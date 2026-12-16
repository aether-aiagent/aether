package com.aether.app.ui.projects

/** Snapshot of already displayed, saved content. No project paths, drafts or model calls. */
internal fun knowledgeMarkdown(notes: String?, journal: String?, notesTitle: String, journalTitle: String): String? {
    if (notes == null && journal == null) return null
    if (notes != null && (notes.length > 8000 || notes.isBlank())) return null
    if (journal != null && (journal.length > 32768 || journal.isBlank() || journal.toByteArray().size > 32768)) return null
    return listOfNotNull(notes?.let { "# $notesTitle\n\n$it" }, journal?.let { "# $journalTitle\n\n$it" })
        .joinToString("\n\n", postfix = "\n")
}
