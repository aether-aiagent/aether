package com.aether.app.ui.files

/** Lexical source navigation. Path filtering is not secret discovery or redaction. */
internal object SourceLens {
    private val extensions = ("kt kts java scala groovy py rb php rs go c cc cpp h hpp m mm swift js jsx ts tsx " +
        "vue svelte dart cs fs lua sh bash sql html css scss xml md rst proto ex exs erl clj hs r zig").split(' ').toSet()
    private val sensitive = Regex("""(?:^|[._-])(?:env|secrets?|credentials?|private[-_]?key|api[-_]?key|keystore|passwords?|tokens?|id_rsa|id_ed25519|google-services|service[-_]?account)(?:[._-]|$)""")
    private val declaration = Regex("""\b(?:class|interface|object|fun|def|function|struct|enum|trait|fn|func|type|val|var|const|let)\s+$""")

    fun accepts(path: String): Boolean {
        val parts = path.lowercase().replace('\\', '/').split('/')
        if (parts.any { it.isEmpty() || it.startsWith('.') || sensitive.containsMatchIn(it) }) return false
        val name = parts.last()
        return name.substringAfterLast('.', "") in extensions && !name.endsWith(".min.js") && !name.endsWith(".min.css")
    }

    /** A single literal suffix, never a pattern or path. */
    fun validExtensionFilter(value: String): Boolean {
        val extension = value.trim().removePrefix(".")
        return value.isBlank() || extension.length in 1..12 &&
            extension.all { it in 'a'..'z' || it in 'A'..'Z' || it in '0'..'9' }
    }

    fun matchesExtension(path: String, value: String): Boolean =
        validExtensionFilter(value) && (value.isBlank() ||
            path.substringAfterLast('/').substringAfterLast('.', "").equals(value.trim().removePrefix("."), true))

    fun literalExpression(query: String, matchCase: Boolean, wholeTerm: Boolean): Regex {
        val escaped = Regex.escape(query)
        val token = """[\p{L}\p{M}\p{N}\p{Pc}]"""
        return Regex(if (wholeTerm) "(?<!$token)$escaped(?!$token)" else escaped,
            if (matchCase) emptySet() else setOf(RegexOption.IGNORE_CASE))
    }

    fun score(path: String, preview: String, query: String): Int {
        if (query.isBlank()) return 0
        val at = preview.indexOf(query, ignoreCase = true)
        val definition = at >= 0 && declaration.containsMatchIn(preview.take(at))
        val filename = path.substringAfterLast('/').substringBeforeLast('.').equals(query, true)
        return (if (definition) 2 else 0) + (if (filename) 1 else 0)
    }
}
