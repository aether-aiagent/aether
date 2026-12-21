package com.aether.app.ui.chat

internal fun responseMotionEnabled(lite: Boolean, durationScale: Float): Boolean =
    !lite && durationScale.isFinite() && durationScale > 0f

/** Local to a mounted answer: saved answers never replay an entrance when scrolled back. */
internal class AnswerSettleGate {
    private var wasStreaming = false

    fun advance(streaming: Boolean, motion: Boolean): Boolean {
        val entering = wasStreaming && !streaming
        wasStreaming = streaming
        return entering && motion
    }
}
