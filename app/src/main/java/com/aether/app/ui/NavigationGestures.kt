package com.aether.app.ui

/** The two actual conversation destinations in the NavHost, not nearby tool routes. */
internal fun isConversationDestination(route: String?): Boolean =
    route == "chat?kind={kind}" || route == "chat/{sessionId}?messageId={messageId}"

/** Settings and editing surfaces own their swipes; normal workspace navigation stays available. */
internal fun drawerSwipeAllowed(route: String?): Boolean = route != null &&
    route !in setOf("settings", "providers", "skills", "stats", "setup") &&
    !route.startsWith("viewer/") && !route.endsWith("/memory")
