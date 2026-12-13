package com.aether.app.ui.chat.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aether.app.R

@Composable
internal fun DotDockItem(active: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    Box(modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(28.dp))
        .background(if (active) colors.surfaceContainer else androidx.compose.ui.graphics.Color.Transparent)
        .semantics { selected = active }
        .clickable(role = Role.Tab, onClick = onClick),
        contentAlignment = Alignment.Center) {
        Icon(painterResource(R.drawable.ic_dot_agent), "Aether", Modifier.size(27.dp),
            tint = if (active) colors.onSurface else colors.onSurfaceVariant)
    }
}

@Composable
internal fun DotIdentityBar(workspace: String, busy: Boolean, enabled: Boolean, onNew: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Spacer(Modifier.size(48.dp))
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(painterResource(R.drawable.ic_dot_agent), null, Modifier.size(44.dp), tint = scheme.onSurface)
            Text("Aether", style = MaterialTheme.typography.titleMedium)
            if (workspace.isNotBlank()) Text(workspace, style = MaterialTheme.typography.labelSmall,
                color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (busy) LinearProgressIndicator(Modifier.width(64.dp).padding(top = 4.dp))
        }
        Surface(shape = CircleShape, color = scheme.surfaceContainerHigh) {
            IconButton(onClick = onNew, enabled = enabled) {
                Icon(Icons.Default.Add, stringResource(R.string.settings_telegram_new_chat))
            }
        }
    }
}
