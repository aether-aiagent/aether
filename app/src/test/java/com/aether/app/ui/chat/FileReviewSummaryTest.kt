package com.aether.app.ui.chat

import com.aether.app.core.Diff
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class FileReviewSummaryTest {
    @Test fun countsFromRealPreviewWithoutCopyingSource() = runBlocking {
        val path = "app/src/Foo.kt"
        val preview = Diff.unified("secret-old\n+++ removed\nhold\n", "secret-new\n--- added\nhold\n", path)
        val summary = requireNotNull(summarizeFileReview(path, preview))
        assertEquals(path, summary.path)
        assertEquals(2, summary.additions)
        assertEquals(2, summary.removals)
        assertFalse(summary.toString().contains("secret-old"))
        assertFalse(summary.toString().contains("secret-new"))
    }

    @Test fun distinguishesTruncationFromContextElision() = runBlocking {
        val path = "Foo.kt"
        val original = (1..3_200).joinToString("\n") { "line-$it" }
        val updated = original.replace("line-1\n", "one\n")
        val summary = requireNotNull(summarizeFileReview(path, Diff.unified(original, updated, path)))
        assertEquals(1, summary.additions)
        assertEquals(1, summary.removals)
        assertTrue(summary.truncated)
        val partial = requireNotNull(summarizeFileReview(path, "--- a/x\n+++ b/x\n  @@ … @@\n+line\n"))
        assertTrue(partial.elided)
        assertFalse(partial.truncated)
    }

    @Test fun markerTextInAnAdditionIsNotTruncation() {
        val summary = requireNotNull(summarizeFileReview("x", "--- a/x\n+++ b/x\n+  [diff truncated for preview]\n"))
        assertFalse(summary.truncated)
        assertEquals(1, summary.additions)
    }

    @Test fun omitsSensitiveOrUnsafePathsEvenWhenCountsAreAvailable() {
        val preview = "--- a/x\n+++ b/x\n+line\n"
        for (path in listOf("/private/path", "src/.env", "secrets/db.txt", "src/thing.pem", "a/../b", "a\u202Eb", "a\nb", "db:source")) {
            assertNull(path, requireNotNull(summarizeFileReview(path, preview)).path)
        }
        assertEquals("проект/код.kt", requireNotNull(summarizeFileReview("проект/код.kt", preview)).path)
    }

    @Test fun rejectsUnknownOrOversizedInput() {
        assertNull(summarizeFileReview("x", "Binary files differ"))
        assertNull(summarizeFileReview("x", "--- a/x\n+++ b/x\n@@ -1 +1 @@\n-old\n+new"))
        assertNull(summarizeFileReview("x", "--- a/x\n+++ b/x\n+" + "a".repeat(4_200_000)))
    }
}
