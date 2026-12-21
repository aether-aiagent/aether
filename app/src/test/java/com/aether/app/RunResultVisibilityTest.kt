package com.aether.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RunResultVisibilityTest {
    private val visibility = RunResultVisibility()
    private val reply = RunResultNotification(
        sessionId = "chat-a", title = "Chat", ok = true, summary = "Run finished",
        redundantWithOpenTranscript = true,
    )

    @Test fun openSameTranscriptSilencesOnlyItsReply() {
        visibility.track("chat-a") { true }
        assertFalse(visibility.shouldPost(reply))
        assertTrue(visibility.shouldPost(reply.copy(sessionId = "chat-b")))
    }

    @Test fun backgroundOrObscuredChatDoesNotSilenceReply() {
        var visible = true
        visibility.track("chat-a") { visible }
        assertFalse(visibility.shouldPost(reply))
        visible = false
        assertTrue(visibility.shouldPost(reply))
    }

    @Test fun removingOldRegistrationDoesNotRemoveTheNewOne() {
        val oldRegistration = visibility.track("chat-a") { true }
        val newRegistration = visibility.track("chat-a") { true }
        oldRegistration()
        assertFalse(visibility.shouldPost(reply))
        newRegistration()
        assertTrue(visibility.shouldPost(reply))
    }

    @Test fun aRememberedButUnmountedChatDoesNotSilenceReply() {
        assertTrue(visibility.shouldPost(reply))
    }

    @Test fun errorsSubagentsAndOtherTaskAlertsArePreserved() {
        visibility.track("chat-a") { true }
        assertTrue(visibility.shouldPost(reply.copy(ok = false)))
        assertTrue(visibility.shouldPost(reply.copy(subagentCallId = "delegate")))
        assertTrue(visibility.shouldPost(reply.copy(redundantWithOpenTranscript = false)))
    }
}
