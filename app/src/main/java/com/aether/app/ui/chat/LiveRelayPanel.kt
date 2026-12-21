package com.aether.app.ui.chat

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aether.app.R
import com.aether.app.agent.CustomReasoning
import com.aether.app.agent.LiveDelegateEffortOption
import com.aether.app.agent.LiveDelegateError
import com.aether.app.agent.liveDelegateEffortOptions
import com.aether.app.agent.isLiveDelegate
import com.aether.app.agent.LiveDelegateStart
import com.aether.app.agent.LiveDelegateTarget
import com.aether.app.agent.SubagentStatus
import com.aether.app.llm.ProviderConfig
import com.aether.app.local.LocalModelCatalog
import com.aether.app.ui.chat.components.compactThinkingLabel
import kotlinx.coroutines.launch

private data class RelayModel(val provider: ProviderConfig, val id: String, val title: String)

/** Explicit text boundary: a call never forwards its transcript or starts a remote job automatically. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun LiveRelayPanel(session: LiveModeSession, suggested: String?, onDismiss: () -> Unit) {
    val runs by session.relayRuns.collectAsStateWithLifecycle(initialValue = emptyList())
    val providers by session.relayProviders.collectAsStateWithLifecycle(initialValue = emptyList())
    val catalogs by session.relayCatalogs.collectAsStateWithLifecycle(initialValue = emptyMap())
    val appSettings by session.relaySettings.collectAsStateWithLifecycle(initialValue = com.aether.app.data.AppSettings())
    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme
    var brief by remember { mutableStateOf(suggested.orEmpty().take(4000)) }
    var query by remember { mutableStateOf("") }
    var picking by remember { mutableStateOf(false) }
    var pickedProvider by remember { mutableStateOf<String?>(null) }
    var pickedModel by remember { mutableStateOf<String?>(null) }
    var effort by remember { mutableStateOf<LiveDelegateEffortOption?>(null) }
    var sending by remember { mutableStateOf(false) }
    var failure by remember { mutableStateOf<LiveDelegateError?>(null) }
    val selectable = remember(providers, catalogs) {
        providers.filter { it.enabled && !LocalModelCatalog.isLocal(it.id) }.flatMap { p ->
            (catalogs[p.id].orEmpty().map { RelayModel(p, it.id, it.displayName ?: it.id) } +
                RelayModel(p, p.model, p.model)).filter { it.id.isNotBlank() }.distinctBy { it.id }
        }
    }
    val selected = selectable.firstOrNull { it.provider.id == pickedProvider && it.id == pickedModel }
    val levels = remember(selected, catalogs, appSettings.reasoningConfigs) {
        selected?.let {
            val config = it.provider.copy(model = it.id)
            liveDelegateEffortOptions(config, catalogs[config.id]?.firstOrNull { entry -> entry.id == config.model },
                appSettings.reasoningConfigs[CustomReasoning.key(config)])
        }.orEmpty()
    }
    val waiting = sending || runs.any { it.isLiveDelegate() && it.status.active }
    val maxHeight = (LocalConfiguration.current.screenHeightDp * .79f).dp
    Dialog(onDismissRequest = onDismiss) {
        Surface(Modifier.fillMaxWidth().imePadding(), shape = RoundedCornerShape(24.dp), color = colors.surfaceContainerHigh) {
            Column(
                Modifier.fillMaxWidth().heightIn(max = maxHeight).verticalScroll(rememberScrollState()).padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(stringResource(R.string.live_relay_title), style = MaterialTheme.typography.titleLarge)
                if (picking) {
                    OutlinedTextField(query, { query = it.take(120) }, Modifier.fillMaxWidth(), singleLine = true,
                        label = { Text(stringResource(R.string.live_relay_search)) })
                    val match = query.trim()
                    val models = selectable.asSequence()
                        .filter { match.isEmpty() || "${it.title} ${it.provider.name}".contains(match, ignoreCase = true) }
                        .take(24).toList()
                    if (models.isEmpty()) Text(stringResource(R.string.live_relay_no_models), style = MaterialTheme.typography.bodySmall)
                    for (choice in models) {
                        Column(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable {
                            pickedProvider = choice.provider.id
                            pickedModel = choice.id
                            effort = null
                            picking = false
                        }.padding(vertical = 6.dp)) {
                            Text(choice.title, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyLarge)
                            Text(choice.provider.name, color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    TextButton(onClick = { picking = false }) { Text(stringResource(R.string.settings_action_cancel)) }
                } else {
                    Text(stringResource(R.string.live_relay_network_notice), color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                    TextButton(onClick = { picking = true }, enabled = !sending) {
                        Text(selected?.let { "${it.provider.name} · ${it.title}" } ?: stringResource(R.string.ui_choose_a_model),
                            maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    if (levels.isNotEmpty()) {
                        Text(stringResource(R.string.live_relay_effort), style = MaterialTheme.typography.labelLarge)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(selected = effort == null, onClick = { effort = null }, label = { Text(stringResource(R.string.ui_auto)) })
                            for (choice in levels) FilterChip(selected = effort == choice, onClick = { effort = choice },
                                label = { Text(choice.effort?.let { compactThinkingLabel(it) } ?: choice.label) })
                        }
                    }
                    OutlinedTextField(brief, { brief = it.take(4000); failure = null }, Modifier.fillMaxWidth(),
                        enabled = !sending, minLines = 2, maxLines = 5, label = { Text(stringResource(R.string.live_relay_brief)) })
                    failure?.let { problem ->
                        val label = when (problem) {
                            LiveDelegateError.AUTH_REQUIRED -> R.string.live_relay_auth_required
                            LiveDelegateError.BUSY -> R.string.live_relay_working
                            LiveDelegateError.EFFORT_UNSUPPORTED -> R.string.live_relay_effort_invalid
                            else -> R.string.live_relay_send_failed
                        }
                        Text(stringResource(label), color = colors.error)
                    }
                    Button(
                        enabled = selected != null && brief.isNotBlank() && !waiting,
                        onClick = {
                            val target = selected ?: return@Button
                            val task = brief.trim()
                            val option = effort?.takeIf { it in levels }
                            val request = LiveDelegateTarget(target.provider.id, target.id, option?.effort, option?.customEffort)
                            sending = true
                            failure = null
                            scope.launch {
                                try {
                                    when (val result = session.submitRelay(request, task)) {
                                        is LiveDelegateStart.Started -> brief = ""
                                        is LiveDelegateStart.Rejected -> failure = result.reason
                                    }
                                } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                                catch (_: Exception) { failure = LiveDelegateError.UNAVAILABLE }
                                finally { sending = false }
                            }
                        },
                    ) { Text(stringResource(if (waiting) R.string.live_relay_working else R.string.live_relay_send)) }
                    for (run in runs.sortedByDescending { it.createdAt }.take(5)) {
                        HorizontalDivider()
                        Text(run.model, style = MaterialTheme.typography.titleSmall)
                        val status = when (run.status) {
                            SubagentStatus.QUEUED, SubagentStatus.RUNNING -> R.string.live_relay_working
                            SubagentStatus.COMPLETED -> R.string.live_relay_done
                            SubagentStatus.FAILED -> R.string.live_relay_send_failed
                            SubagentStatus.STOPPED, SubagentStatus.INTERRUPTED -> R.string.live_relay_stopped
                        }
                        Text(stringResource(status), color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
                        if (run.isLiveDelegate() && run.status.active) {
                            TextButton(onClick = { scope.launch { session.stopRelay(run.id) } }) { Text(stringResource(R.string.live_relay_stop)) }
                        }
                        val response = if (run.status.active) run.preview else run.output
                        if (response.isNotBlank()) {
                            Text(response.take(8000), style = MaterialTheme.typography.bodyMedium)
                            if (run.status == SubagentStatus.COMPLETED) TextButton(onClick = {
                                session.readRelayAloud(response)
                                onDismiss()
                            }) { Text(stringResource(R.string.live_relay_read)) }
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = onDismiss) { Text(stringResource(R.string.settings_action_close)) }
                    }
                }
            }
        }
    }
}
