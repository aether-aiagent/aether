package com.aether.app
import org.junit.Assert.*
import org.junit.Test
class ForegroundReplyRegistryTest {
    @Test fun onlyMatchingForegroundSuccessfulOrdinaryReplyIsSilent() {
        val registry = ForegroundReplyRegistry()
        assertTrue(registry.shouldPost("a", true, true))
        val visible = registry.enter("a")
        assertFalse(registry.shouldPost("a", true, true))
        assertTrue(registry.shouldPost("b", true, true))
        assertTrue(registry.shouldPost("a", false, true))
        assertTrue(registry.shouldPost("a", true, false))
        visible.close()
        assertTrue(registry.shouldPost("a", true, true))
    }
    @Test fun closingOldLeaseCannotHideNewOwnerAndPauseIsSessionScoped() {
        val registry = ForegroundReplyRegistry()
        val old = registry.enter("a")
        val new = registry.enter("a")
        val other = registry.enter("b")
        old.close(); old.close()
        assertFalse(registry.shouldPost("a", true, true))
        assertFalse(registry.shouldPost("b", true, true))
        new.close()
        assertTrue(registry.shouldPost("a", true, true))
        assertFalse(registry.shouldPost("b", true, true))
        other.close()
        assertTrue(registry.shouldPost("b", true, true))
    }
    @Test fun specialResultsRemainOptOutByDefault() {
        assertFalse(RunResultNotification("a", "Chat", true, "Goal finished").ordinaryReply)
        assertFalse(RunResultNotification("a", "Chat", true, "Scheduled result", notificationTitle = "Schedule").ordinaryReply)
        assertFalse(RunResultNotification("a", "Chat", true, "Delegate", subagentCallId = "s").ordinaryReply)
    }
}
