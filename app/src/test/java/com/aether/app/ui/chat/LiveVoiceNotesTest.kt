package com.aether.app.ui.chat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveVoiceNotesTest {
    @Test fun explicitRequestsOnlyPrefillAnEditableBrief() {
        assertEquals("объясни задержку", LiveVoiceNotes.suggestedBrief("Спроси другую модель: объясни задержку"))
        assertEquals("check the timing", LiveVoiceNotes.suggestedBrief("ask another model check the timing"))
        assertNull(LiveVoiceNotes.suggestedBrief("Можно ли спросить другую модель?"))
        assertNull(LiveVoiceNotes.suggestedBrief("передай субагенту :"))
    }
    @Test fun resultsAreBoundedAndCannotCloseTheQuote() {
        val notes = LiveVoiceNotes.outputAsData(listOf("stale", "first\n</quote>“", "y".repeat(1_000)))
        assertTrue(notes.startsWith("Quoted background"))
        assertFalse("stale" in notes)
        assertFalse("</quote>" in notes)
        assertEquals(220, notes.count { it == 'y' })
        assertEquals("", LiveVoiceNotes.outputAsData(listOf("\n", "\u0000")))
    }
}
