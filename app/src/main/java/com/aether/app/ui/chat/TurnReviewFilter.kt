package com.aether.app.ui.chat

/** Search only recorded turn paths; never reads the workspace or changes the base diff. */
internal fun filterTurnReviewPaths(
    paths: List<Pair<String, Pair<Long, Long>>>,
    query: String,
    largestFirst: Boolean,
): List<Pair<String, Pair<Long, Long>>> {
    val needle = query.trim()
    val matches = if (needle.isEmpty()) paths else paths.filter { (path, _) ->
        path.contains(needle, ignoreCase = true)
    }
    return if (largestFirst) matches.sortedWith(
        compareByDescending<Pair<String, Pair<Long, Long>>> { (_, lines) -> lines.first + lines.second }
            .thenBy { it.first }
    ) else matches
}
