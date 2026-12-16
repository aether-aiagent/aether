package com.aether.app.ui.chat.components

import org.junit.Assert.*
import org.junit.Test

class PlanPrecheckTest {
    @Test fun lines() {
        val h = planPrecheck("Title\r\n1. Build\r\n- [ ]\r\n2) Build\r\n* " + "z".repeat(501))
        assertEquals(listOf(3), h.empty)
        assertEquals(listOf(4 to 2), h.repeated)
        assertEquals(listOf(5), h.long)
    }
    @Test fun evidence() {
        val h = planPrecheck("~~~sql\nDROP TABLE example\n-\n~~~\nНе УДАЛИТЬ\nDeleteable")
        assertTrue(h.empty.isEmpty())
        assertEquals(listOf(5 to "УДАЛИТЬ"), h.mentions)
    }
    @Test fun bounds() {
        assertTrue(planPrecheck(" \n").blank)
        val h = planPrecheck("- do\n".repeat(8000))
        assertTrue(h.partial)
        assertEquals(3, h.repeated.size)
        assertFalse(h.blank)
    }
}
