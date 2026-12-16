package com.aether.app.ui.settings

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.aether.app.AppContainer
import com.aether.app.R
import com.aether.app.plugins.LocalEditRecipe
import com.aether.app.plugins.LocalEditRecipe.Reason
import com.aether.app.ui.common.Button
import com.aether.app.ui.common.OutlinedButton
import com.aether.app.ui.common.SecureDialogEffect
import com.aether.app.ui.common.TextButton
import com.aether.app.workspace.FileFs
import kotlinx.coroutines.*

private object RecipePicker : ActivityResultContracts.OpenDocument() {
    override fun createIntent(context: Context, input: Array<String>): Intent =
        super.createIntent(context, input).putExtra(Intent.EXTRA_LOCAL_ONLY, true)
}

private const val SAMPLE = """{
  "version": 1,
  "path": "src/main.py",
  "find": "old",
  "replace": "new"
}"""

private const val BUSY = "local-recipe-workspace-busy"
private class RecipeBlocked(val label: Int) : Exception()

private fun recipeMessage(error: Exception): Int = when (error) {
    is RecipeBlocked -> error.label
    is LocalEditRecipe.Failure -> when (error.reason) {
        Reason.FORMAT -> R.string.recipe_format
        Reason.PATH -> R.string.recipe_path
        Reason.FILE -> R.string.recipe_file
        Reason.TEXT -> R.string.recipe_text
        Reason.MATCH -> R.string.recipe_match
        Reason.STALE -> R.string.recipe_stale
        Reason.WRITE -> R.string.recipe_write
    }
    else -> if (error is IllegalStateException && error.message == BUSY) R.string.recipe_busy else R.string.recipe_failed
}

/** One-shot local operation. No URI grants, snippets or approval state persist across sessions. */
@Composable
internal fun LocalEditRecipeDialog(
    container: AppContainer,
    target: FileFs,
    overrideWorkspace: Boolean,
    enabled: Boolean,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var raw by remember { mutableStateOf("") }
    var preview by remember { mutableStateOf<LocalEditRecipe.Preview?>(null) }
    var savedPath by remember { mutableStateOf<String?>(null) }
    var reading by remember { mutableStateOf(false) }
    var writing by remember { mutableStateOf(false) }
    var error by remember { mutableIntStateOf(0) }
    val ready = enabled && !reading && !writing

    suspend fun checkSelection() {
        if (overrideWorkspace) return // Isolated manager: never consult or use the global workspace.
        val current = container.workspace.currentOnce()
        if (current !is FileFs || current.displayPath != target.displayPath) {
            throw RecipeBlocked(R.string.recipe_stale)
        }
    }

    fun review(source: () -> String) {
        if (!ready || reading || writing || preview != null || savedPath != null) return
        reading = true
        error = 0
        scope.launch {
            try {
                val input = runInterruptible(Dispatchers.IO) { source() }
                val result = withContext(Dispatchers.IO) {
                    checkSelection()
                    LocalEditRecipe.preview(target, input)
                }
                raw = input
                preview = result
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = recipeMessage(e)
            } finally { reading = false }
        }
    }

    val picker = rememberLauncherForActivityResult(RecipePicker) { uri ->
        if (uri != null && raw.isEmpty()) review {
            require(uri.scheme == ContentResolver.SCHEME_CONTENT)
            checkNotNull(container.appContext.contentResolver.openInputStream(uri)).use {
                readRecipeDocument(it, LocalEditRecipe.MAX_BYTES)
            }
        }
    }

    fun commit(snapshot: LocalEditRecipe.Preview) {
        if (!ready || writing || preview !== snapshot || savedPath != null) return
        writing = true
        error = 0
        scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    container.runManager.withIdleWorkspace(target, BUSY) {
                        checkSelection()
                        if (container.editorDrafts.hasAnyDraft()) throw RecipeBlocked(R.string.recipe_draft)
                        currentCoroutineContext().ensureActive()
                        LocalEditRecipe.apply(target, snapshot)
                        // The file is already on disk: invalidate even if this dialog closes during rotation.
                        container.editorScope.launch {
                            container.editorTabs.invalidateSaved(target.displayPath, setOf(snapshot.path))
                        }
                    }
                }
                savedPath = snapshot.path
                raw = ""
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = recipeMessage(e)
            } finally {
                preview = null // Every retry, including after a conflict, requires fresh review.
                writing = false
            }
        }
    }

    val snapshot = preview
    val saved = savedPath
    AlertDialog(
        onDismissRequest = { if (!writing) onDismiss() },
        title = { Text(stringResource(when {
            saved != null -> R.string.recipe_saved
            snapshot != null -> R.string.recipe_review
            else -> R.string.recipe_title
        })) },
        text = {
            SecureDialogEffect()
            key(snapshot, saved) {
                Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    RecipeText(stringResource(R.string.recipe_folder), target.displayPath)
                    if (error != 0) Text(stringResource(error),
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                    if (reading || writing) LinearProgressIndicator(Modifier.fillMaxWidth())
                    when {
                        saved != null -> RecipeText(stringResource(R.string.recipe_target), saved)
                        snapshot != null -> {
                            RecipeText(stringResource(R.string.recipe_line, snapshot.line), snapshot.path)
                            RecipeText(stringResource(R.string.recipe_before), snapshot.find)
                            RecipeText(stringResource(R.string.recipe_after), snapshot.replace)
                            Text(stringResource(R.string.recipe_effect), style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            // Deliberately separate from Preview; the action follows both unabridged snippets.
                            Button(onClick = { commit(snapshot) }, enabled = ready,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                                Text(stringResource(R.string.recipe_commit))
                            }
                        }
                        else -> {
                            Text(stringResource(R.string.recipe_help), style = MaterialTheme.typography.bodySmall)
                            if (raw.isEmpty()) {
                                OutlinedButton(onClick = {
                                    try { picker.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }
                                    catch (_: Exception) { error = R.string.recipe_failed }
                                }, enabled = ready, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                                    Text(stringResource(R.string.recipe_pick))
                                }
                            }
                            OutlinedTextField(
                                value = raw,
                                onValueChange = { value ->
                                    if (value.length > LocalEditRecipe.MAX_BYTES || value.toByteArray().size > LocalEditRecipe.MAX_BYTES) {
                                        error = R.string.recipe_limit
                                    } else {
                                        raw = value
                                        error = 0
                                    }
                                },
                                label = { Text("JSON") },
                                enabled = ready,
                                modifier = Modifier.fillMaxWidth(),
                                minLines = 4, maxLines = 8,
                                keyboardOptions = KeyboardOptions(autoCorrectEnabled = false),
                                textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                            )
                            TextButton(onClick = { raw = if (raw.isEmpty()) SAMPLE else ""; error = 0 }, enabled = ready) {
                                Text(stringResource(if (raw.isEmpty()) R.string.recipe_example else R.string.recipe_clear))
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            when {
                saved != null -> TextButton(onClick = onDismiss) { Text(stringResource(R.string.pm_close)) }
                snapshot != null -> TextButton(onClick = { preview = null }, enabled = ready) {
                    Text(stringResource(R.string.recipe_edit))
                }
                else -> TextButton(onClick = { val input = raw; review { input } },
                    enabled = ready && raw.isNotBlank() && error != R.string.recipe_limit) {
                    Text(stringResource(R.string.recipe_review))
                }
            }
        },
        dismissButton = {
            if (saved == null) TextButton(onClick = onDismiss, enabled = !writing) {
                Text(stringResource(android.R.string.cancel))
            }
        },
    )
}

@Composable
private fun RecipeText(label: String, raw: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge)
        Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow) {
            Text(remember(raw) { recipeLiteral(raw) }, Modifier.padding(12.dp),
                fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall)
        }
    }
}
