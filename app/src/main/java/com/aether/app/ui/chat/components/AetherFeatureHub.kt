package com.aether.app.ui.chat.components

import android.animation.ValueAnimator
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aether.app.R
import com.aether.app.ui.LocalSidebarShortcuts
import com.aether.app.ui.settings.SettingsPage
import com.aether.app.ui.theme.AetherOpaqueScreen
import com.aether.app.ui.theme.LocalLiteEffects

private val HubTileFill = Color(0xFF2F2F2F)
private val HubAccent = Color(0xFF00A4EE)
private val HubBorder = BorderStroke(0.5.dp, Color(0xFF424242))

private val HubTileSide = 18.dp
private val HubTileTop = 20.dp
private val HubTileBottom = 17.dp
private val HubTileGap = 6.dp
private val HubTileIcon = 26.dp

/** A lazy grid aligns the start of each row, but does not stretch shorter siblings. */
internal fun hubRowHeights(
    labelHeightsPx: List<Int>, columns: Int, baseHeightPx: Int, chromeHeightPx: Int,
): List<Int> = labelHeightsPx.chunked(columns).map { row ->
    maxOf(baseHeightPx, chromeHeightPx + row.maxOrNull()!!)
}

private data class HubTile(
    val key: String,
    val label: String,
    val icon: ImageVector,
    val tint: Color,
    val searchAlias: String = "",
    val action: () -> Unit,
)

/** A sibling of the chat scaffold, not a second window over the previous tab. */
@Composable
internal fun AetherFeatureHub(
    onDismiss: () -> Unit,
    onHome: (() -> Unit)?,
    onMenu: () -> Unit,
    onSettings: () -> Unit,
    onAgents: () -> Unit,
    onDot: (() -> Unit)?,
    onCode: () -> Unit,
    onFiles: () -> Unit,
    onTerminal: () -> Unit,
    onPage: (SettingsPage) -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val searchLabel = stringResource(R.string.aether_hub_search)
    val hubTitle = stringResource(R.string.ui_more)
    val routes = LocalSidebarShortcuts.current
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateFlow.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val tiles = listOfNotNull(
        HubTile("antigravity", stringResource(R.string.aether_antigravity_browser), Icons.Outlined.Language,
            Color(0xFF80A6FF), "Google Antigravity") {
            com.aether.app.ui.common.openAntigravityInBrowser(context)
        },
        HubTile("workspace", stringResource(R.string.aether_hub_space), Icons.Outlined.Dashboard,
            Color(0xFFF7D64F), stringResource(SettingsPage.WORKSPACE.title)) { onPage(SettingsPage.WORKSPACE) },
        if (routes != null) HubTile("projects", stringResource(R.string.ui_projects), Icons.Filled.Folder,
            Color(0xFF55CCFD)) { routes.projects() } else null,
        HubTile("files", stringResource(R.string.ui_files), Icons.Outlined.FolderOpen, Color(0xFF61C8FA),
            stringResource(R.string.ui_workspace_files), onFiles),
        if (routes != null) HubTile("scheduled", stringResource(R.string.ui_scheduled), Icons.Outlined.Schedule,
            Color(0xFF9848F6), stringResource(R.string.ui_scheduled_tasks)) { routes.scheduled() } else null,
        HubTile("code", stringResource(R.string.conversation_code), Icons.Outlined.Code, Color(0xFF698FFF), action = onCode),
        HubTile("plugins", stringResource(SettingsPage.PLUGINS.title), Icons.Outlined.Extension,
            Color(0xFF32D5B2)) { onPage(SettingsPage.PLUGINS) },
        HubTile("appearance", stringResource(R.string.ui_configure), Icons.Outlined.Tune, Color(0xFFB380FF),
            stringResource(SettingsPage.APPEARANCE.title)) { onPage(SettingsPage.APPEARANCE) },
        HubTile("agents", stringResource(R.string.aether_hub_agents), Icons.Outlined.AutoAwesome,
            Color(0xFFCBE755), stringResource(R.string.chat_agents_title), onAgents),
        HubTile("terminal", stringResource(R.string.ui_terminal), Icons.Outlined.Terminal, Color(0xFF70DBE4), action = onTerminal),
        HubTile("mcp", "MCP", Icons.Outlined.Hub, Color(0xFF82DCAE),
            stringResource(SettingsPage.MCP.title)) { onPage(SettingsPage.MCP) },
        if (routes != null) HubTile("providers", stringResource(R.string.settings_providers_title), Icons.Outlined.Cloud,
            Color(0xFF80A6FF)) { routes.providers() } else null,
    )
    val preferences = remember(context) {
        context.applicationContext.getSharedPreferences("aether_mobile_hub", android.content.Context.MODE_PRIVATE)
    }
    val allowed = tiles.mapTo(mutableSetOf()) { it.key }
    var pinned by remember(preferences) {
        mutableStateOf(preferences.getStringSet("pinned_tools_v1", emptySet()).orEmpty().intersect(allowed))
    }
    var pinnedOnly by rememberSaveable { mutableStateOf(false) }
    val needle = query.trim()
    val matches = tiles.filter {
        (!pinnedOnly || it.key in pinned) &&
            (it.label.contains(needle, ignoreCase = true) || it.searchAlias.contains(needle, ignoreCase = true))
    }.sortedBy { if (it.key in pinned) 0 else 1 }
    val grid = rememberLazyGridState()
    // The NavBackStackEntry saves the query/filter and grid's index and offset.
    // Only user edits should scroll to the start; an effect on initial composition
    // would erase the restored viewport when returning from a tool or Settings.
    fun updateQuery(value: String) {
        if (query.trim() != value.trim()) grid.requestScrollToItem(0)
        query = value
    }
    fun setPinnedOnly(value: Boolean) {
        if (pinnedOnly != value) grid.requestScrollToItem(0)
        pinnedOnly = value
    }
    fun togglePin(key: String) {
        if (key !in allowed) return
        val next = if (key in pinned) pinned - key else pinned + key
        preferences.edit().putStringSet("pinned_tools_v1", next.toSet()).apply()
        pinned = next
        if (next.isEmpty()) setPinnedOnly(false)
    }
    val density = LocalDensity.current
    val fontScale = density.fontScale.coerceAtLeast(1f)
    val keyboard = LocalSoftwareKeyboardController.current
    val focus = LocalFocusManager.current
    val imeVisible = WindowInsets.ime.getBottom(density) > 0
    fun leaveFor(action: () -> Unit) {
        keyboard?.hide()
        focus.clearFocus()
        action()
    }
    val animateChanges = !LocalLiteEffects.current && ValueAnimator.areAnimatorsEnabled()
    BackHandler(enabled = lifecycleState == Lifecycle.State.RESUMED && !imeVisible && routes?.drawerShowing?.invoke() != true) {
        when {
            query.isNotEmpty() -> {
                updateQuery("")
                focus.clearFocus()
            }
            pinnedOnly -> setPinnedOnly(false)
            else -> onDismiss()
        }
    }
    AetherOpaqueScreen {
        Surface(Modifier.fillMaxSize().semantics { paneTitle = hubTitle }, color = Color.Black, contentColor = Color.White) {
            Column(
                Modifier.fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top))
                    .navigationBarsPadding().imePadding(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                BoxWithConstraints(Modifier.weight(1f).widthIn(max = 560.dp).fillMaxWidth()) {
                    // Measured from the portrait reference: 4% gutters, 4% column gap,
                    // about 0.71 height ÷ width. Keep larger text and compact phones usable.
                    val gutter = (maxWidth * .04f).coerceIn(12.dp, 22.dp)
                    val spacing = (maxWidth * .042f).coerceIn(12.dp, 20.dp)
                    val columns = if (maxWidth >= 124.dp * fontScale * 2 + gutter * 2 + spacing) 2 else 1
                    val cardWidth = (maxWidth - gutter * 2 - spacing * (columns - 1)) / columns
                    val cardHeight = (cardWidth * .71f).coerceIn(106.dp, 168.dp).coerceAtLeast(60.dp + 48.dp * fontScale)
                    // Measure the narrower grid cell: integer division may give its peer one more pixel.
                    // Use the same type, inner padding and icon dimensions as the actual card.
                    val labelStyle = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium)
                    val textMeasurer = rememberTextMeasurer(cacheSize = 24)
                    val gridWidthPx = constraints.maxWidth
                    val labelWidthPx = with(density) {
                        ((gridWidthPx - gutter.roundToPx() * 2 - spacing.roundToPx() * (columns - 1)) / columns
                            - HubTileSide.roundToPx() * 2).coerceAtLeast(1)
                    }
                    val labelBounds = Constraints(maxWidth = labelWidthPx)
                    val heights = hubRowHeights(
                        matches.map { textMeasurer.measure(it.label, style = labelStyle, constraints = labelBounds).size.height },
                        columns, with(density) { cardHeight.roundToPx() },
                        with(density) {
                            HubTileTop.roundToPx() + HubTileBottom.roundToPx() + HubTileGap.roundToPx() + HubTileIcon.roundToPx()
                        },
                    )
                    val headerSpace = 69.dp
                    HubAnimatedVisibility(
                        visible = matches.isEmpty(),
                        modifier = Modifier.align(Alignment.Center),
                        enter = if (animateChanges) fadeIn(tween(135)) else androidx.compose.animation.EnterTransition.None,
                        // Hide old "no results" immediately when new content is selectable.
                        exit = ExitTransition.None,
                    ) {
                        Text(stringResource(if (pinnedOnly && pinned.isEmpty()) R.string.aether_hub_no_pins else R.string.settings_search_empty_title),
                            Modifier.padding(start = 18.dp, end = 18.dp, bottom = 60.dp),
                            textAlign = TextAlign.Center, color = Color.LightGray)
                    }
                    if (matches.isNotEmpty()) {
                        LazyVerticalGrid(
                            state = grid,
                            columns = GridCells.Fixed(columns),
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(spacing),
                            horizontalArrangement = Arrangement.spacedBy(spacing),
                            contentPadding = PaddingValues(start = gutter, end = gutter, top = headerSpace, bottom = 78.dp),
                        ) {
                            itemsIndexed(matches, key = { _, tile -> tile.key }, contentType = { _, _ -> "feature" }) { index, tile ->
                                HubTileCard(tile.copy(action = { leaveFor(tile.action) }),
                                    tile.key in pinned, { togglePin(tile.key) }, with(density) { heights[index / columns].toDp() }, labelStyle,
                                    animateChanges = animateChanges,
                                    modifier = if (!animateChanges) Modifier else Modifier.animateItem(
                                        fadeInSpec = tween(140),
                                        placementSpec = spring(dampingRatio = .90f, stiffness = 610f),
                                        // Removed search results should not look actionable.
                                        fadeOutSpec = null,
                                    ))
                            }
                            if (needle.isEmpty()) item(key = "pin-help", span = { GridItemSpan(maxLineSpan) }) {
                                Text(stringResource(if (pinned.isEmpty()) R.string.aether_hub_no_pins else R.string.aether_hub_pin_hint),
                                    Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
                                    textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyMedium,
                                    color = Color(0xFFBDBDBD))
                            }
                        }
                    }
                    // A soft edge masks results scrolling behind fixed controls.
                    Box(Modifier.align(Alignment.TopCenter).fillMaxWidth().height(72.dp)
                        .background(Brush.verticalGradient(
                            0f to Color.Black, .60f to Color.Black, 1f to Color.Transparent,
                        )))
                    Row(Modifier.align(Alignment.TopCenter).fillMaxWidth()
                        .padding(horizontal = (gutter - 2.dp).coerceAtLeast(8.dp), vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        HubRoundButton(Icons.Outlined.Menu, stringResource(R.string.ui_open_navigation)) { leaveFor(onMenu) }
                        if (pinned.isNotEmpty() || pinnedOnly) {
                            val filterFill = if (pinnedOnly) HubAccent.copy(alpha = .16f) else Color.Transparent
                            val filterInk = if (pinnedOnly) HubAccent else Color.LightGray
                            val fill = if (animateChanges) animateColorAsState(filterFill, tween(150), label = "pin filter fill").value else filterFill
                            val ink = if (animateChanges) animateColorAsState(filterInk, tween(125), label = "pin filter ink").value else filterInk
                            IconToggleButton(checked = pinnedOnly, onCheckedChange = ::setPinnedOnly) {
                                Box(Modifier.size(36.dp).background(fill, CircleShape), contentAlignment = Alignment.Center) {
                                    Icon(if (pinnedOnly) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                                        if (pinnedOnly) stringResource(R.string.aether_hub_all_tools)
                                        else stringResource(R.string.aether_hub_pinned_tools, pinned.size),
                                        modifier = Modifier.size(20.dp), tint = ink)
                                }
                            }
                        }
                        HubRoundButton(Icons.Outlined.Settings, stringResource(R.string.settings_page_title)) { leaveFor(onSettings) }
                    }
                    Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(80.dp)
                        .background(Brush.verticalGradient(
                            0f to Color.Transparent, .5f to Color.Black.copy(alpha = .45f), 1f to Color.Black,
                        )))
                    var searching by remember { mutableStateOf(false) }
                    Surface(shape = CircleShape, color = HubTileFill, border = hubRim(searching),
                        modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = gutter + 4.dp, vertical = 7.dp)) {
                        BasicTextField(query, ::updateQuery, singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(color = Color.White),
                            cursorBrush = SolidColor(HubAccent),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
                            modifier = Modifier.onFocusChanged { searching = it.isFocused }.semantics { contentDescription = searchLabel },
                            decorationBox = { field ->
                                Row(Modifier.heightIn(min = 48.dp).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Icon(Icons.Outlined.Search, null, Modifier.size(24.dp), tint = Color.White)
                                    Box(Modifier.weight(1f)) {
                                        if (query.isEmpty()) Text(
                                            searchLabel, Modifier.fillMaxWidth().then(if (searching) Modifier else Modifier.padding(end = 34.dp)),
                                            textAlign = if (searching) TextAlign.Start else TextAlign.Center,
                                            color = Color(0xFFB1B1B1), maxLines = 1,
                                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                        )
                                        field()
                                    }
                                    if (query.isNotEmpty()) IconButton(onClick = { updateQuery("") }) {
                                        Icon(Icons.Outlined.Close, stringResource(R.string.settings_search_clear), tint = Color.White)
                                    }
                                }
                            })
                    }
                }
                if (!imeVisible) {
                    LiquidNavigationDock(
                        isDot = false,
                        onChat = onHome?.let { action -> { leaveFor(action) } },
                        onDot = onDot?.let { action -> { leaveFor(action) } },
                        onMore = null,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HubTileCard(
    tile: HubTile, pinned: Boolean, onPin: () -> Unit, height: Dp, labelStyle: TextStyle,
    animateChanges: Boolean, modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    var focused by remember { mutableStateOf(false) }
    val pressMotion = if (animateChanges) animateFloatAsState(if (pressed) .97f else 1f,
        if (pressed) tween(105) else spring(dampingRatio = .9f, stiffness = 610f), label = "tile press") else null
    val shape = RoundedCornerShape(24.dp)
    val pinDescription = if (pinned) stringResource(R.string.ui_pinned) else null
    Surface(
        modifier.fillMaxWidth().then(if (pressMotion == null) Modifier else Modifier.graphicsLayer {
            scaleX = pressMotion.value
            scaleY = pressMotion.value
        }),
        shape = shape, border = hubRim(focused),
        color = HubTileFill, contentColor = Color.White,
    ) {
        Column(
            Modifier.fillMaxWidth().heightIn(min = height).clip(shape)
                .onFocusChanged { focused = it.isFocused }
                .semantics { pinDescription?.let { stateDescription = it } }
                .combinedClickable(
                    interactionSource = interaction, indication = ripple(), role = Role.Button,
                    onLongClickLabel = stringResource(if (pinned) R.string.aether_hub_unpin else R.string.aether_hub_pin, tile.label),
                    onLongClick = onPin, onClick = tile.action,
                ).padding(start = HubTileSide, end = HubTileSide, top = HubTileTop, bottom = HubTileBottom),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(tile.label, style = labelStyle)
            Spacer(Modifier.height(HubTileGap))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                when (tile.key) {
                    "workspace" -> Box(Modifier.size(HubTileIcon), contentAlignment = Alignment.Center) {
                        Box(Modifier.offset(x = 3.dp, y = (-2).dp).size(18.dp, 21.dp)
                            .graphicsLayer { rotationZ = 17f }.background(Color(0xFFFF993E), RoundedCornerShape(4.dp)))
                        Box(Modifier.offset(x = (-2).dp, y = 2.dp).size(17.dp, 20.dp)
                            .graphicsLayer { rotationZ = -6f }.background(tile.tint, RoundedCornerShape(4.dp)))
                    }
                    "code", "scheduled" -> Box(Modifier.size(25.dp).background(tile.tint, CircleShape), contentAlignment = Alignment.Center) {
                        Icon(tile.icon, null, Modifier.size(18.dp), tint = Color.White)
                    }
                    "plugins" -> Box(Modifier.size(HubTileIcon).background(Color(0xFF175C53), CircleShape),
                        contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.Extension, null, Modifier.size(19.dp), tint = tile.tint)
                    }
                    "appearance" -> Canvas(Modifier.size(HubTileIcon)) {
                        val start = Offset(size.width * .09f, size.height * .34f)
                        val end = Offset(size.width * .91f, start.y)
                        val stroke = 2.4.dp.toPx()
                        drawLine(tile.tint.copy(alpha = .72f), start, end, stroke, cap = StrokeCap.Round)
                        drawLine(tile.tint.copy(alpha = .72f), start.copy(y = size.height * .69f),
                            end.copy(y = size.height * .69f), stroke, cap = StrokeCap.Round)
                        drawCircle(tile.tint, 4.4.dp.toPx(), Offset(size.width * .65f, start.y))
                        drawCircle(tile.tint, 4.4.dp.toPx(), Offset(size.width * .31f, size.height * .69f))
                    }
                    else -> Icon(tile.icon, null, Modifier.size(HubTileIcon), tint = tile.tint)
                }
                // Pin feedback never changes measured content or exposes a fading stale status to TalkBack.
                Box(Modifier.size(16.dp), contentAlignment = Alignment.Center) {
                    if (animateChanges) {
                        HubAnimatedVisibility(
                            visible = pinned,
                            enter = fadeIn(tween(135)) + scaleIn(tween(160), initialScale = .75f),
                            exit = fadeOut(tween(100)) + scaleOut(tween(100), targetScale = .85f),
                        ) { Icon(Icons.Filled.PushPin, null, Modifier.size(16.dp), tint = Color.LightGray) }
                    } else if (pinned) {
                        Icon(Icons.Filled.PushPin, null, Modifier.size(16.dp), tint = Color.LightGray)
                    }
                }
            }
        }
    }
}

// Resolve the standalone overload outside nested Compose layout receivers.
@Composable
private fun HubAnimatedVisibility(
    visible: Boolean,
    enter: EnterTransition,
    exit: ExitTransition,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    AnimatedVisibility(visible = visible, modifier = modifier, enter = enter, exit = exit) {
        content()
    }
}

private fun hubRim(active: Boolean): BorderStroke =
    if (active) BorderStroke(1.5.dp, HubAccent) else HubBorder

@Composable
private fun HubRoundButton(icon: ImageVector, label: String, action: () -> Unit) {
    IconButton(
        onClick = action,
        modifier = Modifier.size(48.dp).clip(CircleShape).background(HubTileFill)
            .border(1.dp, Color(0xFF515151), CircleShape),
    ) {
        if (icon == Icons.Outlined.Menu) {
            Icon(painterResource(R.drawable.ic_reference_menu), label, Modifier.size(21.dp), tint = Color.White)
        } else Icon(icon, label, Modifier.size(22.dp), tint = Color.White)
    }
}
