package com.aether.app.ui.settings

import java.io.ByteArrayInputStream
import java.io.InputStream
import java.nio.charset.CharacterCodingException
import org.junit.Assert.*
import org.junit.Test

class LocalRecipeDocumentTest {
    @Test fun exactByteLimitAndShortReads() {
        val text = "Пример 🛠"
        val bytes = ("\uFEFF" + text).toByteArray()
        val provider = object : ByteArrayInputStream(bytes) {
            override fun available() = 0
            override fun read(b: ByteArray, off: Int, len: Int) = super.read(b, off, minOf(1, len))
        }
        assertEquals(text, readRecipeDocument(provider, bytes.size))
        assertThrows(IllegalArgumentException::class.java) {
            readRecipeDocument(bytes.inputStream(), bytes.size - 1)
        }
    }

    @Test fun boundedReadRejectsOversizeBeforeConsumingRemainder() {
        val bytes = ByteArray(100_000).inputStream()
        assertThrows(IllegalArgumentException::class.java) { readRecipeDocument(bytes, 32_768) }
        assertEquals(100_000 - 32_769, bytes.available())
    }

    @Test fun rejectsMalformedUtf8AndNoProgressStream() {
        assertThrows(CharacterCodingException::class.java) {
            readRecipeDocument(byteArrayOf(0xC3.toByte(), 0x28).inputStream(), 8)
        }
        val stuck = object : InputStream() {
            override fun read() = -1
            override fun read(b: ByteArray, off: Int, len: Int) = 0
        }
        assertThrows(IllegalArgumentException::class.java) { readRecipeDocument(stuck, 8) }
    }

    @Test fun exactReviewEscapesInvisibleCharactersAndDistinguishesLiteralSlashes() {
        assertEquals("\"\"", recipeLiteral(""))
        assertEquals("\"  \\r\\n\\t\\\\n\\\"Ё\\u202e\\u200b\\u00a0 \"",
            recipeLiteral("  \r\n\t\\n\"Ё\u202e\u200b\u00a0 "))
        assertNotEquals(recipeLiteral("\n"), recipeLiteral("\\n"))
    }
}
