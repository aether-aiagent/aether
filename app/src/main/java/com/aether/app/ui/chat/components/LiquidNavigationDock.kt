package com.aether.app.ui.chat.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.aether.app.R

@Composable
internal fun LiquidNavigationDock(
    isChat: Boolean,
    onChat: () -> Unit,
    isDot: Boolean,
    onDot: () -> Unit,
    onMore: () -> Unit,
) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 3.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        DockItem(stringResource(R.string.memory_section_chat), Icons.Filled.Home, isChat, onChat, Modifier.weight(1f))
        DotDockItem(isDot, onDot, Modifier.weight(1f))
        DockItem(stringResource(R.string.ui_more_options), Icons.Outlined.Widgets, false, onMore, Modifier.weight(1f))
    }
}

@Composable
internal fun DockItem(label: String, icon: ImageVector, active: Boolean, action: (() -> Unit)?, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    Box(modifier.heightIn(min = 48.dp)
        .semantics { selected = active; contentDescription = label }
        .then(if (action != null) Modifier.clickable(role = Role.Tab, onClick = action) else Modifier),
        contentAlignment = Alignment.Center) {
        Box(Modifier.size(width = 66.dp, height = 38.dp).clip(RoundedCornerShape(20.dp))
            .background(if (active) colors.surfaceContainerHigh else Color.Transparent),
            contentAlignment = Alignment.Center) {
            Icon(icon, null, Modifier.size(23.dp), tint = if (active) colors.onSurface else colors.onSurfaceVariant)
        }
    }
}
