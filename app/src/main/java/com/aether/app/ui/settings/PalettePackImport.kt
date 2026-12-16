package com.aether.app.ui.settings

import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.aether.app.R
import com.aether.app.data.CustomThemePalette
import com.aether.app.data.PalettePack
import com.aether.app.data.themeHex
import com.aether.app.ui.common.OutlinedButton
import com.aether.app.ui.common.TextButton
import com.aether.app.ui.theme.amoledSurfaces
import com.aether.app.ui.theme.colorScheme
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext

private object LocalPaletteDocument : ActivityResultContracts.OpenDocument() {
    override fun createIntent(context: Context, input: Array<String>): Intent =
        super.createIntent(context, input).putExtra(Intent.EXTRA_LOCAL_ONLY, true)
}

private data class PalettePreview(val palette: CustomThemePalette, val modes: List<Pair<Int, ColorScheme>>)

private fun PalettePack.preview(): PalettePreview {
    val palette = CustomThemePalette(PalettePack.ID_PREFIX + UUID.randomUUID(), name, primary, secondary, tertiary)
    val dark = palette.colorScheme(true)
    return PalettePreview(palette, listOf(
        R.string.settings_theme_dark to dark,
        R.string.settings_theme_light to palette.colorScheme(false),
        R.string.settings_theme_amoled to dark.amoledSurfaces(),
    ))
}

// Check rendered colors, not the input seeds. Include text, buttons and selected rows.
private fun ColorScheme.readablePack(): Boolean {
    fun check(a: Color, b: Color) =
        a.alpha == 1f && b.alpha == 1f && PalettePack.readable(a.luminance(), b.luminance())
    return check(onSurface, surface) && check(onSurfaceVariant, surfaceContainer) &&
        check(primary, surface) && check(onPrimary, primary) && check(onSecondary, secondary) &&
        check(onTertiary, tertiary) && check(onPrimaryContainer, primaryContainer) &&
        check(onSecondaryContainer, secondaryContainer) && check(onTertiaryContainer, tertiaryContainer)
}

@Composable
internal fun PalettePackImport(
    palettes: List<CustomThemePalette>,
    onImport: suspend (CustomThemePalette) -> Unit,
) {
    val resolver = LocalContext.current.contentResolver
    val scope = rememberCoroutineScope()
    var preview by remember { mutableStateOf<PalettePreview?>(null) }
    var busy by remember { mutableStateOf(false) }
    var failure by remember { mutableStateOf<Int?>(null) }
    val picker = rememberLauncherForActivityResult(LocalPaletteDocument) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        busy = true
        scope.launch {
            try {
                val pack = runInterruptible(Dispatchers.IO) {
                    require(uri.scheme == "content" && !uri.authority.isNullOrBlank())
                    requireNotNull(resolver.openInputStream(uri)).use { PalettePack.read(it) }
                }
                val draft = withContext(Dispatchers.Default) { pack.preview() }
                if (draft.modes.all { it.second.readablePack() }) preview = draft
                else failure = R.string.theme_pack_contrast
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                failure = R.string.theme_pack_invalid
            } finally {
                busy = false
            }
        }
    }

    OutlinedButton(
        modifier = Modifier.heightIn(min = 48.dp),
        enabled = !busy && palettes.size < 24 && preview == null,
        onClick = {
            try {
                picker.launch(arrayOf("application/json", "text/plain", "application/octet-stream"))
            } catch (_: android.content.ActivityNotFoundException) {
                failure = R.string.theme_pack_picker_error
            }
        },
    ) {
        Icon(Icons.Rounded.Palette, null, Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(stringResource(if (busy) R.string.theme_pack_busy else R.string.theme_pack_import))
    }

    preview?.let { draft ->
        val blocked = when {
            palettes.size >= 24 -> R.string.theme_custom_limit
            palettes.any { it.name.equals(draft.palette.name, ignoreCase = true) } -> R.string.theme_pack_duplicate
            else -> null
        }
        AlertDialog(
            onDismissRequest = { if (!busy) preview = null },
            title = { Text(stringResource(R.string.theme_custom_preview)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(draft.palette.name, style = MaterialTheme.typography.titleMedium)
                    draft.modes.forEach { (label, scheme) -> PaletteSample(stringResource(label), scheme) }
                    Text(stringResource(blocked ?: R.string.theme_pack_effect),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (blocked == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error)
                }
            },
            confirmButton = {
                TextButton(enabled = !busy && blocked == null, onClick = {
                    if (busy || blocked != null) return@TextButton
                    busy = true
                    scope.launch {
                        try {
                            // Persist exactly the validated snapshot, never re-read the source on confirmation.
                            onImport(draft.palette)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            failure = R.string.theme_pack_save_error
                        } finally {
                            busy = false
                            preview = null
                        }
                    }
                }) { Text(stringResource(R.string.theme_custom_save)) }
            },
            dismissButton = {
                TextButton(enabled = !busy, onClick = { preview = null }) { Text(stringResource(R.string.settings_action_cancel)) }
            },
        )
    }

    failure?.let { reason ->
        AlertDialog(
            onDismissRequest = { failure = null },
            title = { Text(stringResource(R.string.theme_pack_failed)) },
            text = { Text(stringResource(reason)) },
            confirmButton = {
                TextButton(onClick = { failure = null }) { Text(stringResource(R.string.settings_action_close)) }
            },
        )
    }
}

@Composable
private fun PaletteSample(label: String, scheme: ColorScheme) {
    Surface(shape = RoundedCornerShape(16.dp), color = scheme.surface, contentColor = scheme.onSurface,
        border = BorderStroke(1.dp, scheme.outlineVariant)) {
        Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.labelLarge)
                Text(themeHex(scheme.primary.toArgb().toLong()), color = scheme.primary,
                    fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall)
            }
            listOf(scheme.primary, scheme.secondary, scheme.tertiary).forEach { color ->
                Box(Modifier.size(20.dp).background(color, CircleShape))
            }
        }
    }
}
