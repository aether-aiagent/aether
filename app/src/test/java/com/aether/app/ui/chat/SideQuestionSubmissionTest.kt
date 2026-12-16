package com.aether.app.ui.chat

import org.junit.Assert.*
import org.junit.Test

class SideQuestionSubmissionTest {
    @Test fun busyThreadDoesNotConsumeTypedQuestion() {
        val outcome = sideQuestionSubmission("keep my actual question", running = true)
        assertEquals(SideQuestionSubmission.BUSY, outcome)
        assertFalse(outcome.consumesSlashDraft)
    }

    @Test fun bareCommandOnlyOpensThreadAndCanBeCleared() {
        for (running in listOf(false, true)) {
            val outcome = sideQuestionSubmission("  ", running)
            assertEquals(SideQuestionSubmission.OPENED, outcome)
            assertTrue(outcome.consumesSlashDraft)
        }
    }

    @Test fun idleThreadAcceptsQuestion() {
        assertEquals(SideQuestionSubmission.SUBMITTED, sideQuestionSubmission("question", running = false))
        assertFalse(SideQuestionSubmission.UNAVAILABLE.consumesSlashDraft)
    }
}
