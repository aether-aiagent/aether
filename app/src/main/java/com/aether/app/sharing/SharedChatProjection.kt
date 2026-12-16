package com.aether.app.sharing

import com.aether.app.core.ChatMessage
import com.aether.app.core.Role
import com.aether.app.tools.SecretRedactor

private const val ROWS = 60
private const val MAX_INPUT = 16_384
private const val MAX_LINE = 4_096
private const val MAX_TEXT = 48_000

/**
 * Project only the selected chat's committed Room rows. The caller owns session identity
 * and lifecycle; never append streaming text, queue contents or an unfiltered fallback.
 *
 * A USER row is not necessarily a human message: RunManager also persists recovery
 * instructions, voice transcripts, goal loops, etc. Accept only the ordinary initial
 * question ID assigned by RunManager. A turn missing its question (including a page
 * boundary) cannot publish an orphan reply. Deliberately omit ambiguous/legacy turns.
 */
internal fun sharedChatLines(
    messages: List<ChatMessage>,
    activeTurnId: String? = null,
): List<SharedChatLine> {
    val rows = messages.takeLast(ROWS)
    val publish = HashMap<Int, SharedChatLine>()
    for ((turn, group) in rows.indices.groupBy { rows[it].turnId }) {
        if (turn.isNullOrBlank()) continue
        val question = group.singleOrNull { rows[it].role == Role.USER } ?: continue
        val user = rows[question]
        if (user.id != "$turn-user") continue
        val prompt = user.shareableText() ?: continue
        publish[question] = SharedChatLine(owner = true, text = prompt)

        // A final answer can repeat private tool output (other chats, files, settings),
        // a system note, or personal memories injected even without a tool call.
        if (turn == activeTurnId || group.any { rows[it].hasPrivateContext() }) continue
        val last = group.lastOrNull { rows[it].role == Role.ASSISTANT } ?: continue
        val answer = rows[last]
        if (last <= question || answer.generationMs <= 0L) continue
        val reply = answer.shareableText() ?: continue
        publish[last] = SharedChatLine(owner = false, text = reply)
    }

    // Keep chronological order even for interleaved rows. Give recent messages priority.
    val result = ArrayList<SharedChatLine>(publish.size)
    var remaining = MAX_TEXT
    var first = rows.size
    for (index in rows.indices.reversed()) {
        val line = publish[index] ?: continue
        if (line.text.length > remaining) break
        remaining -= line.text.length
        first = index
    }
    val included = HashSet<String?>()
    for (index in first until rows.size) {
        val line = publish[index] ?: continue
        if (line.owner) included.add(rows[index].turnId)
        if (rows[index].turnId in included) result.add(line)
    }
    return result
}

private fun ChatMessage.hasPrivateContext(): Boolean =
    role == Role.TOOL || role == Role.SYSTEM || toolCalls.isNotEmpty() || toolCallId != null || toolName != null ||
        isError || artifact != null || images.isNotEmpty() || imageData.isNotEmpty() ||
        generation.suppliedMemories.isNotEmpty() || generation.execution.isNotEmpty() || generation.research != null ||
        generation.settings != null || generation.chatHistory != null || generation.storageAccess != null

// Inline formats used by FileAttachments, Response/ArtifactAttachment, skill prompts,
// GoalJudge, ChatRichResponse and the Markdown renderer. Reject even incomplete wrappers:
// cutting at a closing fence could expose the rest of an attachment containing a fence.
private val privateMarkers = listOf(
    "[attached ", "[[aether-", "[[/aether-", "[important: the user has invoked",
    "the full skill content is loaded below", "user request:", "respect project instructions and preserve",
    "this is a goal. keep working", "keep working toward the goal:", "goal check ", "goal resumed.",
    "you are the aether doctor", "explore this workspace thoroughly", "review the pending changes in this workspace",
    "resume the interrupted task", "work autonomously toward this task.", "automation success check:",
    "the plan above is approved.", "is no longer available in aether. using",
    "aether-ui", "aether-html", "aether-svg", "aether-design", "aether-image:", "aether://",
    "::web-preview", "{preview{", "{web-preview{", "![", "](", "data:image/", ";base64,",
    "<!--", "<|", "private key-----", "authorization:", "set-cookie:",
)

private val internalTag = Regex(
    """</?\s*(?:think|analysis|reasoning|tool|function_call|system|assistant|live_mode|chat_transcript|steering_message|artifact|img|svg|html|script)""",
)

private val sensitiveAssignment = Regex(
    """(?:password|passwd|passphrase|api[ _-]?key|token|secret|cookie|authorization|пароль|токен|секрет|ключ)["']?\s*[:=]""",
)

// Do not allow the preview and the escaped browser rendering to disagree about
// control characters or visually reorder the message using explicit bidi controls.
private fun String.unsafeForPreview(): Boolean = indices.any { i ->
    val c = this[i]
    when {
        c == '\n' || c == '\r' || c == '\t' -> false
        c.isHighSurrogate() -> getOrNull(i + 1)?.isLowSurrogate() != true
        c.isLowSurrogate() -> getOrNull(i - 1)?.isHighSurrogate() != true
        else -> c.isISOControl() || c in '\u202a'..'\u202e' || c in '\u2066'..'\u2069'
    }
}

private fun ChatMessage.shareableText(): String? {
    if (id.isNullOrBlank() || createdAt <= 0L || hasPrivateContext() || text.length !in 1..MAX_INPUT) return null
    val value = text.trim()
    if (value.isEmpty() || value.unsafeForPreview()) return null
    val normalized = value.lowercase()
    if (privateMarkers.any { it in normalized } || internalTag.containsMatchIn(normalized) ||
        sensitiveAssignment.containsMatchIn(normalized)) return null
    for (row in normalized.lineSequence()) {
        val line = row.trimStart()
        if (line.startsWith("::") || line.startsWith("{")) return null
    }

    // Heuristic only: ordinary visible prose can still be sensitive. Never emit a
    // partial credential: check the whole bounded input BEFORE clipping for display.
    if (SecretRedactor.redact(value) != value) return null
    if (value.length <= MAX_LINE) return value
    val end = if (value[MAX_LINE - 2].isHighSurrogate()) MAX_LINE - 2 else MAX_LINE - 1
    return value.substring(0, end) + "…"
}
