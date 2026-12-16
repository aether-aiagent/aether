package com.aether.app.ui.chat

import org.junit.Assert.*
import org.junit.Test

class ContextBudgetTest {
    @Test fun noReadingIsNotAnEmptyWindow() {
        val budget = ContextBudget(100, null, 0)
        assertNull(budget.remaining)
        assertNull(budget.used)
    }

    @Test fun estimateAfterCompactionOverridesOldRequest() {
        val budget = ContextBudget(100, 25, 99)
        assertTrue(budget.estimated)
        assertEquals(75L, budget.remaining)
        assertEquals(.25f, budget.fraction, 0f)
        assertEquals(100L, ContextBudget(100, 0, 99).remaining)
    }

    @Test fun previousInputIsNotAnEstimate() {
        val budget = ContextBudget(100, null, 100)
        assertFalse(budget.estimated)
        assertEquals(0L, budget.remaining)
        assertEquals(0L, budget.excess)
    }

    @Test fun shrinkingLimitClampsGaugeNotReading() {
        val budget = ContextBudget(100, -1, Long.MAX_VALUE)
        assertEquals(0L, budget.remaining)
        assertEquals(Long.MAX_VALUE - 100, budget.excess)
        assertEquals(1f, budget.fraction, 0f)
    }
}
