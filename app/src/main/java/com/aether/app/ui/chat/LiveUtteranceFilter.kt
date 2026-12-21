package com.aether.app.ui.chat

/** Filters standalone fillers, not answers like "yes" or commands prefaced by "uh-huh". */
internal enum class LiveInterrupt { IGNORE, STOP_ONLY, SEND_SPEECH }

internal object LiveUtteranceFilter {
    private val separator = Regex("[^\\p{L}\\p{N}]+")
    private val backchannels = setOf("угу", "ага", "мгм", "мм", "м", "эм", "э", "uh huh", "mm hmm", "mhm", "hmm", "uh", "um")

    fun normalize(text: String): String = text.lowercase().replace(separator, " ").trim()

    private val directCues = setOf("нет", "да", "стой", "стоп", "подожди", "спросить",
        "можно вопрос", "no", "yes", "stop", "wait", "hold on", "one question")

    fun interruption(text: String, normalizedAssistantSpeech: String, loud: Boolean, confidence: Float? = null): LiveInterrupt {
        val clean = normalize(text)
        if (clean.isBlank() || " $clean " in " $normalizedAssistantSpeech ") return LiveInterrupt.IGNORE
        if (isBackchannel(clean)) return if (loud) LiveInterrupt.STOP_ONLY else LiveInterrupt.IGNORE
        if (confidence != null && confidence < .35f) return LiveInterrupt.IGNORE
        if (clean in directCues || loud || (confidence != null && confidence >= .60f) || ' ' in clean)
            return LiveInterrupt.SEND_SPEECH
        return LiveInterrupt.IGNORE
    }

    fun isBackchannel(text: String): Boolean {
        val normalized = normalize(text)
        if (normalized.isEmpty() || normalized in backchannels) return true
        val words = normalized.split(' ')
        return words.size > 1 && words.all { it in backchannels }
    }
}
