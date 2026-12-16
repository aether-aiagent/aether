package com.aether.app.ui.chat.components

/** A bounded view of already eligible provider IDs; favourites and history never add a hidden ID. */
internal fun compactSettingsModelOrder(
    eligible: List<String>,
    active: String,
    favourites: List<String>,
    recent: List<String>,
): List<String> {
    val allowed = eligible.toSet()
    return (sequenceOf(active) + favourites.asSequence() + recent.asSequence() + eligible.asSequence())
        .filter { it in allowed }
        .distinct()
        .take(6)
        .toList()
}
