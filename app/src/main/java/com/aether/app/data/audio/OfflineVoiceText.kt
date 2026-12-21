package com.aether.app.data.audio

internal object OfflineVoiceText {
    private val sentenceEdge = Regex("(?<=[.!?…])\\s+|\\n+")
    private val cyrillic = Regex("\\p{IsCyrillic}")
    private val latin = Regex("\\p{IsLatin}")

    fun language(text: String, fallback: String = "en"): String {
        val ru = cyrillic.findAll(text).count()
        val en = latin.findAll(text).count()
        return when { ru == 0 && en == 0 -> fallback; ru >= en -> "ru"; else -> "en" }
    }

    fun segments(text: String): List<Pair<String, String>> {
        val baseline = language(text)
        return sentenceEdge.split(text).filter { it.isNotBlank() }.flatMap { sentence ->
            val lang = language(sentence, baseline)
            TtsTextChunker.chunk(sentence, 320).map { it to lang }
        }
    }
}
