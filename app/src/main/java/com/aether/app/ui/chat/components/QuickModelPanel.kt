package com.aether.app.ui.chat.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.style.TextAlign
import com.aether.app.R
import com.aether.app.agent.CustomReasoning
import com.aether.app.agent.ThinkingLevel
import com.aether.app.agent.ThinkingSpecs
import com.aether.app.ui.theme.LocalLiteEffects
import kotlin.math.roundToInt

/** Centered quick model and effort controls; the editor stays mounted in the background. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun QuickModelPanel(
    model: String,
    modelLabel: String,
    resolved: ThinkingSpecs.ResolvedThinking?,
    level: ThinkingLevel,
    levels: List<ThinkingLevel>,
    editable: Boolean,
    onPickModel: () -> Unit,
    onSettings: () -> Unit,
    onDismiss: () -> Unit,
    onThinking: (ThinkingLevel) -> Unit,
    onCustomThinking: (String) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val current = resolved?.level ?: level
    val custom = resolved?.customConfig?.levels.orEmpty().distinctBy(CustomReasoning::wire)
    val native = levels.distinct()
    val automatic = resolved?.customConfig == null && resolved?.spec?.style == ThinkingSpecs.Style.AUTOMATIC
    val disabledByModel = resolved?.customConfig == null && resolved?.spec?.style == ThinkingSpecs.Style.NONE
    val useCustom = resolved?.customConfig != null
    val options = if (useCustom) custom.map { compactCustomThinkingLabel(it) }
        else native.map {
            if (resolved?.spec?.style == ThinkingSpecs.Style.TOGGLE && it != ThinkingLevel.OFF) stringResource(R.string.aether_thinking_on)
            else compactThinkingLabel(it)
        }
    val applied = if (useCustom) custom.indexOfFirst { CustomReasoning.wire(it) == resolved?.customLevel }
        else native.indexOf(current)
    val slider = !automatic && !disabledByModel && options.size >= 3 && applied >= 0
    var draft by remember(model, options, applied, editable) { mutableFloatStateOf(applied.coerceAtLeast(0).toFloat()) }
    val visible = if (slider) options.getOrNull(draft.roundToInt()) else options.getOrNull(applied)
    val effort = when {
        automatic -> stringResource(R.string.ui_auto)
        disabledByModel -> compactThinkingLabel(ThinkingLevel.OFF)
        visible != null -> visible
        useCustom -> resolved?.label?.let { compactCustomThinkingLabel(it) }.orEmpty()
        else -> compactThinkingLabel(current)
    }
    fun commit(which: Int) {
        if (!editable || which == applied) return
        if (useCustom) custom.getOrNull(which)?.let(onCustomThinking)
        else native.getOrNull(which)?.let(onThinking)
    }

    val lite = LocalLiteEffects.current
    val dark = colors.surface.luminance() < .45f
    val ink = if (dark) Color.White else colors.onSurface
    val secondaryInk = if (dark) Color(0xFFB6B6B6) else colors.onSurfaceVariant
    val backdrop = if (dark) Color(0xFF2F2F2F) else colors.surfaceContainerHigh
    CenteredModelDialog(onDismiss = onDismiss) {
        BoxWithConstraints(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            val large = LocalDensity.current.fontScale > 1.2f || maxWidth < 268.dp
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        stringResource(R.string.aether_model_config_title),
                        modifier = Modifier.weight(1f).padding(start = 6.dp),
                        color = ink,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                    IconButton(onClick = onSettings, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Outlined.Tune, stringResource(R.string.settings_local_models_advanced_show),
                            Modifier.size(20.dp), tint = secondaryInk)
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Filled.Close, stringResource(R.string.settings_action_close),
                            Modifier.size(19.dp), tint = secondaryInk)
                    }
                }
                val chooseModel = stringResource(R.string.ui_choose_a_model)
                val modelShape = RoundedCornerShape(20.dp)
                Surface(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 18.dp),
                    shape = modelShape, color = backdrop,
                    border = BorderStroke(1.dp, colors.onSurface.copy(alpha = .12f)),
                ) {
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 60.dp).clip(modelShape)
                            .clickable(role = Role.Button, onClickLabel = chooseModel, onClick = onPickModel)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (!large) {
                            Surface(color = colors.primaryContainer, contentColor = colors.onPrimaryContainer,
                                shape = RoundedCornerShape(12.dp)) {
                                Box(Modifier.size(36.dp), contentAlignment = Alignment.Center) {
                                    Icon(Icons.Outlined.AutoAwesome, contentDescription = null, Modifier.size(19.dp))
                                }
                            }
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(stringResource(R.string.ui_current_model), style = MaterialTheme.typography.labelMedium,
                                color = secondaryInk)
                            Text(modelLabel, color = ink, style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            if (modelLabel != model) Text(model, style = MaterialTheme.typography.labelSmall,
                                color = secondaryInk, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, Modifier.size(20.dp), tint = colors.primary)
                    }
                }
                val effortName = stringResource(R.string.aether_model_config_effort)
                Row(Modifier.fillMaxWidth().padding(start = 6.dp, end = 6.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(effortName, modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, color = secondaryInk)
                    Text(effort, modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold, color = ink, textAlign = TextAlign.End, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                when {
                    slider -> {
                        val input = remember(model, options) { MutableInteractionSource() }
                        val dragging by input.collectIsDraggedAsState()
                        val pressing by input.collectIsPressedAsState()
                        val focused by input.collectIsFocusedAsState()
                        val scale by animateFloatAsState(
                            if (!lite && editable && (dragging || pressing)) 1.10f else 1f,
                            spring(dampingRatio = .82f, stiffness = 640f), label = "effort thumb",
                        )
                        val accent = if (dark) Color(0xFF00A4EE) else ConversationPalette.User
                        val rail = if (editable) accent else colors.onSurface.copy(alpha = .28f)
                        val mark = if (dark && editable) Color(0xFF787878) else colors.onSurface.copy(alpha = .34f)
                        val ring = if (focused) accent else colors.onSurface.copy(alpha = .065f)
                        // Keep Material's keyboard, accessibility, discrete step and touch handling.
                        Slider(
                            value = draft, onValueChange = { draft = it },
                            onValueChangeFinished = { commit(draft.roundToInt()) },
                            enabled = editable, valueRange = 0f..options.lastIndex.toFloat(), steps = options.size - 2,
                            interactionSource = input,
                            modifier = Modifier.fillMaxWidth().background(backdrop, CircleShape)
                                .border(if (focused) 2.dp else 1.dp, ring, CircleShape)
                                .padding(horizontal = 14.dp, vertical = 9.dp)
                                .heightIn(min = 48.dp).semantics {
                                    contentDescription = effortName
                                    stateDescription = effort
                                },
                            thumb = {
                                Box(Modifier.size(23.dp).graphicsLayer { scaleX = scale; scaleY = scale }
                                    .shadow(if (lite) 0.dp else 3.dp, CircleShape)
                                    .background(if (editable) Color.White else colors.surfaceContainerHighest, CircleShape)
                                    .border(2.dp, if (editable) Color(0xFF161616) else Color.Transparent, CircleShape))
                            },
                            track = {
                                Canvas(Modifier.fillMaxWidth().height(48.dp)) {
                                    val last = options.lastIndex.toFloat()
                                    val rtl = layoutDirection == LayoutDirection.Rtl
                                    fun point(value: Float): Offset {
                                        val fraction = (value / last).coerceIn(0f, 1f)
                                        return Offset(size.width * (if (rtl) 1f - fraction else fraction), center.y)
                                    }
                                    val thickness = 4.dp.toPx()
                                    drawLine(mark, point(0f), point(last), thickness, StrokeCap.Round)
                                    if (draft > 0f) drawLine(rail, point(0f), point(draft), thickness, StrokeCap.Round)
                                    else drawCircle(rail, thickness / 2f, point(0f))
                                    for (index in options.indices) {
                                        val color = when {
                                            !editable || index > draft -> secondaryInk
                                            dark -> Color(0xFF06354A)
                                            else -> Color.White
                                        }
                                        drawCircle(color, 2.dp.toPx(), point(index.toFloat()))
                                    }
                                }
                            },
                        )
                    }
                    !automatic && !disabledByModel && options.size == 2 -> {
                        val group = Modifier.fillMaxWidth().selectableGroup()
                            .background(backdrop, RoundedCornerShape(24.dp)).padding(3.dp)
                        @Composable
                        fun EffortOption(index: Int, modifier: Modifier) {
                            val selected = index == applied
                            val fill = if (selected) colors.onSurface.copy(alpha = .14f) else Color.Transparent
                            val ink = if (selected) colors.onSurface else colors.onSurfaceVariant
                            Box(modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(22.dp)).background(fill)
                                .selectable(selected = selected, enabled = editable, role = Role.RadioButton,
                                    onClick = { commit(index) }).padding(horizontal = 8.dp, vertical = 5.dp),
                                contentAlignment = Alignment.Center) {
                                Text(options[index], color = if (editable) ink else ink.copy(alpha = .6f),
                                    style = MaterialTheme.typography.labelLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        if (large) Column(group) { options.indices.forEach { EffortOption(it, Modifier.fillMaxWidth()) } }
                        else Row(group) { options.indices.forEach { EffortOption(it, Modifier.weight(1f)) } }
                    }
                    visible != null && !automatic && !disabledByModel -> Unit
                    else -> Text(stringResource(if (automatic) R.string.ui_this_model_manages_its_own_effort
                        else R.string.ui_levels_aren_t_reported_for_this_model),
                        modifier = Modifier.fillMaxWidth().background(backdrop, RoundedCornerShape(26.dp))
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.bodyMedium, color = secondaryInk)
                }
            }
        }
    }
}
