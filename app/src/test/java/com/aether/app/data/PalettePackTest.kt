package com.aether.app.data

import java.io.ByteArrayInputStream
import java.io.InputStream
import kotlin.math.pow
import org.junit.Assert.*
import org.junit.Test

class PalettePackTest {
    private val sample = """{"format":"aether.palette.v1","name":"Графит","primary":"#D4d4d4"}"""

    private fun read(text: String) = PalettePack.read(text.byteInputStream())
    private fun reject(text: String) {
        assertThrows(IllegalArgumentException::class.java) { read(text) }
    }

    @Test fun minimalUnicodeAndReorderedFields() {
        assertEquals(PalettePack("Графит", 0xFFD4D4D4, null, null), read(sample))
        val full = """
            {
                "secondary": "#001122",
                "name": "Graphite Light_v1.2",
                "tertiary": "#FFffff",
                "format": "aether.palette.v1",
                "primary": "#000000"
            }
        """.trimIndent()
        assertEquals(PalettePack("Graphite Light_v1.2", 0xFF000000, 0xFF001122, 0xFFFFFFFF), read(full))
    }

    @Test fun rejectsUnknownAndDuplicateKeysAndMissingValues() {
        listOf("", "{}", "[]", sample + sample, sample + " ", sample + "\u0000").forEach {
            if (it == sample + " ") assertEquals(read(sample), read(it)) else reject(it)
        }
        listOf("id", "script", "url", "format", "primary", "name", "permissions").forEach { key ->
            reject(sample.dropLast(1) + ""","$key":"#ffffff"}""")
        }
        reject(sample.replace("v1", "v2"))
        reject(sample.replace(""""name":"Графит",""", ""))
        reject(sample.replace(""","primary":"#D4d4d4"""", ""))
        reject(sample.replace(""""#D4d4d4"""", "null"))
        reject(sample.dropLast(1) + ",}")
        reject(sample.dropLast(1) + ""","secondary":{}}""")
        reject(sample.dropLast(1) + ""","tertiary":["#ffffff"]}""")
    }

    @Test fun rejectsMalformedColorsEscapesAndControlCharacters() {
        listOf("00FF00", "#000", "#FFABC123", " #111111", "#abcdef ", "#FFGG00").forEach { color ->
            reject(sample.replace("#D4d4d4", color))
            reject(sample.dropLast(1) + ""","secondary":"$color"}""")
        }
        listOf("", " ", " Графит", "Bad ", "A".repeat(41), "a\u202Eb", "a\nb", """a\u0062""", "a,b", "../a").forEach {
            reject(sample.replace("Графит", it))
        }
        assertEquals(40, read(sample.replace("Графит", "Я".repeat(40))).name.length)
    }

    @Test fun strictUtf8EvenWithInvalidTail() {
        val malformed = sample.encodeToByteArray() + byteArrayOf(0xC0.toByte(), 0x80.toByte())
        assertThrows(java.nio.charset.CharacterCodingException::class.java) { PalettePack.read(malformed.inputStream()) }
    }

    @Test fun boundedReadEvenWhenProviderLiesOrReturnsShortChunks() {
        val exact = sample + " ".repeat(PalettePack.MAX_BYTES - sample.encodeToByteArray().size)
        val short = object : ByteArrayInputStream(exact.encodeToByteArray()) {
            override fun available() = 0
            override fun read(b: ByteArray, off: Int, len: Int) = super.read(b, off, minOf(3, len))
        }
        assertEquals(read(sample), PalettePack.read(short))
        reject(exact + " ")
        val neverEnds = object : InputStream() {
            var count = 0
            override fun read(): Int {
                count++
                check(count <= PalettePack.MAX_BYTES + 1)
                return 32
            }
        }
        assertThrows(IllegalArgumentException::class.java) { PalettePack.read(neverEnds) }
        assertEquals(PalettePack.MAX_BYTES + 1, neverEnds.count)
    }

    @Test fun neutralSeedsPreserveGrayscaleOrderAndContrastAcrossModes() {
        fun luminance(value: Int): Float {
            val x = value / 255.0
            return (if (x <= 0.04045) x / 12.92 else ((x + 0.055) / 1.055).pow(2.4)).toFloat()
        }
        assertFalse(PalettePack.neutral(0xFFEEEEEF))
        assertFalse(PalettePack.neutral(0x00FFFFFF))
        for (dark in listOf(false, true)) {
            var previous = -1
            for (input in 0..255) {
                val seed = 0xFF000000L or (input * 0x010101L)
                val accent = PalettePack.grayAccent(seed, dark)
                assertTrue(PalettePack.neutral(accent))
                val level = (accent and 255).toInt()
                assertTrue(level >= previous)
                previous = level
                val edge = if (dark) 0x28 else 0xE3
                assertTrue(PalettePack.readable(luminance(level), luminance(edge)))
                assertTrue(PalettePack.readable(luminance(level), luminance(if (dark) 0x18 else 255)))
            }
        }
    }

    @Test fun contrastRejectsUnsafeLuminanceInEitherOrder() {
        assertFalse(PalettePack.readable(0.5f, 0.51f))
        assertFalse(PalettePack.readable(0.51f, 0.5f))
        assertFalse(PalettePack.readable(Float.NaN, 0f))
        assertFalse(PalettePack.readable(-1f, 1f))
        assertTrue(PalettePack.readable(1f, 0f))
        assertTrue(PalettePack.readable(0f, 1f))
    }
}
