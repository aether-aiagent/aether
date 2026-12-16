package com.aether.app.ui.projects

import android.content.Context
import android.content.Intent
import android.os.ParcelFileDescriptor
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.aether.app.R
import com.aether.app.ui.common.OutlinedButton
import kotlinx.coroutines.*

private class LocalMarkdown : ActivityResultContracts.CreateDocument("text/markdown") {
    override fun createIntent(context: Context, input: String): Intent =
        super.createIntent(context, input).putExtra(Intent.EXTRA_LOCAL_ONLY, true)
}

@Composable
internal fun KnowledgeExportPanel(projectId: String, notes: String?, journal: String?, busy: Boolean, setBusy: (Boolean) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var includeNotes by remember(projectId, notes) { mutableStateOf(false) }
    var includeJournal by remember(projectId, journal) { mutableStateOf(false) }
    // Never persist sensitive material in the activity result state. Fail closed on recreation.
    var pending by remember(projectId) { mutableStateOf<String?>(null) }
    var status by remember(projectId, notes, journal, includeNotes, includeJournal) { mutableStateOf<Int?>(null) }
    val chooser = rememberLauncherForActivityResult(remember { LocalMarkdown() }) { uri ->
        val snapshot = pending
        pending = null
        if (snapshot == null) {
            status = R.string.knowledge_failed
        } else if (uri == null) {
            setBusy(false)
        } else {
            scope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        require(uri.scheme == "content")
                        // Never request truncation. Refuse existing content and unknown-size providers.
                        val fd = checkNotNull(context.contentResolver.openFileDescriptor(uri, "rw"))
                        ParcelFileDescriptor.AutoCloseOutputStream(fd).use { output ->
                            check(fd.statSize == 0L)
                            output.write(snapshot.toByteArray(Charsets.UTF_8))
                        }
                    }
                    status = R.string.knowledge_done
                } catch (e: CancellationException) { throw e }
                catch (_: Exception) { status = R.string.knowledge_failed }
                finally { setBusy(false) }
            }
        }
    }
    val noteTitle = context.getString(R.string.ui_project_notes)
    val journalTitle = context.getString(R.string.adr_title)
    val snapshot = remember(notes, journal, includeNotes, includeJournal, noteTitle, journalTitle) {
        knowledgeMarkdown(notes.takeIf { includeNotes }, journal.takeIf { includeJournal }, noteTitle, journalTitle)
    }
    Text(context.getString(R.string.knowledge_export), style = MaterialTheme.typography.titleMedium)
    Text(context.getString(R.string.knowledge_hint), style = MaterialTheme.typography.bodySmall)
    KnowledgeChoice(noteTitle, includeNotes, !busy && !notes.isNullOrBlank()) { includeNotes = it }
    KnowledgeChoice(journalTitle, includeJournal, !busy && !journal.isNullOrBlank()) { includeJournal = it }
    OutlinedButton(onClick = {
        if (snapshot != null && pending == null && !busy) {
            pending = snapshot
            status = null
            setBusy(true)
            try { chooser.launch("aether-knowledge.md") }
            catch (_: Exception) { pending = null; setBusy(false); status = R.string.knowledge_failed }
        }
    }, enabled = !busy && snapshot != null, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
        Text(context.getString(R.string.knowledge_choose))
    }
    status?.let { Text(context.getString(it), color = if (it == R.string.knowledge_failed)
        MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary) }
}

@Composable
private fun KnowledgeChoice(label: String, checked: Boolean, enabled: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(value = checked, enabled = enabled, role = Role.Checkbox, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked, onCheckedChange = null, enabled = enabled, modifier = Modifier.padding(12.dp))
        Text(label)
    }
}
