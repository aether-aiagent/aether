package com.aether.app.ui.chat.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Settings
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
import androidx.compose.ui.semantics.contentDescription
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
    // Separate controls on the black canvas, no enclosing glossy capsule.
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 3.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        DockItem(stringResource(R.string.memory_section_chat), Icons.Filled.Home,
            isChat, onChat, Modifier.weight(1f))
        DockItem(stringResource(R.string.memory_section_code), Icons.Outlined.Code,
            !isChat, onCode, Modifier.weight(1f))
        DockItem(stringResource(SettingsPage.AGENT.title), Icons.Outlined.AccountCircle,
            false, onAgents, Modifier.weight(1f))
        DockItem(stringResource(R.string.ui_more_options), Icons.Outlined.MoreHoriz,
            false, onMore, Modifier.weight(1f))
    }
}

@Composable
private fun DockItem(label: String, icon: ImageVector, active: Boolean, action: () -> Unit, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(28.dp))
            .background(if (active) colors.surfaceContainer else Color.Transparent)
            .semantics { selected = active; contentDescription = label }
            .clickable(role = Role.Tab, onClick = action)
            .padding(horizontal = 4.dp, vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        val tint = if (active) colors.onSurface else colors.onSurfaceVariant
        Icon(icon, contentDescription = null, modifier = Modifier.size(24.dp), tint = tint)
    }
}
