package com.aether.app

/** Unique leases handle disposal, overlapping screens, and same-session owners independently. */
internal class ForegroundReplyRegistry {
    private val owners = mutableMapOf<Any, String>()
    fun enter(sessionId: String): AutoCloseable {
        val token = Any()
        synchronized(this) { owners[token] = sessionId }
        return AutoCloseable { synchronized(this) { owners.remove(token) }; Unit }
    }
    fun shouldPost(sessionId: String, ok: Boolean, ordinaryReply: Boolean): Boolean =
        !ok || !ordinaryReply || synchronized(this) { sessionId !in owners.values }
}
internal val foregroundReplyRegistry = ForegroundReplyRegistry()
