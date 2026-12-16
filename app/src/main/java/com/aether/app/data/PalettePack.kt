package com.aether.app.data

import java.io.InputStream

/** A flat, data-only subset of JSON. Nothing from a pack is a path, identifier or instruction. */
internal data class PalettePack(
    val name: String,
    val primary: Long,
    val secondary: Long?,
    val tertiary: Long?,
) {
    companion object {
        const val MAX_BYTES = 4096
        const val ID_PREFIX = "aether-palette-v1-"

        // Only literal strings. Neither a comma nor an escape is legal inside a field.
        // Match every member in full, so duplicate keys cannot override an earlier value.
        private val member = Regex(
            """[ \t\r\n]*"(format|name|primary|secondary|tertiary)"[ \t\r\n]*:[ \t\r\n]*"([#\p{L}\p{N} ._-]{1,40})"[ \t\r\n]*"""
        )
        private val title = Regex("""[\p{L}\p{N}][\p{L}\p{N} ._-]{0,39}""")
        private val rgb = Regex("#[a-fA-F0-9]{6}")

        /** Read at most MAX_BYTES + 1, even for streams of unknown or misreported size. */
        fun read(source: InputStream): PalettePack {
            val bytes = ByteArray(MAX_BYTES + 1)
            var size = 0
            while (size < bytes.size) {
                val n = source.read(bytes, size, bytes.size - size)
                if (n < 0) break
                require(n > 0)
                size += n
            }
            require(size <= MAX_BYTES)
            val text = bytes.decodeToString(0, size, throwOnInvalidSequence = true).trim(' ', '\r', '\n', '\t')
            require(text.startsWith('{') && text.endsWith('}'))
            val fields = mutableMapOf<String, String>()
            for (part in text.substring(1, text.length - 1).split(',', limit = 6)) {
                val (key, value) = requireNotNull(member.matchEntire(part)).destructured
                require(fields.put(key, value) == null)
            }
            require(fields["format"] == "aether.palette.v1")
            val name = requireNotNull(fields["name"])
            require(name.length <= 40 && title.matches(name) && name == name.trim())
            fun color(key: String) = fields[key]?.let {
                require(rgb.matches(it))
                0xFF000000L or it.substring(1).toLong(16)
            }
            return PalettePack(name, requireNotNull(color("primary")), color("secondary"), color("tertiary"))
        }

        fun neutral(seed: Long): Boolean {
            val channel = seed and 0xFF
            return seed == (0xFF000000L or (channel * 0x010101))
        }

        /** Compress neutral seeds into readable accent ranges, preserving their relative order. */
        fun grayAccent(seed: Long, dark: Boolean): Long {
            val tone = seed and 0xFF
            val level = if (dark) 160 + tone * 95 / 255 else tone * 96 / 255
            return 0xFF000000L or (level * 0x010101)
        }

        /** Inputs are the relative luminances of two rendered, opaque theme roles. */
        fun readable(a: Float, b: Float): Boolean =
            a in 0f..1f && b in 0f..1f && (maxOf(a, b) + 0.05) / (minOf(a, b) + 0.05) >= 4.5
    }
}
