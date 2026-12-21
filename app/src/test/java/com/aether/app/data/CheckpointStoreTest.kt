package com.aether.app.data

import com.aether.app.data.db.CheckpointEntity
import com.aether.app.data.db.AetherDao
import com.aether.app.workspace.FsNode
import com.aether.app.workspace.WorkspaceFs
import java.lang.reflect.Proxy
import java.util.Base64
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class CheckpointStoreTest {
    private inline fun <reified T> proxy(crossinline call: (String, Array<out Any?>) -> Any?): T =
        Proxy.newProxyInstance(T::class.java.classLoader, arrayOf(T::class.java)) { _, method, args ->
            call(method.name, args ?: emptyArray())
        } as T

    private class Node(var text: String = "changed", var exists: Boolean = true) {
        var fail = false
        var deleteResult = true
        var cancelled = false
        var writes = 0
        var raw = text.toByteArray()
        var corruptWrite = false
        var directory = false
        var reportedLength: Long? = null
    }

    private fun checkpoint(path: String, existed: Boolean = true) = CheckpointEntity(
        path, "session", "turn", path,
        Base64.getEncoder().encodeToString("original".toByteArray()), existed, false, 1L,
    )

    private fun fixture(rows: MutableList<CheckpointEntity>, nodes: Map<String, Node>): Pair<CheckpointStore, WorkspaceFs> {
        val dao = proxy<AetherDao> { name, args ->
            when (name) {
                "checkpointsForTurn" -> rows.toList()
                "insertCheckpoint" -> { rows.add(args[0] as CheckpointEntity); Unit }
                "deleteCheckpoint" -> { rows.remove(args[0]); Unit }
                else -> error("Unexpected DAO call: $name")
            }
        }
        val fs = proxy<WorkspaceFs> { name, args ->
            check(name == "resolve")
            val path = args[0] as String
            val node = nodes.getValue(path)
            proxy<FsNode> { op, values ->
                when (op) {
                    "getRelPath" -> path
                    "getExists" -> node.exists
                    "checkRewindTarget" -> Unit
                    "getIsDirectory", "isDirectory" -> node.exists && node.directory
                    "getIsFile", "isFile" -> node.exists && !node.directory
                    "getLength" -> node.reportedLength ?: node.raw.size.toLong()
                    "openInputStream" -> node.raw.inputStream()
                    "writeBytes" -> {
                        if (node.cancelled) throw CancellationException("cancelled")
                        check(!node.fail) { "Access denied" }
                        node.raw = if (node.corruptWrite) byteArrayOf(42) else (values[0] as ByteArray).copyOf()
                        node.text = String(node.raw, Charsets.UTF_8)
                        node.exists = true
                        node.writes++
                        Unit
                    }
                    "deleteForRewind" -> { if (node.deleteResult) node.exists = false; node.deleteResult }
                    else -> error("Unexpected node call: $op")
                }
            }
        }
        return CheckpointStore(dao) to fs
    }

    @Test fun `two edits retain first snapshot and rewind original binary bytes including invalid UTF8`() = runBlocking {
        val original = byteArrayOf(0, -1, -2, 13, 10, 0, 42) + "\uFFFD".toByteArray()
        val node = Node().apply { raw = original.copyOf() }
        val rows = mutableListOf<CheckpointEntity>()
        val (store, fs) = fixture(rows, mapOf("bin" to node))
        store.snapshot("session", "turn", fs, "bin")
        node.raw = byteArrayOf(1, 2)
        store.snapshot("session", "turn", fs, "bin")
        node.raw = byteArrayOf(3, 4)
        assertArrayEquals(original, Base64.getDecoder().decode(rows.single().contentB64))
        assertEquals(1, store.rewind("session", "turn", fs).restored)
        assertArrayEquals(original, node.raw)
        assertTrue(rows.isEmpty())
    }

    @Test fun `a checkpoint whose raw write did not round trip remains available`() = runBlocking {
        val rows = mutableListOf(checkpoint("bin"))
        val node = Node().apply { corruptWrite = true }
        val (store, fs) = fixture(rows, mapOf("bin" to node))
        val result = store.rewind("session", "turn", fs)
        assertEquals(setOf("bin"), result.failedPaths)
        assertEquals(1, rows.size)
    }

    @Test fun `legacy replacement text and unbacked directory never overwrite or disappear`() = runBlocking {
        val rows = mutableListOf(checkpoint("old").copy(
            contentB64 = Base64.getEncoder().encodeToString("old\uFFFD".toByteArray())
        ), checkpoint("dir").copy(wasDirectory = true, contentB64 = ""))
        val old = Node()
        val dir = Node(exists = false)
        val (store, fs) = fixture(rows, mapOf("old" to old, "dir" to dir))
        assertEquals(setOf("old", "dir"), store.rewind("session", "turn", fs).failedPaths)
        assertEquals(2, rows.size)
        assertEquals(0, old.writes)
        assertFalse(dir.exists)
    }

    @Test fun `directory guard applies even to an already checkpointed new path`() = runBlocking {
        val node = Node(exists = false)
        val rows = mutableListOf<CheckpointEntity>()
        val (store, fs) = fixture(rows, mapOf("dir" to node))
        store.snapshot("session", "turn", fs, "dir")
        node.exists = true
        node.directory = true
        assertTrue(runCatching { store.snapshot("session", "turn", fs, "dir") }.isFailure)
        assertEquals(1, rows.size)
    }

    @Test fun `incomplete or oversized reads refuse edits without storing a checkpoint`() = runBlocking {
        val node = Node().apply { reportedLength = raw.size.toLong() + 2 }
        val rows = mutableListOf<CheckpointEntity>()
        val (store, fs) = fixture(rows, mapOf("file" to node))
        assertTrue(runCatching { store.snapshot("session", "turn", fs, "file") }.isFailure)
        node.reportedLength = 10_000_000L
        assertTrue(runCatching { store.snapshot("session", "turn", fs, "file") }.isFailure)
        assertTrue(rows.isEmpty())
    }

    @Test fun `partial failure keeps only failed checkpoints and retry restores them`() = runBlocking {
        val rows = mutableListOf(checkpoint("good"), checkpoint("bad"))
        val good = Node()
        val bad = Node().apply { fail = true }
        val (store, fs) = fixture(rows, mapOf("good" to good, "bad" to bad))
        val first = store.rewind("session", "turn", fs)
        assertEquals(1, first.restored)
        assertEquals(1, first.failed)
        assertEquals(setOf("good"), first.paths)
        assertEquals(setOf("bad"), first.failedPaths)
        assertEquals(listOf("bad"), rows.map { it.relPath })
        bad.fail = false
        val retry = store.rewind("session", "turn", fs)
        assertEquals(1, retry.restored)
        assertEquals(0, retry.failed)
        assertTrue(retry.failedPaths.isEmpty())
        assertEquals("original", bad.text)
        assertEquals(1, good.writes)
        assertTrue(rows.isEmpty())
    }

    @Test fun `false delete result remains retryable`() = runBlocking {
        val rows = mutableListOf(checkpoint("new", existed = false))
        val node = Node().apply { deleteResult = false }
        val (store, fs) = fixture(rows, mapOf("new" to node))
        assertEquals(1, store.rewind("session", "turn", fs).failed)
        assertEquals(1, rows.size)
        node.deleteResult = true
        assertEquals(1, store.rewind("session", "turn", fs).restored)
        assertFalse(node.exists)
        assertTrue(rows.isEmpty())
    }

    @Test fun `already absent new file completes without delete`() = runBlocking {
        val rows = mutableListOf(checkpoint("new", existed = false))
        val (store, fs) = fixture(rows, mapOf("new" to Node(exists = false)))
        assertEquals(1, store.rewind("session", "turn", fs).restored)
        assertTrue(rows.isEmpty())
    }

    @Test fun `cancellation preserves checkpoint and propagates`() = runBlocking {
        val rows = mutableListOf(checkpoint("file"))
        val (store, fs) = fixture(rows, mapOf("file" to Node().apply { cancelled = true }))
        try {
            store.rewind("session", "turn", fs)
            fail("Expected cancellation")
        } catch (_: CancellationException) {
            assertEquals(1, rows.size)
        }
    }

    @Test fun `directory replaced by file is a retryable failure`() = runBlocking {
        val rows = mutableListOf(checkpoint("dir").copy(wasDirectory = true))
        val (store, fs) = fixture(rows, mapOf("dir" to Node()))
        assertEquals(1, store.rewind("session", "turn", fs).failed)
        assertEquals(1, rows.size)
    }

    @Test fun `aliases through a bound workspace preserve the bytes before the first edit`() = runBlocking {
        val root = java.nio.file.Files.createTempDirectory("rewind-alias").toFile()
        try {
            val disk = com.aether.app.workspace.FileFs(root)
            val fs = com.aether.app.workspace.ChatWorkspaceFs("w", listOf(
                com.aether.app.workspace.ChatWorkspaceBinding("w", "project", true, disk)))
            val rows = mutableListOf<CheckpointEntity>()
            val (store, _) = fixture(rows, emptyMap())
            disk.resolve("a.txt").writeText("original")
            store.snapshot("session", "turn", fs, "./a.txt")
            disk.resolve("a.txt").writeText("intermediate")
            store.snapshot("session", "turn", fs, "a.txt")
            disk.resolve("a.txt").writeText("final")
            val canonical = fs.key("w", "a.txt")
            assertEquals(canonical, rows.single().relPath)
            assertEquals(setOf(canonical), store.rewind("session", "turn", fs).paths)
            assertEquals("original", disk.resolve("a.txt").readText())
        } finally { root.deleteRecursively() }
    }

    @Test fun `legacy alias duplicates are retained without overwriting the live file`() = runBlocking {
        val root = java.nio.file.Files.createTempDirectory("rewind-legacy-alias").toFile()
        try {
            val fs = com.aether.app.workspace.FileFs(root)
            val rows = mutableListOf(checkpoint("./a.txt"), checkpoint("a.txt").copy(
                contentB64 = Base64.getEncoder().encodeToString("intermediate".toByteArray()),
            ))
            val (store, _) = fixture(rows, emptyMap())
            fs.resolve("a.txt").writeText("current")
            assertTrue(runCatching { store.snapshot("session", "turn", fs, "a.txt") }.isFailure)
            val result = store.rewind("session", "turn", fs)
            assertEquals(0, result.restored)
            assertEquals(2, result.failed)
            assertEquals(setOf("./a.txt", "a.txt"), result.failedPaths)
            assertEquals("current", fs.resolve("a.txt").readText())
            assertEquals(2, rows.size)
        } finally { root.deleteRecursively() }
    }

    @Test fun `real workspace writes raw bytes and rejects directory and symbolic-link snapshots`() = runBlocking {
        val root = java.nio.file.Files.createTempDirectory("rewind-raw").toFile()
        try {
            val fs = com.aether.app.workspace.FileFs(root)
            val rows = mutableListOf<CheckpointEntity>()
            val (store, _) = fixture(rows, emptyMap())
            val original = byteArrayOf(0, -1, -128, 10, 13, 42)
            fs.resolve("dir/file.bin").writeBytes(original)
            store.snapshot("session", "turn", fs, "dir/file.bin")
            fs.resolve("dir/file.bin").writeBytes(byteArrayOf(7))
            assertTrue(runCatching { store.snapshot("session", "turn", fs, "dir") }.isFailure)
            assertEquals(setOf("dir/file.bin"), store.rewind("session", "turn", fs).paths)
            assertArrayEquals(original, java.io.File(root, "dir/file.bin").readBytes())
            java.nio.file.Files.createSymbolicLink(root.toPath().resolve("shortcut"), root.toPath().resolve("dir/file.bin"))
            assertTrue(runCatching { store.snapshot("session", "turn", fs, "shortcut") }.isFailure)
            assertTrue(rows.isEmpty())
        } finally { root.deleteRecursively() }
    }

    @Test fun `nonrecursive rewind respects read-only chat workspace grant and can retry`() = runBlocking {
        val root = java.nio.file.Files.createTempDirectory("rewind-grant").toFile()
        try {
            val disk = com.aether.app.workspace.FileFs(root)
            fun scoped(edit: Boolean) = com.aether.app.workspace.ChatWorkspaceFs("w", listOf(
                com.aether.app.workspace.ChatWorkspaceBinding("w", "project", edit, disk)))
            val rows = mutableListOf<CheckpointEntity>()
            val (store, _) = fixture(rows, emptyMap())
            store.snapshot("session", "turn", scoped(true), "new")
            disk.resolve("new").writeText("keep me")
            val key = scoped(true).key("w", "new")
            assertEquals(setOf(key), store.rewind("session", "turn", scoped(false)).failedPaths)
            assertEquals("keep me", disk.resolve("new").readText())
            assertEquals(setOf(key), store.rewind("session", "turn", scoped(true)).paths)
            assertFalse(disk.resolve("new").exists)
            assertTrue(rows.isEmpty())
        } finally { root.deleteRecursively() }
    }

    @Test fun `rewinding an agent created directory preserves untracked shell files and saves removed source`() = runBlocking {
        val root = java.nio.file.Files.createTempDirectory("rewind-safety").toFile()
        try {
            val fs = com.aether.app.workspace.FileFs(java.io.File(root, "workspace"))
            fs.resolve("site/tracked.js").writeText("saved source")
            fs.resolve("site/untracked.css").writeText("shell work")
            val rows = mutableListOf(checkpoint("site", false), checkpoint("site/tracked.js", false))
            val dao = proxy<AetherDao> { name, args -> when (name) {
                "checkpointsForTurn" -> rows.toList()
                "deleteCheckpoint" -> { rows.remove(args[0]); Unit }
                else -> error("Unexpected DAO call: $name")
            } }
            val history = WorkspaceFileHistory(java.io.File(root, "history"))
            val result = CheckpointStore(dao, history).rewind("session", "turn", fs)
            assertEquals(1, result.failed)
            assertEquals(setOf("site"), result.failedPaths)
            assertEquals(1, result.restored)
            assertEquals("shell work", fs.resolve("site/untracked.css").readText())
            assertEquals(listOf("site"), rows.map { it.relPath })
            val version = history.versions("session", fs, "site/tracked.js").first { !it.deleted }
            history.restore("session", fs, "site/tracked.js", version.id)
            assertEquals("saved source", fs.resolve("site/tracked.js").readText())
        } finally { root.deleteRecursively() }
    }
}
