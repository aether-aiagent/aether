package com.aether.app.core

import kotlin.random.Random
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DiffTest {

    @Test
    fun `lineCounts counts pure insertion`() {
        // Insert x between a and b.
        val (added, removed) = Diff.lineCounts("a\nb", "a\nx\nb")
        assertEquals(1, added)
        assertEquals(0, removed)
    }

    @Test
    fun `lineCounts counts replacement as remove plus add`() {
        val (added, removed) = Diff.lineCounts("a\nb\nc", "a\nb\nd")
        assertEquals(1, added)
        assertEquals(1, removed)
    }

    @Test
    fun `lineCounts handles empty sides`() {
        assertEquals((3) to 0, Diff.lineCounts("", "a\nb\nc"))
        assertEquals(0 to (3), Diff.lineCounts("a\nb\nc", ""))
        assertEquals(0 to 0, Diff.lineCounts("same", "same"))
    }

    @Test
    fun `parseUnified parses unified output with accurate line numbers`() = runBlocking {
        val old = "line 1\nline 2\nline 3\nline 4"
        val new = "line 1\nline 2 modified\nline 4\nline 5"
        val diffText = Diff.unified(old, new, "test.kt")
        
        val parsed = Diff.parseUnified(diffText)
        assertEquals("test.kt", parsed.newPath)
        assertEquals(1, parsed.hunks.size)
        
        val hunk = parsed.hunks.first()
        val lines = hunk.lines
        
        // Check line 1 (context)
        assertEquals(DiffLineType.CONTEXT, lines[0].type)
        assertEquals(1, lines[0].oldNum)
        assertEquals(1, lines[0].newNum)
        assertEquals("line 1", lines[0].text)

        // Check line 2 (remove old, add new)
        val removeLine = lines.firstOrNull { it.type == DiffLineType.REMOVE }
        val addLine = lines.firstOrNull { it.type == DiffLineType.ADD }
        assertNotNull(removeLine)
        assertNotNull(addLine)
        assertEquals(2, removeLine?.oldNum)
        assertEquals(null, removeLine?.newNum)
        assertEquals("line 2", removeLine?.text)

        assertEquals(null, addLine?.oldNum)
        assertEquals(2, addLine?.newNum)
        assertEquals("line 2 modified", addLine?.text)
    }

    @Test
    fun `parseUnified parses git style hunks and internal markers`() {
        val gitDiff = """
            --- a/foo.txt
            +++ b/foo.txt
            @@ -10,3 +10,4 @@
             context line
            -removed line
            +added line 1
            +added line 2
             context 2
              @@ … @@
             after skip
        """.trimIndent()

        val parsed = Diff.parseUnified(gitDiff)
        assertEquals("foo.txt", parsed.oldPath)
        assertEquals("foo.txt", parsed.newPath)
        assertEquals(1, parsed.hunks.size)
        val lines = parsed.hunks[0].lines

        assertEquals(DiffLineType.CONTEXT, lines[0].type)
        assertEquals(10, lines[0].oldNum)
        assertEquals(10, lines[0].newNum)

        assertEquals(DiffLineType.REMOVE, lines[1].type)
        assertEquals(11, lines[1].oldNum)
        assertEquals(null, lines[1].newNum)

        assertEquals(DiffLineType.ADD, lines[2].type)
        assertEquals(null, lines[2].oldNum)
        assertEquals(11, lines[2].newNum)

        assertEquals(DiffLineType.ADD, lines[3].type)
        assertEquals(null, lines[3].oldNum)
        assertEquals(12, lines[3].newNum)

        assertEquals(DiffLineType.HEADER, lines[5].type)
        assertEquals("@@ … @@", lines[5].text)
    }
    @Test fun `file-like prefixes and marker text are not mistaken for metadata`() = runBlocking {
        val preview = Diff.unified("-- old", "++ [diff truncated in this source line]", "b/sub/file")
        val parsed = Diff.parseUnified(preview)
        assertEquals("b/sub/file", parsed.oldPath)
        assertEquals("b/sub/file", parsed.newPath)
        assertFalse(parsed.isTruncated)
        assertEquals(
            listOf(DiffLine(DiffLineType.REMOVE, 1, null, "-- old"),
                DiffLine(DiffLineType.ADD, null, 1, "++ [diff truncated in this source line]")),
            parsed.hunks.single().lines,
        )
    }

    @Test fun `real hunks keep literal legacy marker spellings in context`() {
        val parsed = Diff.parseUnified("--- a/first\n+++ b/first\n@@ -11,3 +20,3 @@ fn\n" +
            "--- old\n+++ new\n  [diff truncated for preview]\n  @@ … @@\n" +
            "--- a/second\n+++ b/second\n@@ -2 +5 @@\n-old\n+new\n")
        assertFalse(parsed.isTruncated)
        assertEquals("second", parsed.newPath)
        assertEquals(2, parsed.hunks.size)
        assertEquals(listOf(DiffLineType.REMOVE, DiffLineType.ADD, DiffLineType.CONTEXT, DiffLineType.CONTEXT),
            parsed.hunks.first().lines.map { it.type })
        assertEquals(listOf(11, null, 12, 13), parsed.hunks.first().lines.map { it.oldNum })
        assertEquals(listOf(null, 20, 21, 22), parsed.hunks.first().lines.map { it.newNum })
    }

    @Test fun `very dissimilar 3000 line files have explicit unavailable preview and no invented edits`() = runBlocking {
        val before = (1..3000).joinToString("\n") { "old $it" }
        val after = (1..3000).joinToString("\n") { "new $it" }
        val parsed = Diff.parseUnified(Diff.unified(before, after, "large"))
        assertTrue(parsed.isTruncated)
        assertTrue(parsed.hunks.isEmpty())
        assertEquals("large", parsed.newPath)
        // The historical non-null chip API still computes the exact counts for its bounded inputs.
        assertEquals(3000 to 3000, Diff.lineCounts(before, after))
    }

    @Test fun `cutoff never turns a shifted unchanged line into a removal`() = runBlocking {
        val old = (1..3200).joinToString("\n") { "same $it" }
        val withInsertion = Diff.parseUnified(Diff.unified(old, "intro\n$old", "sample"))
        assertTrue(withInsertion.isTruncated)
        assertEquals(1, withInsertion.totalAdded)
        assertEquals(0, withInsertion.totalRemoved)
        val withUnknownTail = Diff.parseUnified(Diff.unified(old, "intro\n" + old + "\nend", "sample"))
        assertTrue(withUnknownTail.isTruncated)
        assertTrue(withUnknownTail.hunks.isEmpty())
    }

    @Test fun `preview reports large text budgets without copying the text into output`() = runBlocking {
        val rendered = Diff.unified("old", "x".repeat(1_024_001), "large")
        assertTrue(Diff.parseUnified(rendered).isTruncated)
        assertTrue(rendered.length < 100)
    }

    @Test fun `compressed backtracking produces a minimum edit on repeated lines`() = runBlocking {
        val random = Random(681)
        repeat(400) {
            val before = List(random.nextInt(17)) { random.nextInt(4).toString() }
            val after = List(random.nextInt(17)) { random.nextInt(4).toString() }
            val lcs = Array(before.size + 1) { IntArray(after.size + 1) }
            for (i in before.indices.reversed()) for (j in after.indices.reversed()) {
                lcs[i][j] = if (before[i] == after[j]) 1 + lcs[i + 1][j + 1]
                    else maxOf(lcs[i + 1][j], lcs[i][j + 1])
            }
            val old = before.joinToString("\r\n")
            val new = after.joinToString("\n")
            val expected = (after.size - lcs[0][0]) to (before.size - lcs[0][0])
            val parsed = Diff.parseUnified(Diff.unified(old, new, "sample"))
            assertFalse(parsed.isTruncated)
            assertEquals(expected, parsed.totalAdded to parsed.totalRemoved)
            assertEquals(expected, Diff.lineCounts(old, new))
        }
    }
}
