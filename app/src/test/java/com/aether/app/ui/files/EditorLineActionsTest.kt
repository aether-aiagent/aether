package com.aether.app.ui.files

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EditorLineActionsTest {
    private fun apply(source: String, start: Int, end: Int, sort: Boolean = false): String {
        val change = requireNotNull(lineEdit(source, start, end, sort))
        return source.replaceRange(change.start, change.end, change.replacement).also {
            check(change.caret in 0..it.length)
        }
    }

    @Test fun duplicateLinesPreservesIndentAndFinalNewline() {
        assertEquals("  a\n  a\nz\n", apply("  a\nz\n", 2, 2))
        assertEquals("a\nz\nz", apply("a\nz", 3, 3))
        assertEquals("\n", apply("", 0, 0))
        assertEquals("a\n\n", apply("a\n", 2, 2))
    }

    @Test fun duplicateSelectionExcludesTrailingColumnZero() {
        assertEquals("a\nb\na\nb\nc", apply("a\nb\nc", 0, 4))
        assertEquals("ab\ncd\nab\ncd\nef", apply("ab\ncd\nef", 1, 4))
    }

    @Test fun sortPreservesOuterLinesAndDuplicates() {
        assertEquals("q\na\na\nb\nz", apply("q\nb\na\na\nz", 2, 8, true))
        assertEquals("а\nб\n", apply("б\nа\n", 0, 4, true))
        assertEquals("\na\nb", apply("b\n\na", 0, 4, true))
    }

    @Test fun sortRejectsSingleLineAndBadBounds() {
        assertNull(lineEdit("ab\nc", 0, 3, true))
        assertNull(lineEdit("ab\nc", 0, 0, true))
        assertNull(lineEdit("ab\nc", 4, 2, false))
    }
}
