package com.aether.app.ui.projects

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.aether.app.R
import com.aether.app.ui.common.OutlinedButton
import com.aether.app.workspace.FileFs
import com.aether.app.workspace.WorkspaceFs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun ProjectPreflightCard(workspace: WorkspaceFs?) {
    val fs = workspace as? FileFs
    val colors = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    var loading by remember(fs) { mutableStateOf(false) }
    var failed by remember(fs) { mutableStateOf(false) }
    var report by remember(fs) { mutableStateOf<ProjectPreflight?>(null) }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = colors.surfaceContainer,
        border = BorderStroke(1.dp, colors.outlineVariant),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.aether_preflight_title), style = MaterialTheme.typography.titleMedium)
            Text(
                stringResource(if (fs == null) R.string.aether_preflight_local_only else R.string.aether_preflight_scope),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
            if (fs != null) OutlinedButton(
                enabled = !loading,
                onClick = {
                    loading = true
                    failed = false
                    report = null
                    scope.launch {
                        try {
                            report = withContext(Dispatchers.IO) { readLocalProjectPreflight(fs.shellRoot.toPath()) }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            failed = true
                        } finally {
                            loading = false
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
                Text(stringResource(if (loading) R.string.aether_preflight_loading else R.string.aether_preflight_scan))
            }
            if (failed) Text(stringResource(R.string.aether_preflight_error), color = colors.error)
            report?.let {
                PreflightCount(stringResource(R.string.aether_preflight_manifests, it.manifests.size), it.manifests)
                PreflightCount(stringResource(R.string.aether_preflight_tests, it.testFolders.size), it.testFolders)
                PreflightCount(stringResource(R.string.aether_preflight_instructions, it.instructions.size), it.instructions)
            }
        }
    }
}

@Composable
private fun PreflightCount(label: String, paths: List<String>) {
    Text(label, style = MaterialTheme.typography.labelLarge)
    if (paths.isNotEmpty()) Text(paths.joinToString(" · "), style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant)
}
