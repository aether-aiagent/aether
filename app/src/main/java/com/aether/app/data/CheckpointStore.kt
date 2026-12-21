package com.aether.app.data

import com.aether.app.data.db.CheckpointEntity
import com.aether.app.data.db.AetherDao
import com.aether.app.data.db.TurnFirstPojo
import com.aether.app.workspace.WorkspaceFs
import com.aether.app.workspace.FsNode
import java.io.ByteArrayOutputStream
import java.util.Base64
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Stores pre-modification file snapshots so a turn can be rewound.
 * File payloads are Base64 of the original bytes; the opaque row ID marks the
 * format without changing Room's schema or the text diff preview's encoding.
 */
class CheckpointStore(private val dao: AetherDao, val history: WorkspaceFileHistory? = null) {
    private val snapshotLock = Mutex()

    suspend fun saveVersion(sessionId: String, workspace: WorkspaceFs, path: String, reason: String, recordMissing: Boolean = false) {
        history?.record(sessionId, workspace, path, reason, recordMissing)
    }

    /** Capture the "before" state of [relPath] in [sessionId]'s workspace. */
    suspend fun snapshot(
        sessionId: String,
        turnId: String,
        workspace: WorkspaceFs,
        relPath: String,
    ) = snapshotLock.withLock {
        val node = workspace.resolve(relPath)
        node.checkRewindTarget()
        // Qualify against the resolver, not the raw tool spelling (./file and
        // file are one checkpoint). Verify that this key can be resolved later
        // under all the same path/grant checks, including for bound workspaces.
        val key = node.relPath
        val canonical = workspace.resolve(key)
        check(canonical.relPath == key) { "Cannot make a stable checkpoint for $relPath" }
        canonical.checkRewindTarget()
        val exists = node.exists
        // A directory row cannot represent any of its descendants. Check even if
        // this turn first created the path and has already checkpointed it.
        check(!exists || node.isFile) {
            "Cannot checkpoint a directory or special file: $relPath. Edit or remove its files individually."
        }
        val matching = dao.checkpointsForTurn(sessionId, turnId).filter { saved ->
            saved.relPath == key || workspace.resolve(saved.relPath).relPath == key
        }
        check(matching.size <= 1) { "Multiple earlier checkpoints refer to $key; recover from file history instead" }
        val prior = matching.singleOrNull()
        if (prior != null && prior.existedBefore) {
            check(!prior.wasDirectory) { "The previous checkpoint has no directory contents" }
            payload(prior) // A legacy, ambiguous snapshot cannot protect another edit.
        }
        val bytes = if (prior == null && exists) readFileBytes(node) else null
        saveVersion(sessionId, workspace, key, "before edit")
        if (prior != null) return@withLock // keep the earliest, pre-turn state
        dao.insertCheckpoint(
            CheckpointEntity(
                id = RAW_ID_PREFIX + UUID.randomUUID(),
                sessionId = sessionId,
                turnId = turnId,
                relPath = key,
                contentB64 = bytes?.let { Base64.getEncoder().encodeToString(it) }.orEmpty(),
                existedBefore = exists,
                wasDirectory = false,
                createdAt = System.currentTimeMillis(),
            )
        )
    }

    // Room reads a checkpoint as one CursorWindow row. Keep its Base64 text
    // below 1 MiB rather than writing a row that Android cannot read for Undo.
    private companion object {
        const val RAW_ID_PREFIX = "bytes-v2:"
        const val MAX_BYTES = 720 * 1024
        fun readFileBytes(node: FsNode): ByteArray {
            val length = node.length
            check(node.isFile && length in 0L..MAX_BYTES.toLong()) { "File is too large or cannot be backed up safely (720 KiB limit)" }
            return checkNotNull(node.openInputStream()) { "Cannot read file for undo" }.use { input ->
                val out = ByteArrayOutputStream()
                val buffer = ByteArray(8192)
                while (true) {
                    val n = input.read(buffer)
                    if (n < 0) break
                    check(n > 0 && out.size() + n <= MAX_BYTES) { "File could not be read within the undo limit" }
                    out.write(buffer, 0, n)
                }
                check(out.size().toLong() == length) { "File length changed or the read was incomplete" }
                out.toByteArray()
            }
        }

        fun payload(cp: CheckpointEntity): ByteArray {
            check(cp.contentB64.length <= (MAX_BYTES + 2) / 3 * 4) { "Checkpoint is too large to verify" }
            val raw = Base64.getDecoder().decode(cp.contentB64)
            if (!cp.id.startsWith(RAW_ID_PREFIX)) {
                // Older versions decoded to UTF-8 before making the snapshot.
                // A replacement character can mean that the original bytes were lost.
                val text = Charsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(raw)).toString()
                check('\uFFFD' !in text) { "Legacy text checkpoint may have lost bytes; recover from file history instead" }
            }
            return raw
        }
    }

    suspend fun turnsWithCheckpoints(sessionId: String): Set<String> =
        dao.turnsWithCheckpoints(sessionId).toSet()

    /** Checkpointed turns in chronological order (earliest snapshot first). */
    suspend fun turnsOrdered(sessionId: String): List<TurnFirstPojo> =
        dao.checkpointTurnsOrdered(sessionId)

    /** All checkpoints for the given turns (any order). */
    suspend fun entitiesForTurns(sessionId: String, turnIds: List<String>): List<CheckpointEntity> =
        turnIds.flatMap { dao.checkpointsForTurn(sessionId, it) }

    /**
     * Restore the workspace to its state before [turnId]: replay that turn's
     * snapshots, then drop only those restored successfully. Returns how many paths restored cleanly and
     * how many failed (failures were previously silent, the UI now reports
     * them so "undo" can't quietly lie). [RewindResult.paths] lists every
     * restored relPath so callers can refresh derived state. [RewindResult.failedPaths]
     * lists the checkpoints retained for a retry.
     */
    suspend fun rewind(sessionId: String, turnId: String, workspace: WorkspaceFs): RewindResult {
        val checkpoints = dao.checkpointsForTurn(sessionId, turnId)
        // Old builds could capture several aliases for the same path. There is
        // no reliable winner (creation timestamps can tie). Do not write any
        // member of such a group or consume its rows.
        val locations = checkpoints.associateWith { cp ->
            try { workspace.resolve(cp.relPath).relPath }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { null }
        }
        val duplicates = locations.values.filterNotNull().groupingBy { it }.eachCount()
            .filterValues { it > 1 }.keys

        // Back up every current file that could be restored before consuming
        // any checkpoint. A failed backup leaves the entire turn untouched.
        if (history != null) locations.forEach { (cp, key) ->
            if (key != null && key !in duplicates) {
                workspace.resolve(cp.relPath).checkRewindTarget()
                saveVersion(sessionId, workspace, key, "before rewind")
            }
        }
        var restored = 0
        var failed = 0
        val paths = LinkedHashSet<String>()
        val failedPaths = LinkedHashSet<String>()
        // A child created by the turn must be removed before its new parent.
        val ordered = checkpoints.sortedByDescending { cp -> (locations[cp] ?: cp.relPath).count { it == '/' } }
        ordered.forEach { cp ->
            val key = locations[cp]
            if (key == null || key in duplicates) {
                failed++
                failedPaths += cp.relPath
                return@forEach
            }
            val ok = runCatching {
                val node = workspace.resolve(cp.relPath)
                check(node.relPath == key) { "Checkpoint path changed during rewind" }
                node.checkRewindTarget()
                when {
                    !cp.existedBefore -> if (node.exists) {
                        check(node.isDirectory || node.isFile) { "Not a regular file or directory" }
                        check(node.deleteForRewind() && !workspace.resolve(cp.relPath).exists) {
                            "Could not safely remove ${cp.relPath}"
                        }
                    }
                    cp.wasDirectory -> error("This old checkpoint did not save directory contents; recover descendants from backup")
                    else -> {
                        val expected = payload(cp)
                        check(!node.exists || node.isFile) { "Target is not a regular file" }
                        node.writeBytes(expected)
                        // SAF and SSH nodes may cache their original type/existence.
                        // Re-resolve after a write so verification reads the new file.
                        check(readFileBytes(workspace.resolve(cp.relPath)).contentEquals(expected)) {
                            "Restored bytes could not be verified"
                        }
                    }
                }
                saveVersion(sessionId, workspace, key, "after rewind", recordMissing = true)
            }.onFailure { if (it is CancellationException) throw it }.isSuccess
            if (ok) {
                dao.deleteCheckpoint(cp)
                restored++
                paths += key
            } else {
                failed++
                failedPaths += cp.relPath
            }
        }
        return RewindResult(restored, failed, paths, failedPaths)
    }

    data class RewindResult(
        val restored: Int,
        val failed: Int,
        val paths: Set<String> = emptySet(),
        val failedPaths: Set<String> = emptySet(),
    )

    suspend fun clearSession(sessionId: String) {
        dao.deleteCheckpoints(sessionId)
    }
}
