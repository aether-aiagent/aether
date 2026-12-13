package com.aether.app.ui.chat.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aether.app.R

@Composable
internal fun DotDockItem(active: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    Box(modifier.heightIn(min = 48.dp)
        .semantics { selected = active; contentDescription = "Aether Agent" }
        .clickable(role = Role.Tab, onClick = onClick), contentAlignment = Alignment.Center) {
        Box(Modifier.size(width = 66.dp, height = 38.dp).clip(RoundedCornerShape(20.dp))
            .background(if (active) colors.surfaceContainerHigh else Color.Transparent),
            contentAlignment = Alignment.Center) {
            Icon(painterResource(R.drawable.ic_dot_agent), null, Modifier.size(25.dp),
                tint = if (active) colors.onSurface else colors.onSurfaceVariant)
        }
    }
}

@Composable
internal fun DotIdentityBar(workspace: String, busy: Boolean, enabled: Boolean, onNew: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(painterResource(R.drawable.ic_dot_agent), null, Modifier.size(25.dp))
        Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
            Text("Aether Agent", style = MaterialTheme.typography.titleSmall)
            if (workspace.isNotBlank()) Text(workspace, style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (busy) LinearProgressIndicator(Modifier.width(64.dp))
        }
        IconButton(onClick = onNew, enabled = enabled) {
            Icon(Icons.Default.Add, stringResource(R.string.settings_telegram_new_chat))
        }
    }
}

@Composable
internal fun AetherStartPanel(modifier: Modifier, showStarters: Boolean, onPrefill: (String) -> Unit) =
    StudioAgentStartPanel(modifier, showStarters, onPrefill)
