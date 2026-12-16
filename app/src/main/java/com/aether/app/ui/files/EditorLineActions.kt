package com.aether.app.ui.files

/** Offsets refer to the LF-normalized draft, not to the file's encoded bytes. */
internal data class EditorLineEdit(val start: Int, val end: Int, val replacement: String, val caret: Int)

internal fun lineEdit(source: String, left: Int, right: Int, sort: Boolean): EditorLineEdit? {
    if (left !in 0..source.length || right !in left..source.length) return null
    val start = source.lastIndexOf('\n', left - 1) + 1
    // A selection ending at column zero does not include that following line.
    val end = if (right > left && source[right - 1] == '\n') right - 1
        else source.indexOf('\n', right).let { if (it < 0) source.length else it }
    val lines = source.substring(start, end)
    if (!sort) {
        return EditorLineEdit(end, end, "\n" + lines, end + 1 + (left - start))
    }
    if (left == right || '\n' !in lines) return null
    val sorted = lines.split('\n').sorted().joinToString("\n")
    return EditorLineEdit(start, end, sorted, start)
}
