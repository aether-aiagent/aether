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

    private class Node(text: String = "changed", var exists: Boolean = true) {
        var bytes = text.toByteArray()
        val text: String get() = bytes.toString(Charsets.UTF_8)
        var fail = false
        var deleteResult = true
        var cancelled = false
        var writes = 0
    }

    private fun checkpoint(path: String, existed: Boolean = true) = CheckpointEntity(
        path, "session", "turn", path,
        if (existed) CheckpointStore.encodeInline("original".toByteArray()) else "", existed, false, 1L,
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
            val node = nodes.getValue(args[0] as String)
            proxy<FsNode> { op, values ->
                when (op) {
                    "getExists" -> node.exists
                    "getIsDirectory", "isDirectory" -> false
                    "getIsFile", "isFile" -> node.exists
                    "getLength" -> node.bytes.size.toLong()
                    "openInputStream" -> node.bytes.inputStream()
                    "writeBytes" -> {
                        if (node.cancelled) throw CancellationException("cancelled")
                        check(!node.fail) { "Access denied" }
                        node.bytes = (values[0] as ByteArray).copyOf()
                        node.exists = true
                        node.writes++
                        Unit
                    }
                    "delete", "deleteVerifiedRegularFile" -> { if (node.deleteResult) node.exists = false; node.deleteResult }
                    else -> error("Unexpected node call: $op")
                }
            }
        }
        return CheckpointStore(dao) to fs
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

    @Test fun `legacy existing row cannot corrupt either file in a mixed turn`() = runBlocking {
        val legacy = checkpoint("bad").copy(contentB64 = Base64.getEncoder().encodeToString("original".toByteArray()))
        val rows = mutableListOf(checkpoint("good"), legacy)
        val good = Node()
        val bad = Node()
        val (store, fs) = fixture(rows, mapOf("good" to good, "bad" to bad))
        val result = store.rewind("session", "turn", fs)
        assertEquals(0, result.restored)
        assertEquals(2, result.failed)
        assertEquals(0, good.writes)
        assertEquals(0, bad.writes)
        assertEquals(2, rows.size)
    }

    @Test fun `corrupted inline checkpoint cannot overwrite current file`() = runBlocking {
        val valid = checkpoint("file")
        val corrupted = valid.copy(contentB64 = valid.contentB64.substringBeforeLast(':') + ":AA==")
        val rows = mutableListOf(checkpoint("other"), corrupted)
        val node = Node()
        val other = Node()
        val (store, fs) = fixture(rows, mapOf("file" to node, "other" to other))
        assertEquals(2, store.rewind("session", "turn", fs).failed)
        assertEquals(0, node.writes)
        assertEquals(0, other.writes)
        assertEquals("changed", node.text)
        assertEquals(2, rows.size)
    }

    private fun realFixture(root: java.io.File, rows: MutableList<CheckpointEntity>): Pair<CheckpointStore, WorkspaceFs> {
        val dao = proxy<AetherDao> { name, args -> when (name) {
            "checkpointsForTurn" -> rows.toList()
            "insertCheckpoint" -> { rows.add(args[0] as CheckpointEntity); Unit }
            "deleteCheckpoint" -> { rows.remove(args[0]); Unit }
            else -> error("Unexpected DAO call: $name")
        } }
        return CheckpointStore(dao, WorkspaceFileHistory(java.io.File(root, "history"))) to
            com.aether.app.workspace.FileFs(java.io.File(root, "workspace"))
    }

    @Test fun `history-backed undo restores exact non UTF8 bytes and keeps original across edits`() = runBlocking {
        val root = java.nio.file.Files.createTempDirectory("binary-checkpoint").toFile()
        try {
            val rows = mutableListOf<CheckpointEntity>()
            val (store, fs) = realFixture(root, rows)
            val original = ByteArray(1024 * 1024) { it.toByte() }
            val middle = byteArrayOf(-1, 0, 4, 44)
            fs.resolve("data.bin").writeBytes(original)
            store.snapshot("session", "turn", fs, "data.bin")
            fs.resolve("data.bin").writeBytes(middle)
            store.snapshot("session", "turn", fs, "data.bin")
            assertEquals(1, rows.size)
            assertTrue(rows.single().contentB64.length < 100)
            fs.resolve("data.bin").writeBytes(byteArrayOf(3))
            assertEquals(1, store.rewind("session", "turn", fs).restored)
            assertArrayEquals(original, fs.resolve("data.bin").openInputStream()!!.use { it.readBytes() })
            assertTrue(rows.isEmpty())
            assertTrue(store.history!!.versions("session", fs, "data.bin").any { it.sha256 == WorkspaceFileHistory.hash(middle) })
        } finally { root.deleteRecursively() }
    }

    @Test fun `broken history version leaves checkpoint and current bytes untouched`() = runBlocking {
        val root = java.nio.file.Files.createTempDirectory("broken-checkpoint").toFile()
        try {
            val rows = mutableListOf<CheckpointEntity>()
            val (store, fs) = realFixture(root, rows)
            fs.resolve("image.bin").writeBytes(byteArrayOf(-1, 0))
            store.snapshot("session", "turn", fs, "image.bin")
            val version = store.history!!.versions("session", fs, "image.bin").single()
            java.io.File(root, "history/${version.id}.gz").writeText("corrupt")
            val newBytes = byteArrayOf(1, 2, 3)
            fs.resolve("image.bin").writeBytes(newBytes)
            assertEquals(1, store.rewind("session", "turn", fs).failed)
            assertArrayEquals(newBytes, fs.resolve("image.bin").openInputStream()!!.use { it.readBytes() })
            assertEquals(1, rows.size)
        } finally { root.deleteRecursively() }
    }

    @Test fun `nonempty directory is refused before a destructive tool can run`() = runBlocking {
        val root = java.nio.file.Files.createTempDirectory("folder-checkpoint").toFile()
        try {
            val rows = mutableListOf<CheckpointEntity>()
            val (store, fs) = realFixture(root, rows)
            fs.resolve("tree/nested/file").writeBytes(byteArrayOf(0, -1))
            assertTrue(runCatching { store.snapshot("session", "turn", fs, "tree") }.isFailure)
            assertTrue(rows.isEmpty())
            assertArrayEquals(byteArrayOf(0, -1), fs.resolve("tree/nested/file").openInputStream()!!.use { it.readBytes() })
        } finally { root.deleteRecursively() }
    }

    @Test fun `verified empty local directory is restored but legacy directory is not guessed`() = runBlocking {
        val root = java.nio.file.Files.createTempDirectory("empty-checkpoint").toFile()
        try {
            val rows = mutableListOf<CheckpointEntity>()
            val (store, fs) = realFixture(root, rows)
            fs.resolve("empty").mkdirs()
            store.snapshot("session", "turn", fs, "empty")
            assertTrue(fs.resolve("empty").deleteVerifiedEmptyDirectory())
            assertEquals(1, store.rewind("session", "turn", fs).restored)
            assertTrue(fs.resolve("empty").isDirectory)
            rows.add(checkpoint("old").copy(contentB64 = "", wasDirectory = true))
            assertEquals(1, store.rewind("session", "turn", fs).failed)
            assertFalse(fs.resolve("old").exists)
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
                "insertCheckpoint" -> { rows.add(args[0] as CheckpointEntity); Unit }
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
