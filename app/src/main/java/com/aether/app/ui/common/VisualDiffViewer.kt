package com.aether.app.ui.common

import com.aether.app.R
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aether.app.core.Diff
import com.aether.app.core.DiffHunk
import com.aether.app.core.DiffLine
import com.aether.app.core.DiffLineType
import com.aether.app.core.ParsedDiff
import com.aether.app.ui.files.DiffStatText
import com.aether.app.ui.theme.AetherMono
import com.aether.app.ui.theme.LocalStatusColors
import com.aether.app.ui.theme.fastEffectsSpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Mobile-native visual diff viewer designed specifically for touchscreen code review:
 * - Fixed dual gutter with old/new line numbers + diff markers (+ / -)
 * - Full-width tinted rows (success green for additions, error red for deletions)
 * - Fluid horizontal scroll for code content without wrapping or layout jitter
 * - Hunk headers with collapsible section support
 * - Copy raw diff button & summary chips
 */
@Composable
fun VisualDiffViewer(
    diffText: String,
    modifier: Modifier = Modifier,
    filePath: String? = null,
    maxHeight: Dp = 380.dp,
    initiallyExpanded: Boolean = true,
    showFileHeader: Boolean = true,
    onOpenFile: ((String) -> Unit)? = null,
) {
    val uiContext = androidx.compose.ui.platform.LocalContext.current
    var expanded by rememberSaveable(initiallyExpanded, filePath) { mutableStateOf(initiallyExpanded) }
    var result by remember(diffText) { mutableStateOf<Pair<ParsedDiff, DiffQuality>?>(null) }
    LaunchedEffect(diffText) {
        result = withContext(Dispatchers.Default) {
            val diff = Diff.parseUnified(diffText)
            diff to checkDiffQuality(diff)
        }
    }
    val parsed = result?.first
    val scheme = MaterialTheme.colorScheme
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current

    val displayPath = filePath ?: parsed?.newPath ?: parsed?.oldPath
    val copyDiff: () -> Unit = {
        clipboard.setText(AnnotatedString(diffText))
        Toast.makeText(context, uiContext.getString(R.string.ui_diff_copied_to_clipboard), Toast.LENGTH_SHORT).show()
    }
    val toggle: @Composable () -> Unit = {
        IconButton(onClick = { expanded = !expanded }, modifier = Modifier.size(48.dp)) {
            Icon(
                if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                contentDescription = uiContext.getString(if (expanded) R.string.ui_collapse else R.string.ui_expand),
            )
        }
    }

    Surface(
        color = scheme.surfaceContainerLowest,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.5f)),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(Modifier.fillMaxWidth()) {
            if (showFileHeader && displayPath != null && parsed != null) {
                DiffHeaderBar(
                    filePath = displayPath,
                    added = parsed.totalAdded.toLong(),
                    removed = parsed.totalRemoved.toLong(),
                    showStats = !parsed.isTruncated,
                    onCopy = copyDiff,
                    toggle = toggle,
                    onOpenFile = onOpenFile?.let { cb -> { cb(displayPath) } },
                )
                HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.4f))
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = copyDiff, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Default.ContentCopy, uiContext.getString(R.string.ui_copy_diff))
                    }
                    toggle()
                }
            }

            if (!expanded) return@Column
            if (parsed == null) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    Text(uiContext.getString(R.string.ui_loading_preview))
                }
            } else if (parsed.hunks.isEmpty()) {
                // Fallback for non-standard diffs or empty patches
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                ) {
                    Text(
                        diffText.ifBlank { uiContext.getString(R.string.ui_empty_diff) },
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = AetherMono,
                        color = scheme.onSurfaceVariant,
                    )
                }
            } else {
                val blocks = remember(parsed) { reviewBlocks(parsed.hunks) }
                val canHideContext = remember(parsed) {
                    parsed.hunks.any { h -> h.lines.any { it.type == DiffLineType.CONTEXT } }
                }
                var focused by remember(diffText) { mutableStateOf(-1) }
                var changesOnly by remember(diffText) { mutableStateOf(false) }
                var showChecks by remember(diffText) { mutableStateOf(false) }
                if (blocks.isNotEmpty()) {
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        FilterChip(
                            selected = showChecks,
                            onClick = { showChecks = !showChecks },
                            label = { Text(uiContext.getString(R.string.diff_quality_title)) },
                        )
                        if (canHideContext) {
                            FilterChip(
                                selected = changesOnly,
                                onClick = { changesOnly = !changesOnly },
                                label = { Text(uiContext.getString(R.string.review_changes_only)) },
                            )
                        }
                        if (blocks.size > 1) {
                            IconButton(
                                onClick = { focused = if (focused == -1) blocks.lastIndex else (focused - 1).coerceAtLeast(0) },
                                enabled = focused != 0,
                                modifier = Modifier.size(48.dp),
                            ) {
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, uiContext.getString(R.string.review_previous))
                            }
                            Text(
                                if (focused < 0) uiContext.getString(R.string.review_block_count, blocks.size)
                                else uiContext.getString(R.string.review_position, focused + 1, blocks.size),
                                style = MaterialTheme.typography.labelMedium,
                            )
                            IconButton(
                                onClick = { focused = (focused + 1).coerceAtMost(blocks.lastIndex) },
                                enabled = focused < blocks.lastIndex,
                                modifier = Modifier.size(48.dp),
                            ) {
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, uiContext.getString(R.string.review_next))
                            }
                            if (focused >= 0) {
                                TextButton(onClick = { focused = -1 }) {
                                    Text(uiContext.getString(R.string.review_all))
                                }
                            }
                        }
                    }
                }
                val quality = result?.second
                if (showChecks && quality != null) {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)) {
                        Text(
                            uiContext.getString(R.string.diff_quality_scope),
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                        )
                        for ((label, hits) in listOf(
                            R.string.diff_quality_conflicts to quality.conflicts,
                            R.string.diff_quality_direction_controls to quality.directionControls,
                            R.string.diff_quality_todos to quality.tasks,
                            R.string.diff_quality_spaces to quality.trailing,
                        )) {
                            val suffix = if (hits.samples.isEmpty()) "" else
                                uiContext.getString(R.string.diff_quality_examples, hits.samples.joinToString())
                            Text(
                                uiContext.getString(label, hits.total) + suffix,
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                    }
                }
                val visible = remember(parsed, focused, changesOnly) {
                    val sections = blocks.getOrNull(focused)?.let { listOf(it) } ?: parsed.hunks
                    if (changesOnly) sections.map(::withoutReviewContext) else sections
                }
                key(diffText, focused, changesOnly) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = maxHeight)
                            .verticalScroll(rememberScrollState()),
                    ) {
                        visible.forEachIndexed { hunkIndex, hunk ->
                            if (hunkIndex > 0) {
                                HorizontalDivider(
                                    color = scheme.outlineVariant.copy(alpha = 0.3f),
                                    modifier = Modifier.padding(vertical = 2.dp),
                                )
                            }
                            LeftToRightContent { DiffHunkSection(hunk = hunk) }
                        }
                    }
                }
                // Visible even when a review filter selects just one change.
                if (parsed.isTruncated) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(scheme.surfaceContainerHigh.copy(alpha = 0.5f))
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Text(
                            uiContext.getString(R.string.ui_diff_truncated_for_display_performance),
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.onSurfaceVariant,
                            fontFamily = AetherMono,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DiffHeaderBar(
    filePath: String,
    added: Long,
    removed: Long,
    showStats: Boolean,
    onCopy: () -> Unit,
    toggle: @Composable () -> Unit,
    onOpenFile: (() -> Unit)? = null,
) {
    val uiContext = androidx.compose.ui.platform.LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val fileName = filePath.substringAfterLast('/')
    val dir = filePath.substringBeforeLast('/', "")

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .background(scheme.surfaceContainerLow)
            .then(if (onOpenFile != null) Modifier.clickable { onOpenFile() } else Modifier)
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        Icon(
            Icons.Outlined.Code,
            contentDescription = null,
            modifier = Modifier.size(15.dp),
            tint = scheme.onSurfaceVariant,
        )
        Spacer(Modifier.width(6.dp))
        Column(Modifier.weight(1f)) {
            Text(
                fileName,
                style = MaterialTheme.typography.labelMedium,
                fontFamily = AetherMono,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (dir.isNotBlank()) {
                Text(
                    dir,
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (showStats) DiffStatText(added, removed)
        IconButton(
            onClick = onCopy,
            modifier = Modifier.size(48.dp),
        ) {
            Icon(
                Icons.Default.ContentCopy,
                contentDescription = uiContext.getString(R.string.ui_copy_diff),
                tint = scheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp),
            )
        }
        toggle()
    }
}

@Composable
private fun DiffHunkSection(hunk: DiffHunk) {
    val uiContext = androidx.compose.ui.platform.LocalContext.current
    val scheme = MaterialTheme.colorScheme
    var expanded by remember { mutableStateOf(true) }

    Column(Modifier.fillMaxWidth()) {
        if (hunk.header.isNotBlank()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(scheme.surfaceContainerHigh.copy(alpha = 0.45f))
                    .clickable { expanded = !expanded }
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Text(
                    hunk.header,
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = AetherMono,
                    color = scheme.primary,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (expanded) uiContext.getString(R.string.ui_collapse_hunk) else uiContext.getString(R.string.ui_expand_hunk),
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
            }
        }

        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(fastEffectsSpec()) + fadeIn(fastEffectsSpec()),
            exit = shrinkVertically(fastEffectsSpec()) + fadeOut(fastEffectsSpec()),
        ) {
            val horizontalScroll = rememberScrollState()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(horizontalScroll),
            ) {
                hunk.lines.forEach { line ->
                    DiffLineRow(line = line)
                }
            }
        }
    }
}

@Composable
private fun DiffLineRow(line: DiffLine) {
    val scheme = MaterialTheme.colorScheme
    val status = LocalStatusColors.current

    val (bg, gutterColor, symbol) = when (line.type) {
        DiffLineType.ADD -> Triple(
            status.success.copy(alpha = 0.13f),
            status.success,
            "+",
        )
        DiffLineType.REMOVE -> Triple(
            scheme.error.copy(alpha = 0.13f),
            scheme.error,
            "−",
        )
        DiffLineType.HEADER -> Triple(
            scheme.surfaceContainerHigh.copy(alpha = 0.35f),
            scheme.primary,
            "~",
        )
        DiffLineType.CONTEXT -> Triple(
            Color.Transparent,
            scheme.onSurfaceVariant.copy(alpha = 0.5f),
            " ",
        )
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .background(bg)
            .padding(vertical = 1.5.dp),
    ) {
        // Gutter: Old Line Number (30dp) + New Line Number (30dp) + Marker (12dp)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .background(scheme.surfaceContainerLow.copy(alpha = 0.6f))
                .padding(horizontal = 4.dp),
        ) {
            Text(
                text = line.oldNum?.toString().orEmpty(),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                fontFamily = AetherMono,
                color = scheme.onSurfaceVariant.copy(alpha = 0.6f),
                textAlign = TextAlign.End,
                modifier = Modifier.width(26.dp),
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = line.newNum?.toString().orEmpty(),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                fontFamily = AetherMono,
                color = scheme.onSurfaceVariant.copy(alpha = 0.6f),
                textAlign = TextAlign.End,
                modifier = Modifier.width(26.dp),
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = symbol,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                fontFamily = AetherMono,
                color = gutterColor,
                textAlign = TextAlign.Center,
                modifier = Modifier.width(12.dp),
            )
        }

        Spacer(Modifier.width(6.dp))

        // Code line text
        Text(
            text = line.text,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 16.sp),
            fontFamily = AetherMono,
            color = when (line.type) {
                DiffLineType.ADD -> status.success
                DiffLineType.REMOVE -> scheme.error
                DiffLineType.HEADER -> scheme.primary
                DiffLineType.CONTEXT -> scheme.onSurface
            },
            softWrap = false,
            modifier = Modifier.padding(end = 12.dp),
        )
    }
}
