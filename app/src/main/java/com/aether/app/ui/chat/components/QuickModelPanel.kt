package com.aether.app.ui.chat.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.material.icons.outlined.Bolt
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
import androidx.compose.ui.unit.sp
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
    val modelName = compactAgentModelLabel(model)
    CenteredModelDialog(onDismiss = onDismiss) {
        BoxWithConstraints(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            val large = LocalDensity.current.fontScale > 1.2f || maxWidth < 268.dp
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onPickModel, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Outlined.Bolt, stringResource(R.string.ui_choose_a_model),
                            Modifier.size(22.dp), tint = ink)
                    }
                    val settingsName = stringResource(R.string.aether_model_config_title)
                    Row(
                        Modifier.weight(1f).heightIn(min = 48.dp).clip(RoundedCornerShape(18.dp))
                            .clickable(role = Role.Button, onClickLabel = settingsName, onClick = onSettings)
                            .semantics { contentDescription = listOf(model, effort, settingsName).joinToString(", ") },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        if (large || modelName.length > 15) {
                            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(modelName, color = ink, style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                if (effort.isNotEmpty()) Text(effort, style = MaterialTheme.typography.bodyMedium,
                                    color = secondaryInk, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        } else {
                            Text(
                                androidx.compose.ui.text.buildAnnotatedString {
                                    pushStyle(androidx.compose.ui.text.SpanStyle(fontWeight = FontWeight.Bold))
                                    append(modelName)
                                    pop()
                                    if (effort.isNotEmpty()) {
                                        pushStyle(androidx.compose.ui.text.SpanStyle(color = secondaryInk))
                                        append(" ")
                                        append(effort)
                                        pop()
                                    }
                                },
                                modifier = Modifier.weight(1f, fill = false),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Medium, color = ink, fontSize = 20.sp,
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, Modifier.size(17.dp), tint = secondaryInk)
                    }
                    // Keep a visible dismiss action as well as Android Back.
                    IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Filled.Close, stringResource(R.string.settings_action_close),
                            Modifier.size(19.dp), tint = secondaryInk)
                    }
                }
                val effortName = stringResource(R.string.aether_model_config_effort)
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
                                Box(Modifier.size(38.dp).graphicsLayer { scaleX = scale; scaleY = scale }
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
                                    val thickness = 44.dp.toPx()
                                    if (draft > 0f) drawLine(rail, point(0f), point(draft), thickness, StrokeCap.Round)
                                    else drawCircle(rail, thickness / 2f, point(0f))
                                    for (index in options.indices) {
                                        val color = if (editable && index <= draft) Color.White.copy(alpha = .25f) else mark
                                        drawCircle(color, 5.5.dp.toPx(), point(index.toFloat()))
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
