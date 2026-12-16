package com.aether.app.ui.chat.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aether.app.R

/** Outside the editor so opening the IME or typing doesn't change its height or width. */
@Composable
internal fun ComposerModelBar(
    modelLabel: String,
    modelId: String?,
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
    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 18.dp)) {
        // Keep the model readable on small windows and at larger font scales.
        val showEffortLabel = maxWidth >= 324.dp * LocalDensity.current.fontScale
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                modifier = Modifier.weight(1f, fill = false),
                color = fill,
                contentColor = if (enabled) scheme.onSurface else scheme.onSurfaceVariant,
                shape = CircleShape,
                border = border,
            ) {
                Row(
                    Modifier.heightIn(min = 48.dp).clip(CircleShape)
                        .clickable(enabled = enabled, role = Role.Button, onClickLabel = chooseModel, onClick = onChooseModel)
                        .testTag("composer-model-picker")
                        .semantics { if (modelId != null && modelId != modelLabel) stateDescription = modelId }
                        .padding(start = 16.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        modelLabel, modifier = Modifier.weight(1f, fill = false),
                        style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    Icon(Icons.Filled.KeyboardArrowDown, null, Modifier.size(18.dp), tint = scheme.onSurfaceVariant)
                }
            }
            if (onChooseEffort != null) {
                Surface(color = fill, contentColor = scheme.onSurfaceVariant, shape = CircleShape, border = border) {
                    Row(
                        Modifier.heightIn(min = 48.dp).widthIn(min = 48.dp).clip(CircleShape)
                            .clickable(enabled = enabled, role = Role.Button, onClickLabel = chooseEffort, onClick = onChooseEffort)
                            .testTag("composer-effort-picker")
                            .padding(horizontal = if (showEffortLabel) 12.dp else 0.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Outlined.Tune, if (showEffortLabel) null else chooseEffort, Modifier.size(19.dp))
                        if (showEffortLabel) Text(chooseEffort, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                    }
                }
            }
        }
    }
}
