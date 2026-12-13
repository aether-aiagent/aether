package com.aether.app.ui.chat.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.aether.app.R
import com.aether.app.ui.settings.SettingsPage
import com.aether.app.ui.theme.LocalAetherGlass

private data class HubTile(val label: String, val icon: ImageVector, val tint: Color, val action: () -> Unit)

/** Actual Aether destinations; no simulated services or placeholder cards. */
@Composable
internal fun AetherFeatureHub(
    onDismiss: () -> Unit,
    onHome: () -> Unit,
    onMenu: () -> Unit,
    onSettings: () -> Unit,
    onAgents: () -> Unit,
    onCode: () -> Unit,
    onFiles: () -> Unit,
    onTerminal: () -> Unit,
    onPage: (SettingsPage) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    var query by rememberSaveable { mutableStateOf("") }
    val searchLabel = stringResource(R.string.settings_search_placeholder)
    val tiles = listOf(
        HubTile(stringResource(SettingsPage.WORKSPACE.title), Icons.Outlined.FolderOpen, Color(0xFFFFC56B)) { onPage(SettingsPage.WORKSPACE) },
        HubTile(stringResource(R.string.ui_workspace_files), Icons.Outlined.Folder, Color(0xFF66C7F5), onFiles),
        HubTile(stringResource(R.string.memory_section_code), Icons.Outlined.Code, Color(0xFF8DAAFF), onCode),
        HubTile(stringResource(SettingsPage.PLUGINS.title), Icons.Outlined.Extension, Color(0xFF63D5C1)) { onPage(SettingsPage.PLUGINS) },
        HubTile(stringResource(R.string.chat_agents_title), Icons.Outlined.AutoAwesome, Color(0xFFBBA3FA), onAgents),
        HubTile(stringResource(SettingsPage.MCP.title), Icons.Outlined.Hub, Color(0xFF77C8D9)) { onPage(SettingsPage.MCP) },
        HubTile("Terminal", Icons.Outlined.Terminal, Color(0xFFA8D9A4), onTerminal),
        HubTile(stringResource(SettingsPage.APPEARANCE.title), Icons.Outlined.Tune, Color(0xFFBAA0FA)) { onPage(SettingsPage.APPEARANCE) },
    ).filter { it.label.contains(query.trim(), ignoreCase = true) }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Surface(Modifier.fillMaxSize(), color = LocalAetherGlass.current.surface, contentColor = scheme.onSurface) {
            Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding().padding(horizontal = 16.dp)) {
                Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    HubRoundButton(Icons.Outlined.Menu, stringResource(R.string.ui_open_navigation), onMenu)
                    Spacer(Modifier.weight(1f))
                    HubRoundButton(Icons.Outlined.Settings, stringResource(R.string.settings_page_title), onSettings)
                }
                LazyColumn(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp),
                    contentPadding = PaddingValues(top = 4.dp, bottom = 16.dp)) {
                    items((tiles.size + 1) / 2) { row ->
                        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            for (i in row * 2..row * 2 + 1) {
                                if (i < tiles.size) HubTileCard(tiles[i], Modifier.weight(1f).fillMaxHeight())
                                else Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                    if (tiles.isEmpty()) item {
                        Text(stringResource(R.string.settings_search_empty_title), Modifier.padding(16.dp), color = scheme.onSurfaceVariant)
                    }
                }
                Surface(shape = CircleShape, color = scheme.surfaceContainerHigh, border = BorderStroke(.75.dp, scheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                    BasicTextField(query, { query = it }, singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = scheme.onSurface),
                        cursorBrush = SolidColor(scheme.primary),
                        modifier = Modifier.semantics { contentDescription = searchLabel },
                        decorationBox = { field ->
                            Row(Modifier.heightIn(min = 48.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Icon(Icons.Outlined.Search, null, Modifier.size(24.dp), tint = scheme.onSurfaceVariant)
                                Box(Modifier.weight(1f)) {
                                    if (query.isEmpty()) Text(stringResource(R.string.settings_search_placeholder), color = scheme.onSurfaceVariant)
                                    field()
                                }
                                if (query.isNotEmpty()) IconButton(onClick = { query = "" }) {
                                    Icon(Icons.Outlined.Close, stringResource(R.string.settings_search_clear))
                                }
                            }
                        })
                }
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DockItem(stringResource(R.string.memory_section_chat), Icons.Filled.Home, false, onHome, Modifier.weight(1f))
                    DockItem(stringResource(R.string.memory_section_code), Icons.Outlined.Code, false, onCode, Modifier.weight(1f))
                    DockItem(stringResource(R.string.chat_agents_title), Icons.Outlined.AutoAwesome, false, onAgents, Modifier.weight(1f))
                    DockItem(stringResource(R.string.ui_more_options), Icons.Outlined.Widgets, true, null, Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun HubTileCard(tile: HubTile, modifier: Modifier) {
    val scheme = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) .96f else 1f, spring(dampingRatio = .82f, stiffness = 500f), label = "tile press")
    val shape = RoundedCornerShape(26.dp)
    Surface(modifier.graphicsLayer { scaleX = scale; scaleY = scale },
        shape = shape, color = scheme.surfaceContainerHigh, contentColor = scheme.onSurface,
        border = BorderStroke(.75.dp, scheme.outlineVariant)) {
        Column(Modifier.fillMaxWidth().heightIn(min = 118.dp).clip(shape)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = tile.action)
            .padding(18.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Text(tile.label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(18.dp))
            Icon(tile.icon, null, Modifier.size(28.dp), tint = tile.tint)
        }
    }
}

@Composable
private fun HubRoundButton(icon: ImageVector, label: String, action: () -> Unit) {
    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(.75.dp, MaterialTheme.colorScheme.outlineVariant)) {
        IconButton(onClick = action) { Icon(icon, label, Modifier.size(24.dp)) }
    }
}
