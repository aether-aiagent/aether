package com.aether.app.ui.chat

/** An Undo offer belongs only to the run observed ending, never to old history. */
internal data class FileChangeOffer(val sessionId: String, val turnId: String) {
    fun isCurrent(sessionId: String?, busy: Boolean, checkpoints: Set<String>): Boolean =
        !busy && this.sessionId == sessionId && turnId in checkpoints
}

internal class CheckpointCompletionTracker {
    private var active: FileChangeOffer? = null
    private var eligible = false
    private val offered = linkedSetOf<FileChangeOffer>()
    fun reset() { active = null; eligible = false }
    fun observe(sessionId: String?, running: Boolean, turnId: String?, knownCheckpoints: Set<String>): FileChangeOffer? {
        if (sessionId == null) { reset(); return null }
        if (running) {
            val next = turnId?.takeIf { it.isNotBlank() }?.let { FileChangeOffer(sessionId, it) }
            if (active != next) { active = next; eligible = next != null && next.turnId !in knownCheckpoints }
            return null
        }
        val finished = active?.takeIf { eligible && it.sessionId == sessionId }
        reset()
        return finished
    }
    fun afterRefresh(candidate: FileChangeOffer?, sessionId: String?, checkpoints: Set<String>): FileChangeOffer? {
        if (candidate == null || !candidate.isCurrent(sessionId, false, checkpoints) || !offered.add(candidate)) return null
        if (offered.size > 128) offered.remove(offered.first())
        return candidate
    }
}
