package com.aether.app.ui

import com.aether.app.data.db.SessionEntity

/** The caller supplies visible sessions from the active Work conversation kind. */
internal fun latestSidebarWork(
    sessions: List<SessionEntity>,
    workspaceId: String?,
    workProjectId: String?,
    archived: Set<String>,
    archivedProjects: Set<String>,
    selectedSessionId: String?,
): SessionEntity? {
    if (workspaceId.isNullOrBlank()) return null
    return sessions.asSequence()
        .filter { session ->
            session.id !in archived && session.projectId == workspaceId &&
                (workProjectId == null || session.workProjectId == workProjectId) &&
                session.workProjectId !in archivedProjects
        }
        .maxWithOrNull(compareBy<SessionEntity>({ it.updatedAt }, { it.createdAt }, { it.id }))
        ?.takeUnless { it.id == selectedSessionId }
}
