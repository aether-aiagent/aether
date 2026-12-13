package com.aether.app.ui.chat

import org.junit.Assert.*
import org.junit.Test

class CodingWorkflowsTest {
    @Test fun allWorkflowsResolveAndKeepUserText() {
        assertEquals(16, CodingWorkflows.entries.size)
        assertEquals(16, CodingWorkflows.entries.map { it.command }.toSet().size)
        for (entry in CodingWorkflows.entries) {
            assertEquals(entry.instruction, VisualCommands.instruction(entry.command))
            val resolved = SlashCommands.resolve("${entry.command} check my project", emptySet(), emptyMap()) { null }
            assertEquals(SlashCommands.Kind.VISUAL, resolved.kind)
            assertTrue(resolved.agentText.orEmpty().contains("check my project"))
        }
    }

    @Test fun emptyWorkflowUsesProjectContextInsteadOfInventingExample() {
        val resolved = SlashCommands.resolve("/build", emptySet(), emptyMap()) { null }
        assertTrue(resolved.agentText.orEmpty().contains("current project"))
        assertFalse(resolved.agentText.orEmpty().contains("Choose a useful example"))
    }

    @Test fun palettePreservesDraftAndReplacesPreviousWorkflow() {
        assertEquals("/build ", CodingWorkflows.prefill("/build", ""))
        assertEquals("/debug inspect the crash", CodingWorkflows.prefill("/debug", "/build inspect the crash"))
        assertEquals("/api implement login", CodingWorkflows.prefill("/api", "implement login"))
        assertEquals("/docs check /sdcard/path", CodingWorkflows.prefill("/docs", "check /sdcard/path"))
        assertNull(CodingWorkflows.instruction("/unknown"))
    }
}
