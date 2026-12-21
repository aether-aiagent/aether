package com.aether.app.ui.chat.components

import android.widget.Toast
import com.aether.app.ui.theme.*
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.windowInsetsPadding
import com.aether.app.ui.theme.AetherGlassSurface as Surface
import com.aether.app.ui.common.ExpressiveDropdownMenu as DropdownMenu
import com.aether.app.ui.common.ExpressiveDropdownMenuItem as DropdownMenuItem

import com.aether.app.ui.common.localizedOption
import com.aether.app.ui.common.localizedThinkingOption
import androidx.compose.material.icons.filled.Add

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.ForkRight
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.QueryStats
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.TravelExplore
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.LayoutDirection
import com.aether.app.R
import com.aether.app.agent.AgentMode
import com.aether.app.agent.PermissionMode
import com.aether.app.agent.ThinkingLevel
import com.aether.app.ui.theme.fastEffectsSpec
import com.aether.app.ui.common.BiometricAuth
import com.aether.app.ui.common.ExpressiveIconButton
import com.aether.app.ui.common.TextButton

/**
 * Mobile exposes only the current conversation chrome; model and effort stay near the composer.
 * Desktop retains its workspace controls.
 * Labels and touch targets grow with the system font size.
 */
@Composable
internal fun MainHeader(
    sessionTitle: String,
    busy: Boolean,
    pickerLabel: String,
    mode: AgentMode,
    dualPlanning: Boolean = false,
    thinkingLevel: ThinkingLevel,
    /** Choices for this provider; an empty list means no configurable effort. */
    thinkingLevels: List<ThinkingLevel>,
    permissionMode: PermissionMode,
    canUndo: Boolean,
    onOpenDrawer: () -> Unit,
    onPickModel: () -> Unit,
    onOpenTerminal: () -> Unit,
    onSetThinking: (ThinkingLevel) -> Unit,
    onSetPermission: (PermissionMode) -> Unit,
    onSetMode: (AgentMode) -> Unit,
    onToggleDualPlanning: () -> Unit = {},
    onOpenContext: () -> Unit,
    onOpenUndo: () -> Unit,
    onOpenFiles: () -> Unit,
    onOpenGitHub: () -> Unit,
    canOpenGitHub: Boolean = true,
    onOpenWebPreview: () -> Unit = {},
    showWebPreviewShortcut: Boolean = false,
    onFind: (() -> Unit)? = null,
    modelScopeLabel: String? = null,
    workspaceName: String? = null,
    thinkingResolved: com.aether.app.agent.ThinkingSpecs.ResolvedThinking? = null,
    onCustomizeThinking: (() -> Unit)? = null,
    onAddThinkingLevel: (() -> Unit)? = null,
    onSetCustomThinking: (String) -> Unit = {},
    conversation: com.aether.app.data.ConversationConfig = com.aether.app.data.ConversationConfig(),
    searchDepth: com.aether.app.data.SearchDepth = com.aether.app.data.SearchDepth.AUTO,
    onSetSearchDepth: (com.aether.app.data.SearchDepth) -> Unit = {},
    onOpenChatSettings: (() -> Unit)? = null,
    onShareSession: (() -> Unit)? = null,
    onOpenSources: (() -> Unit)? = null,
    chatPinned: Boolean = false,
    chatArchived: Boolean = false,
    onToggleChatPin: (() -> Unit)? = null,
    onToggleChatArchive: (() -> Unit)? = null,
    workspaceControl: (@Composable () -> Unit)? = null,
    modelInComposer: Boolean = false,
    compactMobileChrome: Boolean = false,
    onLive: (() -> Unit)? = null,
    onNewDot: (() -> Unit)? = null,
    onModelShelf: (() -> Unit)? = null,
    showDotIdentity: Boolean = true,
    onConfigureLive: (() -> Unit)? = null,
) {
    val uiContext = androidx.compose.ui.platform.LocalContext.current
    var menu by remember { mutableStateOf(false) }
    var searchMenu by remember { mutableStateOf(false) }
    var thinkingMenu by remember { mutableStateOf(false) }
    val scheme = MaterialTheme.colorScheme
    val thinkingOn = thinkingLevel != ThinkingLevel.OFF
    val glass = LocalAetherGlass.current.mode != AetherGlassMode.OFF

    if (com.aether.app.ui.LocalDesktopLayout.current) {
        Column(if (glass) Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
            .padding(8.dp) else Modifier) {
            DesktopConversationHeader(sessionTitle, busy, pickerLabel, thinkingLevel, thinkingLevels, mode,
            permissionMode, onPickModel, onSetThinking, onSetMode, onSetPermission,
            onOpenContext, onOpenUndo, canUndo, onOpenGitHub, canOpenGitHub, onOpenWebPreview, thinkingResolved, onCustomizeThinking, onSetCustomThinking, onAddThinkingLevel,
            showPreviewShortcut = showWebPreviewShortcut, conversation = conversation,
            workspaceName = workspaceName, onOpenDrawer = onOpenDrawer,
            searchDepth = searchDepth, onSetSearchDepth = onSetSearchDepth, onFind = onFind,
            onOpenChatSettings = onOpenChatSettings, onOpenSources = onOpenSources,
            onShareSession = onShareSession,
            chatPinned = chatPinned, chatArchived = chatArchived, onToggleChatPin = onToggleChatPin, onToggleChatArchive = onToggleChatArchive)
        }
        return
    }

    val darkMobile = scheme.surface.luminance() < .45f
    // Keep setup discoverable without implicitly enabling Live Mode or requesting a microphone.
    val liveAction = onLive ?: onConfigureLive
    val liveLabel = if (onLive != null) uiContext.getString(R.string.live_start) else
        uiContext.getString(R.string.ui_configure) + ": " + uiContext.getString(R.string.live_title)
    val headerLiveAction = liveAction?.takeIf { compactMobileChrome && (conversation.isChat || conversation.isDot) }
    val showMobileMark = compactMobileChrome && conversation.isDot && showDotIdentity
    val edgeFill = if (darkMobile) Color(0xFF2F2F2F) else scheme.surfaceContainerHigh
    val edgeRim = if (darkMobile) Color(0xFF515151) else scheme.outlineVariant
    val edgeInk = if (darkMobile) Color.White else scheme.onSurface
    val edgeShell = Modifier.size(48.dp).clip(CircleShape).background(edgeFill).border(1.dp, edgeRim, CircleShape)
    Column(
        Modifier
            .then(if (compactMobileChrome) Modifier.windowInsetsPadding(
                WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
            ).padding(horizontal = 15.dp, vertical = 3.dp)
                else if (glass) Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)).padding(horizontal = 12.dp, vertical = if (conversation.isChat) 8.dp else 2.dp)
                else Modifier.conversationHeaderBacking().statusBarsPadding()),
    ) {
        Column(Modifier.fillMaxWidth()) {
            BoxWithConstraints {
                val extraActionWidth = if (headerLiveAction != null) 96.dp else 48.dp
                val canBalanceMobileMark = showMobileMark && maxWidth >= (48.dp + extraActionWidth) * 2 + 72.dp
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .padding(horizontal = if (glass || compactMobileChrome) 0.dp else 10.dp),
                ) {
                    if (compactMobileChrome) {
                        androidx.compose.material3.IconButton(
                            onClick = onOpenDrawer,
                            modifier = if (showMobileMark) edgeShell.align(Alignment.Top) else edgeShell,
                        ) {
                            Icon(painterResource(R.drawable.ic_reference_menu),
                                uiContext.getString(R.string.ui_open_navigation), Modifier.size(21.dp), tint = edgeInk)
                        }
                    } else {
                        ExpressiveIconButton(glassChrome = conversation.isChat, onClick = onOpenDrawer) {
                            Icon(painterResource(R.drawable.ic_chat_menu),
                                uiContext.getString(R.string.ui_open_navigation), Modifier.size(18.dp))
                        }
                    }
                    // Center the empty-state mark when there is room; leave the actions full-size on narrow phones.
                    if (canBalanceMobileMark) {
                        Spacer(Modifier.width(extraActionWidth))
                    }
                    Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                        if (showMobileMark) {
                            Column(
                                Modifier.weight(1f).padding(vertical = 2.dp, horizontal = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Icon(painterResource(R.drawable.ic_aether_header_face), null,
                                    modifier = Modifier.size(56.dp), tint = scheme.onSurface)
                                Text(uiContext.getString(R.string.aether_mobile_avatar_label),
                                    modifier = Modifier.background(
                                        if (darkMobile) Color(0xFF2F2F2F) else scheme.surfaceContainerHigh, CircleShape
                                    ).padding(horizontal = 10.dp, vertical = 3.dp),
                                    style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis, color = scheme.onSurface)
                            }
                        } else if (!conversation.isChat && !(compactMobileChrome && conversation.isDot)) {
                            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                if (workspaceControl != null) workspaceControl() else Text(
                                    workspaceName?.takeIf { it.isNotBlank() } ?: "Aether",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                                    color = scheme.onSurface,
                                )
                            }
                        } else if (compactMobileChrome) {
                            Spacer(Modifier.weight(1f))
                        } else if (modelInComposer) {
                            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Box(Modifier.size(8.dp).background(
                                    if (scheme.background.luminance() < .4f) ConversationPalette.Accent
                                    else ConversationPalette.User, CircleShape))
                                Text("Aether", style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                    color = scheme.onSurface)
                            }
                        } else {
                            HeaderModelPicker(pickerLabel, onPickModel, Modifier.weight(1f, fill = false), scopeLabel = modelScopeLabel,
                                compact = true)
                            if (thinkingResolved?.customConfig != null || thinkingLevels.isNotEmpty() || thinkingResolved?.spec?.style == com.aether.app.agent.ThinkingSpecs.Style.AUTOMATIC) {
                                Spacer(Modifier.width(4.dp))
                                HeaderThinkingControl(thinkingLevel, thinkingLevels, thinkingMenu,
                                    { thinkingMenu = it }, onSetThinking, onPickModel, thinkingResolved, busy, onCustomizeThinking, onSetCustomThinking, onAddThinkingLevel)
                            }
                        }
                    }

                    if (conversation.isChat && !compactMobileChrome) {
                        if (glass) Spacer(Modifier.width(4.dp))
                        SearchDepthControl(searchDepth, onSetSearchDepth, iconOnly = true)
                        Spacer(Modifier.width(2.dp))
                    }
                    Box(if (showMobileMark) Modifier.align(Alignment.Top) else Modifier) {
                        if (compactMobileChrome) {
                            Row(
                                Modifier.clip(CircleShape).background(edgeFill).border(1.dp, edgeRim, CircleShape),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (headerLiveAction != null) {
                                    androidx.compose.material3.IconButton(
                                        onClick = headerLiveAction,
                                        modifier = Modifier.size(48.dp).semantics { contentDescription = liveLabel },
                                    ) { LiveGlyph(edgeInk, size = 23.dp) }
                                }
                                ReportBugButton(tint = edgeInk)
                                androidx.compose.material3.IconButton(onClick = { menu = true }, modifier = Modifier.size(48.dp)) {
                                    Icon(painterResource(R.drawable.ic_chat_ellipsis_vertical),
                                        uiContext.getString(R.string.ui_more_options), Modifier.size(20.dp), tint = edgeInk)
                                }
                            }
                        } else {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                ReportBugButton()
                                ExpressiveIconButton(
                                    glassChrome = conversation.isChat,
                                    glassDecoration = conversation.isChat,
                                    onClick = { menu = true },
                                ) {
                                    Icon(painterResource(R.drawable.ic_chat_ellipsis_vertical),
                                        uiContext.getString(R.string.ui_more_options), Modifier.size(18.dp))
                                }
                            }
                        }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            if (compactMobileChrome) {
                                DropdownMenuItem(
                                    text = { Text(uiContext.getString(R.string.ui_model)) },
                                    leadingIcon = { Icon(painterResource(R.drawable.ic_brain), null, Modifier.size(18.dp)) },
                                    onClick = { menu = false; (onModelShelf ?: onPickModel).invoke() },
                                )
                                if (liveAction != null && headerLiveAction == null) DropdownMenuItem(
                                    text = { Text(liveLabel) },
                                    leadingIcon = { LiveGlyph(scheme.onSurfaceVariant, size = 18.dp) },
                                    onClick = { menu = false; liveAction() },
                                )
                                if (onNewDot != null) DropdownMenuItem(
                                    text = { Text(uiContext.getString(R.string.settings_telegram_new_chat)) },
                                    leadingIcon = { Icon(Icons.Filled.Add, null) },
                                    onClick = { menu = false; onNewDot() },
                                )
                                if (conversation.isChat) DropdownMenuItem(
                                    text = { Text(uiContext.getString(R.string.ui_search_depth_current,
                                        uiContext.getString(searchDepthShort(searchDepth)))) },
                                    leadingIcon = { Icon(Icons.Outlined.TravelExplore, null) },
                                    onClick = { menu = false; searchMenu = true },
                                )
                            }
                            if (!conversation.isChat) {
                                DropdownMenuItem(
                                    text = { Text(uiContext.getString(R.string.ui_workspace_files)) },
                                    leadingIcon = { Icon(painterResource(R.drawable.ic_chat_folder), null, Modifier.size(18.dp)) },
                                    onClick = { menu = false; onOpenFiles() },
                                )
                                WorkspaceMenuEntries { menu = false }
                                DropdownMenuItem(
                                    text = { Text("GitHub") }, enabled = canOpenGitHub,
                                    leadingIcon = { Icon(painterResource(R.drawable.ic_github), null, Modifier.size(18.dp)) },
                                    onClick = { menu = false; onOpenGitHub() },
                                )
                                DropdownMenuItem(
                                    text = { Text(if (mode == AgentMode.PLAN && !dualPlanning) uiContext.getString(R.string.ui_act_mode) else uiContext.getString(R.string.ui_plan_mode)) },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Outlined.EditNote,
                                            contentDescription = null,
                                            tint = if (mode == AgentMode.PLAN && !dualPlanning) scheme.primary else scheme.onSurfaceVariant,
                                        )
                                    },
                                    trailingIcon = {
                                        if (mode == AgentMode.PLAN && !dualPlanning) {
                                            Icon(Icons.Filled.Check, contentDescription = uiContext.getString(R.string.settings_headers_enabled), tint = scheme.primary)
                                        }
                                    },
                                    onClick = {
                                        menu = false
                                        onSetMode(if (mode == AgentMode.PLAN && !dualPlanning) AgentMode.ACT else AgentMode.PLAN)
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(uiContext.getString(R.string.ui_dual_planning)) },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Outlined.ForkRight,
                                            contentDescription = null,
                                            tint = if (dualPlanning) scheme.primary else scheme.onSurfaceVariant,
                                        )
                                    },
                                    trailingIcon = {
                                        if (dualPlanning) {
                                            Icon(Icons.Filled.Check, contentDescription = uiContext.getString(R.string.settings_headers_enabled), tint = scheme.primary)
                                        }
                                    },
                                    onClick = {
                                        menu = false
                                        onToggleDualPlanning()
                                    },
                                )
                            }
                            if (conversation.isChat && !compactMobileChrome) DropdownMenuItem(
                                text = { Text(uiContext.getString(R.string.ui_thinking_152, (localizedThinkingOption(thinkingResolved?.label ?: thinkingLevel.label)).toString())) },
                                leadingIcon = {
                                    Icon(
                                        painterResource(R.drawable.ic_brain),
                                        contentDescription = null,
                                        tint = if (thinkingOn) scheme.primary else scheme.onSurfaceVariant,
                                    )
                                },
                                trailingIcon = {
                                    Icon(
                                        Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                        contentDescription = null,
                                        tint = scheme.onSurfaceVariant,
                                    )
                                },
                                onClick = { menu = false; thinkingMenu = true },
                            )
                            if (conversation.isChat) {
                                ChatOrganizationMenuItems(chatPinned, chatArchived, onToggleChatPin, onToggleChatArchive) { menu = false }
                                if (onShareSession != null) ShareSessionMenuItem { menu = false; onShareSession() }
                                DropdownMenuItem(
                                    text = { Text(uiContext.getString(R.string.chat_settings_title)) },
                                    leadingIcon = { Icon(Icons.Outlined.EditNote, contentDescription = null) },
                                    enabled = onOpenChatSettings != null,
                                    onClick = { menu = false; onOpenChatSettings?.invoke() },
                                )
                                DropdownMenuItem(
                                    text = { Text(uiContext.getString(R.string.chat_sources_library)) },
                                    leadingIcon = { Icon(Icons.Outlined.Language, contentDescription = null) },
                                    enabled = onOpenSources != null,
                                    onClick = { menu = false; onOpenSources?.invoke() },
                                )
                            }
                            DropdownMenuItem(
                                text = { Text(uiContext.getString(R.string.ui_find_in_chat)) },
                                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                                enabled = onFind != null,
                                onClick = { menu = false; onFind?.invoke() },
                            )
                            DropdownMenuItem(
                                text = { Text(uiContext.getString(R.string.ui_context_limits)) },
                                leadingIcon = {
                                    Icon(Icons.Outlined.QueryStats, contentDescription = null)
                                },
                                onClick = { menu = false; onOpenContext() },
                            )
                            if (!conversation.isChat) {
                                HorizontalDivider(Modifier.padding(vertical = 6.dp))
                                DropdownMenuItem(
                                    text = { Text(uiContext.getString(R.string.ui_terminal)) },
                                    leadingIcon = { Icon(Icons.Outlined.Terminal, contentDescription = null) },
                                    onClick = { menu = false; onOpenTerminal() },
                                )
                                DropdownMenuItem(
                                    text = { Text(uiContext.getString(R.string.ui_web_preview_localhost)) },
                                    leadingIcon = { Icon(Icons.Outlined.Language, contentDescription = null) },
                                    onClick = { menu = false; onOpenWebPreview() },
                                )
                                DropdownMenuItem(
                                    text = { Text(uiContext.getString(R.string.ui_undo_file_changes)) },
                                    leadingIcon = { Icon(Icons.Outlined.History, contentDescription = null) },
                                    enabled = canUndo,
                                    onClick = { menu = false; onOpenUndo() },
                                )
                            }
                        }
                        if (compactMobileChrome && conversation.isChat) {
                            DropdownMenu(expanded = searchMenu, onDismissRequest = { searchMenu = false }) {
                                com.aether.app.data.SearchDepth.entries.forEach { option ->
                                    DropdownMenuItem(
                                        text = { Text(uiContext.getString(searchDepthLabel(option))) },
                                        trailingIcon = if (option == searchDepth) {
                                            { Icon(Icons.Filled.Check, uiContext.getString(R.string.settings_selected)) }
                                        } else null,
                                        onClick = { searchMenu = false; onSetSearchDepth(option) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        if (!glass && !compactMobileChrome) HorizontalDivider(color = conversationHeaderRule())
    }
}

@Composable
private fun ReportBugButton(tint: Color = MaterialTheme.colorScheme.onSurface) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    androidx.compose.material3.IconButton(
        modifier = Modifier.size(48.dp),
        onClick = {
            try {
                uriHandler.openUri("https://github.com/aether-aiagent/aether/issues")
            } catch (_: IllegalArgumentException) {
                Toast.makeText(context, R.string.aether_report_bug_no_browser, Toast.LENGTH_SHORT).show()
            }
        },
    ) {
        Icon(painterResource(R.drawable.ic_chat_report_bug), stringResource(R.string.aether_report_bug),
            modifier = Modifier.size(21.dp), tint = tint)
    }
}

@Composable
private fun DesktopConversationHeader(
    title: String, busy: Boolean, model: String, thinking: ThinkingLevel, levels: List<ThinkingLevel>,
    mode: AgentMode, permission: PermissionMode,
    onModel: () -> Unit, onThinking: (ThinkingLevel) -> Unit, onMode: (AgentMode) -> Unit,
    onPermission: (PermissionMode) -> Unit, onContext: () -> Unit, onUndo: () -> Unit,
    canUndo: Boolean, onGitHub: () -> Unit, canGitHub: Boolean, onPreview: () -> Unit,
    thinkingResolved: com.aether.app.agent.ThinkingSpecs.ResolvedThinking?,
    onCustomizeThinking: (() -> Unit)?,
    onSetCustomThinking: (String) -> Unit,
    onAddThinkingLevel: (() -> Unit)?,
    showPreviewShortcut: Boolean,
    conversation: com.aether.app.data.ConversationConfig,
    workspaceName: String?,
    onOpenDrawer: () -> Unit,
    searchDepth: com.aether.app.data.SearchDepth,
    onSetSearchDepth: (com.aether.app.data.SearchDepth) -> Unit,
    onFind: (() -> Unit)? = null,
    onOpenChatSettings: (() -> Unit)? = null,
    onShareSession: (() -> Unit)? = null,
    onOpenSources: (() -> Unit)? = null,
    chatPinned: Boolean = false,
    chatArchived: Boolean = false,
    onToggleChatPin: (() -> Unit)? = null,
    onToggleChatArchive: (() -> Unit)? = null,
) {
    val uiContext = androidx.compose.ui.platform.LocalContext.current
    val scheme = MaterialTheme.colorScheme
    var menu by remember { mutableStateOf(false) }
    var thinkingMenu by remember { mutableStateOf(false) }
    val chatOnly = conversation.isChat
    val workspaceTools = com.aether.app.ui.LocalWorkspaceHeaderTools.current
    val glass = LocalAetherGlass.current.mode != AetherGlassMode.OFF
    Column(if (glass) Modifier else Modifier.conversationHeaderBacking()) {
        Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                ExpressiveIconButton(glassChrome = true, onClick = onOpenDrawer, modifier = Modifier.size(36.dp)) {
                    Icon(painterResource(R.drawable.ic_chat_menu), uiContext.getString(R.string.ui_open_navigation), Modifier.size(18.dp))
                }
                Column(Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    ConversationModeLabel(conversation, workspaceName)
                }
                if (busy) androidx.compose.material3.CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 1.5.dp)
                HeaderModelPicker(model, onModel, Modifier.widthIn(max = 180.dp), compact = chatOnly)
                if (thinkingResolved?.customConfig != null || levels.isNotEmpty() || thinkingResolved?.spec?.style == com.aether.app.agent.ThinkingSpecs.Style.AUTOMATIC)
                    HeaderThinkingControl(thinking, levels, thinkingMenu, { thinkingMenu = it }, onThinking, onModel, thinkingResolved, busy, onCustomizeThinking, onSetCustomThinking, onAddThinkingLevel)
                if (!chatOnly) TextButton(onClick = { onMode(if (mode == AgentMode.PLAN) AgentMode.ACT else AgentMode.PLAN) }) {
                    Text(if (mode == AgentMode.PLAN) uiContext.getString(R.string.settings_telegram_plan) else uiContext.getString(R.string.settings_telegram_act), style = MaterialTheme.typography.labelMedium)
                }
                if (!chatOnly) ExpressiveIconButton(glassChrome = true, onClick = onGitHub, enabled = canGitHub, modifier = Modifier.size(36.dp)) {
                    Icon(painterResource(R.drawable.ic_github), uiContext.getString(R.string.ui_open_github), Modifier.size(18.dp))
                }
                if (!chatOnly && workspaceTools != null) {
                    androidx.compose.material3.VerticalDivider(Modifier.size(width = 1.dp, height = 24.dp).padding(horizontal = 4.dp),
                        color = scheme.outlineVariant.copy(alpha = .6f))
                    workspaceTools()
                }
                if (!chatOnly && showPreviewShortcut) ExpressiveIconButton(glassChrome = true, onClick = onPreview, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Outlined.Language, uiContext.getString(R.string.ui_open_web_browser), Modifier.size(18.dp))
                }
                if (chatOnly) {
                    Spacer(Modifier.width(6.dp))
                    SearchDepthControl(searchDepth, onSetSearchDepth)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                ReportBugButton()
                Box {
                    ExpressiveIconButton(glassChrome = true, onClick = { menu = true }, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Filled.MoreVert, uiContext.getString(R.string.ui_conversation_actions), Modifier.size(18.dp))
                    }
                    DropdownMenu(menu, { menu = false }) {
                        if (!chatOnly) WorkspaceMenuEntries { menu = false }
                        if (chatOnly) ChatOrganizationMenuItems(chatPinned, chatArchived, onToggleChatPin, onToggleChatArchive) { menu = false }
                        if (chatOnly && onShareSession != null) ShareSessionMenuItem { menu = false; onShareSession() }
                        DropdownMenuItem(
                            text = { Text(uiContext.getString(R.string.ui_find_in_chat)) },
                            enabled = onFind != null,
                            onClick = { menu = false; onFind?.invoke() },
                        )
                        DropdownMenuItem(text = { Text(uiContext.getString(R.string.ui_context_limits)) }, onClick = { menu = false; onContext() })
                        if (chatOnly) DropdownMenuItem(
                            text = { Text(uiContext.getString(R.string.chat_settings_title)) },
                            onClick = { menu = false; onOpenChatSettings?.invoke() },
                        )
                        if (chatOnly) DropdownMenuItem(
                            text = { Text(uiContext.getString(R.string.chat_sources_library)) },
                            onClick = { menu = false; onOpenSources?.invoke() },
                        )
                        if (!chatOnly) DropdownMenuItem(text = { Text(uiContext.getString(R.string.ui_web_preview)) }, onClick = { menu = false; onPreview() })
                        if (!chatOnly) DropdownMenuItem(text = { Text("GitHub") }, enabled = canGitHub, onClick = { menu = false; onGitHub() })
                        if (!chatOnly) DropdownMenuItem(text = { Text(uiContext.getString(R.string.ui_undo_file_changes_165)) }, enabled = canUndo, onClick = { menu = false; onUndo() })

                    }
                }
            }
        }
        HorizontalDivider(color = conversationHeaderRule())
    }
}

@Composable
private fun ShareSessionMenuItem(onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(androidx.compose.ui.res.stringResource(R.string.aether_share_title)) },
        leadingIcon = { Icon(Icons.Outlined.Share, contentDescription = null) },
        onClick = onClick,
    )
}

@Composable
private fun Modifier.conversationHeaderBacking(): Modifier {
    val scheme = MaterialTheme.colorScheme
    if (scheme.background.luminance() >= .4f) return background(scheme.surface)
    return background(Brush.verticalGradient(listOf(
        lerp(ConversationPalette.Canvas, ConversationPalette.Assistant, .33f), ConversationPalette.Canvas,
    )))
}

@Composable
private fun conversationHeaderRule(): Color {
    val scheme = MaterialTheme.colorScheme
    return if (scheme.background.luminance() < .4f) ConversationPalette.Accent.copy(alpha = .15f)
    else scheme.outlineVariant.copy(alpha = .5f)
}

@Composable
private fun HeaderModelPicker(label: String, onPickModel: () -> Unit, modifier: Modifier = Modifier, scopeLabel: String? = null,
    compact: Boolean = false) {
    val uiContext = androidx.compose.ui.platform.LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.background.luminance() < .4f
    val glass = LocalAetherGlass.current.mode != AetherGlassMode.OFF
    val shape = RoundedCornerShape(14.dp)
    val edge = if (dark) ConversationPalette.Accent else scheme.outlineVariant
    val plate = if (dark) ConversationPalette.Assistant else scheme.surfaceContainerHigh
    val affordance = uiContext.getString(R.string.ui_switch_model)
    Row(
        modifier.then(if (compact) Modifier.widthIn(max = 136.dp) else Modifier)
            .heightIn(min = 48.dp).clip(shape)
            .then(if (glass) Modifier else Modifier
                .background(plate)
                .border(1.dp, edge.copy(alpha = if (dark) .23f else .7f), shape))
            .clickable(onClickLabel = affordance, onClick = onPickModel)
            .padding(horizontal = 9.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f, fill = false)) {
            Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface)
            scopeLabel?.let { Text(it, style = MaterialTheme.typography.labelSmall,
                color = if (dark) ConversationPalette.Accent else scheme.primary,
                maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }
        Spacer(Modifier.width(4.dp))
        Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null,
            tint = if (dark) ConversationPalette.Accent else scheme.onSurfaceVariant, modifier = Modifier.size(14.dp))
    }
}

@Composable
private fun ChatOrganizationMenuItems(
    pinned: Boolean,
    archived: Boolean,
    onTogglePin: (() -> Unit)?,
    onToggleArchive: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    if (onTogglePin != null) DropdownMenuItem(
        text = { Text(context.getString(if (pinned) R.string.ui_unpin else R.string.ui_pin)) },
        leadingIcon = { Icon(Icons.Outlined.PushPin, null) },
        onClick = { onDismiss(); onTogglePin() },
    )
    if (onToggleArchive != null) DropdownMenuItem(
        text = { Text(context.getString(if (archived) R.string.ui_unarchive else R.string.ui_archive)) },
        leadingIcon = { Icon(Icons.Outlined.Archive, null) },
        onClick = { onDismiss(); onToggleArchive() },
    )
    if (onTogglePin != null || onToggleArchive != null) HorizontalDivider()
}

/** Compact badge for Chat's research depth, next to the conversation menu. */
@Composable
private fun SearchDepthControl(
    depth: com.aether.app.data.SearchDepth,
    onSet: (com.aether.app.data.SearchDepth) -> Unit,
    iconOnly: Boolean = false,
) {
    val uiContext = androidx.compose.ui.platform.LocalContext.current
    val scheme = MaterialTheme.colorScheme
    var menu by remember { mutableStateOf(false) }
    val neutral = depth == com.aether.app.data.SearchDepth.AUTO || depth == com.aether.app.data.SearchDepth.OFF
    val label = uiContext.getString(searchDepthShort(depth))
    Box {
        Surface(
            chrome = false,
            shape = RoundedCornerShape(50),
            color = if (LocalAetherGlass.current.mode != AetherGlassMode.OFF) Color.Transparent else if (neutral) scheme.surfaceContainerHigh else scheme.primaryContainer,
            contentColor = if (LocalAetherGlass.current.mode != AetherGlassMode.OFF) scheme.onSurface else if (neutral) scheme.onSurfaceVariant else scheme.primary,
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .clickable { menu = true }
                .semantics { contentDescription = uiContext.getString(R.string.ui_search_depth_current, label) },
        ) {
            Row(
                Modifier.heightIn(min = if (LocalAetherGlass.current.mode != AetherGlassMode.OFF) 40.dp else 32.dp).padding(horizontal = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.TravelExplore, contentDescription = null, modifier = Modifier.size(if (LocalAetherGlass.current.mode != AetherGlassMode.OFF) 18.dp else 15.dp))
                if (!iconOnly) {
                    Spacer(Modifier.width(4.dp))
                    Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                }
            }
        }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            com.aether.app.data.SearchDepth.entries.forEach { option ->
                DropdownMenuItem(
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Text(uiContext.getString(searchDepthLabel(option)), style = MaterialTheme.typography.bodyMedium)
                            Text(
                                uiContext.getString(searchDepthHint(option)),
                                style = MaterialTheme.typography.labelSmall,
                                color = scheme.onSurfaceVariant,
                            )
                        }
                    },
                    trailingIcon = {
                        if (option == depth) {
                            Icon(Icons.Filled.Check, uiContext.getString(R.string.settings_selected), Modifier.size(16.dp))
                        }
                    },
                    onClick = { menu = false; onSet(option) },
                )
            }
        }
    }
}

private fun searchDepthShort(depth: com.aether.app.data.SearchDepth): Int = when (depth) {
    com.aether.app.data.SearchDepth.OFF -> R.string.ui_search_depth_off_short
    com.aether.app.data.SearchDepth.INSTANT -> R.string.ui_search_depth_instant_short
    com.aether.app.data.SearchDepth.DEEP -> R.string.ui_search_depth_deep_short
    com.aether.app.data.SearchDepth.AUTO -> R.string.ui_search_depth_auto_short
    com.aether.app.data.SearchDepth.DEEP_RESEARCH -> R.string.ui_search_depth_research_short
    com.aether.app.data.SearchDepth.MAX_RESEARCH -> R.string.ui_search_depth_max_short
}

private fun searchDepthLabel(depth: com.aether.app.data.SearchDepth): Int = when (depth) {
    com.aether.app.data.SearchDepth.OFF -> R.string.ui_search_depth_off
    com.aether.app.data.SearchDepth.INSTANT -> R.string.ui_search_depth_instant
    com.aether.app.data.SearchDepth.DEEP -> R.string.ui_search_depth_deep
    com.aether.app.data.SearchDepth.AUTO -> R.string.ui_search_depth_auto
    com.aether.app.data.SearchDepth.DEEP_RESEARCH -> R.string.ui_search_depth_research
    com.aether.app.data.SearchDepth.MAX_RESEARCH -> R.string.ui_search_depth_max
}

private fun searchDepthHint(depth: com.aether.app.data.SearchDepth): Int = when (depth) {
    com.aether.app.data.SearchDepth.OFF -> R.string.ui_search_depth_off_hint
    com.aether.app.data.SearchDepth.INSTANT -> R.string.ui_search_depth_instant_hint
    com.aether.app.data.SearchDepth.DEEP -> R.string.ui_search_depth_deep_hint
    com.aether.app.data.SearchDepth.AUTO -> R.string.ui_search_depth_auto_hint
    com.aether.app.data.SearchDepth.DEEP_RESEARCH -> R.string.ui_search_depth_research_hint
    com.aether.app.data.SearchDepth.MAX_RESEARCH -> R.string.ui_search_depth_max_hint
}

@Composable
internal fun HeaderThinkingControl(
    thinkingLevel: ThinkingLevel,
    thinkingLevels: List<ThinkingLevel>,
    thinkingMenu: Boolean,
    onMenuChange: (Boolean) -> Unit,
    onSetThinking: (ThinkingLevel) -> Unit,
    onPickModel: () -> Unit,
    resolved: com.aether.app.agent.ThinkingSpecs.ResolvedThinking? = null,
    appliesNext: Boolean = false,
    onCustomize: (() -> Unit)? = null,
    onCustomLevel: (String) -> Unit = {},
    onAddLevel: (() -> Unit)? = null,
    compactModelLabel: String? = null,
    fullModelLabel: String? = null,
    modelReady: Boolean = true,
    onQuickSettings: (() -> Unit)? = null,
    modelSettingsProvider: com.aether.app.llm.ProviderConfig? = null,
    modelSettingsCatalog: List<com.aether.app.llm.ModelEntry> = emptyList(),
    modelSettingsEditable: Boolean = true,
    onSelectSettingsModel: ((providerId: String, modelId: String) -> Unit)? = null,
) {
    val uiContext = androidx.compose.ui.platform.LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val thinkingOn = resolved?.active ?: (thinkingLevel != ThinkingLevel.OFF)
    val layoutDirection = LocalLayoutDirection.current
    val density = LocalDensity.current
    val windowWidth = LocalWindowInfo.current.containerSize.width
    val edgeMargin = with(density) { 12.dp.roundToPx() }
    val maxMenuWidth = with(density) { (windowWidth - 2 * edgeMargin).coerceAtLeast(0).toDp() }.coerceAtMost(320.dp)
    var anchorBounds by remember { mutableStateOf(Rect.Zero) }
    var menuWidth by remember(density) { mutableIntStateOf(with(density) { 248.dp.roundToPx() }) }
    // Center on the badge, then keep the menu inset from either window edge.
    // The default start/end candidates can both fail and snap a wide menu to x = 0.
    val menuLeft = (anchorBounds.center.x - menuWidth / 2f)
        .coerceIn(edgeMargin.toFloat(), (windowWidth - edgeMargin - menuWidth).coerceAtLeast(edgeMargin).toFloat())
    val horizontalOffset = if (layoutDirection == LayoutDirection.Ltr) menuLeft - anchorBounds.left
        else anchorBounds.right - menuLeft - menuWidth
    Box(Modifier.onGloballyPositioned { anchorBounds = it.boundsInWindow() }) {
        // The phone composer uses one plain-text control, with no brain or permission glyph.
        if (compactModelLabel != null) {
            val levelLabel = if (!modelReady) null else if (resolved?.customConfig != null) {
                compactCustomThinkingLabel(resolved.label)
            } else when (resolved?.spec?.style) {
                com.aether.app.agent.ThinkingSpecs.Style.AUTOMATIC -> uiContext.getString(R.string.ui_auto)
                com.aether.app.agent.ThinkingSpecs.Style.NONE -> compactThinkingLabel(ThinkingLevel.OFF)
                com.aether.app.agent.ThinkingSpecs.Style.TOGGLE -> if (resolved?.active == true) uiContext.getString(R.string.aether_thinking_on) else compactThinkingLabel(ThinkingLevel.OFF)
                else -> compactThinkingLabel(resolved?.level ?: thinkingLevel)
            }
            Row(
                Modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(12.dp))
                    .clickable { if (modelReady) { if (onQuickSettings != null) onQuickSettings() else onMenuChange(true) } else onPickModel() }
                    .semantics { contentDescription = listOfNotNull(fullModelLabel ?: compactModelLabel, levelLabel, uiContext.getString(R.string.ui_thinking_options)).joinToString(", ") }
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    androidx.compose.ui.text.buildAnnotatedString {
                        pushStyle(androidx.compose.ui.text.SpanStyle(fontWeight = FontWeight.SemiBold))
                        append(compactModelLabel)
                        pop()
                        if (levelLabel != null) {
                            pushStyle(androidx.compose.ui.text.SpanStyle(color = scheme.onSurfaceVariant))
                            append(" ")
                            append(levelLabel)
                            pop()
                        }
                    },
                    modifier = Modifier.weight(1f, fill = false),
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelLarge,
                    color = scheme.onSurface, fontWeight = FontWeight.Medium,
                )
            }
        } else Box(
            Modifier.widthIn(max = 148.dp).heightIn(min = 36.dp).clip(RoundedCornerShape(if (LocalAetherGlass.current.mode != AetherGlassMode.OFF) 100.dp else 8.dp)).clickable { onMenuChange(true) },
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                chrome = false,
                shape = RoundedCornerShape(if (LocalAetherGlass.current.mode != AetherGlassMode.OFF) 100.dp else 8.dp),
                color = if (LocalAetherGlass.current.mode != AetherGlassMode.OFF) Color.Transparent else if (thinkingOn) scheme.primaryContainer else scheme.surfaceContainerHigh,
                contentColor = if (LocalAetherGlass.current.mode != AetherGlassMode.OFF) scheme.onSurface else if (thinkingOn) scheme.primary else scheme.onSurfaceVariant,
            ) {
                Row(Modifier.heightIn(min = if (LocalAetherGlass.current.mode != AetherGlassMode.OFF) 40.dp else 28.dp).padding(horizontal = 8.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Icon(painterResource(R.drawable.ic_brain), contentDescription = uiContext.getString(R.string.ui_thinking_level), modifier = Modifier.size(if (LocalAetherGlass.current.mode != AetherGlassMode.OFF) 18.dp else 14.dp),
                        tint = if (LocalAetherGlass.current.mode != AetherGlassMode.OFF) scheme.onSurface else if (thinkingOn) scheme.primary else scheme.onSurfaceVariant)
                    Spacer(Modifier.width(4.dp))
                    Text(resolved?.label ?: localizedOption(thinkingLevel.label), maxLines = 1, overflow = TextOverflow.Ellipsis, style = if (LocalAetherGlass.current.mode != AetherGlassMode.OFF) MaterialTheme.typography.labelLarge else MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium)
                }
            }
        }
        if (compactModelLabel != null && thinkingMenu) {
            CompactModelSettingsSheet(
                model = fullModelLabel ?: compactModelLabel,
                level = thinkingLevel,
                levels = thinkingLevels,
                resolved = resolved,
                appliesNext = appliesNext,
                onDismiss = { onMenuChange(false) },
                onPickModel = { onMenuChange(false); onPickModel() },
                modelProvider = modelSettingsProvider,
                modelCatalog = modelSettingsCatalog,
                editable = modelSettingsEditable,
                onSelectModel = onSelectSettingsModel,
                onSetThinking = onSetThinking,
                onCustomLevel = onCustomLevel,
                onCustomize = onCustomize?.let { action -> { onMenuChange(false); action() } },
                onAddLevel = onAddLevel?.let { action -> { onMenuChange(false); action() } },
            )
        } else if (compactModelLabel == null) DropdownMenu(
            expanded = thinkingMenu,
            onDismissRequest = { onMenuChange(false) },
            offset = DpOffset(with(density) { horizontalOffset.toDp() }, 4.dp),
            modifier = Modifier.widthIn(min = 248.dp.coerceAtMost(maxMenuWidth), max = maxMenuWidth)
                .onSizeChanged { menuWidth = it.width }
                .semantics { paneTitle = uiContext.getString(R.string.ui_thinking_options) },
        ) {
            Text(uiContext.getString(R.string.ui_thinking_level), Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                style = MaterialTheme.typography.labelLarge, color = scheme.onSurfaceVariant)
            if (appliesNext) {
                Text(uiContext.getString(R.string.ui_applies_to_your_next_message), Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelSmall, color = scheme.primary)
            }
            if (resolved?.customConfig == null && thinkingLevels.isEmpty()) {
                Text(if (resolved?.spec?.reasoningSupported == true) uiContext.getString(R.string.ui_this_model_manages_its_own_effort) else uiContext.getString(R.string.ui_levels_aren_t_reported_for_this_model),
                    Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
            }
            resolved?.customConfig?.levels?.forEach { name ->
                ThinkingMenuOption(com.aether.app.agent.CustomReasoning.label(name),
                    resolved.customLevel == com.aether.app.agent.CustomReasoning.wire(name)) {
                    onCustomLevel(name); onMenuChange(false)
                }
            }
            if (resolved?.customConfig == null) thinkingLevels.forEach { entry ->
                ThinkingMenuOption(localizedThinkingOption(resolved?.optionLabel(entry) ?: entry.label),
                    entry == (resolved?.level ?: thinkingLevel)) {
                    onSetThinking(entry); onMenuChange(false)
                }
            }
            HorizontalDivider(Modifier.padding(vertical = 4.dp))
            if (onCustomize != null) DropdownMenuItem(
                text = { Text(uiContext.getString(R.string.ui_customize_thinking)) },
                leadingIcon = { Icon(Icons.Outlined.EditNote, null, tint = scheme.onSurfaceVariant) },
                onClick = { onMenuChange(false); onCustomize() },
            )
            val addLevel = onAddLevel ?: onCustomize
            if (addLevel != null) DropdownMenuItem(
                text = { Text(uiContext.getString(R.string.ui_add_thinking_level)) },
                leadingIcon = { Icon(Icons.Filled.Add, null, tint = scheme.primary) },
                onClick = { onMenuChange(false); addLevel() },
            )
            DropdownMenuItem(
                text = { Text(uiContext.getString(R.string.ui_switch_model_174)) },
                leadingIcon = {
                    Icon(Icons.Outlined.SwapHoriz, contentDescription = null, tint = scheme.primary)
                },
                onClick = {
                    onMenuChange(false)
                    onPickModel()
                },
            )
        }
    }
}

@Composable
private fun ThinkingMenuOption(label: String, isSelected: Boolean, onClick: () -> Unit) {
    val uiContext = androidx.compose.ui.platform.LocalContext.current
    val scheme = MaterialTheme.colorScheme
    DropdownMenuItem(
        modifier = Modifier.padding(horizontal = 6.dp).clip(RoundedCornerShape(10.dp))
            .background(if (isSelected) scheme.secondaryContainer else Color.Transparent)
            .semantics { selected = isSelected },
        text = { Text(label, color = if (isSelected) scheme.onSecondaryContainer else scheme.onSurface,
            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal) },
        trailingIcon = { if (isSelected) Icon(Icons.Filled.Check, uiContext.getString(R.string.settings_selected), tint = scheme.onSecondaryContainer) },
        onClick = onClick,
    )
}

/** Accent for the Full access permission mode, warning orange, distinct from error red. */
internal val FullAccessOrange = Color(0xFFF59E0B)

@Composable
private fun WorkspaceMenuEntries(onDismiss: () -> Unit) {
    val uiContext = androidx.compose.ui.platform.LocalContext.current
    val launcher = com.aether.app.ui.files.LocalWorkspaceToolLauncher.current ?: return
    listOf(
        com.aether.app.ui.files.WorkspaceToolMode.FILES to uiContext.getString(R.string.ui_quick_open),
        com.aether.app.ui.files.WorkspaceToolMode.SEARCH to uiContext.getString(R.string.ui_search_project),
        com.aether.app.ui.files.WorkspaceToolMode.COMMANDS to uiContext.getString(R.string.ui_command_palette),
    ).forEach { (mode, label) ->
        DropdownMenuItem(text = { Text(label) }, onClick = { onDismiss(); launcher(mode) })
    }
    HorizontalDivider()
}

/** A short presentation vocabulary; selection and transport still use ThinkingSpecs. */
@Composable
internal fun compactThinkingLabel(level: ThinkingLevel): String = androidx.compose.ui.res.stringResource(when (level) {
    ThinkingLevel.OFF -> R.string.aether_thinking_none
    ThinkingLevel.MINIMAL -> R.string.ui_minimal
    ThinkingLevel.LOW -> R.string.ui_low
    ThinkingLevel.MEDIUM -> R.string.aether_thinking_medium
    ThinkingLevel.HIGH -> R.string.ui_high
    ThinkingLevel.XHIGH -> R.string.aether_thinking_large
    ThinkingLevel.MAX -> R.string.aether_thinking_maximum
    ThinkingLevel.ULTRA -> R.string.ui_reasoning_ultra
})

@Composable
internal fun compactCustomThinkingLabel(name: String): String {
    val wire = com.aether.app.agent.CustomReasoning.wire(name)
    return when (wire) {
        "on", "enabled" -> androidx.compose.ui.res.stringResource(R.string.aether_thinking_on)
        else -> com.aether.app.agent.CustomReasoning.native(wire)?.let { compactThinkingLabel(it) }
            ?: com.aether.app.agent.CustomReasoning.label(name)
    }
}
