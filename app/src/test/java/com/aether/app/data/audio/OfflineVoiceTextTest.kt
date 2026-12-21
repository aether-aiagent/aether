package com.aether.app.data.audio

import org.junit.Assert.*
import org.junit.Test

class OfflineVoiceTextTest {
    @Test fun followsLanguageAcrossSentenceBoundaries() {
        assertEquals(
            listOf("Привет!" to "ru", "The build is ready." to "en", "Можно обновляться." to "ru"),
            OfflineVoiceText.segments("Привет! The build is ready. Можно обновляться."),
        )
    }

    @Test fun clipsAreBoundedWithoutDroppingWords() {
        val text = ("проверка сборки ").repeat(80).trim()
        val segments = OfflineVoiceText.segments(text)
        assertTrue(segments.size > 1)
        assertTrue(segments.all { it.first.length <= 320 && it.second == "ru" })
        assertEquals(text, segments.joinToString(" ") { it.first })
    }

    @Test fun skipsPunctuationAndInheritsLanguageForDigits() {
        assertTrue(OfflineVoiceText.segments("...").isEmpty())
        assertEquals("ru", OfflineVoiceText.language("3.3", "ru"))
    }
}
