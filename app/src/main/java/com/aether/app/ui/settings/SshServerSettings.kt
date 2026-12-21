package com.aether.app.ui.settings

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.aether.app.AppContainer
import com.aether.app.R
import com.aether.app.data.ConversationConfig
import com.aether.app.data.db.ProjectEntity
import com.aether.app.ui.common.SshWorkspaceDialog
import com.aether.app.workspace.SshFs
import com.aether.app.workspace.WorkspaceManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
internal fun SshServerSettings(
    container: AppContainer,
    projects: List<ProjectEntity>,
    onPermissions: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val servers = remember(container, projects) {
        projects.filter { it.kind == WorkspaceManager.KIND_SSH }.mapNotNull { project ->
            (runCatching { container.workspace.fsFor(project) }.getOrNull() as? SshFs)?.let { project to it }
        }
    }
    var adding by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<SshFs?>(null) }
    var changingScope by remember { mutableStateOf<SshFs?>(null) }
    var opening by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val fallbackError = stringResource(R.string.ui_could_not_create_chat)

    Button(onClick = { adding = true }, enabled = !opening, modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.ssh_settings_add))
    }

    servers.forEach { (project, fs) ->
        key(project.id) {
            SettingsPanel(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(project.name, style = MaterialTheme.typography.titleMedium)
                    Text(fs.root, style = MaterialTheme.typography.bodyMedium)
                    Button(enabled = !opening, onClick = {
                        opening = true
                        error = null
                        scope.launch {
                            try {
                                val id = container.sessions.createSession(project.name, project.id, ConversationConfig(kind = com.aether.app.data.ConversationKind.CODE))
                                container.chatModels.initialize(id)
                                container.pendingSessionId.emit(id)
                            } catch (e: CancellationException) { throw e }
                            catch (e: Exception) { error = e.message ?: fallbackError }
                            finally { opening = false }
                        }
                    }) { Text(stringResource(R.string.ssh_settings_open_code)) }
                    TextButton(enabled = !opening, onClick = { changingScope = fs }) {
                        Text(stringResource(R.string.ssh_scope_title))
                    }
                    TextButton(enabled = !opening, onClick = { editing = fs }) {
                        Text(stringResource(R.string.ui_connection_settings))
                    }
                }
            }
        }
    }
    if (opening) com.aether.app.ui.common.AppLinearProgressIndicator(Modifier.fillMaxWidth())
    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    SettingsPanel(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(R.string.ssh_actions_title), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.ssh_actions_description), style = MaterialTheme.typography.bodyMedium)
            TextButton(onClick = onPermissions, enabled = !opening) {
                Text(stringResource(R.string.ssh_actions_open))
            }
        }
    }

    if (adding) SshWorkspaceDialog(container, activateWorkspace = false, remoteByDefault = true, onDismiss = { adding = false })
    editing?.let { fs -> SshWorkspaceDialog(container, existing = fs, onDismiss = { editing = null }) }
    changingScope?.let { fs ->
        SshWorkspaceDialog(container, existing = fs, activateWorkspace = false, selectScopeOnly = true,
            onDismiss = { changingScope = null })
    }
}
