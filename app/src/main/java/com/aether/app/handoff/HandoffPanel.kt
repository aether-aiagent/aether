package com.aether.app.handoff

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.aether.app.R
import com.aether.app.ui.common.SecureDialogEffect
import kotlinx.coroutines.*

@Composable
internal fun HandoffPanel(enabled: Boolean) {
    val resolver = LocalContext.current.contentResolver
    val scope = rememberCoroutineScope()
    var open by remember { mutableStateOf(false) }
    var project by remember { mutableStateOf("") }
    var task by remember { mutableStateOf("") }
    var preview by remember { mutableStateOf<TaskHandoff?>(null) }
    var pending by remember { mutableStateOf<TaskHandoff?>(null) }
    var busy by remember { mutableStateOf(false) }
    var notice by remember { mutableIntStateOf(0) }

    fun io(block: suspend () -> Unit) {
        busy = true
        notice = 0
        scope.launch {
            try { block() }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { notice = R.string.handoff_error }
            finally { busy = false }
        }
    }
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        val snapshot = pending
        pending = null
        if (snapshot != null && uri != null && open) io {
            withContext(Dispatchers.IO) {
                require(uri.scheme == "content")
                checkNotNull(resolver.openOutputStream(uri, "wt")).use { it.write(snapshot.encode().toByteArray()) }
            }
            notice = R.string.handoff_saved
        }
    }
    val load = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null && open) io {
            preview = withContext(Dispatchers.IO) {
                require(uri.scheme == "content")
                checkNotNull(resolver.openInputStream(uri)).use { TaskHandoff.read(it) }
            }
        }
    }
    fun close() {
        if (busy) return
        open = false
        project = ""
        task = ""
        preview = null
        pending = null
        notice = 0
    }

    OutlinedButton(onClick = { open = true }, enabled = enabled) { Text(stringResource(R.string.handoff_title)) }
    if (!open) return
    AlertDialog(
        onDismissRequest = { close() },
        title = { Text(stringResource(if (preview == null) R.string.handoff_title else R.string.handoff_preview)) },
        text = {
            SecureDialogEffect()
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.handoff_note), style = MaterialTheme.typography.bodySmall)
                val incoming = preview
                if (incoming == null) {
                    OutlinedTextField(project, { if (it.length <= 100) { project = it; notice = 0 } },
                        enabled = !busy, singleLine = true, label = { Text(stringResource(R.string.handoff_project)) })
                    OutlinedTextField(task, { if (it.length <= TaskHandoff.TASK_LIMIT) { task = it; notice = 0 } },
                        enabled = !busy, minLines = 3, maxLines = 8, label = { Text(stringResource(R.string.handoff_task)) })
                    val progressHeadings = listOf(
                        stringResource(R.string.bench_handoff_goal),
                        stringResource(R.string.bench_handoff_done),
                        stringResource(R.string.bench_handoff_evidence),
                        stringResource(R.string.bench_handoff_next),
                    )
                    val bugHeadings = listOf(
                        stringResource(R.string.bench_handoff_symptom),
                        stringResource(R.string.bench_handoff_expected),
                        stringResource(R.string.bench_handoff_checked),
                        stringResource(R.string.bench_handoff_next),
                    )
                    Text(stringResource(R.string.bench_handoff_templates), style = MaterialTheme.typography.labelLarge)
                    Text(stringResource(R.string.bench_handoff_count, task.length, TaskHandoff.TASK_LIMIT),
                        style = MaterialTheme.typography.labelSmall)
                    val progressDraft = appendHandoffTemplate(task, progressHeadings)
                    val bugDraft = appendHandoffTemplate(task, bugHeadings)
                    OutlinedButton(enabled = !busy && progressDraft != null, onClick = {
                        progressDraft?.let { task = it; notice = 0 }
                    }) { Text(stringResource(R.string.bench_handoff_progress)) }
                    OutlinedButton(enabled = !busy && bugDraft != null, onClick = {
                        bugDraft?.let { task = it; notice = 0 }
                    }) { Text(stringResource(R.string.bench_handoff_bug)) }
                    OutlinedButton(onClick = { load.launch(arrayOf("text/plain")) }, enabled = !busy) {
                        Text(stringResource(R.string.settings_action_import))
                    }
                } else {
                    Text(incoming.project, style = MaterialTheme.typography.titleMedium)
                    Text(incoming.task)
                }
                if (busy) LinearProgressIndicator()
                if (notice != 0) Text(stringResource(notice))
            }
        },
        confirmButton = {
            TextButton(enabled = !busy, onClick = {
                val incoming = preview
                if (incoming != null) {
                    project = incoming.project
                    task = incoming.task
                    preview = null
                } else {
                    pending = runCatching { TaskHandoff(project, task) }.getOrNull()
                    if (pending == null) notice = R.string.handoff_error
                    else save.launch("aether-handoff.txt")
                }
            }) { Text(stringResource(if (preview == null) R.string.settings_action_export else R.string.handoff_apply)) }
        },
        dismissButton = {
            TextButton(enabled = !busy, onClick = { if (preview == null) close() else preview = null }) {
                Text(stringResource(android.R.string.cancel))
            }
        }
    )
}
