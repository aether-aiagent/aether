package com.aether.app.ui.files

import java.nio.file.Files
import org.junit.Assert.*
import org.junit.Test

class RecentFilesTest {
    @Test fun stableNewestFirst() {
        val dates = mapOf("a" to 12L, "b" to 20L, "c" to 20L)
        assertEquals(listOf("b", "c", "a", "missing"),
            listOf("missing", "a", "b", "c").sortedWith(recentOrder { dates[it] }))
    }

    @Test fun onlyLocalRegularFiles() {
        val dir = Files.createTempDirectory("recent")
        try {
            val file = Files.createFile(dir.resolve("sample"))
            assertNotNull(localModified(file))
            assertNull(localModified(dir))
            assertNull(localModified(dir.resolve("missing")))
            assertNull(localModified(Files.createSymbolicLink(dir.resolve("link"), file)))
        } finally {
            dir.toFile().deleteRecursively()
        }
    }
}
