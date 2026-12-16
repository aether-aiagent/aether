package com.aether.app.ui.files

import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path
import java.nio.file.attribute.BasicFileAttributes

internal fun localModified(path: Path): Long? = try {
    Files.readAttributes(path, BasicFileAttributes::class.java, LinkOption.NOFOLLOW_LINKS)
        .takeIf { it.isRegularFile }?.lastModifiedTime()?.toMillis()?.takeIf { it > 0 }
} catch (_: java.io.IOException) {
    null
} catch (_: UnsupportedOperationException) {
    null
} catch (_: SecurityException) {
    null
}

// Stable sorting keeps the existing name order on ties. Missing dates stay visible last.
internal fun <T> recentOrder(time: (T) -> Long?): Comparator<T> = compareByDescending(time)
