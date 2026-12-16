package com.aether.app.ui.chat

// This is intentionally a report, not a .patch. The preview generator elides
// context and lacks numbered hunks; its output cannot safely recreate edits.
internal data class FileReviewSummary(
    val path: String?,
    val additions: Int,
    val removals: Int,
    val elided: Boolean,
    val truncated: Boolean,
)

private const val MAX_REVIEW_PREVIEW_CHARS = 4_200_000
private const val MAX_REVIEW_PATH_CHARS = 160
private val SENSITIVE_REVIEW_PATHS = setOf(
    "credentials", "credential", "secrets", "secret", "private", "tokens", "node_modules",
    "id_rsa", "id_ed25519", "local.properties", "google-services.json", "keystore",
)
private val SENSITIVE_REVIEW_SUFFIXES = listOf(".key", ".pem", ".jks", ".p12", ".pfx", ".keystore", ".kdbx")

internal fun summarizeFileReview(path: String, preview: String): FileReviewSummary? {
    if (preview.length > MAX_REVIEW_PREVIEW_CHARS) return null
    val lines = preview.lineSequence().iterator()
    if (!lines.hasNext() || !lines.next().startsWith("--- ")) return null
    if (!lines.hasNext() || !lines.next().startsWith("+++ ")) return null

    var additions = 0
    var removals = 0
    var elided = false
    var truncated = false
    while (lines.hasNext()) {
        val line = lines.next()
        when {
            line == "  [diff truncated for preview]" -> truncated = true
            line == "  @@ … @@" -> elided = true
            line.startsWith('+') -> additions++
            line.startsWith('-') -> removals++
            line.isEmpty() || line.startsWith(' ') -> Unit
            else -> return null // Unexpected producer format: don't guess the counts.
        }
    }

    return FileReviewSummary(reviewReportPath(path), additions, removals, elided, truncated)
}

private fun reviewReportPath(path: String): String? {
    // Omit absolute/hidden/sensitive paths and ambiguous path syntax entirely.
    if (path.length !in 1..MAX_REVIEW_PATH_CHARS || path.any {
            val type = Character.getType(it)
            it == ':' || it == '\\' || it.isISOControl() || type == Character.FORMAT.toInt() ||
                type == Character.LINE_SEPARATOR.toInt() || type == Character.PARAGRAPH_SEPARATOR.toInt()
        }) return null
    val segments = path.split('/')
    if (segments.any { part ->
            val lower = part.trim().lowercase(java.util.Locale.ROOT)
            lower.isEmpty() || lower.startsWith('.') || lower in SENSITIVE_REVIEW_PATHS ||
                SENSITIVE_REVIEW_SUFFIXES.any { lower.endsWith(it) }
        }) return null
    return path
}
