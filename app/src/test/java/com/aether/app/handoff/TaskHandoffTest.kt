package com.aether.app.handoff

import org.junit.Assert.*
import org.junit.Test

class TaskHandoffTest {
    @Test fun roundTrip() {
        val note = TaskHandoff("Код", "Проверка\nПлан")
        assertEquals(note, TaskHandoff.read(note.encode().replace("\n", "\r\n").byteInputStream()))
    }
    @Test fun rejectUntrusted() {
        for (text in listOf("AETHER-HANDOFF/2\na\n\nx", "AETHER-HANDOFF/1\na\n\npassword = x",
            "AETHER-HANDOFF/1\na\n\n\u202eabc", "AETHER-HANDOFF/1\na\n\n" + "x".repeat(16500))) {
            assertThrows(IllegalArgumentException::class.java) { TaskHandoff.read(text.byteInputStream()) }
        }
    }
    @Test fun lengthBounds() {
        assertThrows(IllegalArgumentException::class.java) { TaskHandoff(" ", "some") }
        assertThrows(IllegalArgumentException::class.java) { TaskHandoff("test", "x".repeat(4001)) }
    }
}
