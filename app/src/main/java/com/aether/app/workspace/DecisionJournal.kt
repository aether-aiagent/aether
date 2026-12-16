package com.aether.app.workspace

import java.time.Instant
import java.nio.ByteBuffer
import java.nio.file.Files

/** Manually authored ADR log; not included in the memory prompt. Never prune existing decisions. */
internal object DecisionJournal {
    private const val PATH = ".aether/decisions.md"
    private const val LIMIT = 32 * 1024

    private fun resolve(fs: WorkspaceFs): FileFsNode {
        require(fs is FileFs) { "Decision journal requires a file-backed workspace" }
        val node = fs.resolve(PATH) as FileFsNode
        check(!Files.isSymbolicLink(node.file.toPath()) &&
            !Files.isSymbolicLink(node.file.parentFile.toPath()) && node.relPath == PATH)
        return node
    }

    fun read(fs: WorkspaceFs): String = readFile(resolve(fs))

    private fun readFile(file: FileFsNode): String {
        if (!file.exists) return ""
        require(file.isFile && file.length <= LIMIT)
        val bytes = ByteArray(LIMIT + 1)
        var used = 0
        checkNotNull(file.openInputStream()).use { input ->
            while (used < bytes.size) {
                val n = input.read(bytes, used, bytes.size - used)
                if (n < 0) break
                check(n > 0)
                used += n
            }
        }
        check(used <= LIMIT)
        return Charsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes, 0, used)).toString()
    }

    fun append(old: String, title: String, reason: String, time: Instant = Instant.now()): String {
        require(title.isNotBlank() && title.length <= 160 && reason.isNotBlank() && reason.length <= 2000)
        val body = reason.trim().lines().joinToString("\n") { "    $it" }
        val text = "## $time\n\n    ${title.trim().lines().joinToString(" ")}\n\n$body\n\n$old"
        require(text.toByteArray().size <= LIMIT)
        return text
    }

    /**
     * Caller holds the workspace idle guard. The file replacement is atomic,
     * but the preceding comparison is not a cross-process compare-and-swap.
     */
    fun save(fs: WorkspaceFs, expected: String, next: String) {
        require(next.toByteArray().size <= LIMIT && next.endsWith(expected))
        val file = resolve(fs)
        check(readFile(file) == expected)
        file.writeText(next)
    }
}
