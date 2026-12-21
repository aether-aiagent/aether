package com.aether.app

/** A completed-run notification. */
data class RunResultNotification(
    val sessionId: String,
    val title: String,
    val ok: Boolean,
    val summary: String,
    val notificationTitle: String? = null,
    val subagentCallId: String? = null,
    /** Ordinary replies already shown in the open transcript don't need a second alert. */
    val redundantWithOpenTranscript: Boolean = false,
)

/** Tracks on-screen transcripts, not the last chat remembered in settings. */
internal class RunResultVisibility {
    private class Transcript(val sessionId: String, val onScreen: () -> Boolean)
    private val transcripts = mutableSetOf<Transcript>()

    /** The returned callback removes only this registration, including during navigation transitions. */
    fun track(sessionId: String, onScreen: () -> Boolean): () -> Unit {
        val transcript = Transcript(sessionId, onScreen)
        synchronized(transcripts) { transcripts.add(transcript) }
        return { synchronized(transcripts) { transcripts.remove(transcript) } }
    }

    fun shouldPost(result: RunResultNotification): Boolean {
        // Critical/follow-up alerts and results not represented as an ordinary reply are not duplicates.
        if (!result.ok || result.subagentCallId != null || !result.redundantWithOpenTranscript) return true
        val matching = synchronized(transcripts) { transcripts.filter { it.sessionId == result.sessionId } }
        return matching.none { it.onScreen() }
    }
}
