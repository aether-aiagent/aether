package com.aether.app.ui.chat.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aether.app.R
import com.aether.app.ui.theme.LocalLiteEffects
import kotlin.math.sin

/** Outside the editor so opening the IME or typing doesn't change its height or width. */
@Composable
internal fun ComposerModelBar(
    modelLabel: String,
    modelId: String?,
    effortLabel: String?,
    enabled: Boolean,
    onChooseModel: () -> Unit,
    onChooseEffort: (() -> Unit)?,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.surface.luminance() < .45f
    val fill = if (dark) Color(0xFF202020) else scheme.surfaceContainerHigh
    val border = BorderStroke(1.dp, if (dark) Color(0xFF393939) else scheme.outlineVariant)
    val chooseModel = stringResource(R.string.ui_choose_a_model)
    val chooseEffort = stringResource(R.string.aether_model_config_effort)
    val modelSettle by rememberControlSettle(modelId ?: modelLabel, enabled)
    val effortSettle by rememberControlSettle(effortLabel, enabled)
    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 18.dp)) {
        // Keep the model readable on small windows and at larger font scales.
        val barWidth = maxWidth.coerceAtMost(360.dp)
        val showEffortLabel = barWidth >= 246.dp * LocalDensity.current.fontScale
        Surface(
            modifier = Modifier.align(Alignment.Center).widthIn(max = 360.dp).fillMaxWidth(),
            color = fill,
            contentColor = if (enabled) scheme.onSurface else scheme.onSurfaceVariant,
            shape = CircleShape,
            border = border,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(
                    Modifier.weight(1f).heightIn(min = 48.dp)
                        .clickable(enabled = enabled, role = Role.Button, onClickLabel = chooseModel, onClick = onChooseModel)
                        .testTag("composer-model-picker")
                        .semantics { if (modelId != null && modelId != modelLabel) stateDescription = modelId }
                        .padding(start = 16.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(painterResource(R.drawable.ic_chat_model_orbit), null, Modifier.size(20.dp).graphicsLayer {
                        rotationZ = -18f * modelSettle
                        scaleX = 1f + .14f * modelSettle
                        scaleY = scaleX
                    }, tint = if (dark) Color(0xFFC5DCE7) else scheme.onSurfaceVariant)
                    Text(modelLabel, modifier = Modifier.weight(1f, fill = false),
                        style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Icon(Icons.Filled.KeyboardArrowDown, null, Modifier.size(18.dp), tint = scheme.onSurfaceVariant)
                }
                if (onChooseEffort != null) {
                    Box(Modifier.width(1.dp).height(21.dp).background(scheme.onSurfaceVariant.copy(alpha = .30f)))
                    Row(
                        Modifier.heightIn(min = 48.dp).widthIn(min = 48.dp, max = (barWidth * .43f).coerceAtLeast(48.dp))
                            .clickable(enabled = enabled, role = Role.Button, onClickLabel = chooseEffort, onClick = onChooseEffort)
                            .testTag("composer-effort-picker")
                            .semantics { contentDescription = chooseEffort; effortLabel?.let { stateDescription = it } }
                            .padding(horizontal = if (showEffortLabel) 12.dp else 0.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Outlined.Tune, null, Modifier.size(19.dp).graphicsLayer {
                            translationY = -1.5.dp.toPx() * effortSettle
                            scaleX = 1f + .16f * effortSettle
                            scaleY = scaleX
                        }, tint = scheme.onSurfaceVariant)
                        if (showEffortLabel) Text(effortLabel ?: chooseEffort, style = MaterialTheme.typography.labelLarge,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

/** Brief confirmation of an applied selection, not an animation on open, focus, or draft edits. */
@Composable
private fun rememberControlSettle(value: String?, enabled: Boolean): State<Float> {
    val lite = LocalLiteEffects.current
    val previous = remember { arrayOf(value) }
    val strength = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(value, enabled, lite) {
        val changed = previous[0] != null && value != null && previous[0] != value
        previous[0] = value
        if (changed && enabled && !lite) {
            // Compose applies the system duration scale. At scale zero this ends directly at rest.
            animate(0f, 1f, animationSpec = tween(280, easing = FastOutSlowInEasing)) { fraction, _ ->
                strength.floatValue = if (fraction > 0f && fraction < 1f) sin(Math.PI * fraction).toFloat() else 0f
            }
        } else {
            strength.floatValue = 0f
        }
    }
    return strength
}
