package com.aether.app.ui.common

import com.aether.app.core.DiffHunk
import com.aether.app.core.DiffLine
import com.aether.app.core.DiffLineType

private val DiffLine.isEdit: Boolean
    get() = type == DiffLineType.ADD || type == DiffLineType.REMOVE

/** One edit block is a contiguous run of +/- lines, including a replacement pair.
 * Aether's own patches can have several edits under one unnamed hunk.
 * Keep at most two neighbouring context lines; never invent line numbers.
 */
internal fun reviewBlocks(hunks: List<DiffHunk>): List<DiffHunk> = buildList {
    for (hunk in hunks) {
        val lines = hunk.lines
        var cursor = 0
        while (cursor < lines.size) {
            if (!lines[cursor].isEdit) {
                cursor++
                continue
            }
            val start = cursor
            while (cursor < lines.size && lines[cursor].isEdit) cursor++
            var left = start
            var right = cursor
            while (start - left < 2 && left > 0 && lines[left - 1].type == DiffLineType.CONTEXT) left--
            while (right - cursor < 2 && right < lines.size && lines[right].type == DiffLineType.CONTEXT) right++
            add(hunk.copy(lines = lines.subList(left, right)))
        }
    }
}

/** Preserve a separator between nonadjacent lines instead of implying continuity. */
internal fun withoutReviewContext(hunk: DiffHunk): DiffHunk {
    val result = mutableListOf<DiffLine>()
    var skipped = false
    for (line in hunk.lines) {
        if (line.type == DiffLineType.CONTEXT) {
            skipped = true
            continue
        }
        if (skipped && line.isEdit && result.lastOrNull()?.isEdit == true) {
            result += DiffLine(DiffLineType.HEADER, null, null, "…")
        }
        result += line
        skipped = false
    }
    return hunk.copy(lines = result)
}
