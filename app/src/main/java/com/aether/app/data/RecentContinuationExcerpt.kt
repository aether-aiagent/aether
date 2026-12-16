package com.aether.app.data

/** Keep only a bounded, chronological tail of the already filtered, newest-first text projection. */
internal object RecentContinuationExcerpt {
    private const val MAX_CHARS = 32_000

    fun format(newestFirst: List<String>, maxChars: Int = MAX_CHARS): String {
        val picked = mutableListOf<String>()
        var remaining = maxChars
        for (text in newestFirst) {
            if (remaining <= 0) break
            if (text.substringAfter(": ").isBlank()) continue
            val suffix = text.takeLast(remaining)
            val safe = if (suffix.firstOrNull()?.isLowSurrogate() == true) suffix.drop(1) else suffix
            if (safe.isNotEmpty()) picked += safe
            remaining -= suffix.length + 2
        }
        return picked.asReversed().joinToString("\n\n")
    }
}
