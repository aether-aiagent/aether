package com.aether.app.ui.projects

import com.aether.app.R
import com.aether.app.ui.common.AppLinearProgressIndicator
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aether.app.AppContainer
import com.aether.app.agent.MemoryNotes
import com.aether.app.ui.common.AppHeader
import com.aether.app.workspace.ProjectMemory
import com.aether.app.workspace.DecisionJournal
import com.aether.app.workspace.FileFs
import com.aether.app.workspace.SshFs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.aether.app.ui.common.Button
import com.aether.app.ui.common.OutlinedButton
import com.aether.app.ui.common.TextButton

@Composable
fun ProjectMemoryScreen(container: AppContainer, projectId: String, onBack: () -> Unit) {
    val uiContext = androidx.compose.ui.platform.LocalContext.current
    val projects by container.workspace.projects.collectAsStateWithLifecycle(initialValue = emptyList())
    val project = projects.firstOrNull { it.id == projectId }
    var baseline by rememberSaveable(projectId) { mutableStateOf("") }
    var draft by rememberSaveable(projectId) { mutableStateOf("") }
    var loaded by rememberSaveable(projectId) { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var discardFor by rememberSaveable { mutableStateOf<String?>(null) }
    var saved by remember { mutableStateOf(false) }
    var decision by rememberSaveable(projectId) { mutableStateOf("") }
    var reason by rememberSaveable(projectId) { mutableStateOf("") }
    var journal by remember(projectId) { mutableStateOf<String?>(null) }
    var journalError by remember(projectId) { mutableStateOf(false) }
    val dirty = loaded && draft != baseline
    val scope = rememberCoroutineScope()

    fun load() {
        val captured = project ?: return
        busy = true
        scope.launch {
            try {
                val text = withContext(Dispatchers.IO) { ProjectMemory.read(container.workspace.fsFor(captured)) }
                baseline = text; draft = text; loaded = true; error = null; saved = false
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { error = e.message ?: uiContext.getString(R.string.ui_could_not_read_memory_retry_when_the) }
            finally { busy = false }
        }
    }
    LaunchedEffect(project?.id) { if (project != null && !loaded) load() }
    fun leave() { if (!busy) { if (dirty || decision.isNotBlank() || reason.isNotBlank()) discardFor = "back" else onBack() } }
    BackHandler { leave() }

    val workspace = remember(project) { project?.let { runCatching { container.workspace.fsFor(it) }.getOrNull() } }
    val ssh = workspace as? SshFs
    com.aether.app.ui.settings.SettingsExpressiveTheme {
    Scaffold(topBar = {
        Column {
            AppHeader(uiContext.getString(R.string.ui_memory), subtitle = project?.name, onBack = ::leave)
            com.aether.app.ui.common.SshWorkspaceBar(container, ssh, includeStatusBarPadding = false)
        }
    }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).imePadding().verticalScroll(rememberScrollState())
            .padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(uiContext.getString(R.string.ui_notes_shared_by_chats_in_this_project), style = MaterialTheme.typography.bodyMedium)
            if (project == null) Text(uiContext.getString(R.string.ui_this_project_is_no_longer_available))
            else {
                ProjectPreflightCard(workspace)
                ProjectNotebookPanel(project.id)
                if (busy) AppLinearProgressIndicator(Modifier.fillMaxWidth())
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }
                if (loaded) {
                    OutlinedTextField(draft, onValueChange = { draft = it; saved = false },
                        label = { Text(uiContext.getString(R.string.ui_project_notes)) }, enabled = !busy, minLines = 5, maxLines = 12,
                        modifier = Modifier.fillMaxWidth(),
                        supportingText = { Text("${draft.length} / ${MemoryNotes.MAX_CHARS}") },
                        isError = draft.length > MemoryNotes.MAX_CHARS)
                    if (saved) Text(uiContext.getString(R.string.ui_saved), color = MaterialTheme.colorScheme.primary)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = {
                            val captured = project
                            val expected = baseline
                            val content = draft
                            busy = true
                            scope.launch {
                                try {
                                    withContext(Dispatchers.IO) {
                                        val fs = container.workspace.fsFor(captured)
                                        container.runManager.withIdleWorkspace(fs,
                                            busyMessage = uiContext.getString(R.string.ui_a_task_is_working_in_this_project)) {
                                            ProjectMemory.save(fs, expected, content)
                                        }
                                    }
                                    baseline = content; error = null; saved = true
                                } catch (e: CancellationException) { throw e }
                                catch (e: Exception) { error = e.message ?: uiContext.getString(R.string.ui_could_not_save_memory_your_draft_is) }
                                finally { busy = false }
                            }
                        }, enabled = dirty && !busy && draft.length <= MemoryNotes.MAX_CHARS,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text(uiContext.getString(R.string.settings_action_save)) }
                        OutlinedButton(onClick = { draft = ""; saved = false }, enabled = !busy && draft.isNotEmpty(),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text(uiContext.getString(R.string.ui_clear)) }
                    }
                }
                TextButton(onClick = { if (dirty) discardFor = "reload" else load() }, enabled = !busy,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(if (loaded) uiContext.getString(R.string.ui_reload_latest_notes) else uiContext.getString(R.string.ui_retry)) }
                HorizontalDivider()
                Text(uiContext.getString(R.string.adr_title), style = MaterialTheme.typography.titleMedium)
                if (workspace is FileFs) {
                    Text(uiContext.getString(R.string.adr_info), style = MaterialTheme.typography.bodySmall)
                    OutlinedButton(onClick = {
                        val captured = project
                        busy = true
                        scope.launch {
                            try {
                                journal = withContext(Dispatchers.IO) {
                                    val fs = container.workspace.fsFor(captured)
                                    DecisionJournal.read(fs)
                                }
                                journalError = false
                            } catch (e: CancellationException) { throw e }
                            catch (_: Exception) { journalError = true }
                            finally { busy = false }
                            }
                        }, enabled = !busy, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                            Text(uiContext.getString(if (journal == null) R.string.adr_open else R.string.adr_refresh))
                        }
                        if (journalError) Text(uiContext.getString(R.string.adr_error), color = MaterialTheme.colorScheme.error)
                        journal?.let { expected ->
                            OutlinedTextField(decision, { if (it.length <= 160) decision = it },
                                label = { Text(uiContext.getString(R.string.adr_decision)) }, singleLine = true,
                                enabled = !busy, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(reason, { if (it.length <= 2000) reason = it },
                                label = { Text(uiContext.getString(R.string.adr_reason)) }, maxLines = 6,
                                enabled = !busy, modifier = Modifier.fillMaxWidth())
                            Button(onClick = {
                                val captured = project
                                val title = decision
                                val why = reason
                                busy = true
                                scope.launch {
                                    try {
                                        val updated = withContext(Dispatchers.IO) {
                                            val fs = container.workspace.fsFor(captured)
                                            val next = DecisionJournal.append(expected, title, why)
                                            container.runManager.withIdleWorkspace(fs,
                                                busyMessage = uiContext.getString(R.string.ui_a_task_is_working_in_this_project)) {
                                                DecisionJournal.save(fs, expected, next)
                                            }
                                            next
                                        }
                                        journal = updated; decision = ""; reason = ""; journalError = false
                                    } catch (e: CancellationException) { throw e }
                                    catch (_: Exception) { journalError = true }
                                    finally { busy = false }
                                }
                            }, enabled = !busy && decision.isNotBlank() && reason.isNotBlank(),
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                                Text(uiContext.getString(R.string.adr_add))
                            }
                            if (expected.isNotEmpty()) androidx.compose.foundation.text.selection.SelectionContainer {
                                Text(expected, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                } else {
                    Text(uiContext.getString(R.string.adr_unsupported), style = MaterialTheme.typography.bodySmall)
                }
                HorizontalDivider()
                KnowledgeExportPanel(projectId, baseline.takeIf { loaded && error == null },
                    journal.takeIf { workspace is FileFs && !journalError }, busy) { busy = it }
            }
        }
    }
    }
    if (discardFor != null) AlertDialog(onDismissRequest = { discardFor = null },
        title = { Text(uiContext.getString(R.string.ui_discard_your_changes)) }, text = { Text(uiContext.getString(R.string.ui_your_unsaved_notes_will_be_lost)) },
        confirmButton = { TextButton(onClick = {
            val action = discardFor; discardFor = null
            if (action == "back") onBack() else load()
        }) { Text(uiContext.getString(R.string.settings_action_discard)) } },
        dismissButton = { TextButton(onClick = { discardFor = null }) { Text(uiContext.getString(R.string.settings_root_browser_keep_editing)) } })
}
