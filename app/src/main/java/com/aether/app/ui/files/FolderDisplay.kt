package com.aether.app.ui.files

internal enum class FolderKind {
    ALL, FILES, FOLDERS;

    fun accepts(directory: Boolean, file: Boolean) = when (this) {
        ALL -> true
        FILES -> file
        FOLDERS -> directory
    }
}

internal enum class FolderOrder {
    NAME, REVERSE, EXTENSION;

    fun <T> comparator(name: (T) -> String, directory: (T) -> Boolean): Comparator<T> {
        val names = compareBy<T, String>(String.CASE_INSENSITIVE_ORDER) { name(it) }.thenBy { name(it) }
        val ordered = when (this) {
            NAME -> names
            REVERSE -> names.reversed()
            EXTENSION -> compareBy<T> {
                val n = name(it)
                val dot = n.lastIndexOf('.')
                if (directory(it) || dot <= 0) "" else n.substring(dot + 1).lowercase()
            }.then(names)
        }
        return compareBy<T> { !directory(it) }.then(ordered)
    }
}
