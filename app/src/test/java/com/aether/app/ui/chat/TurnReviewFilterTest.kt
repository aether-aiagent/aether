package com.aether.app.ui.chat

import org.junit.Assert.assertEquals
import org.junit.Test

class TurnReviewFilterTest {
    private val recorded = listOf(
        "src/B[1].kt" to (3L to 0L),
        "docs/пример.md" to (2L to 4L),
        "src/a.kt" to (1L to 2L),
    )

    @Test fun blankQueryPreservesOriginalOrder() {
        assertEquals(recorded, filterTurnReviewPaths(recorded, "  ", false))
    }

    @Test fun literalCaseInsensitiveSearchMatchesWholePaths() {
        assertEquals(listOf(recorded[0]), filterTurnReviewPaths(recorded, "  SRC/b[1] ", false))
        assertEquals(listOf(recorded[1]), filterTurnReviewPaths(recorded, "ПРИМЕР", true))
        assertEquals(emptyList<String>(), filterTurnReviewPaths(recorded, "*.kt", false))
    }

    @Test fun sortUsesAddedAndRemovedAndTieBreaksByPath() {
        assertEquals(listOf(recorded[1], recorded[0], recorded[2]), filterTurnReviewPaths(recorded, "", true))
        assertEquals(listOf(recorded[0] , recorded[2]), filterTurnReviewPaths(recorded.reversed(), "src/", true))
    }

    @Test fun sortSupportsCountsBeyondIntRange() {
        val big = "src/big.kt" to (3_000_000_000L to 0L)
        assertEquals(listOf(big, recorded[1], recorded[0], recorded[2]),
            filterTurnReviewPaths(recorded + big, "", true))
    }
}
