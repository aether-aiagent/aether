package com.aether.app.ui.common

import com.aether.app.core.Diff
import com.aether.app.core.DiffLineType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DiffReviewBlocksTest {
    @Test fun replacementIsOneEditAndContextIsBounded() {
        val h = Diff.parseUnified("@@ -12,5 +12,5 @@\n a\n b\n c\n-old\n+new\n d\n+extra")
        val blocks = reviewBlocks(h.hunks)
        assertEquals(2, blocks.size)
        assertEquals(listOf("b", "c", "old", "new", "d"), blocks.first().lines.map { it.text })
        assertEquals(listOf("d", "extra"), blocks.last().lines.map { it.text })
        assertEquals(15, blocks.first().lines[3].newNum)
        assertEquals(7, h.hunks.single().lines.size)
    }

    @Test fun hiddenContextKeepsDisjointEditsApart() {
        val h = Diff.parseUnified(" a\n-one\n+two\n middle\n+three\n trailing").hunks.single()
        val filtered = withoutReviewContext(h)
        assertEquals(listOf("one", "two", "…", "three"), filtered.lines.map { it.text })
        assertEquals(DiffLineType.HEADER, filtered.lines[2].type)
        assertEquals(6, h.lines.size)
    }

    @Test fun existingSeparatorsAndHunkBoundariesSplitChanges() {
        val h = Diff.parseUnified("+one\n  @@ … @@\n+two\n@@ -1 +1 @@\n-three")
        assertEquals(3, reviewBlocks(h.hunks).size)
        assertTrue(reviewBlocks(Diff.parseUnified(" unchanged").hunks).isEmpty())
    }
}
