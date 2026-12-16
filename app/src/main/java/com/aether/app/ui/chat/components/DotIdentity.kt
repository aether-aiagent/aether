package com.aether.app.ui.chat.components

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aether.app.R
import com.aether.app.ui.common.AetherMark

@Composable
internal fun DotIdentityBar(workspace: String, busy: Boolean, enabled: Boolean, onNew: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    // MainHeader already shows the project. Keep its name in the action label for TalkBack.
    val newChat = if (workspace.isBlank()) stringResource(R.string.settings_telegram_new_chat)
        else stringResource(R.string.landing_new_chat_in, workspace)
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        AetherMark(24.dp)
        Text(
            stringResource(R.string.aether_studio_wordmark),
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleSmall,
            color = scheme.onSurface, fontWeight = FontWeight.SemiBold,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        if (busy) CircularProgressIndicator(Modifier.size(16.dp), color = scheme.onSurfaceVariant, strokeWidth = 2.dp)
        IconButton(onClick = onNew, enabled = enabled, modifier = Modifier.size(48.dp)) {
            Icon(Icons.Default.Add, newChat, Modifier.size(20.dp))
        }
    }
}

/** The welcome stays quiet; optional starters only fill the draft. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AetherStartPanel(modifier: Modifier, showStarters: Boolean, onPrefill: (String) -> Unit) {
    val imeVisible = WindowInsets.isImeVisible
    if (!showStarters || imeVisible) {
        AetherWelcome(modifier)
        return
    }
    val scheme = MaterialTheme.colorScheme
    val starters = listOf(
        ChatStarter(
            icon = Icons.Outlined.AccountTree,
            label = stringResource(R.string.aether_starter_explore_label),
            text = stringResource(R.string.aether_starter_explore_prompt),
            hint = stringResource(R.string.aether_starter_explore_hint),
        ),
        ChatStarter(
            icon = Icons.Outlined.Terminal,
            label = stringResource(R.string.aether_starter_server_label),
            text = stringResource(R.string.aether_starter_server_prompt),
            hint = stringResource(R.string.aether_starter_server_hint),
        ),
        ChatStarter(
            icon = Icons.Outlined.Code,
            label = stringResource(R.string.aether_starter_interface_label),
            text = stringResource(R.string.aether_starter_interface_prompt),
            hint = stringResource(R.string.aether_starter_interface_hint),
        ),
    )
    var examplesOpen by remember { mutableStateOf(false) }
    Column(
        modifier.fillMaxWidth().padding(horizontal = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AetherWelcome(Modifier.weight(1f))
        // The previous always-open cards now live in a single optional action near the composer.
        Box {
            TextButton(onClick = { examplesOpen = true }, modifier = Modifier.heightIn(min = 48.dp)) {
                Icon(Icons.Outlined.Lightbulb, contentDescription = null, modifier = Modifier.size(16.dp),
                    tint = scheme.onSurfaceVariant)
                Spacer(Modifier.width(7.dp))
                Text(stringResource(R.string.aether_home_examples), color = scheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelLarge)
            }
            DropdownMenu(
                expanded = examplesOpen,
                onDismissRequest = { examplesOpen = false },
                modifier = Modifier.widthIn(max = 310.dp),
            ) {
                starters.forEach { starter ->
                    DropdownMenuItem(
                        text = {
                            Column {
                                Text(starter.label, style = MaterialTheme.typography.labelLarge)
                                starter.hint?.let {
                                    Text(it, style = MaterialTheme.typography.bodySmall,
                                        color = scheme.onSurfaceVariant)
                                }
                            }
                        },
                        leadingIcon = { Icon(starter.icon, contentDescription = null, modifier = Modifier.size(20.dp)) },
                        onClick = {
                            examplesOpen = false
                            onPrefill(starter.text)
                        },
                    )
                }
            }
        }
    }
}
