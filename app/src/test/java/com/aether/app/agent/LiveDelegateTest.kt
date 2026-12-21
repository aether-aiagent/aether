package com.aether.app.agent

import com.aether.app.core.ToolCallData
import com.aether.app.llm.ModelEntry
import com.aether.app.llm.ProviderConfig
import com.aether.app.llm.ProviderType
import org.junit.Assert.*
import org.junit.Test

class LiveDelegateTest {
    private val config = ProviderConfig("voice-target", "Test", ProviderType.OPENAI_COMPAT,
        "https://example.invalid/v1", "exact-model")
    private val target = LiveDelegateTarget(config.id, config.model)

    @Test fun `approved brief is bounded and keeps user-visible text`() {
        assertEquals("Переведи.\nTranslate.", LiveDelegatePolicy.approvedBrief(" Переведи.\nTranslate. "))
        assertNull(LiveDelegatePolicy.approvedBrief(" \n "))
        assertNull(LiveDelegatePolicy.approvedBrief("hey\u0000there"))
        assertNotNull(LiveDelegatePolicy.approvedBrief("x".repeat(LiveDelegatePolicy.MAX_BRIEF_CHARS)))
        assertNull(LiveDelegatePolicy.approvedBrief("x".repeat(LiveDelegatePolicy.MAX_BRIEF_CHARS + 1)))
        assertNull(LiveDelegatePolicy.approvedBrief("authorization: Bearer example-token"))
        assertNull(LiveDelegatePolicy.approvedBrief("sk-ak-" + "0".repeat(32)))
    }

    @Test fun `unknown or non-reasoning models get no fake effort control`() {
        val disabled = ModelEntry(config.model, reasoning = false)
        assertTrue(liveDelegateEffortOptions(config, disabled).isEmpty())
        assertNotNull(LiveDelegatePolicy.options(config, disabled, null, target))
        assertNull(LiveDelegatePolicy.options(config, disabled, null, target.copy(effort = ThinkingLevel.MAX)))
    }

    @Test fun `accepted effort actually forms the selected model request`() {
        val entry = ModelEntry(config.model, reasoning = true, reasoningEfforts = listOf("low", "high"))
        val accepted = liveDelegateEffortOptions(config, entry)
        assertTrue(accepted.any { it.effort == ThinkingLevel.HIGH })
        assertFalse(accepted.any { it.effort == ThinkingLevel.MAX })
        val options = checkNotNull(LiveDelegatePolicy.options(config, entry, null, target.copy(effort = ThinkingLevel.HIGH)))
        assertEquals("high", options.resolveThinking(config).effort)
        assertNull(LiveDelegatePolicy.options(config, entry, null, target.copy(effort = ThinkingLevel.MAX)))
    }

    @Test fun `custom choice is validated and belongs only to this model`() {
        val entry = ModelEntry(config.model, reasoning = true, reasoningEfforts = listOf("low", "high"))
        val custom = CustomReasoningConfig(listOf("Low", "Persistent"))
        val choices = liveDelegateEffortOptions(config, entry, custom)
        assertEquals(listOf("Low", "Persistent"), choices.map { it.label })
        val opts = checkNotNull(LiveDelegatePolicy.options(config, entry, custom, target.copy(customEffort = "PERSISTENT")))
        assertEquals("persistent", opts.resolveThinking(config).customLevel)
        assertNull(opts.resolveThinking(config.copy(model = "other-model")).customLevel)
        assertNull(LiveDelegatePolicy.options(config, entry, custom, target.copy(customEffort = "ultrafast")))
        assertNull(LiveDelegatePolicy.options(config, entry, custom,
            target.copy(effort = ThinkingLevel.HIGH, customEffort = "persistent")))
    }

    @Test fun `regular subagents are never tagged as voice relays`() {
        val existing = SubagentRun("session", "turn", ToolCallData("test", "task", "{}"), "title", "brief",
            config.model, config.id, background = false)
        assertFalse(existing.isLiveDelegate())
        assertTrue(existing.copy(call = existing.call.copy(name = LiveDelegatePolicy.CALL)).isLiveDelegate())
    }
}
