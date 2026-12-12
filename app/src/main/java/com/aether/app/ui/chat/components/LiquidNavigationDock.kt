package com.aether.app.ui.chat.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aether.app.R
import com.aether.app.ui.settings.SettingsPage
import com.aether.app.ui.theme.AetherGlassSurface

/** Phone-only navigation: actual section switches, agent picker and drawer, not mock controls. */
@Composable
internal fun LiquidNavigationDock(
    isChat: Boolean,
    onChat: () -> Unit,
    onCode: () -> Unit,
    onAgents: () -> Unit,
    onMore: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    AetherGlassSurface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        shape = RoundedCornerShape(32.dp),
        color = scheme.surfaceContainerHigh,
        contentColor = scheme.onSurface,
        chrome = true,
        centerOpacityFloor = .50f,
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 5.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            DockItem(stringResource(R.string.memory_section_chat), Icons.Outlined.ChatBubbleOutline,
                isChat, onChat, Modifier.weight(1f))
            DockItem(stringResource(R.string.memory_section_code), Icons.Outlined.Code,
                !isChat, onCode, Modifier.weight(1f))
            DockItem(stringResource(SettingsPage.AGENT.title), Icons.Outlined.AccountCircle,
                false, onAgents, Modifier.weight(1f))
            DockItem(stringResource(R.string.ui_more_options), Icons.Outlined.MoreHoriz,
                false, onMore, Modifier.weight(1f))
        }
    }
}

@Composable
private fun DockItem(label: String, icon: ImageVector, active: Boolean, action: () -> Unit, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier.heightIn(min = 48.dp).clip(CircleShape)
            .background(if (active) colors.primaryContainer else Color.Transparent)
            .semantics { selected = active }
            .clickable(role = Role.Tab, onClick = action)
            .padding(horizontal = 4.dp, vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        val tint = if (active) colors.onPrimaryContainer else colors.onSurfaceVariant
        Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp), tint = tint)
        Text(label, style = MaterialTheme.typography.labelSmall, color = tint,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
