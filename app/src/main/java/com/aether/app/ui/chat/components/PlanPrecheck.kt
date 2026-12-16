package com.aether.app.ui.chat.components

/** Advisory source-line hints only. Never used as an authorization or a safety verdict. */
internal data class PlanHints(
    val blank: Boolean, val partial: Boolean,
    val empty: List<Int>, val repeated: List<Pair<Int, Int>>,
    val long: List<Int>, val mentions: List<Pair<Int, String>>,
)

private val bullet = Regex("""^(?:[-*+]|[0-9]{1,9}[.)])(?:\s+|$)(?:\[[ xX]](?:\s+|$))?""")
private val reviewWord = Regex("""(?<![\p{L}\p{N}_])(?:delete|erase|overwrite|drop table|удалить|стереть|перезаписать)(?![\p{L}\p{N}_])""", RegexOption.IGNORE_CASE)

internal fun planPrecheck(text: String): PlanHints {
    val sample = text.take(32768)
    val partial = sample.length < text.length
    val empty = mutableListOf<Int>()
    val repeated = mutableListOf<Pair<Int, Int>>()
    val long = mutableListOf<Int>()
    val mentions = mutableListOf<Pair<Int, String>>()
    val seen = mutableMapOf<String, Int>()
    var fence: String? = null
    val lines = sample.lines()
    for ((i, raw) in lines.withIndex()) {
        if (partial && i == lines.lastIndex) break
        val line = raw.trim()
        val open = fence
        if (open != null) {
            if (line.startsWith(open) && line.all { it == open.first() }) fence = null
            continue
        }
        if (line.startsWith("```") || line.startsWith("~~~")) {
            fence = line.takeWhile { it == line.first() }
            continue
        }
        val n = i + 1
        if (mentions.size < 3) reviewWord.find(line)?.let { mentions.add(n to it.value) }
        val marker = bullet.find(line) ?: continue
        val body = line.drop(marker.value.length).trim()
        if (body.isBlank()) {
            if (empty.size < 3) empty.add(n)
            continue
        }
        if (body.length > 500 && long.size < 3) long.add(n)
        val first = seen.getOrPut(body) { n }
        if (first != n && repeated.size < 3) repeated.add(n to first)
    }
    return PlanHints(!partial && sample.isBlank(), partial, empty, repeated, long, mentions)
}
