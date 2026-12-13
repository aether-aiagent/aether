package com.aether.app.ui.chat.components

/** Display only: the provider still receives its original model ID. */
private val miniMaxModel = Regex("^minimax[-_ ]?m(\\d+(?:\\.\\d+)?)(?:$|[-_.+ ].*)", RegexOption.IGNORE_CASE)

internal fun compactAgentModelLabel(label: String): String {
    val name = label.substringAfterLast('/').trim()
    miniMaxModel.matchEntire(name)?.let { return "M${it.groupValues[1]}" }
    val gpt = Regex("^gpt[-_ ]?(\\d+(?:\\.\\d+)?)(?:[-_ ](astra|mini|nano|pro))?(?:[-_ ].*)?$", RegexOption.IGNORE_CASE)
    gpt.matchEntire(name)?.let { match ->
        val variant = match.groupValues[2].takeIf { it.isNotBlank() }?.let { " " + it.replaceFirstChar { c -> c.uppercase() } }.orEmpty()
        return "GPT-${match.groupValues[1]}$variant"
    }
    return name
}
