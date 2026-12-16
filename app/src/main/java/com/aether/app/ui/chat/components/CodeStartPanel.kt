package com.aether.app.ui.chat.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.aether.app.R
import com.aether.app.agent.AgentMode
import com.aether.app.ui.chat.ChatUiState
import com.aether.app.ui.chat.CodingAction
import com.aether.app.ui.chat.CodingCommands
import com.aether.app.ui.theme.AetherMono
import com.aether.app.ui.theme.LocalLiteEffects

private const val PRIMARY_ACTIONS = 4

/** Code shortcuts share the same command registry and precedence as the slash picker. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CodeStartPanel(
    state: ChatUiState,
    canPrefill: Boolean,
    onPrefill: (String) -> Unit,
    onFiles: () -> Unit,
    onTerminal: () -> Unit,
    onSetMode: (AgentMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    val plan = state.mode == AgentMode.PLAN
    val expandedLabel = stringResource(R.string.ui_expanded)
    val collapsedLabel = stringResource(R.string.ui_collapsed)
    val actions = remember(state.skills, state.snippets) { CodingCommands.available(state) }
    var expanded by rememberSaveable(state.sessionId) { mutableStateOf(false) }
    var showRecipes by rememberSaveable(state.sessionId) { mutableStateOf(false) }
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = 600.dp).fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(horizontal = 4.dp, vertical = 6.dp),
        ) {
            // Keep the permission boundary visible even after the user starts typing.
            val heroShape = RoundedCornerShape(24.dp)
            val ink = colors.onSurface
            val sheen = remember(ink) {
                Brush.linearGradient(listOf(ink.copy(alpha = .10f), ink.copy(alpha = .02f),
                    ink.copy(alpha = .055f)))
            }
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = heroShape,
                color = colors.surfaceContainerLow,
                border = studioRim(active = false),
            ) {
                Column(
                    Modifier.then(if (LocalLiteEffects.current) Modifier else Modifier.background(sheen))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    FlowRow(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.Start),
                        itemVerticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Outlined.Code, null, Modifier.size(24.dp), tint = ink)
                            Text(
                                stringResource(when {
                                    state.dualPlanning -> R.string.work_dual
                                    plan -> R.string.work_plan
                                    else -> R.string.work_act
                                }),
                                modifier = Modifier.semantics { heading() },
                                style = type.titleLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = ink,
                            )
                        }
                        if (!state.dualPlanning) {
                            val enabled = !state.busy && !state.conversationSaving
                            Surface(
                                onClick = { onSetMode(if (plan) AgentMode.ACT else AgentMode.PLAN) },
                                enabled = enabled,
                                shape = RoundedCornerShape(24.dp),
                                color = colors.surfaceContainerHigh,
                                border = studioRim(active = false),
                            ) {
                                Box(
                                    Modifier.heightIn(min = 48.dp).padding(horizontal = 12.dp, vertical = 6.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        stringResource(if (plan) R.string.work_to_act else R.string.work_to_plan),
                                        style = type.labelLarge,
                                        color = if (enabled) ink else colors.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                    Text(
                        stringResource(when {
                            state.dualPlanning -> R.string.work_dual_detail
                            plan -> R.string.landing_plan_detail
                            else -> R.string.landing_edit_detail
                        }),
                        color = colors.onSurfaceVariant,
                        style = type.bodySmall,
                        modifier = Modifier.padding(top = 5.dp),
                    )
                }
            }

            if (canPrefill) {
                Row(
                    Modifier.fillMaxWidth().padding(top = 8.dp).heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(16.dp)).background(colors.surfaceContainerHigh)
                        .semantics {
                            stateDescription = if (showRecipes) expandedLabel else collapsedLabel
                        }
                        .clickable(role = Role.Button) { showRecipes = !showRecipes }
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(if (showRecipes) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                        null, Modifier.size(18.dp), tint = colors.onSurfaceVariant)
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.forge_recipes_title), style = type.titleSmall)
                        Text(stringResource(R.string.forge_recipes_detail), style = type.bodySmall,
                            color = colors.onSurfaceVariant)
                    }
                }
                if (showRecipes) {
                    FlowRow(
                        Modifier.fillMaxWidth().padding(top = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        itemVerticalAlignment = Alignment.CenterVertically,
                    ) {
                        ForgeRecipe(R.string.forge_recipe_plan, R.string.forge_prompt_plan, onPrefill)
                        ForgeRecipe(R.string.forge_recipe_build, R.string.forge_prompt_build, onPrefill)
                        ForgeRecipe(R.string.forge_recipe_test, R.string.forge_prompt_test, onPrefill)
                        ForgeRecipe(R.string.forge_recipe_review, R.string.forge_prompt_review, onPrefill)
                    }
                }
            }

            if (canPrefill && actions.isNotEmpty()) {
                BoxWithConstraints(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    val fontScale = LocalDensity.current.fontScale.coerceAtLeast(1f)
                    val twoColumns = maxWidth >= 376.dp * fontScale
                    val stackCommand = twoColumns || maxWidth < 300.dp * fontScale
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        WorkTaskGrid(actions.take(PRIMARY_ACTIONS), twoColumns, stackCommand, onPrefill)
                        if (actions.size > PRIMARY_ACTIONS) {
                            // The toggle stays in place. The next focus target is the first extra command.
                            val description = stringResource(if (expanded) R.string.ui_expanded else R.string.ui_collapsed)
                            Row(
                                Modifier.fillMaxWidth()
                                    .semantics { stateDescription = description }
                                    .clickable(role = Role.Button) { expanded = !expanded }
                                    .heightIn(min = 48.dp)
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Icon(
                                    if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                                    null, Modifier.size(18.dp), tint = colors.onSurfaceVariant,
                                )
                                Text(
                                    if (expanded) stringResource(R.string.landing_less)
                                    else stringResource(R.string.landing_more, actions.size - PRIMARY_ACTIONS),
                                    style = type.labelLarge, color = colors.onSurfaceVariant,
                                )
                            }
                            if (expanded) WorkTaskGrid(
                                actions.drop(PRIMARY_ACTIONS), twoColumns, stackCommand, onPrefill,
                            )
                        }
                    }
                }
            }
            FlowRow(
                Modifier.fillMaxWidth().padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                WorkTool(stringResource(R.string.ui_files), Icons.Outlined.FolderOpen, onFiles)
                WorkTool(stringResource(R.string.ui_terminal), Icons.Outlined.Terminal, onTerminal)
                if (canPrefill) WorkTool(stringResource(R.string.work_mention), null) { onPrefill("@") }
            }
        }
    }
}

@Composable
private fun WorkTaskGrid(
    actions: List<CodingAction>,
    twoColumns: Boolean,
    stackCommand: Boolean,
    onPrefill: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (!twoColumns) actions.forEach { WorkTask(it, stackCommand, onPrefill) }
        else actions.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                pair.forEach { WorkTask(it, stackCommand, onPrefill, Modifier.weight(1f)) }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun WorkTask(
    action: CodingAction,
    stackCommand: Boolean,
    onPrefill: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val lite = LocalLiteEffects.current
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (pressed && !lite) .978f else 1f,
        spring(dampingRatio = .88f, stiffness = 500f), label = "studio starter press")
    val shape = RoundedCornerShape(16.dp)
    val clickLabel = stringResource(R.string.aether_starter_prefill)
    Surface(
        modifier = modifier.fillMaxWidth().graphicsLayer { scaleX = scale; scaleY = scale },
        shape = shape,
        color = colors.surfaceContainer,
        border = studioRim(active = pressed || focused),
    ) {
        Row(
            Modifier.fillMaxWidth().clip(shape).onFocusChanged { focused = it.isFocused }
                .clickable(interactionSource = interaction, indication = ripple(),
                    role = Role.Button, onClickLabel = clickLabel) {
                    onPrefill(action.command + " ")
                }
                .heightIn(min = 48.dp)
                .padding(horizontal = 10.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(32.dp).clip(RoundedCornerShape(10.dp)).background(colors.surfaceContainerHigh),
                contentAlignment = Alignment.Center) {
                Icon(action.icon, null, Modifier.size(19.dp), tint = colors.onSurface)
            }
            val command: @Composable () -> Unit = {
                Text(action.command, fontFamily = AetherMono, style = type.labelMedium, color = colors.onSurfaceVariant)
            }
            Column(Modifier.weight(1f)) {
                Text(stringResource(action.title), style = type.titleSmall, color = colors.onSurface,
                    fontWeight = FontWeight.Medium)
                if (stackCommand) command()
            }
            if (!stackCommand) Box(Modifier.widthIn(max = 108.dp)) { command() }
        }
    }
}

@Composable
private fun studioRim(active: Boolean): BorderStroke {
    val ink = MaterialTheme.colorScheme.onSurface
    if (active || LocalLiteEffects.current) {
        return BorderStroke(1.dp, ink.copy(alpha = if (active) .62f else .16f))
    }
    return remember(ink) {
        BorderStroke(1.dp, Brush.linearGradient(listOf(ink.copy(alpha = .30f),
            ink.copy(alpha = .06f), ink.copy(alpha = .16f))))
    }
}

@Composable
private fun WorkTool(label: String, icon: ImageVector?, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val ink = colors.onSurfaceVariant
    val shape = RoundedCornerShape(18.dp)
    Row(
        Modifier.clip(shape).background(colors.surfaceContainerLow)
            .clickable(role = Role.Button, onClick = onClick)
            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
    ) {
        if (icon != null) Icon(icon, null, Modifier.size(17.dp), tint = ink)
        Text(label, style = MaterialTheme.typography.labelLarge, color = ink)
    }
}


/** Only populate the current draft. Do not run a command or change the active mode. */
@Composable
private fun ForgeRecipe(label: Int, prompt: Int, onPrefill: (String) -> Unit) {
    val text = stringResource(prompt)
    WorkTool(stringResource(label), icon = null) { onPrefill(text) }
}
