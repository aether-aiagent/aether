package com.aether.app.ui.chat.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.graphicsLayer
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
        DockItem(stringResource(R.string.chat_agents_title), Icons.Outlined.AutoAwesome,
            false, onAgents, Modifier.weight(1f))
        DockItem(stringResource(R.string.ui_more_options), Icons.Outlined.Widgets,
            false, onMore, Modifier.weight(1f))
    }
}

@Composable
internal fun DockItem(label: String, icon: ImageVector, active: Boolean, action: (() -> Unit)?, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) .93f else 1f, spring(dampingRatio = .8f, stiffness = 650f), label = "dock press")
    val fill by animateColorAsState(if (active) colors.surfaceContainer else Color.Transparent, label = "dock selection")
    Column(
        modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(28.dp))
            .background(fill)
            .semantics { selected = active; contentDescription = label }
            .then(if (action != null) Modifier.clickable(interactionSource = interaction, indication = null, role = Role.Tab, onClick = action) else Modifier)
            .padding(horizontal = 4.dp, vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        val tint = if (active) colors.onSurface else colors.onSurfaceVariant
        Icon(icon, contentDescription = null, modifier = Modifier.size(25.dp).graphicsLayer { scaleX = scale; scaleY = scale }, tint = tint)
    }
}
