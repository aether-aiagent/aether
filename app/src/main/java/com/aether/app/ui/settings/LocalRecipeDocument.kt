package com.aether.app.ui.settings

import java.io.InputStream
import java.nio.ByteBuffer

/** The provider's MIME type, size metadata and available() are not trusted. */
internal fun readRecipeDocument(input: InputStream, limit: Int): String {
    val bytes = ByteArray(limit + 1)
    var size = 0
    while (true) {
        val n = input.read(bytes, size, bytes.size - size)
        if (n < 0) break
        require(n > 0 && n <= limit - size)
        size += n
    }
    return Charsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes, 0, size)).toString().removePrefix("\uFEFF")
}

/** Keep whitespace, empty replacements and invisible directional controls unambiguous in review. */
internal fun recipeLiteral(value: String): String = buildString {
    append('"')
    for (c in value) {
        when (c) {
            '"' -> append("\\\"")
            '\\' -> append("\\\\")
            '\n' -> append("\\n")
            '\r' -> append("\\r")
            '\t' -> append("\\t")
            ' ' -> append(c)
            else -> when (c.category) {
                CharCategory.FORMAT, CharCategory.CONTROL, CharCategory.LINE_SEPARATOR,
                CharCategory.PARAGRAPH_SEPARATOR, CharCategory.SPACE_SEPARATOR ->
                    append("\\u").append(c.code.toString(16).padStart(4, '0'))
                else -> append(c)
            }
        }
    }
    append('"')
}
