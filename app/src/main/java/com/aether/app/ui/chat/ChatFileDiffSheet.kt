package com.aether.app.ui.chat

import android.content.Context
import android.content.Intent
import android.os.ParcelFileDescriptor
import android.provider.DocumentsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import com.aether.app.R
import com.aether.app.ui.common.AppLinearProgressIndicator
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import com.aether.app.ui.common.VisualDiffViewer
import com.aether.app.ui.theme.AetherMono
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.aether.app.ui.common.TextButton

private data class FileReviewPreview(val diff: String, val summary: FileReviewSummary?)

private class CreateLocalReviewReport : ActivityResultContracts.CreateDocument("text/plain") {
    override fun createIntent(context: Context, input: String): Intent =
        super.createIntent(context, input).putExtra(Intent.EXTRA_LOCAL_ONLY, true)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ChatFileDiffSheet(
    path: String,
    loadDiff: suspend () -> String,
    onOpenFile: () -> Unit,
    onDismiss: () -> Unit,
) {
    val uiContext = androidx.compose.ui.platform.LocalContext.current
    val reviewHeight = (LocalConfiguration.current.screenHeightDp * 0.45f).dp
    val diff by key(path) {
        produceState<Result<FileReviewPreview>?>(null) {
            value = try {
                val body = loadDiff()
                val summary = withContext(Dispatchers.Default) { summarizeFileReview(path, body) }
                Result.success(FileReviewPreview(body, summary))
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Result.failure(error)
            }
        }
    }
    val scope = rememberCoroutineScope()
    // A pending export is intentionally not persisted across process recreation.
    var pending by remember(path) { mutableStateOf<ByteArray?>(null) }
    var writing by remember(path) { mutableStateOf(false) }
    var status by remember(path) { mutableStateOf<Int?>(null) }
    val chooser = rememberLauncherForActivityResult(remember { CreateLocalReviewReport() }) { uri ->
        val report = pending
        pending = null
        if (uri != null && report != null) {
            writing = true
            scope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        // Restrict exports to standard Android local storage. The
                        // chooser's EXTRA_LOCAL_ONLY alone is advisory to providers.
                        check(uri.authority in setOf(
                            "com.android.providers.downloads.documents",
                            "com.android.externalstorage.documents",
                        ) && DocumentsContract.isDocumentUri(uiContext, uri))
                        val fd = checkNotNull(uiContext.contentResolver.openFileDescriptor(uri, "rw"))
                        ParcelFileDescriptor.AutoCloseOutputStream(fd).use { output ->
                            check(fd.statSize == 0L) // Never truncate or replace an existing document.
                            output.write(report)
                        }
                    }
                    status = R.string.aether_review_export_saved
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    status = R.string.aether_review_export_failed
                } finally {
                    writing = false
                }
            }
        }
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Text(uiContext.getString(R.string.ui_file_changes), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                TextButton(onClick = onOpenFile) { Text(uiContext.getString(R.string.ui_open_file)) }
            }
            Text(path, style = MaterialTheme.typography.bodyMedium, fontFamily = AetherMono)
            Text(
                uiContext.getString(R.string.ui_before_this_turn_current_file),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val result = diff
            when {
                result == null -> AppLinearProgressIndicator(Modifier.fillMaxWidth())
                result.isFailure -> Text(
                    result.exceptionOrNull()?.message ?: uiContext.getString(R.string.ui_could_not_load_the_diff),
                    color = MaterialTheme.colorScheme.error,
                )
                else -> {
                    val review = result.getOrThrow()
                    val summary = review.summary
                    TextButton(enabled = summary != null && pending == null && !writing, onClick = {
                        if (summary != null && pending == null && !writing) {
                            val report = reviewReportText(uiContext, summary).toByteArray(Charsets.UTF_8)
                            if (report.size <= 4096) {
                                pending = report
                                status = null
                                try {
                                    chooser.launch("aether-review.txt")
                                } catch (_: Exception) {
                                    pending = null
                                    status = R.string.aether_review_export_failed
                                }
                            } else status = R.string.aether_review_export_failed
                        }
                    }, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(uiContext.getString(R.string.aether_review_export_save))
                    }
                    Text(uiContext.getString(status ?: if (summary != null) R.string.aether_review_export_hint
                        else R.string.aether_review_export_unavailable),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (status == R.string.aether_review_export_failed) MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.onSurfaceVariant)
                    VisualDiffViewer(
                        diffText = review.diff,
                        filePath = path,
                        maxHeight = reviewHeight,
                        showFileHeader = false,
                    )
                }
            }
        }
    }
}

private fun reviewReportText(context: Context, summary: FileReviewSummary): String = buildString {
    appendLine(context.getString(R.string.aether_review_export_title))
    summary.path?.let { appendLine(context.getString(R.string.aether_review_export_path, it)) }
        ?: appendLine(context.getString(R.string.aether_review_export_path_omitted))
    appendLine(context.getString(R.string.aether_review_export_counts, summary.additions, summary.removals))
    if (summary.elided) appendLine(context.getString(R.string.aether_review_export_elided))
    if (summary.truncated) appendLine(context.getString(R.string.aether_review_export_truncated))
    appendLine(context.getString(R.string.aether_review_export_real_patch))
}
