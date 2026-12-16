package com.aether.app.ui.chat.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ConversationPaletteTest {
    @Test fun messageInkIsWhiteAndPassesNormalTextContrast() {
        assertEquals(Color.White, ConversationPalette.Text)
        assertTextContrast(ConversationPalette.Text, ConversationPalette.User)
        assertTextContrast(ConversationPalette.Text, ConversationPalette.Assistant)
        assertTextContrast(ConversationPalette.Accent, ConversationPalette.Assistant)
    }

    @Test fun cyanActionUsesOnlyThePairedReadableInk() {
        assertTextContrast(ConversationPalette.ActionInk, ConversationPalette.Action)
    }

    @Test fun outgoingMessagesStayBlueAndIncomingMessagesStayNeutral() {
        val user = ConversationPalette.User
        assertTrue(user.blue > user.green && user.green > user.red)
        val assistant = ConversationPalette.Assistant
        assertEquals(assistant.red, assistant.green, 0f)
        assertEquals(assistant.red, assistant.blue, 0f)
    }

    private fun assertTextContrast(ink: Color, fill: Color) {
        val first = ink.luminance()
        val second = fill.luminance()
        val ratio = (maxOf(first, second) + .05f) / (minOf(first, second) + .05f)
        assertTrue("Expected 4.5:1, observed $ratio for $ink on $fill", ratio >= 4.5f)
    }
}
