package com.aether.app.ui.chat.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aether.app.R
import com.aether.app.data.ChatAgentProfile

/** Only complete prompts supplied by a chat agent send immediately. */
internal data class ChatStarter(
    val icon: ImageVector,
    val label: String,
    val text: String,
    val hint: String? = null,
    val send: Boolean = false,
)

/** The parent supplies the area between the header and composer, including when the IME is up. */
@Composable
internal fun AetherWelcome(modifier: Modifier) {
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.background.luminance() < .4f
    val title = MaterialTheme.typography.titleMedium.copy(
        fontSize = 20.sp, lineHeight = 28.sp, fontWeight = FontWeight.Normal, letterSpacing = 0.sp,
    )
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Column(
            Modifier.widthIn(max = 460.dp).fillMaxWidth()
                .verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                stringResource(R.string.aether_home_welcome),
                modifier = Modifier.semantics { heading() },
                color = if (dark) Color.White else scheme.onSurface,
                style = title, textAlign = TextAlign.Center,
            )
            Text(
                stringResource(R.string.aether_home_question),
                color = if (dark) Color(0xFFAEAEAE) else scheme.onSurfaceVariant,
                style = title, textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
internal fun ChatEmptyState(
    agent: ChatAgentProfile?,
    startersVisible: Boolean,
    onSend: (String) -> Unit,
    onPrefill: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    if (agent == null) {
        AetherWelcome(modifier)
        return
    }
    val starters = when {
        !startersVisible -> emptyList()
        else -> agent.starters.map { ChatStarter(Icons.AutoMirrored.Outlined.Send, it, it, send = true) }
    }
    fun pick(starter: ChatStarter) {
        haptic.performHapticFeedback(HapticFeedbackType.ContextClick)
        if (starter.send) onSend(starter.text) else onPrefill(starter.text.trimEnd() + " ")
    }
    StarterPanel(modifier, starters, ::pick) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(agentIcon(agent.avatar), null, Modifier.size(22.dp), tint = scheme.onSurfaceVariant)
            Text(
                agent.name,
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = scheme.onSurface,
                textAlign = TextAlign.Center,
            )
        }
        if (agent.description.isNotBlank()) {
            Text(
                agent.description, style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant, textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
    }
}

@Composable
private fun ChatStarter.actionLabel() = stringResource(
    if (send) R.string.aether_starter_send else R.string.aether_starter_prefill,
)

/** Chat and Studio share the same top inset and compact single-column layout. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun StarterPanel(
    modifier: Modifier,
    starters: List<ChatStarter>,
    onTap: (ChatStarter) -> Unit,
    header: @Composable () -> Unit,
) {
    val imeVisible = WindowInsets.isImeVisible
    Box(modifier.fillMaxWidth(), contentAlignment = if (imeVisible) Alignment.BottomCenter else Alignment.TopCenter) {
        if (imeVisible) {
            if (starters.isNotEmpty()) StarterChips(starters, onTap)
        } else {
            Column(
                Modifier.widthIn(max = 520.dp).fillMaxWidth().verticalScroll(rememberScrollState())
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                header()
                if (starters.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    StarterList(starters, onTap)
                }
            }
        }
    }
}

@Composable
private fun StarterList(starters: List<ChatStarter>, onTap: (ChatStarter) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = scheme.surfaceContainerLow,
        contentColor = scheme.onSurface,
    ) {
        Column {
            starters.forEach { starter ->
                Row(
                    Modifier.fillMaxWidth()
                        .clickable(role = Role.Button, onClickLabel = starter.actionLabel()) { onTap(starter) }
                        .heightIn(min = 48.dp)
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (!starter.send) Icon(starter.icon, null, Modifier.size(18.dp), tint = scheme.onSurfaceVariant)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(starter.label, style = MaterialTheme.typography.titleSmall)
                        if (starter.hint != null) {
                            Text(starter.hint, color = scheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    // Only a prompt that immediately sends gets the outgoing arrow.
                    if (starter.send) Icon(starter.icon, null, Modifier.size(18.dp), tint = scheme.onSurface)
                }
            }
        }
    }
}

/** With the keyboard open, keep the same actions within reach in one scrolling strip. */
@Composable
private fun StarterChips(starters: List<ChatStarter>, onTap: (ChatStarter) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        starters.forEach { starter ->
            Row(
                Modifier.widthIn(max = 280.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(scheme.surfaceContainer)
                    .clickable(role = Role.Button, onClickLabel = starter.actionLabel()) { onTap(starter) }
                    .heightIn(min = 48.dp)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(starter.icon, null, Modifier.size(18.dp), tint = scheme.onSurfaceVariant)
                Text(starter.label, style = MaterialTheme.typography.labelLarge, color = scheme.onSurface,
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
