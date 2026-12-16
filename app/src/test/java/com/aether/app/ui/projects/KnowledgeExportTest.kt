package com.aether.app.ui.projects

import org.junit.Assert.*
import org.junit.Test

class KnowledgeExportTest {
    private fun render(n: String?, j: String?) = knowledgeMarkdown(n, j, "Notes", "ADR")
    @Test fun explicitSelection() {
        assertNull(render(null, null))
        assertEquals("# Notes\n\nТекст\n", render("Текст", null))
        assertEquals("# ADR\n\n## now\n    reason\n", render(null, "## now\n    reason"))
    }
    @Test fun preserveWhitespace() {
        assertEquals("# Notes\n\n x  \n\n# ADR\n\n    y\n", render(" x  ", "    y"))
    }
    @Test fun rejectInvalidRatherThanTruncate() {
        assertNull(render(" ", "valid"))
        assertNull(render("x".repeat(8001), null))
        assertNull(render(null, "я".repeat(16385)))
        assertNotNull(render("x".repeat(8000), "я".repeat(16384)))
    }
}
