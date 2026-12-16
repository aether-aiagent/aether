package com.aether.app.ui.projects

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aether.app.R
import com.aether.app.ui.chat.CopyIconButton
import com.aether.app.ui.common.OutlinedButton
import com.aether.app.ui.common.TextButton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun ProjectNotebookPanel(projectId: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var notes by remember(projectId) { mutableStateOf<List<NotebookNote>?>(null) }
    var editing by remember(projectId) { mutableStateOf<NotebookNote?>(null) }
    var confirmDelete by remember(projectId) { mutableStateOf(false) }
    var busy by remember(projectId) { mutableStateOf(false) }
    var failed by remember(projectId) { mutableStateOf(false) }

    fun refresh() {
        busy = true
        failed = false
        scope.launch {
            try { notes = withContext(Dispatchers.IO) { ProjectNotebook.list(context, projectId) } }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { failed = true }
            finally { busy = false }
        }
    }

    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(stringResource(R.string.project_notebook_title), style = MaterialTheme.typography.titleMedium)
        Text(stringResource(R.string.project_notebook_notice), style = MaterialTheme.typography.bodySmall)
        OutlinedButton(onClick = ::refresh, enabled = !busy, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text(stringResource(if (notes == null) R.string.project_notebook_open else R.string.project_notebook_refresh))
        }
        if (failed) Text(stringResource(R.string.project_notebook_error), color = MaterialTheme.colorScheme.error)
        if (notes?.isEmpty() == true) Text(stringResource(R.string.project_notebook_empty))
        notes.orEmpty().forEach { note ->
            TextButton(onClick = { editing = note }, enabled = !busy, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text(note.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }

    editing?.let { note ->
        if (!confirmDelete) AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text(note.title) },
            text = {
                Column(Modifier.heightIn(max = 340.dp).verticalScroll(rememberScrollState())) {
                    SelectionContainer { Text(note.body) }
                }
            },
            confirmButton = { CopyIconButton(note.body) },
            dismissButton = { TextButton(onClick = { confirmDelete = true }) { Text(stringResource(R.string.project_notebook_remove)) } },
        ) else AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.project_notebook_remove)) },
            text = { Text(stringResource(R.string.project_notebook_remove_notice)) },
            confirmButton = { TextButton(onClick = {
                confirmDelete = false
                editing = null
                busy = true
                failed = false
                scope.launch {
                    try {
                        notes = withContext(Dispatchers.IO) {
                            ProjectNotebook.delete(context, projectId, note.source)
                            ProjectNotebook.list(context, projectId)
                        }
                    } catch (e: CancellationException) { throw e }
                    catch (_: Exception) { failed = true }
                    finally { busy = false }
                }
            }) { Text(stringResource(R.string.project_notebook_remove)) } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(android.R.string.cancel)) } },
        )
    }
}
