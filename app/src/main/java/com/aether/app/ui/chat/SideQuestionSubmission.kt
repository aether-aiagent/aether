package com.aether.app.ui.chat

/** Opening an activity panel is not the same as handing over a draft. */
internal enum class SideQuestionSubmission {
    OPENED, BUSY, SUBMITTED, UNAVAILABLE;

    val consumesSlashDraft: Boolean get() = this == OPENED || this == SUBMITTED
}

internal fun sideQuestionSubmission(question: String, running: Boolean): SideQuestionSubmission = when {
    question.isBlank() -> SideQuestionSubmission.OPENED
    running -> SideQuestionSubmission.BUSY
    else -> SideQuestionSubmission.SUBMITTED
}
