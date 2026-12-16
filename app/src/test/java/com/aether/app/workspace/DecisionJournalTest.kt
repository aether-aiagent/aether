package com.aether.app.workspace

import java.time.Instant
import java.nio.file.Files
import org.junit.Assert.*
import org.junit.Test
import org.junit.Rule
import org.junit.rules.TemporaryFolder

class DecisionJournalTest {
    @get:Rule val folder = TemporaryFolder()

    @Test fun recordsRationaleWithoutPruning() {
        val text = DecisionJournal.append("previous", "SQLite", "Local\nOffline", Instant.EPOCH)
        assertTrue(text.startsWith("## 1970-01-01T00:00:00Z"))
        assertTrue(text.contains("    Local\n    Offline"))
        assertTrue(text.endsWith("previous"))
    }

    @Test fun preservesExternalEditsAndMemory() {
        val fs = FileFs(folder.newFolder())
        fs.resolve(".aether/memory.md").writeText("memory")
        val next = DecisionJournal.append("", "a", "b")
        DecisionJournal.save(fs, "", next)
        assertThrows(IllegalStateException::class.java) { DecisionJournal.save(fs, "", "stale") }
        assertEquals(next, DecisionJournal.read(fs))
        assertEquals("memory", fs.resolve(".aether/memory.md").readText())
    }

    @Test fun replacesJournalAndRetainsHistory() {
        val fs = FileFs(folder.newFolder())
        val first = DecisionJournal.append("", "a", "b")
        DecisionJournal.save(fs, "", first)
        val second = DecisionJournal.append(first, "c", "d")
        DecisionJournal.save(fs, first, second)
        assertEquals(second, DecisionJournal.read(fs))
        assertTrue(second.endsWith(first))
    }

    @Test fun refusesProvidersWithoutAtomicWriteContract() {
        val backing = FileFs(folder.newFolder())
        val wrapper = object : WorkspaceFs by backing {}
        assertThrows(IllegalArgumentException::class.java) {
            DecisionJournal.save(wrapper, "", "must not write")
        }
        assertEquals("", DecisionJournal.read(backing))
    }

    @Test fun refusesSymlinkToAnExternalJournalDirectory() {
        val root = folder.newFolder().toPath()
        val outside = folder.newFolder().toPath()
        val target = Files.writeString(outside.resolve("decisions.md"), "outside")
        Files.createSymbolicLink(root.resolve(".aether"), outside)
        assertThrows(IllegalStateException::class.java) {
            DecisionJournal.save(FileFs(root.toFile()), "outside", "new outside")
        }
        assertEquals("outside", Files.readString(target))
    }

    @Test fun refusesEmptyReasonsAndOverflow() {
        assertThrows(IllegalArgumentException::class.java) { DecisionJournal.append("", "a", " ") }
        assertThrows(IllegalArgumentException::class.java) { DecisionJournal.append("я".repeat(16384), "a", "b") }
    }
}
