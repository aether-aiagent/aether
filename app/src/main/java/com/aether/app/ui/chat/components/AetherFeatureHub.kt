package com.aether.app.ui.chat.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.aether.app.R
import com.aether.app.ui.settings.SettingsPage

private data class HubTile(val label: String, val icon: ImageVector, val action: () -> Unit)

@Composable
internal fun AetherFeatureHub(
    onDismiss: () -> Unit,
    onHome: () -> Unit,
    onMenu: () -> Unit,
    onSettings: () -> Unit,
    onAgents: () -> Unit,
    onDot: () -> Unit,
    onCode: () -> Unit,
    onFiles: () -> Unit,
    onTerminal: () -> Unit,
    onPage: (SettingsPage) -> Unit,
    onWorkflows: (() -> Unit)? = null,
    onStudioPage: ((String) -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    var query by rememberSaveable { mutableStateOf("") }
    val tiles = buildList {
        onWorkflows?.let { add(HubTile(stringResource(R.string.studio_workflows), Icons.Outlined.Code, it)) }
        onStudioPage?.let { open ->
            add(HubTile(stringResource(R.string.ui_projects), Icons.Outlined.FolderOpen) { open("projects") })
            add(HubTile(stringResource(R.string.studio_tasks), Icons.Outlined.Notifications) { open("tasks") })
            add(HubTile(stringResource(R.string.ui_build_test), Icons.Outlined.Build) { open("build") })
            add(HubTile(stringResource(R.string.studio_project_changes), Icons.Outlined.Code) { open("changes") })
        }
        addAll(listOf(
        HubTile("Aether Agent", Icons.Outlined.AutoAwesome, onDot),
        HubTile(stringResource(R.string.memory_section_code), Icons.Outlined.Code, onCode),
        HubTile(stringResource(SettingsPage.WORKSPACE.title), Icons.Outlined.FolderOpen) { onPage(SettingsPage.WORKSPACE) },
        HubTile(stringResource(R.string.ui_workspace_files), Icons.Outlined.Folder, onFiles),
        HubTile(stringResource(SettingsPage.PLUGINS.title), Icons.Outlined.Extension) { onPage(SettingsPage.PLUGINS) },
        HubTile(stringResource(R.string.chat_agents_title), Icons.Outlined.AutoAwesome, onAgents),
        HubTile(stringResource(SettingsPage.MCP.title), Icons.Outlined.Hub) { onPage(SettingsPage.MCP) },
        HubTile("Terminal", Icons.Outlined.Terminal, onTerminal),
        HubTile(stringResource(SettingsPage.LIVE_MODE.title), Icons.Outlined.Mic) { onPage(SettingsPage.LIVE_MODE) },
        HubTile(stringResource(SettingsPage.VOICE.title), Icons.Outlined.RecordVoiceOver) { onPage(SettingsPage.VOICE) },
        HubTile(stringResource(SettingsPage.STORAGE.title), Icons.Outlined.Storage) { onPage(SettingsPage.STORAGE) },
        HubTile(stringResource(SettingsPage.BACKGROUND.title), Icons.Outlined.Notifications) { onPage(SettingsPage.BACKGROUND) },
        HubTile(stringResource(SettingsPage.MODELS.title), Icons.Outlined.Tune) { onPage(SettingsPage.MODELS) },
        HubTile(stringResource(SettingsPage.PRIVACY.title), Icons.Outlined.Lock) { onPage(SettingsPage.PRIVACY) },
        HubTile(stringResource(SettingsPage.APPEARANCE.title), Icons.Outlined.Palette) { onPage(SettingsPage.APPEARANCE) },
        HubTile(stringResource(SettingsPage.GITHUB.title), Icons.Outlined.Code) { onPage(SettingsPage.GITHUB) },
        HubTile(stringResource(SettingsPage.SKILLS.title), Icons.Outlined.AutoAwesome) { onPage(SettingsPage.SKILLS) },
        HubTile(stringResource(SettingsPage.ENVIRONMENT.title), Icons.Outlined.Terminal) { onPage(SettingsPage.ENVIRONMENT) },
        ))
    }.filter { it.label.contains(query.trim(), ignoreCase = true) }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Surface(Modifier.fillMaxSize(), color = scheme.surface, contentColor = scheme.onSurface) {
            Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding().padding(horizontal = 16.dp)) {
                Row(Modifier.fillMaxWidth().heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onMenu) { Icon(Icons.Outlined.Menu, stringResource(R.string.ui_open_navigation)) }
                    Text("Aether", modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                    IconButton(onClick = onSettings) { Icon(Icons.Outlined.Settings, stringResource(R.string.settings_page_title)) }
                }
                OutlinedTextField(query, { query = it }, modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                    singleLine = true, shape = RoundedCornerShape(24.dp),
                    placeholder = { Text(stringResource(R.string.settings_search_placeholder)) },
                    leadingIcon = { Icon(Icons.Outlined.Search, null) },
                    trailingIcon = { if (query.isNotEmpty()) IconButton(onClick = { query = "" }) {
                        Icon(Icons.Outlined.Close, stringResource(R.string.settings_search_clear))
                    } })
                LazyColumn(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 12.dp)) {
                    items((tiles.size + 1) / 2) { row ->
                        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            for (i in row * 2..row * 2 + 1) {
                                if (i < tiles.size) {
                                    val tile = tiles[i]
                                    Surface(onClick = tile.action, modifier = Modifier.weight(1f).fillMaxHeight(),
                                        shape = RoundedCornerShape(18.dp), color = scheme.surfaceContainerLow,
                                        border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = .45f))) {
                                        Column(Modifier.fillMaxWidth().heightIn(min = 98.dp).padding(14.dp),
                                            verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                            Icon(tile.icon, null, Modifier.size(23.dp), tint = scheme.onSurfaceVariant)
                                            Text(tile.label, style = MaterialTheme.typography.titleSmall,
                                                maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                } else Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                    if (tiles.isEmpty()) item {
                        Text(stringResource(R.string.settings_search_empty_title), Modifier.padding(16.dp), color = scheme.onSurfaceVariant)
                    }
                }
                Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    DockItem(stringResource(R.string.memory_section_chat), Icons.Filled.Home, false, onHome, Modifier.weight(1f))
                    DotDockItem(false, onDot, Modifier.weight(1f))
                    DockItem(stringResource(R.string.ui_more_options), Icons.Outlined.Widgets, true, null, Modifier.weight(1f))
                }
            }
        }
    }
}
