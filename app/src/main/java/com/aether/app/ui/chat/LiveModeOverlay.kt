package com.aether.app.ui.chat

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aether.app.R
import com.aether.app.data.LiveModeAccess
import com.aether.app.ui.chat.components.ConversationPalette
import com.aether.app.ui.theme.LocalLiteEffects

private val LiveInk = Color(0xFFF3F7FF)
private val LiveBackground = Color(0xFF05285A)
private val LiveEndFill = Color(0xFFDD302D)
private val LiveColors = darkColorScheme(
    primary = Color(0xFF90C8FF),
    secondary = Color(0xFF87B4F8),
    tertiary = Color(0xFF71C0F8),
    surface = LiveBackground,
    onSurface = LiveInk,
    onSurfaceVariant = Color(0xFFD5E7F7),
    error = Color(0xFFFFDDD9),
    surfaceContainerHigh = Color(0xFF172E49),
    tertiaryContainer = Color(0xFF162D49),
    onTertiaryContainer = Color(0xFFD0E6FF),
)

/** Presents the existing Live Mode session; it does not own the microphone or other permissions. */
@Composable
internal fun LiveModeOverlay(session: LiveModeSession, onClose: () -> Unit) {
    val ui by session.state.collectAsStateWithLifecycle()
    val listener = session.listener
    var relayOpen by remember(session) { mutableStateOf(false) }
    // The microphone may not stay open in the background without a foreground service.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { session.pause() }

    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        MaterialTheme(colorScheme = LiveColors) {
            Surface(Modifier.fillMaxSize(), color = LiveBackground, contentColor = LiveInk) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    LiveBackdrop()
                    BoxWithConstraints(
                        Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        val compact = maxHeight < 420.dp
                        val bundledCall = com.aether.app.BuildConfig.BUNDLED_CALL_MODEL && ui.localConversation
                        val hasTranscript = !bundledCall && (ui.exchanges.isNotEmpty() || ui.asking != null)
                        Column(Modifier.widthIn(max = 600.dp).fillMaxSize()) {
                            // Pin controls below the weighted area so transcripts/errors cannot push End offscreen.
                            Column(
                                Modifier.fillMaxWidth().weight(1f),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                LiveIdentity(ui, listener, compact, session::interrupt)
                                LiveStatus(ui, listener, compact)
                                if (hasTranscript) {
                                    LiveConversation(ui, Modifier.weight(1f).padding(horizontal = 4.dp))
                                } else Spacer(Modifier.weight(1f))
                            }
                            LiveAccessLine(ui)
                            if (!bundledCall && ui.localConversation && ui.model.isNotBlank()) {
                                TextButton(onClick = {
                                    session.pause()
                                    relayOpen = true
                                }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                                    Text(stringResource(R.string.live_relay_open))
                                }
                            }
                            LiveControls(ui, session, onClose, compact)
                        }
                    }
                }
            }
        }
    }
    if (relayOpen && ui.localConversation) {
        LiveRelayPanel(session, ui.relaySuggestion ?: ui.exchanges.lastOrNull()?.user) { relayOpen = false }
    }
}

/** One viewport-sized paint, no system-overlay or captured-screen content. */
@Composable
private fun LiveBackdrop() {
    Canvas(Modifier.fillMaxSize()) {
        drawRect(Brush.linearGradient(
            0f to Color(0xFF07688A),
            .47f to Color(0xFF00538F),
            1f to LiveBackground,
            start = Offset.Zero,
            end = Offset(size.width * 1.1f, size.height * .92f),
        ))
        // Keep edge light outside the mostly central status text, not a captured backdrop.
        drawRect(Brush.radialGradient(
            colors = listOf(Color(0x3C6DB4D0), Color.Transparent),
            center = Offset(0f, size.height * .11f),
            radius = size.minDimension * .88f,
        ))
        drawRect(Brush.radialGradient(
            colors = listOf(Color(0x3C71AECC), Color.Transparent),
            center = Offset(size.width, size.height * .09f),
            radius = size.minDimension * .82f,
        ))
    }
}

@Composable
private fun LiveAccessLine(ui: LiveUi) {
    // Only report the effective model and access once session startup has resolved them.
    if (ui.model.isBlank()) return
    Text(
        text = "${stringResource(accessLabel(ui.access))} · ${ui.model}",
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        overflow = TextOverflow.Ellipsis,
        maxLines = 2,
        textAlign = TextAlign.Center,
    )
}

@Composable
internal fun ExperimentalTag() {
    Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.tertiaryContainer) {
        Text(stringResource(R.string.live_experimental), style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onTertiaryContainer, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
    }
}

internal fun accessLabel(access: LiveModeAccess): Int = when (access) {
    LiveModeAccess.TALK -> R.string.live_access_talk_short
    LiveModeAccess.READ -> R.string.live_access_read_short
    LiveModeAccess.START_TASKS -> R.string.live_access_tasks_short
}

@Composable
private fun LiveIdentity(ui: LiveUi, listener: LiveListener, compact: Boolean, onPress: () -> Unit) {
    val lite = LocalLiteEffects.current
    val starting = ui.phase == LivePhase.STARTING
    val moving = starting || ui.phase == LivePhase.THINKING || ui.phase == LivePhase.SPEAKING
    val breath = if (moving && !lite) {
        rememberInfiniteTransition(label = "live-avatar").animateFloat(
            initialValue = .97f, targetValue = 1.03f,
            animationSpec = infiniteRepeatable(tween(1_300), RepeatMode.Reverse),
            label = "live-avatar-breath",
        )
    } else null
    val level by animateFloatAsState(
        targetValue = if (!lite && ui.phase == LivePhase.LISTENING && listener.level.isFinite()) {
            listener.level.coerceIn(0f, 1f)
        } else 0f,
        animationSpec = tween(120), label = "live-avatar-level",
    )
    val name = stringResource(R.string.aether_mobile_avatar_label)
    val action = stringResource(when (ui.phase) {
        LivePhase.STARTING -> R.string.live_status_starting
        LivePhase.LISTENING -> R.string.live_pause
        LivePhase.PAUSED -> R.string.live_resume
        else -> R.string.live_interrupt
    })
    Column(
        modifier = Modifier.padding(top = if (compact) 4.dp else 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (compact) 0.dp else 4.dp),
    ) {
        Box(
            Modifier.size(if (compact) 48.dp else 68.dp).clip(CircleShape)
                .clickable(enabled = !starting, role = Role.Button, onClickLabel = action, onClick = onPress)
                .semantics { contentDescription = name },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_aether_header_face),
                contentDescription = null,
                tint = LiveInk,
                modifier = Modifier.size(if (compact) 39.dp else 62.dp).graphicsLayer {
                    val factor = (breath?.value ?: 1f) + level * .045f
                    scaleX = factor
                    scaleY = factor
                },
            )
        }
        Text(
            name,
            modifier = Modifier.clearAndSetSemantics { },
            style = MaterialTheme.typography.titleSmall,
            color = LiveInk,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
private fun LiveConversation(ui: LiveUi, modifier: Modifier) {
    val list = rememberLazyListState()
    val count = ui.exchanges.size + if (ui.asking != null) 1 else 0
    LaunchedEffect(count, ui.streaming.length / 80) { if (count > 0) list.animateScrollToItem(count - 1) }
    LazyColumn(modifier.fillMaxWidth(), state = list, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        items(ui.exchanges) { exchange -> LiveExchangeItem(exchange.user, exchange.reply) }
        ui.asking?.let { asking -> item { LiveExchangeItem(asking, ui.streaming, pending = true) } }
    }
}

@Composable
private fun LiveExchangeItem(user: String, reply: String, pending: Boolean = false) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Surface(Modifier.align(Alignment.End).widthIn(max = 320.dp), shape = RoundedCornerShape(18.dp),
            color = ConversationPalette.User, contentColor = ConversationPalette.Text) {
            Text(user, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp))
        }
        if (reply.isNotBlank() || pending) {
            Surface(Modifier.align(Alignment.Start).widthIn(max = 520.dp), shape = RoundedCornerShape(18.dp),
                color = ConversationPalette.Assistant, contentColor = ConversationPalette.Text) {
                Text(if (reply.isNotBlank()) reply else "…", style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp))
            }
        }
    }
}

@Composable
private fun LiveStatus(ui: LiveUi, listener: LiveListener, compact: Boolean) {
    val error = ui.error ?: listener.error
    val text = when {
        error != null -> error
        ui.phase == LivePhase.LISTENING && listener.partial.isNotBlank() -> listener.partial
        else -> stringResource(statusLabel(ui, listener.hearing))
    }
    val liveAnnouncement = if (listener.partial.isBlank() || ui.phase != LivePhase.LISTENING || error != null)
        Modifier.semantics { liveRegion = LiveRegionMode.Polite } else Modifier
    Column(
        Modifier.fillMaxWidth().padding(
            top = if (compact) 4.dp else 20.dp, bottom = if (compact) 4.dp else 12.dp,
        ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        val errorPlate = if (error == null) Modifier else Modifier
            .background(LiveBackground, RoundedCornerShape(14.dp)).padding(horizontal = 12.dp, vertical = 6.dp)
        Text(text, modifier = liveAnnouncement.then(errorPlate),
            style = if (compact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center, maxLines = if (compact) 2 else 3,
            overflow = TextOverflow.Ellipsis,
            color = if (error != null) MaterialTheme.colorScheme.error else LiveInk)
        ui.notice?.let {
            Spacer(Modifier.size(4.dp))
            Text(it, style = MaterialTheme.typography.labelMedium, color = LiveInk,
                maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
        }
    }
}

private fun statusLabel(ui: LiveUi, hearing: LiveHearing): Int = when (ui.phase) {
    LivePhase.STARTING -> R.string.live_status_starting
    LivePhase.THINKING -> if (ui.tool != null) R.string.live_status_reading else R.string.live_status_thinking
    LivePhase.SPEAKING -> R.string.live_voice_speaking
    LivePhase.PAUSED -> R.string.live_voice_paused
    LivePhase.LISTENING -> when (hearing) {
        LiveHearing.HEARING -> R.string.live_status_hearing
        LiveHearing.TRANSCRIBING -> R.string.live_status_transcribing
        else -> R.string.live_status_listening
    }
}

@Composable
private fun LiveControls(
    ui: LiveUi,
    session: LiveModeSession,
    onClose: () -> Unit,
    compact: Boolean,
) {
    val colors = MaterialTheme.colorScheme
    val paused = ui.phase == LivePhase.PAUSED
    val starting = ui.phase == LivePhase.STARTING
    val canInterrupt = ui.phase == LivePhase.THINKING || ui.phase == LivePhase.SPEAKING
    val canPlan = ui.access == LiveModeAccess.START_TASKS && ui.exchanges.isNotEmpty()
    BoxWithConstraints(
        Modifier.fillMaxWidth().padding(top = 6.dp, bottom = if (compact) 8.dp else 40.dp),
        contentAlignment = Alignment.Center,
    ) {
        val button = if (maxWidth < 330.dp || compact) 48.dp
            else (maxWidth * .215f).coerceIn(66.dp, 80.dp)
        val labels = !compact && maxWidth >= 286.dp
        val key = Modifier.size(button).clip(CircleShape)
            .background(colors.onSurface.copy(alpha = .13f))
        Column(Modifier.widthIn(max = 420.dp).fillMaxWidth(.96f), horizontalAlignment = Alignment.CenterHorizontally) {
            if (canPlan) TextButton(onClick = session::sendPlan) {
                Text(stringResource(R.string.live_send_plan), color = LiveInk, textAlign = TextAlign.Center)
            }
            // Auxiliary actions sit on the edges; the stop button never moves as session state changes.
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(if (this@BoxWithConstraints.maxWidth < 260.dp) 2.dp else 8.dp),
                verticalAlignment = Alignment.Top,
            ) {
                LiveControlKey(Modifier.weight(1f), labels,
                    if (canInterrupt) R.string.live_voice_stop_short else null,
                ) {
                    if (canInterrupt) IconButton(onClick = session::interrupt, modifier = key) {
                        Icon(Icons.Filled.Stop, stringResource(R.string.live_interrupt))
                    }
                }
                LiveControlKey(Modifier.weight(1f), labels, R.string.live_voice_end_short) {
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.size(button).clip(CircleShape).background(LiveEndFill),
                        colors = IconButtonDefaults.iconButtonColors(contentColor = Color.White),
                    ) {
                        Icon(Icons.Filled.CallEnd, stringResource(R.string.live_end),
                            Modifier.size(if (compact) 23.dp else 28.dp))
                    }
                }
                LiveControlKey(Modifier.weight(1f), labels, R.string.live_voice_mic_short) {
                    IconButton(onClick = { if (paused) session.resume() else session.pause() },
                        enabled = !starting, modifier = key,
                        colors = IconButtonDefaults.iconButtonColors(
                            contentColor = if (ui.phase == LivePhase.LISTENING) colors.primary else colors.onSurface,
                        ),
                    ) {
                        Icon(
                            if (paused || starting) Icons.Filled.MicOff else Icons.Filled.Mic,
                            stringResource(if (paused) R.string.live_resume else if (starting) R.string.live_status_starting else R.string.live_pause),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveControlKey(modifier: Modifier, labels: Boolean, label: Int?, content: @Composable () -> Unit) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        content()
        if (labels && label != null) {
            Spacer(Modifier.height(4.dp))
            Text(
                stringResource(label), modifier = Modifier.clearAndSetSemantics { },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
                maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
