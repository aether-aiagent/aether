package com.aether.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RecentContinuationExcerptTest {
    @Test fun preservesOrderAndSkipsBlankText() {
        assertEquals("USER: earlier\n\nASSISTANT: latest",
            RecentContinuationExcerpt.format(listOf("ASSISTANT: latest", "USER: \t", "USER: earlier")))
    }

    @Test fun truncatesOldestTextWithoutSplittingEmoji() {
        val result = RecentContinuationExcerpt.format(listOf("ASSISTANT: latest", "USER: 😀😀"), 20)
        assertEquals("ASSISTANT: latest", result)
        assertTrue(result.length <= 20)
    }
}
