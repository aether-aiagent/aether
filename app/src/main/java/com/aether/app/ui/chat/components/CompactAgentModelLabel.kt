package com.aether.app.ui.chat.components

/** Display only: the provider still receives its original model ID. */
private val miniMaxModel = Regex("^minimax[-_ ]?m(\\d+(?:\\.\\d+)?)(?:$|[-_.+ ].*)", RegexOption.IGNORE_CASE)

internal fun compactAgentModelLabel(label: String): String {
    val trimmed = label.trim()
    val name = trimmed.substringAfterLast('/')
    // kilo-auto/free and openrouter/free are different model routes.
    if (name.equals("free", ignoreCase = true) && '/' in trimmed) return trimmed
    return miniMaxModel.matchEntire(name)?.let { "M${it.groupValues[1]}" } ?: name
}

/** Use a provider's catalog title when supplied; never truncate a namespaced route here. */
internal fun composerActiveModelLabel(displayName: String?, modelId: String?, providerName: String): String =
    displayName?.trim()?.takeIf(String::isNotEmpty) ?: modelId?.takeIf(String::isNotBlank) ?: providerName
