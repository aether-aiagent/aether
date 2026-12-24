package com.aether.app.ui.chat
import org.junit.Assert.*
import org.junit.Test
class CheckpointCompletionTrackerTest {
    @Test fun oldCheckpointIsNotOfferedAfterPlainReply() {
        val t = CheckpointCompletionTracker()
        assertNull(t.observe("chat", true, "plain", setOf("old")))
        val candidate = t.observe("chat", false, null, setOf("old"))
        assertEquals(FileChangeOffer("chat", "plain"), candidate)
        assertNull(t.afterRefresh(candidate, "chat", setOf("old")))
    }
    @Test fun usesCheckpointRefreshRatherThanBusyTransitionOrAssistantMessage() {
        val t = CheckpointCompletionTracker()
        t.observe("chat", true, "new", setOf("old"))
        val candidate = t.observe("chat", false, null, setOf("old"))
        assertEquals(FileChangeOffer("chat", "new"), t.afterRefresh(candidate, "chat", setOf("old", "new")))
        assertNull(t.afterRefresh(candidate, "chat", setOf("old", "new")))
        assertNull(t.observe("chat", false, null, setOf("old", "new")))
    }
    @Test fun sessionSwitchAndKnownCheckpointResumeDoNotReoffer() {
        val t = CheckpointCompletionTracker()
        t.observe("first", true, "one", emptySet())
        assertNull(t.observe("second", false, null, setOf("one")))
        t.observe("second", true, "old", setOf("old"))
        assertNull(t.observe("second", false, null, setOf("old")))
    }
    @Test fun lateRefreshAndStaleTapCannotTargetOtherSession() {
        val t = CheckpointCompletionTracker()
        t.observe("first", true, "one", emptySet())
        val candidate = t.observe("first", false, null, emptySet())
        assertNull(t.afterRefresh(candidate, "second", setOf("one")))
        val offer = checkNotNull(candidate)
        assertTrue(offer.isCurrent("first", false, setOf("one")))
        assertFalse(offer.isCurrent("second", false, setOf("one")))
        assertFalse(offer.isCurrent("first", true, setOf("one")))
        assertFalse(offer.isCurrent("first", false, emptySet()))
    }
}
