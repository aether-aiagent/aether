package com.aether.app.ui.chat.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aether.app.R
import com.aether.app.agent.CustomReasoning
import com.aether.app.agent.ThinkingLevel
import com.aether.app.agent.ThinkingSpecs
import com.aether.app.data.ModelShortcuts
import com.aether.app.data.ModelVisibility
import com.aether.app.llm.ModelEntry
import com.aether.app.llm.ProviderConfig
import com.aether.app.llm.ProviderModelSearch

@Composable
internal fun CompactModelSettingsSheet(
    model: String,
    level: ThinkingLevel,
    levels: List<ThinkingLevel>,
    resolved: ThinkingSpecs.ResolvedThinking?,
    appliesNext: Boolean,
    onDismiss: () -> Unit,
    onPickModel: () -> Unit,
    onSetThinking: (ThinkingLevel) -> Unit,
    onCustomLevel: (String) -> Unit,
    onCustomize: (() -> Unit)?,
    onAddLevel: (() -> Unit)?,
    modelProvider: ProviderConfig? = null,
    modelCatalog: List<ModelEntry> = emptyList(),
    editable: Boolean = true,
    onSelectModel: ((providerId: String, modelId: String) -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    val dark = colors.surface.luminance() < .45f
    val sheet = if (dark) Color(0xFF2F2F2F) else colors.surfaceContainer
    val card = if (dark) sheet else colors.surfaceContainerLow
    val rim = if (dark) Color(0xFF505050) else colors.outlineVariant
    val done = if (dark) Color(0xFF393939) else colors.surfaceContainerHighest
    val current = resolved?.level ?: level
    val custom = resolved?.customConfig?.levels.orEmpty().distinctBy(CustomReasoning::wire)
    val native = levels.distinct()
    val defaultEffort = if (resolved?.customConfig == null) resolved?.spec?.defaultLevel?.takeIf { it in native } else null
    val hasOptions = if (resolved?.customConfig != null) custom.isNotEmpty()
        else resolved?.spec?.style != ThinkingSpecs.Style.AUTOMATIC &&
            resolved?.spec?.style != ThinkingSpecs.Style.NONE && native.isNotEmpty()
    var advanced by rememberSaveable(model) { mutableStateOf(false) }
    var showModelList by rememberSaveable(modelProvider?.id, model) { mutableStateOf(false) }
    var showEffort by rememberSaveable(model) { mutableStateOf(false) }
    val quickModels = if (modelProvider != null && onSelectModel != null) {
        rememberSettingsModelChoices(modelProvider, modelCatalog, model)
    } else emptyList()
    val showQuickModels = modelProvider != null && onSelectModel != null && quickModels.isNotEmpty()
    val hasAdvancedOptions = onCustomize != null || onAddLevel != null
    val effort = appliedThinkingLabel(resolved, level)
    CenteredModelDialog(onDismiss = onDismiss, color = sheet) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 15.dp, top = 22.dp, end = 15.dp, bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(stringResource(R.string.aether_model_config_title),
                style = MaterialTheme.typography.titleLarge, fontSize = 20.sp, fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(bottom = 3.dp))
            Surface(shape = RoundedCornerShape(22.dp), color = card,
                border = BorderStroke(1.dp, rim), modifier = Modifier.fillMaxWidth()) {
                Column {
                    ModelSettingRow(stringResource(R.string.ui_model), model, expanded = showModelList,
                        onClick = if (!editable) null else if (showQuickModels) ({
                            showEffort = false
                            showModelList = !showModelList
                        }) else onPickModel)
                    if (showModelList && showQuickModels && editable) {
                        Surface(color = done, shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, bottom = 8.dp)) {
                            Column(Modifier.selectableGroup()) {
                                Text(stringResource(R.string.aether_model_quick_choices),
                                    color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 10.dp))
                                quickModels.forEach { entry ->
                                    val selected = entry.id == model
                                    val name = entry.displayName?.takeIf { it.isNotBlank() && it != entry.id }
                                    ModelSettingRow(name ?: entry.id, selected = selected,
                                        subtitle = entry.id.takeIf { name != null },
                                        onClick = {
                                            showModelList = false
                                            if (editable && !selected && modelProvider != null) {
                                                onSelectModel?.invoke(modelProvider.id, entry.id)
                                            }
                                        })
                                }
                                HorizontalDivider(color = rim, modifier = Modifier.padding(horizontal = 12.dp))
                                ModelSettingRow(stringResource(R.string.ui_show_all_models),
                                    onClick = { showModelList = false; onPickModel() })
                            }
                        }
                    }
                    HorizontalDivider(color = rim, modifier = Modifier.padding(horizontal = 12.dp))
                    ModelSettingRow(stringResource(R.string.aether_model_config_effort), effort,
                        expanded = showEffort,
                        onClick = if (hasOptions && editable) ({
                            showModelList = false
                            showEffort = !showEffort
                        }) else null)
                    if (showEffort && hasOptions && editable) {
                        Surface(color = done, shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, bottom = 8.dp)) {
                            Column(Modifier.selectableGroup()) {
                                if (resolved?.customConfig != null) {
                                    custom.forEach { option ->
                                        ModelSettingRow(compactCustomThinkingLabel(option), selected = resolved.customLevel == CustomReasoning.wire(option)) {
                                            if (editable && resolved.customLevel != CustomReasoning.wire(option)) onCustomLevel(option)
                                            showEffort = false
                                        }
                                    }
                                } else {
                                    native.forEach { option ->
                                        val label = if (resolved?.spec?.style == ThinkingSpecs.Style.TOGGLE && option != ThinkingLevel.OFF)
                                            stringResource(R.string.aether_thinking_on) else compactThinkingLabel(option)
                                        ModelSettingRow(label, selected = option == current) {
                                            if (editable && current != option) onSetThinking(option)
                                            showEffort = false
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (!hasOptions) {
                        Text(stringResource(if (resolved?.spec?.reasoningSupported == true)
                            R.string.ui_this_model_manages_its_own_effort else R.string.ui_levels_aren_t_reported_for_this_model),
                            modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 12.dp),
                            color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                    }
                    if (hasAdvancedOptions) {
                        HorizontalDivider(color = rim, modifier = Modifier.padding(horizontal = 12.dp))
                        ModelSettingRow(stringResource(if (advanced) R.string.settings_local_models_advanced_hide
                            else R.string.settings_local_models_advanced_show),
                            expanded = advanced, onClick = { advanced = !advanced })
                    }
                }
            }
            if (appliesNext) Text(stringResource(R.string.ui_applies_to_your_next_message),
                style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            if (advanced && hasAdvancedOptions) {
                onCustomize?.let { edit ->
                    TextButton(onClick = edit) { Text(stringResource(R.string.ui_customize_thinking)) }
                }
                (onAddLevel ?: onCustomize)?.let { add ->
                    TextButton(onClick = add) { Text(stringResource(R.string.ui_add_thinking_level)) }
                }
            }
            if (defaultEffort != null && hasOptions) {
                OutlinedButton(onClick = { onSetThinking(defaultEffort) },
                    enabled = editable && defaultEffort != current, border = BorderStroke(1.dp, rim),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp)) {
                    Text(stringResource(R.string.aether_effort_default),
                        color = if (editable && defaultEffort != current && dark) Color(0xFF9FD9F1) else Color.Unspecified)
                }
            }
            Button(onClick = onDismiss, modifier = Modifier.fillMaxWidth().padding(top = 10.dp).heightIn(min = 50.dp),
                shape = RoundedCornerShape(20.dp), colors = ButtonDefaults.buttonColors(
                    containerColor = done, contentColor = colors.onSurface,
                )) {
                Text(stringResource(R.string.settings_action_done))
            }
        }
    }
}

@Composable
private fun ModelSettingRow(
    label: String, value: String? = null, selected: Boolean? = null,
    expanded: Boolean = false, subtitle: String? = null, onClick: (() -> Unit)?,
) {
    val colors = MaterialTheme.colorScheme
    val action = when {
        onClick == null -> Modifier
        selected != null -> Modifier.selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
        else -> Modifier.clickable(role = Role.Button, onClick = onClick)
    }
    BoxWithConstraints(
        Modifier.fillMaxWidth().heightIn(min = 52.dp).then(action).padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        val stack = LocalDensity.current.fontScale > 1.25f || maxWidth < 230.dp
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.bodyMedium, fontSize = 14.sp,
                    fontWeight = if (selected == true) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = if (stack) 3 else 2, overflow = TextOverflow.Ellipsis)
                subtitle?.let {
                    Text(it, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant,
                        maxLines = if (stack) 3 else 2, overflow = TextOverflow.Ellipsis)
                }
                if (stack && value != null) Text(value, style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant, maxLines = 3, overflow = TextOverflow.Ellipsis)
            }
            if (!stack && value != null) Text(value, Modifier.weight(1.15f).widthIn(max = 220.dp),
                style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant,
                textAlign = TextAlign.End, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (selected == true) Icon(Icons.Filled.Check, null, Modifier.size(18.dp), tint = colors.onSurface)
            else if (selected == null && onClick != null) Icon(
                if (expanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown, null,
                Modifier.size(18.dp), tint = colors.onSurfaceVariant)
        }
    }
}

/** Use the real active provider's visible options and local shortcuts, never another provider's labels. */
@Composable
private fun rememberSettingsModelChoices(
    provider: ProviderConfig,
    catalog: List<ModelEntry>,
    active: String,
): List<ModelEntry> {
    val context = LocalContext.current
    val visibility = remember(context) { ModelVisibility.get(context) }
    val shortcuts = remember(context) { ModelShortcuts.get(context) }
    val visible by visibility.state.collectAsStateWithLifecycle()
    val saved by shortcuts.state.collectAsStateWithLifecycle()
    return remember(provider, catalog, active, visible, saved) {
        if (!provider.enabled) emptyList() else {
            val available = ProviderModelSearch.models(provider, catalog)
                .filter { visible.includes(provider.id, it.id) }
                .associateBy { it.id }
            compactSettingsModelOrder(available.keys.toList(), active,
                saved.favourites.filter { it.providerId == provider.id }.map { it.modelId },
                saved.recent.filter { it.providerId == provider.id }.map { it.modelId })
                .mapNotNull(available::get)
        }
    }
}

/** The composer and settings always describe the actual provider capability, not an invented dial. */
@Composable
internal fun appliedThinkingLabel(resolved: ThinkingSpecs.ResolvedThinking?, level: ThinkingLevel): String {
    val current = resolved?.level ?: level
    return when {
        resolved?.customConfig != null -> compactCustomThinkingLabel(resolved.label)
        resolved?.spec?.style == ThinkingSpecs.Style.AUTOMATIC -> stringResource(R.string.ui_auto)
        resolved?.spec?.style == ThinkingSpecs.Style.NONE -> compactThinkingLabel(ThinkingLevel.OFF)
        resolved?.spec?.style == ThinkingSpecs.Style.TOGGLE && current != ThinkingLevel.OFF -> stringResource(R.string.aether_thinking_on)
        else -> compactThinkingLabel(current)
    }
}
