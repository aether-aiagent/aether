package com.aether.app.ui.chat

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.aether.app.R
import com.aether.app.core.ChatMessage
import com.aether.app.sharing.SharedPublicAddress
import com.aether.app.sharing.SharedPublicIdentityMismatch
import com.aether.app.sharing.SharedChatLine
import com.aether.app.sharing.SharedSessionServer
import com.aether.app.sharing.SharedTls
import com.aether.app.sharing.SharedWebView
import com.aether.app.sharing.sharedChatLines
import com.aether.app.ui.common.Button
import com.aether.app.ui.common.OutlinedButton
import com.aether.app.ui.common.TextButton
import kotlinx.coroutines.*
import java.net.Inet4Address
import java.net.NetworkInterface
import java.util.concurrent.atomic.AtomicReference
import javax.net.ssl.SSLContext

private object LocalServerIdentity : ActivityResultContracts.OpenDocument() {
    override fun createIntent(context: Context, input: Array<String>): Intent =
        super.createIntent(context, input).putExtra(Intent.EXTRA_LOCAL_ONLY, true)
}

/** The renderer sees only a sanitized immutable page. Cancellation revokes reads
 * immediately; use closes the listener and clients on IO even if startup races Stop. */
private suspend fun serveChat(
    tls: SSLContext,
    password: CharArray,
    page: AtomicReference<String>,
    publicAddress: SharedPublicAddress?,
    onCount: (Int) -> Unit,
) = withContext(Dispatchers.IO) {
    val lease = coroutineContext.job
    val host = try {
        SharedSessionServer(
            tls, password, render = { if (lease.isActive) page.get() else "" },
            publicAddress = publicAddress,
        )
    } finally {
        password.fill('\u0000')
    }
    host.use {
        ensureActive()
        host.start()
        while (isActive) {
            check(host.boundPort != 0)
            val count = host.activeViewers()
            withContext(Dispatchers.Main.immediate) { onCount(count) }
            delay(2_000)
        }
    }
}

private fun localAddresses(): List<String> = try {
    NetworkInterface.getNetworkInterfaces().toList()
        .filter { it.isUp && !it.isLoopback }
        .flatMap { it.inetAddresses.toList() }
        .filterIsInstance<Inet4Address>()
        .filter { it.isSiteLocalAddress && !it.isLoopbackAddress && !it.isLinkLocalAddress }
        .mapNotNull { it.hostAddress }.distinct().take(4).map { "https://$it:6779/" }
} catch (_: Exception) {
    emptyList() // A restricted network API must not be presented as a verified address.
}

/** Mounted under the header and keyed to the current Chat. Only an explicit
 * minimize action keeps sharing alive with the persistent, tappable Stop strip. */
@Composable
internal fun SharedSessionDialog(
    messages: List<ChatMessage>,
    activeTurnId: String?,
    onDismiss: () -> Unit,
) {
    val resolver = LocalContext.current.applicationContext.contentResolver
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val scope = rememberCoroutineScope()
    val language = LocalConfiguration.current.locales[0]?.language ?: "en"
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val title = stringResource(R.string.aether_share_chat)
    val page = remember { AtomicReference("") }
    var preview by remember(messages, activeTurnId, language, dark) { mutableStateOf<List<SharedChatLine>?>(null) }
    var confirmed by remember(preview) { mutableStateOf(false) }
    var identity by remember { mutableStateOf<Uri?>(null) }
    var certificatePassword by remember { mutableStateOf("") }
    var guestPassword by remember { mutableStateOf("") }
    var publicMode by remember { mutableStateOf(false) }
    var publicIp by remember { mutableStateOf("") }
    val publicAddress = remember(publicMode, publicIp) {
        if (publicMode) SharedPublicAddress.parse(publicIp) else null
    }
    var failure by remember { mutableIntStateOf(0) }
    var hosting by remember { mutableStateOf(false) }
    var viewers by remember { mutableStateOf<Int?>(null) }
    var minimized by remember { mutableStateOf(false) }
    var task by remember { mutableStateOf<Job?>(null) }

    fun close() {
        task?.cancel()
        page.set("")
        certificatePassword = ""
        guestPassword = ""
        identity = null
        onDismiss()
    }

    DisposableEffect(Unit) {
        onDispose { task?.cancel(); page.set("") }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) {
        // A system picker temporarily pauses the unstarted form. Never restore secrets or a listener.
        if (hosting) close() else {
            certificatePassword = ""
            guestPassword = ""
            confirmed = false
        }
    }
    LaunchedEffect(messages, activeTurnId, language, dark) {
        try {
            val (lines, html) = withContext(Dispatchers.Default) {
                val filtered = sharedChatLines(messages, activeTurnId)
                filtered to SharedWebView.render(title, filtered, language, dark)
            }
            preview = lines
            page.set(html)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            task?.cancel()
            page.set("")
            hosting = false
            viewers = null
            minimized = false
            preview = emptyList()
            failure = R.string.aether_share_preview_error
        }
    }
    val addresses by produceState<List<String>>(emptyList()) {
        while (isActive) {
            value = withContext(Dispatchers.IO) { localAddresses() }
            delay(15_000)
        }
    }
    val picker = rememberLauncherForActivityResult(LocalServerIdentity) { uri ->
        if (uri != null && !hosting) {
            if (uri.scheme == ContentResolver.SCHEME_CONTENT && !uri.authority.isNullOrBlank()) {
                identity = uri
                failure = 0
            } else failure = R.string.aether_share_cert_error
        }
    }
    val minLength = if (publicMode) 20 else 12
    val validGuest = guestPassword.length in minLength..128 && guestPassword.isNotBlank() &&
        guestPassword.all { it in ' '..'~' } && guestPassword != certificatePassword
    val ready = confirmed && (!publicMode || publicAddress != null) && !preview.isNullOrEmpty() && validGuest &&
        identity != null && certificatePassword.isNotEmpty() && !hosting

    fun start() {
        val source = identity ?: return
        if (!ready || hosting || !lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) return
        hosting = true
        failure = 0
        val key = certificatePassword.toCharArray()
        val guest = guestPassword.toCharArray()
        certificatePassword = ""
        guestPassword = ""
        confirmed = false
        task = scope.launch(start = CoroutineStart.UNDISPATCHED) {
            var loaded = false
            try {
                val tls = runInterruptible(Dispatchers.IO) {
                    checkNotNull(resolver.openInputStream(source)).use { SharedTls.load(it, key, publicAddress) }
                }
                key.fill('\u0000')
                loaded = true
                identity = null
                if (publicAddress == null) {
                    serveChat(tls, guest, page, null) { viewers = it }
                } else {
                    val ended = withTimeoutOrNull(30 * 60_000L) {
                        serveChat(tls, guest, page, publicAddress) { viewers = it }
                        false
                    } ?: true
                    if (ended) {
                        minimized = false
                        failure = R.string.aether_share_public_timeout
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: SharedPublicIdentityMismatch) {
                failure = R.string.aether_share_public_cert_error
                minimized = false
            } catch (_: Exception) {
                failure = if (loaded) R.string.aether_share_network_error else R.string.aether_share_cert_error
                minimized = false
            } finally {
                key.fill('\u0000')
                guest.fill('\u0000')
                hosting = false
                viewers = null
            }
        }
    }

    val count = viewers
    if (count != null && minimized) {
        SharedSessionStrip(count, onOpen = { minimized = false }, onStop = ::close)
        return
    }
    AlertDialog(
        properties = DialogProperties(securePolicy = SecureFlagPolicy.SecureOn),
        onDismissRequest = ::close,
        title = { Text(stringResource(R.string.aether_share_title)) },
        text = {
            key(hosting, count != null) {
                Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (failure != 0) Text(stringResource(failure), color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                    when {
                        count != null -> {
                            Text(stringResource(R.string.aether_share_viewers, count), style = MaterialTheme.typography.titleMedium)
                            AddressPanel(addresses, publicAddress)
                            Text(stringResource(R.string.aether_share_login))
                            Text(stringResource(R.string.aether_share_stop_hint), style = MaterialTheme.typography.bodySmall)
                            SharedPreview(preview, review = false)
                        }
                        hosting -> {
                            LinearProgressIndicator(Modifier.fillMaxWidth())
                            Text(stringResource(R.string.aether_share_starting))
                        }
                        else -> {
                            Text(stringResource(R.string.aether_share_scope))
                            SharedPreview(preview, review = true)
                            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(
                                value = publicMode, role = Role.Checkbox,
                                onValueChange = { publicMode = it; confirmed = false; failure = 0 }),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Checkbox(checked = publicMode, onCheckedChange = null)
                                Text(stringResource(R.string.aether_share_public_mode))
                            }
                            if (publicMode) {
                                OutlinedTextField(
                                    value = publicIp,
                                    onValueChange = { publicIp = it.take(32); confirmed = false; failure = 0 },
                                    modifier = Modifier.fillMaxWidth(),
                                    label = { Text(stringResource(R.string.aether_share_public_ip)) },
                                    isError = publicIp.isNotBlank() && publicAddress == null,
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(autoCorrectEnabled = false),
                                )
                                Text(stringResource(R.string.aether_share_public_setup), style = MaterialTheme.typography.bodySmall)
                                if (publicAddress != null) {
                                    AddressPanel(addresses, publicAddress)
                                }
                            } else {
                                Text(stringResource(R.string.aether_share_network), style = MaterialTheme.typography.bodySmall)
                                AddressPanel(addresses)
                            }
                            OutlinedButton(onClick = {
                                identity = null
                                failure = 0
                                try { picker.launch(arrayOf("*/*")) }
                                catch (_: Exception) { failure = R.string.aether_share_cert_error }
                            }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                                Text(stringResource(if (identity == null) R.string.aether_share_pick else R.string.aether_share_change))
                            }
                            if (identity != null) {
                                SharePassword(certificatePassword, R.string.aether_share_cert_password) { certificatePassword = it }
                                SharePassword(guestPassword, R.string.aether_share_guest_password,
                                    invalid = guestPassword.isNotEmpty() && !validGuest) { guestPassword = it }
                                Text(stringResource(if (publicMode) R.string.aether_share_public_password_hint
                                    else R.string.aether_share_password_hint), style = MaterialTheme.typography.bodySmall)
                                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(
                                    value = confirmed, role = Role.Checkbox,
                                    enabled = !preview.isNullOrEmpty(), onValueChange = { confirmed = it }),
                                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Checkbox(checked = confirmed, onCheckedChange = null, enabled = !preview.isNullOrEmpty())
                                    Text(stringResource(R.string.aether_share_consent), style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (hosting) Button(onClick = ::close) {
                Text(stringResource(if (count == null) R.string.settings_action_cancel else R.string.aether_share_stop))
            } else Button(onClick = ::start, enabled = ready) { Text(stringResource(R.string.aether_share_start)) }
        },
        dismissButton = {
            if (count != null) TextButton(onClick = { minimized = true }) { Text(stringResource(R.string.aether_share_hide)) }
            else if (!hosting) TextButton(onClick = ::close) { Text(stringResource(R.string.settings_action_cancel)) }
        },
    )
}

@Composable
private fun SharedSessionStrip(count: Int, onOpen: () -> Unit, onStop: () -> Unit) {
    Surface(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 3.dp),
        shape = RoundedCornerShape(15.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f).clickable(role = Role.Button, onClick = onOpen).heightIn(min = 48.dp)
                .padding(start = 12.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Outlined.Lock, contentDescription = null, modifier = Modifier.size(17.dp))
                Text(stringResource(R.string.aether_share_live, count), style = MaterialTheme.typography.labelLarge)
            }
            TextButton(onClick = onStop, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.aether_share_stop))
            }
        }
    }
}

@Composable
private fun AddressPanel(addresses: List<String>, publicAddress: SharedPublicAddress? = null) {
    Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stringResource(if (publicAddress == null) R.string.aether_share_address_hint
                else R.string.aether_share_public_url), style = MaterialTheme.typography.bodySmall)
            if (publicAddress == null && addresses.isEmpty()) Text(stringResource(R.string.aether_share_no_address))
            else SelectionContainer {
                Text(publicAddress?.url ?: addresses.joinToString("\n"), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun SharePassword(value: String, label: Int, invalid: Boolean = false, change: (String) -> Unit) {
    OutlinedTextField(
        value = value, onValueChange = change, singleLine = true, isError = invalid,
        label = { Text(stringResource(label)) }, modifier = Modifier.fillMaxWidth(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
        visualTransformation = PasswordVisualTransformation(),
    )
}

@Composable
private fun SharedPreview(lines: List<SharedChatLine>?, review: Boolean) {
    // Show the actual bounded payload before the user can reach the confirmation.
    // Never collapse a changed preview simply because a previous one was hidden.
    var expanded by remember(if (review) lines else null) { mutableStateOf(review) }
    when {
        lines == null -> LinearProgressIndicator(Modifier.fillMaxWidth())
        lines.isEmpty() -> Text(stringResource(R.string.aether_share_empty), style = MaterialTheme.typography.bodySmall)
        else -> {
            TextButton(onClick = { expanded = !expanded }, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(if (expanded) stringResource(R.string.aether_share_collapse, lines.size)
                    else stringResource(R.string.aether_share_preview, lines.size))
            }
            if (expanded) Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                Column(Modifier.fillMaxWidth().heightIn(max = 240.dp).verticalScroll(rememberScrollState()).padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (line in lines) {
                        Text(if (line.owner) stringResource(R.string.aether_share_you) else "Aether",
                            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(line.text, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}
