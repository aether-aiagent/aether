package com.aether.app.core

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

enum class DiffLineType {
    CONTEXT,
    ADD,
    REMOVE,
    HEADER,
}

data class DiffLine(
    val type: DiffLineType,
    val oldNum: Int?,
    val newNum: Int?,
    val text: String,
)

data class DiffHunk(
    val header: String,
    val oldStart: Int,
    val newStart: Int,
    val lines: List<DiffLine>,
)

data class ParsedDiff(
    val oldPath: String? = null,
    val newPath: String? = null,
    val hunks: List<DiffHunk> = emptyList(),
    val isTruncated: Boolean = false,
) {
    val totalAdded: Int get() = hunks.sumOf { h -> h.lines.count { it.type == DiffLineType.ADD } }
    val totalRemoved: Int get() = hunks.sumOf { h -> h.lines.count { it.type == DiffLineType.REMOVE } }
}

/** Myers O(ND) line diff producing unified-diff-style preview text. */
object Diff {

    private const val MAX_LINES = 3000
    private const val CONTEXT = 2
    private const val MAX_PREVIEW_CHARS = 1_024_000L
    private const val TRACE_CELLS = 1_000_000 // At most ~4 MiB of backtracking rows, plus the linear frontier.
    private const val TRACE_WORK = 2_000_000
    private const val TRUNCATED = "  [diff truncated for preview]"
    private const val GAP = "  @@ … @@"
    private val HUNK_HEADER = Regex("^@@ -(\\d+)(?:,(\\d+))? \\+(\\d+)(?:,(\\d+))? @@(?:.*)$")

    /**
     * Parse raw unified diff string into structured [ParsedDiff] with computed old/new line numbers.
     */
    fun parseUnified(diffText: String): ParsedDiff {
        val lines = splitLines(diffText)
        var oldPath: String? = null
        var newPath: String? = null
        val hunks = mutableListOf<DiffHunk>()
        var currentLines = mutableListOf<DiffLine>()
        var currentHeader = ""
        var oldStart = 1
        var newStart = 1
        var oldCursor = 1
        var newCursor = 1
        var inHunk = false
        var isTruncated = false

        var oldRemaining: Int? = null
        var newRemaining: Int? = null

        fun flushHunk() {
            if (inHunk && (currentHeader.isNotEmpty() || currentLines.isNotEmpty())) {
                hunks += DiffHunk(currentHeader, oldStart, newStart, currentLines.toList())
                currentLines = mutableListOf()
            }
        }

        fun consume(type: DiffLineType, text: String) {
            inHunk = true
            val hasOld = type == DiffLineType.REMOVE || type == DiffLineType.CONTEXT
            val hasNew = type == DiffLineType.ADD || type == DiffLineType.CONTEXT
            currentLines += DiffLine(type, if (hasOld) oldCursor++ else null,
                if (hasNew) newCursor++ else null, text)
            if (hasOld) oldRemaining = oldRemaining?.let { (it - 1).coerceAtLeast(0) }
            if (hasNew) newRemaining = newRemaining?.let { (it - 1).coerceAtLeast(0) }
        }

        var idx = 0
        while (idx < lines.size) {
            val line = lines[idx++]
            val next = lines.getOrNull(idx)
            val atHunkEnd = oldRemaining == 0 && newRemaining == 0
            val inDeclaredHunk = oldRemaining != null && !atHunkEnd
            val header = if (line.startsWith("@@ -")) HUNK_HEADER.matchEntire(line) else null
            when {
                // The header is a pair outside an active hunk. A deleted "-- text" or
                // an added "++ text" looks identical to a path line once prefixed.
                ((!inHunk && oldPath == null) || atHunkEnd) &&
                    line.startsWith("--- ") && next?.startsWith("+++ ") == true -> {
                    flushHunk()
                    inHunk = false
                    currentHeader = ""
                    oldRemaining = null; newRemaining = null
                    oldStart = 1; newStart = 1; oldCursor = 1; newCursor = 1
                    oldPath = line.substring(4).substringBefore('\t').trim().removePrefix("a/")
                    newPath = next.substring(4).substringBefore('\t').trim().removePrefix("b/")
                    idx++
                }
                header != null -> {
                    flushHunk()
                    inHunk = true
                    currentHeader = line
                    oldStart = header.groupValues[1].toIntOrNull() ?: 1
                    newStart = header.groupValues[3].toIntOrNull() ?: 1
                    oldRemaining = header.groupValues[2].toIntOrNull() ?: 1
                    newRemaining = header.groupValues[4].toIntOrNull() ?: 1
                    oldCursor = oldStart
                    newCursor = newStart
                }
                !inDeclaredHunk && line == GAP -> consume(DiffLineType.HEADER, line.trim())
                !inDeclaredHunk && line == TRUNCATED -> isTruncated = true
                line.startsWith("+") -> consume(DiffLineType.ADD, line.substring(1))
                line.startsWith("-") -> consume(DiffLineType.REMOVE, line.substring(1))
                line.startsWith(" ") -> consume(DiffLineType.CONTEXT, line.substring(1))
                line.startsWith("\\") -> Unit // "\ No newline at end of file"
                // Non-prefixed context is accepted for legacy fragments, but Git file
                // metadata outside a completed hunk isn't a line in the source.
                inHunk && !atHunkEnd && line.isNotEmpty() -> consume(DiffLineType.CONTEXT, line)
            }
        }
        flushHunk()

        return ParsedDiff(
            oldPath = oldPath,
            newPath = newPath,
            hunks = hunks,
            isTruncated = isTruncated,
        )
    }

    /**
     * Unified diff between [oldText] and [newText]. Lines are prefixed with
     * ' ', '-' or '+'; long unchanged runs collapse into "@@ … @@" separators.
     */
    suspend fun unified(oldText: String, newText: String, path: String): String =
        withContext(Dispatchers.Default) {
            val sb = StringBuilder()
            sb.append("--- ").append(if (oldText.isEmpty()) "/dev/null" else "a/$path").append('\n')
            sb.append("+++ ").append(if (newText.isEmpty()) "/dev/null" else "b/$path").append('\n')
            fun unavailable() = sb.append(TRUNCATED).append('\n').toString()
            if (oldText.length.toLong() + newText.length > MAX_PREVIEW_CHARS) return@withContext unavailable()

            // Keep inspect-only work bounded even if every character is a newline. If a long
            // file has a provably common tail, drop only that tail, not two arbitrary prefixes
            // (which would turn lines shifted across the cutoff into fictitious additions).
            val inspectLimit = 2 * MAX_LINES
            val old = prefixLines(oldText, inspectLimit + 1)
            val new = prefixLines(newText, inspectLimit + 1)
            if (old.size > inspectLimit || new.size > inspectLimit) return@withContext unavailable()
            val excess = (maxOf(old.size, new.size) - MAX_LINES).coerceAtLeast(0)
            if (excess > minOf(old.size, new.size) ||
                (0 until excess).any { old[old.lastIndex - it] != new[new.lastIndex - it] }) return@withContext unavailable()
            val oldLines = old.subList(0, old.size - excess)
            val newLines = new.subList(0, new.size - excess)
            val ops = myers(oldLines, newLines) { coroutineContext.ensureActive() }
                ?: return@withContext unavailable()

            val lastChange = ops.indexOfLast { it.first != ' ' }
            var equalRun = 0
            var inChange = false
            var skipped = false
            for ((idx, op) in ops.withIndex()) {
                val (mark, line) = op
                if (mark == ' ') {
                    if (inChange) {
                        sb.append(mark).append(line).append('\n')
                        equalRun++
                        if (equalRun > CONTEXT) {
                            // lookahead: if more changes are coming, elide the gap
                            if (idx < lastChange) {
                                sb.append(GAP).append('\n')
                                skipped = true
                            }
                            inChange = false
                            equalRun = 0
                        }
                    } else if (!skipped) {
                        equalRun++
                        if (equalRun > CONTEXT) {
                            sb.append(GAP).append('\n')
                            skipped = true
                        } else {
                            sb.append(mark).append(line).append('\n')
                        }
                    }
                    if (skipped) equalRun = 0
                } else {
                    inChange = true
                    skipped = false
                    equalRun = 0
                    sb.append(mark).append(line).append('\n')
                }
            }
            if (excess > 0) sb.append(TRUNCATED).append('\n')
            sb.toString()
        }

    /** Counts of added/removed lines between [oldText] and [newText] (for "+N −M" chips). */
    fun lineCounts(oldText: String, newText: String): Pair<Int, Int> {
        // POSIX line splitting: empty text is zero lines, and a trailing
        // newline never counts as an extra (phantom) line.
        return checkNotNull(countLines(prefixLines(oldText, MAX_LINES), prefixLines(newText, MAX_LINES), Int.MAX_VALUE))
    }

    /** Full-file counts for usage. Returns null when the exact diff exceeds the work budget. */
    fun exactLineCounts(oldText: String, newText: String): Pair<Int, Int>? {
        if (oldText == newText) return 0 to 0
        if (oldText.length.toLong() + newText.length > MAX_PREVIEW_CHARS) return null
        return countLines(splitLines(oldText), splitLines(newText), TRACE_WORK)
    }

    private fun countLines(old: List<String>, new: List<String>, workBudget: Int): Pair<Int, Int>? {
        var start = 0
        while (start < old.size && start < new.size && old[start] == new[start]) start++
        var oldEnd = old.size
        var newEnd = new.size
        while (oldEnd > start && newEnd > start && old[oldEnd - 1] == new[newEnd - 1]) {
            oldEnd--; newEnd--
        }
        val n = oldEnd - start
        val m = newEnd - start
        if (n == 0) return m to 0
        if (m == 0) return 0 to n

        // Counts need only the edit distance, not Myers' full trace. Keep memory
        // linear and skip an expensive diff rather than recording partial counts.
        val max = n + m
        val offset = max + 1
        val frontier = IntArray(2 * max + 3)
        var work = workBudget
        for (distance in 0..max) {
            for (diagonal in -distance..distance step 2) {
                if (--work < 0) return null
                val index = offset + diagonal
                var x = if (diagonal == -distance ||
                    (diagonal != distance && frontier[index - 1] < frontier[index + 1])) {
                    frontier[index + 1]
                } else frontier[index - 1] + 1
                var y = x - diagonal
                while (x < n && y < m && old[start + x] == new[start + y]) {
                    if (--work < 0) return null
                    x++; y++
                }
                frontier[index] = x
                if (x >= n && y >= m) return (distance + m - n) / 2 to (distance + n - m) / 2
            }
        }
        return null
    }

    data class UndoSection(val offset: Int, val before: String, val after: String)

    /** Exact text chunks, including CRLF and final newlines. Never use a truncated preview for writes. */
    fun undoSections(base: String, current: String): List<UndoSection> {
        fun chunks(text: String) = Regex("[^\\n]*\\n|[^\\n]+$").findAll(text).map { it.value }.toList()
        val old = chunks(base)
        val new = chunks(current)
        require(old.size + new.size <= 3000 && base.length + current.length <= 1000000) {
            "This file is too large for section undo. Use Undo file instead."
        }
        val sections = mutableListOf<UndoSection>()
        var offset = 0
        var start = 0
        var before = StringBuilder()
        var after = StringBuilder()
        fun flush() {
            if (before.isNotEmpty() || after.isNotEmpty()) {
                sections += UndoSection(start, before.toString(), after.toString())
                before = StringBuilder(); after = StringBuilder()
            }
        }
        val ops = requireNotNull(myers(old, new)) { "This diff is too complex for section undo. Use Undo file instead." }
        for ((op, chunk) in ops) {
            if (op == ' ') { flush(); offset += chunk.length }
            else {
                if (before.isEmpty() && after.isEmpty()) start = offset
                if (op == '-') before.append(chunk) else { after.append(chunk); offset += chunk.length }
            }
        }
        flush()
        return sections
    }

    fun undoSection(current: String, expected: String, section: UndoSection): String {
        require(current == expected) { "File changed since this preview. Refresh it before undoing." }
        require(section.offset >= 0 && section.offset + section.after.length <= current.length &&
            current.substring(section.offset, section.offset + section.after.length) == section.after) { "Section no longer matches" }
        return current.replaceRange(section.offset, section.offset + section.after.length, section.before)
    }

    /** A bounded equivalent of splitLines(text).take(limit), including CRLF handling. */
    private fun prefixLines(text: String, limit: Int): List<String> {
        val lines = ArrayList<String>(minOf(limit, 64))
        var start = 0
        while (start < text.length && lines.size < limit) {
            var end = start
            while (end < text.length && text[end] != '\n' && text[end] != '\r') end++
            lines += text.substring(start, end)
            start = if (end < text.lastIndex && text[end] == '\r' && text[end + 1] == '\n') end + 2 else end + 1
        }
        return lines
    }

    /** Returns (op, line) where op is ' ', '-' or '+', or null if the trace exceeds budget. */
    private fun myers(a: List<String>, b: List<String>, checkCancelled: () -> Unit = {}): List<Pair<Char, String>>? {
        val n = a.size
        val m = b.size
        if (n == 0) return b.map { '+' to it }
        if (m == 0) return a.map { '-' to it }
        val max = n + m
        val offset = max + 1
        val trace = mutableListOf<IntArray>()
        val v = IntArray(2 * max + 3)
        var traceLeft = TRACE_CELLS
        var work = TRACE_WORK
        var reached = false
        for (d in 0..max) {
            checkCancelled()
            if (d + 1 > traceLeft) return null
            traceLeft -= d + 1
            // Only d+1 diagonals are reachable at distance d; the other parity
            // and unused ends of the frontier are never needed for backtracking.
            val row = IntArray(d + 1)
            trace += row
            for (k in -d..d step 2) {
                if (--work < 0) return null
                val index = k + offset
                var x = if (k == -d || (k != d && v[index - 1] < v[index + 1])) v[index + 1] else v[index - 1] + 1
                var y = x - k
                while (x < n && y < m && a[x] == b[y]) {
                    if (--work < 0) return null
                    x++; y++
                }
                v[index] = x
                row[(k + d) / 2] = x
                if (x >= n && y >= m) {
                    reached = true
                    break
                }
            }
            if (reached) break
        }
        if (!reached) return null
        val ops = ArrayDeque<Pair<Char, String>>()
        var x = n
        var y = m
        for (d in trace.lastIndex downTo 1) {
            val previous = trace[d - 1]
            val k = x - y
            val prevK = if (k == -d || (k != d && previous[(k + d - 2) / 2] < previous[(k + d) / 2])) k + 1 else k - 1
            val prevX = previous[(prevK + d - 1) / 2]
            val prevY = prevX - prevK
            while (x > prevX && y > prevY) {
                ops.addFirst(' ' to a[--x])
                y--
            }
            if (x == prevX) ops.addFirst('+' to b[--y]) else ops.addFirst('-' to a[--x])
        }
        while (x > 0 && y > 0) {
            ops.addFirst(' ' to a[--x])
            y--
        }
        return ops.toList()
    }
}
