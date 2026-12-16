package com.aether.app.ui.common

import com.aether.app.core.DiffLineType
import com.aether.app.core.ParsedDiff

internal data class ReviewHits(val total: Int, val samples: List<Int>)
internal data class DiffQuality(val trailing: ReviewHits, val tasks: ReviewHits, val conflicts: ReviewHits, val directionControls: ReviewHits)

private val taskMarker = Regex("""(?i)\b(TODO|FIXME|HACK)\b""")
private val mergeMarker = Regex("""^(?:<{7,64}|>{7,64}|={7,64}|[|]{7,64})(?:\s|$)""")

/** Heuristics only. Inspect parsed additions, never store source text or evaluate code. */
internal fun checkDiffQuality(diff: ParsedDiff): DiffQuality {
    class Hits {
        var count = 0
        val samples = mutableListOf<Int>()
        fun add(line: Int?) {
            count++
            if (line != null && line > 0 && samples.size < 3) samples.add(line)
        }
        fun freeze() = ReviewHits(count, samples.toList())
    }
    val trailing = Hits()
    val tasks = Hits()
    val conflicts = Hits()
    val directionControls = Hits()
    for (hunk in diff.hunks) for (line in hunk.lines) {
        if (line.type != DiffLineType.ADD) continue
        val text = line.text
        if (text.endsWith(' ') || text.endsWith('\t')) trailing.add(line.newNum)
        if (taskMarker.containsMatchIn(text)) tasks.add(line.newNum)
        if (mergeMarker.containsMatchIn(text)) conflicts.add(line.newNum)
        // Directional formatting, not ordinary right-to-left letters or emoji joiners.
        if (text.any { it == '\u061c' || it in '\u200e'..'\u200f' ||
                it in '\u202a'..'\u202e' || it in '\u2066'..'\u2069' }) {
            directionControls.add(line.newNum)
        }
    }
    return DiffQuality(trailing.freeze(), tasks.freeze(), conflicts.freeze(), directionControls.freeze())
}
