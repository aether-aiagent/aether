package com.aether.app.ui.chat.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aether.app.R
import com.aether.app.ui.theme.LocalLiteEffects

private class DockDestination(
    val label: String,
    @DrawableRes val icon: Int,
    @DrawableRes val selectedIcon: Int,
    val action: (() -> Unit)?,
)

@Composable
internal fun LiquidNavigationDock(
    isDot: Boolean,
    onChat: (() -> Unit)?,
    onDot: (() -> Unit)?,
    onMore: (() -> Unit)?,
) {
    val items = listOf(
        DockDestination(stringResource(R.string.aether_nav_home),
            R.drawable.ic_dock_home, R.drawable.ic_dock_home_selected, onChat),
        DockDestination("Aether", R.drawable.ic_dot_agent, R.drawable.ic_dock_agent_selected, onDot),
        DockDestination(stringResource(R.string.work_more),
            R.drawable.ic_dock_hub_outline, R.drawable.ic_dock_hub, onMore),
    )
    val selectedIndex = when {
        onMore == null -> 2 // The feature hub hosts its own copy of this dock.
        isDot -> 1
        else -> 0 // Chat/Work are modes in Home, not separate destinations.
    }
    val colors = MaterialTheme.colorScheme
    // More deliberately uses an opaque black canvas even when the chat theme is light.
    // Give the glyphs, selection capsule and bar the very same contrast decision.
    val dark = onMore == null || colors.onSurface.luminance() > .45f
    val canvas = if (dark) Color.Black else colors.surface
    // Keep system navigation insets with the host. The reference's three glyphs
    // sit at 22.5%, 50%, 77.5% of phone width; only the selected tab has a fill.
    BoxWithConstraints(
        Modifier.fillMaxWidth().background(canvas).padding(top = 4.dp, bottom = 5.dp),
        contentAlignment = Alignment.Center,
    ) {
        val showLabels = LocalDensity.current.fontScale > 1.25f
        if (maxWidth < 144.dp) {
            Column(Modifier.fillMaxWidth().selectableGroup()) {
                items.forEachIndexed { index, item ->
                    DockItem(item, index == selectedIndex, true, dark, Modifier.fillMaxWidth())
                }
            }
        } else {
            val rowWidth = (maxWidth * (if (showLabels) 1f else .825f)).coerceIn(144.dp, 356.dp)
            Row(Modifier.width(rowWidth).selectableGroup(), verticalAlignment = Alignment.CenterVertically) {
                items.forEachIndexed { index, item ->
                    DockItem(item, index == selectedIndex, showLabels, dark, Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun DockItem(item: DockDestination, active: Boolean, showLabel: Boolean, dark: Boolean, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    val fill = if (dark) Color(0xFF1F1F1F) else colors.surfaceContainerHigh
    val available = active || item.action != null
    val tint = (if (active) {
        if (dark) Color.White else colors.onSurface
    } else {
        if (dark) Color(0xFFCDCDCD) else colors.onSurfaceVariant
    }).let { if (available) it else it.copy(alpha = .56f) }
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val lite = LocalLiteEffects.current
    val pressMotion = if (lite) null else animateFloatAsState(
        targetValue = if (pressed) .95f else 1f,
        animationSpec = tween(durationMillis = if (pressed) 75 else 115, easing = LinearOutSlowInEasing),
        label = "dock glyph press",
    )
    val selection = if (item.action != null) {
        Modifier.selectable(
            selected = active, role = Role.Tab, onClick = item.action,
            interactionSource = interaction, indication = ripple(),
        )
    } else {
        // Already in More, or a destination that is not available here. Do not
        // expose a fake click action for an Aether session we cannot open.
        Modifier.semantics(mergeDescendants = true) {
            selected = active
            role = Role.Tab
            if (!available) disabled()
        }
    }
    val shape = RoundedCornerShape(24.dp)
    Box(
        modifier.heightIn(min = 48.dp).clip(shape).then(selection),
        contentAlignment = Alignment.Center,
    ) {
        // The capsule and selected icon must change on the same frame, including
        // when the More screen takes over from the chat's copy of this dock.
        val capsule = if (showLabel) Modifier.fillMaxWidth().heightIn(min = 48.dp)
            else Modifier.size(width = 74.dp, height = 48.dp)
        Column(
            capsule.then(if (active) Modifier.background(fill, shape) else Modifier)
                .padding(vertical = 3.dp, horizontal = 2.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                painterResource(if (active) item.selectedIcon else item.icon),
                if (showLabel) null else item.label,
                Modifier.size(23.dp).then(
                    if (pressMotion == null) Modifier else Modifier.graphicsLayer {
                        // Only move the glyph; the button's bounds, capsule and
                        // accessibility state are never part of a transition.
                        scaleX = pressMotion.value
                        scaleY = pressMotion.value
                    },
                ),
                tint = tint,
            )
            if (showLabel) Text(
                text = item.label, color = tint,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
