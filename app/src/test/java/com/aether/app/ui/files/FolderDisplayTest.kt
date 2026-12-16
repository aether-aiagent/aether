package com.aether.app.ui.files

import org.junit.Assert.*
import org.junit.Test

class FolderDisplayTest {
    private val rows = listOf("two.kt", "z/dir", "one.KT", "a.txt", ".gitignore", "a/dir")

    @Test fun orderKeepsFoldersFirstAndDotfilesExtensionless() {
        val byExtension = rows.sortedWith(FolderOrder.EXTENSION.comparator<String>({ it }, { '/' in it }))
        assertEquals(listOf("a/dir", "z/dir", ".gitignore", "one.KT", "two.kt", "a.txt"), byExtension)
        val reverse = rows.sortedWith(FolderOrder.REVERSE.comparator<String>({ it }, { '/' in it }))
        assertEquals(listOf("z/dir", "a/dir", "two.kt", "one.KT", "a.txt", ".gitignore"), reverse)
    }

    @Test fun filtersDoNotTreatUnknownNodesAsFiles() {
        assertTrue(FolderKind.ALL.accepts(false, false))
        assertFalse(FolderKind.FILES.accepts(false, false))
        assertFalse(FolderKind.FILES.accepts(true, false))
        assertTrue(FolderKind.FILES.accepts(false, true))
        assertTrue(FolderKind.FOLDERS.accepts(true, false))
        assertFalse(FolderKind.FOLDERS.accepts(false, true))
    }
}
