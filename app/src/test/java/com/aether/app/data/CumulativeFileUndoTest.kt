package com.aether.app.data

import java.io.ByteArrayOutputStream
import java.util.zip.GZIPOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class CumulativeFileUndoTest {
    @Test fun `unknown first baseline survives later known content and recreation`() {
        val first = mergeCumulativeFileChange(null, "chat", "app.kt", 0, 0, true, true, null, 1)
        val second = mergeCumulativeFileChange(first, "chat", "app.kt", 1, 2, true, false, "intermediate", 2)
        val recreated = mergeCumulativeFileChange(second, "chat", "app.kt", 3, 0, false, true, "", 3)
        assertFalse(second.hasBase)
        assertNull(second.baseGzip)
        assertTrue(second.isDeleted)
        assertFalse(recreated.hasBase)
        assertFalse(recreated.isNew)
        assertFalse(recreated.isDeleted)
        assertEquals(4L, recreated.added)
        assertEquals(2L, recreated.removed)
        assertThrows(IllegalStateException::class.java) { cumulativeUndoBaseline(recreated) }
    }

    @Test fun `known first baseline is retained exactly across later edits`() {
        val original = "Привет 👋\r\nhello"
        val first = mergeCumulativeFileChange(null, "chat", "app.kt", 2, 2, true, true, original, 1)
        val second = mergeCumulativeFileChange(first, "chat", "app.kt", 2, 2, true, true, "newer", 2)
        assertSame(first.baseGzip, second.baseGzip)
        assertEquals(original, cumulativeUndoBaseline(second))
    }

    @Test fun `missing file baseline remains distinct from existing empty file`() {
        val absent = mergeCumulativeFileChange(null, "chat", "new.kt", 1, 0, false, true, null, 1)
        val empty = mergeCumulativeFileChange(null, "chat", "empty.kt", 1, 0, true, true, "", 1)
        assertTrue(absent.isNew)
        assertNull(absent.baseGzip)
        assertFalse(empty.isNew)
        assertEquals("", cumulativeUndoBaseline(absent))
        assertEquals("", cumulativeUndoBaseline(empty))
    }

    @Test fun `loss markers and malformed surrogate text never become a baseline`() {
        for (input in listOf("x\uFFFDy", "x\u0000y", "x\uD800y")) {
            val row = mergeCumulativeFileChange(null, "chat", "app.kt", 1, 0, true, true, input, 1)
            assertFalse(row.hasBase)
            assertNull(row.baseGzip)
        }
    }

    @Test fun `strict reader rejects malformed bytes loss markers and incomplete reads`() {
        val text = "one\r\nдва\n🙂"
        val bytes = text.toByteArray(Charsets.UTF_8)
        assertEquals(text, readCumulativeUndoText(bytes.inputStream(), bytes.size.toLong()))
        assertThrows(IllegalStateException::class.java) {
            readCumulativeUndoText(byteArrayOf(0xc3.toByte(), 0x28).inputStream())
        }
        assertThrows(IllegalStateException::class.java) {
            readCumulativeUndoText("a\uFFFD".byteInputStream())
        }
        assertThrows(IllegalStateException::class.java) {
            readCumulativeUndoText(bytes.inputStream(), bytes.size.toLong() + 1)
        }
        assertThrows(IllegalStateException::class.java) {
            readCumulativeUndoText(ByteArray(MAX_CUMULATIVE_UNDO_BYTES + 1).inputStream())
        }
    }

    @Test fun `legacy lossy or oversized compressed baselines never restore`() {
        val original = mergeCumulativeFileChange(null, "chat", "a.kt", 1, 0, true, true, "prior", 1)
        val invalid = listOf(
            "legit or lossy \uFFFD".toByteArray(Charsets.UTF_8),
            byteArrayOf(0xc3.toByte(), 0x28),
            ByteArray(MAX_CUMULATIVE_UNDO_BYTES + 1) { 65 },
        )
        for (bytes in invalid) {
            val stream = ByteArrayOutputStream()
            GZIPOutputStream(stream).use { it.write(bytes) }
            assertThrows(IllegalStateException::class.java) {
                cumulativeUndoBaseline(original.copy(baseGzip = stream.toByteArray()))
            }
        }
        assertThrows(IllegalStateException::class.java) {
            cumulativeUndoBaseline(original.copy(baseGzip = null))
        }
    }
}
