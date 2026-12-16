package com.aether.app.ui

import com.aether.app.data.db.SessionEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MobileResumeWorkTest {
    private fun chat(id: String, updated: Long, workspace: String = "active", project: String? = "work") =
        SessionEntity(id, id, 0, updated, projectId = workspace, workProjectId = project)

    @Test fun onlyCurrentWorkspaceAndProjectCanWin() {
        val sessions = listOf(chat("otherWorkspace", 9, "other"), chat("older", 1), chat("matching", 2),
            chat("otherProject", 8, project = "another"), chat("archived", 7))
        assertEquals("matching", latestSidebarWork(sessions, "active", "work", setOf("archived"), emptySet(), null)?.id)
    }

    @Test fun hidesWhenNotNeededOrWorkspaceUnknown() {
        val sessions = listOf(chat("old", 1), chat("alreadyOpen", 2))
        assertNull(latestSidebarWork(sessions, null, null, emptySet(), emptySet(), null))
        assertNull(latestSidebarWork(sessions, "active", null, emptySet(), emptySet(), "alreadyOpen"))
        assertNull(latestSidebarWork(sessions, "active", null, emptySet(), setOf("work"), null))
    }

    @Test fun independentWorkChatsRemainEligibleWithoutSelectedProject() {
        val sessions = listOf(chat("personalWork", 4, project = null), chat("project", 3))
        assertEquals("personalWork", latestSidebarWork(sessions, "active", null, emptySet(), emptySet(), null)?.id)
    }
}
