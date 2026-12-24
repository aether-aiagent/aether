package com.aether.app.data

import com.aether.app.data.db.CheckpointEntity
import com.aether.app.data.db.AetherDao
import com.aether.app.data.db.TurnFirstPojo
import com.aether.app.workspace.FsNode
import com.aether.app.workspace.WorkspaceFs
import java.util.Base64
import java.util.UUID

/**
 * Stores pre-modification file snapshots so a turn can be rewound.
 * New snapshots refer to authenticated-by-hash raw bytes in private file history.
 * Old text snapshots cannot certify original bytes and must not overwrite files.
 */
class CheckpointStore(private val dao: AetherDao, val history: WorkspaceFileHistory? = null) {

    suspend fun saveVersion(sessionId: String, workspace: WorkspaceFs, path: String, reason: String, recordMissing: Boolean = false) {
        history?.record(sessionId, workspace, path, reason, recordMissing)
    }

    /** Capture the "before" state of [relPath] in [sessionId]'s workspace. */
    suspend fun snapshot(
        sessionId: String,
        turnId: String,
        workspace: WorkspaceFs,
        relPath: String,
    ) {
        val node = workspace.resolve(relPath)
        // Check directory safety even if an earlier operation already has a row.
        // A recursive delete or move could otherwise destroy children not present
        // in that row. Fail before the tool runs, rather than claim partial Undo.
        val existed = node.exists
        val directory = existed && node.isDirectory
        if (directory) check(node.isVerifiedEmptyDirectory()) {
            "Cannot save Undo for a nonempty or unverifiable directory: $relPath"
        }
        if (existed && !directory) check(node.isFile) { "Cannot checkpoint special file: $relPath" }
        val prior = dao.checkpointsForTurn(sessionId, turnId).firstOrNull { it.relPath == relPath }
        if (prior != null) check(supported(prior)) { "Legacy checkpoint needs manual recovery before another edit" }
        // Also preserve intermediate pre-edit versions. The per-turn row itself
        // always retains the earliest state.
        val version = if (existed && !directory) backupCurrent(sessionId, workspace, relPath, "before edit") else null
        if (prior != null) return

        val content = when {
            !existed -> MISSING
            directory -> EMPTY_DIRECTORY
            history != null -> HISTORY_PREFIX + requireNotNull(version).id
            else -> encodeInline(readBounded(node, INLINE_LIMIT))
        }
        dao.insertCheckpoint(
            CheckpointEntity(
                id = UUID.randomUUID().toString(),
                sessionId = sessionId,
                turnId = turnId,
                relPath = relPath,
                contentB64 = content,
                existedBefore = existed,
                wasDirectory = directory,
                createdAt = System.currentTimeMillis(),
            )
        )
    }

    private suspend fun backupCurrent(sessionId: String, workspace: WorkspaceFs, path: String, reason: String): FileVersion? {
        val store = history ?: return null
        val node = workspace.resolve(path)
        if (!node.exists || !node.isFile) return null
        val version = requireNotNull(store.recordCheckpointVersion(sessionId, workspace, path, reason)) {
            "Could not save file history for $path"
        }
        // A deduplicated backup must also be readable and intact before overwrite.
        store.readCheckpointVersion(sessionId, workspace, path, version.id)
        return version
    }

    private fun supported(cp: CheckpointEntity): Boolean = when {
        !cp.existedBefore -> !cp.wasDirectory && cp.contentB64 in setOf(MISSING, "")
        cp.wasDirectory -> cp.contentB64 == EMPTY_DIRECTORY
        else -> cp.contentB64.startsWith(HISTORY_PREFIX) || cp.contentB64.startsWith(INLINE_PREFIX)
    }

    /** Obtain the exact prior bytes for Undo or a read-only diff. No legacy guesswork. */
    suspend fun snapshotBytes(checkpoint: CheckpointEntity, workspace: WorkspaceFs, maxBytes: Int = FILE_LIMIT): ByteArray {
        require(checkpoint.existedBefore && !checkpoint.wasDirectory)
        val document = checkpoint.contentB64
        val bytes = when {
            document.startsWith(HISTORY_PREFIX) -> requireNotNull(history) { "File history unavailable" }
                .readCheckpointVersion(checkpoint.sessionId, workspace, checkpoint.relPath,
                    document.removePrefix(HISTORY_PREFIX), maxBytes)
            document.startsWith(INLINE_PREFIX) -> {
                val encoded = document.removePrefix(INLINE_PREFIX)
                val digest = encoded.substringBefore(':')
                val encodedBytes = encoded.substringAfter(':', "")
                check(encodedBytes.length <= ((INLINE_LIMIT + 2) / 3) * 4) { "Invalid checkpoint size" }
                val data = Base64.getDecoder().decode(encodedBytes)
                check(data.size <= INLINE_LIMIT && WorkspaceFileHistory.hash(data) == digest) { "Checkpoint failed its integrity check" }
                data
            }
            else -> error("Legacy text checkpoint cannot certify the original file. Use File History to inspect and restore an exact saved version.")
        }
        check(bytes.size <= maxBytes) { "Checkpoint is too large" }
        return bytes
    }

    /** A text-only change row is not proof that its original file was text. */
    suspend fun requireVerifiedTextBaseline(sessionId: String, workspace: WorkspaceFs, path: String, baseline: String) {
        val normalized = com.aether.app.workspace.normalizeRelPath(path)
        for (turn in turnsOrdered(sessionId)) {
            val checkpoint = dao.checkpointsForTurn(sessionId, turn.turnId).firstOrNull {
                com.aether.app.workspace.normalizeRelPath(it.relPath) == normalized
            } ?: continue
            val exact = snapshotBytes(checkpoint, workspace, maxBytes = 1_000_000)
            check(0.toByte() !in exact && exact.contentEquals(baseline.toByteArray(Charsets.UTF_8))) {
                "Original text could not be verified; inspect the exact copy in File History."
            }
            return
        }
        error("Original text could not be verified; inspect the exact copy in File History.")
    }

    private fun readBounded(node: FsNode, maxBytes: Int): ByteArray {
        check(node.isFile && node.length in 0..maxBytes.toLong()) { "File too large to checkpoint safely" }
        val output = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        requireNotNull(node.openInputStream()) { "Could not read ${node.relPath}" }.use { input ->
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                check(n > 0 && n <= maxBytes - output.size()) { "File exceeds checkpoint size limit" }
                output.write(buffer, 0, n)
            }
        }
        return output.toByteArray()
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
        val unsupported = checkpoints.any { !supported(it) }
        // Existing legacy file/folder rows cannot prove an exact original state.
        // Keep the whole turn untouched, including its history, for manual recovery.
        if (unsupported) return RewindResult(0, checkpoints.size, failedPaths = checkpoints.map { it.relPath }.toSet())
        // Back up every current file before consuming any original checkpoint.
        // A failed backup must leave the entire turn untouched.
        try {
            // Validate every original payload before the first mutation. Read one
            // bounded file at a time so a multi-file turn does not exhaust RAM.
            checkpoints.forEach { cp ->
                if (cp.existedBefore && !cp.wasDirectory) snapshotBytes(cp, workspace)
            }
            checkpoints.forEach { backupCurrent(sessionId, workspace, it.relPath, "before rewind") }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            return RewindResult(0, checkpoints.size, failedPaths = checkpoints.map { it.relPath }.toSet())
        }
        var restored = 0
        var failed = 0
        val paths = LinkedHashSet<String>()
        val failedPaths = LinkedHashSet<String>()
        val ordered = checkpoints.sortedWith(compareBy<com.aether.app.data.db.CheckpointEntity> {
            when { it.wasDirectory -> 0; !it.existedBefore -> 2; else -> 1 }
        }.thenByDescending { it.relPath.count { c -> c == '/' } })
        ordered.forEach { cp ->
            val ok = runCatching {
                val node = workspace.resolve(cp.relPath)
                when {
                    !cp.existedBefore -> if (node.exists) {
                        // Never recursively delete untracked work added to an
                        // agent-created directory by a shell or another chat.
                        val deleted = when {
                            node.isDirectory -> node.deleteVerifiedEmptyDirectory()
                            node.isFile -> node.deleteVerifiedRegularFile()
                            else -> false
                        }
                        check(deleted && !workspace.resolve(cp.relPath).exists) { "Could not safely delete ${cp.relPath}" }
                    }
                    !cp.wasDirectory -> {
                        val data = snapshotBytes(cp, workspace)
                        check(!node.exists || node.isFile) { "Cannot replace a directory or special file" }
                        node.writeBytes(data)
                        val restoredBytes = readBounded(workspace.resolve(cp.relPath), FILE_LIMIT)
                        check(data.contentEquals(restoredBytes)) { "Restored bytes did not match checkpoint" }
                    }
                    // Only a directory verified empty before this turn may be recreated.
                    cp.wasDirectory -> {
                        if (!node.exists) node.mkdirs()
                        check(workspace.resolve(cp.relPath).isDirectory) { "Could not restore directory ${cp.relPath}" }
                    }
                }
                saveVersion(sessionId, workspace, cp.relPath, "after rewind", recordMissing = true)
            }.onFailure { if (it is kotlinx.coroutines.CancellationException) throw it }.isSuccess
            if (ok) {
                dao.deleteCheckpoint(cp)
                restored++
                paths += cp.relPath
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

    companion object {
        private const val MISSING = "undo-v2:missing"
        private const val EMPTY_DIRECTORY = "undo-v2:empty-directory"
        private const val HISTORY_PREFIX = "undo-v2:history:"
        private const val INLINE_PREFIX = "undo-v2:inline:"
        private const val INLINE_LIMIT = 256 * 1024 // Keep SQLite CursorWindow rows small.
        private const val FILE_LIMIT = 32 * 1024 * 1024

        internal fun encodeInline(data: ByteArray): String {
            require(data.size <= INLINE_LIMIT)
            return INLINE_PREFIX + WorkspaceFileHistory.hash(data) + ":" + Base64.getEncoder().encodeToString(data)
        }
    }

    suspend fun clearSession(sessionId: String) {
        dao.deleteCheckpoints(sessionId)
    }
}
