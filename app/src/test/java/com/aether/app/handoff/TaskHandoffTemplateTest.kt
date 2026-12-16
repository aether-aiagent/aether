package com.aether.app.handoff

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TaskHandoffTemplateTest {
    @Test fun insertsSectionsInBlankDraft() {
        assertEquals("Goal:\n\n\nNext:\n", appendHandoffTemplate("", listOf("Goal", "Next")))
    }

    @Test fun keepsExistingDraftAndRoundTripsThroughPortableFormat() {
        val draft = "Уже сделано\nВажное решение"
        val result = appendHandoffTemplate(draft, listOf("Следующий шаг"))!!
        assertEquals("$draft\n\nСледующий шаг:\n", result)
        val handoff = TaskHandoff("Demo", result)
        assertEquals(handoff, TaskHandoff.read(handoff.encode().byteInputStream()))
    }

    @Test fun rejectsTemplateRatherThanTruncatingDraft() {
        assertNull(appendHandoffTemplate("a".repeat(TaskHandoff.TASK_LIMIT), listOf("Goal")))
    }
}
