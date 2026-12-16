package com.aether.app.handoff

import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.nio.ByteBuffer

/** Plain UTF-8. Never interpret fields as a filesystem path, command, or prompt. */
internal data class TaskHandoff(val project: String, val task: String) {
    init {
        require(project.isNotBlank() && project.length <= 100 && '\n' !in project)
        require(task.isNotBlank() && task.length <= TASK_LIMIT)
        for (field in listOf(project, task)) {
            require(field.none { (it.isISOControl() && it != '\n') || Character.getType(it) == Character.FORMAT.toInt() })
            require(Charsets.UTF_8.newEncoder().canEncode(field))
            require(!SECRET.containsMatchIn(field))
        }
    }

    fun encode(): String = "AETHER-HANDOFF/1\n$project\n\n$task"

    companion object {
        const val TASK_LIMIT = 4000

        private val SECRET = Regex("""(?i)(?:-----BEGIN [^\n]*PRIVATE KEY|\b(?:password|passwd|secret|api[_-]?key|token|пароль|токен)\s*[:=]|\bbearer\s+\S+|\b(?:ghp_|github_pat_|sk-)[a-zA-Z0-9_-]{12,})""")
        fun read(input: InputStream): TaskHandoff {
            val bytes = ByteArrayOutputStream()
            val buffer = ByteArray(1024)
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                require(n > 0 && bytes.size() + n <= 16384)
                bytes.write(buffer, 0, n)
            }
            val lines = Charsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes.toByteArray()))
                .toString().replace("\r\n", "\n").split('\n', limit = 4)
            require(lines.size == 4 && lines[0] == "AETHER-HANDOFF/1" && lines[2].isEmpty())
            return TaskHandoff(lines[1], lines[3])
        }
    }
}

/** Append a user-chosen checklist to a draft without replacing or interpreting its text. */
internal fun appendHandoffTemplate(draft: String, headings: List<String>): String? {
    if (headings.isEmpty()) return null
    val template = headings.joinToString("\n\n") { "$it:\n" }
    val combined = if (draft.isBlank()) template else "$draft\n\n$template"
    return combined.takeIf { it.length <= TaskHandoff.TASK_LIMIT }
}
