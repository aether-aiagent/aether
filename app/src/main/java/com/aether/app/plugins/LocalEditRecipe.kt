package com.aether.app.plugins

import com.aether.app.config.ConfigDocument
import com.aether.app.ui.files.EditorFileCodec
import com.aether.app.ui.files.readEditorBytes
import com.aether.app.workspace.FileFs
import com.aether.app.workspace.FileFsNode
import com.aether.app.workspace.WorkspaceFs
import com.aether.app.workspace.WorkspaceIgnore
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.nio.file.StandardOpenOption.CREATE_NEW
import java.nio.file.StandardOpenOption.WRITE
import java.nio.file.attribute.BasicFileAttributes
import java.nio.file.attribute.FileTime
import java.nio.file.attribute.PosixFileAttributeView
import java.nio.file.attribute.PosixFilePermissions
import java.util.UUID
import java.util.concurrent.CancellationException

/**
 * A local, declarative edit, deliberately separate from executable plugins and agent tools.
 * {"version":1,"path":"src/main.py","find":"old","replace":"new"}
 * Both operations are blocking. There is no installation, implicit write or activation hook.
 */
internal object LocalEditRecipe {
    const val MAX_BYTES = 32 * 1024
    const val MAX_FILE_BYTES = 256 * 1024

    enum class Reason { FORMAT, PATH, FILE, TEXT, MATCH, STALE, WRITE }

    // Never echo raw parser exceptions, file contents or untrusted strings into UI errors.
    class Failure(val reason: Reason) : IllegalArgumentException(reason.name)

    /** Text for review uses the actual line endings, excluding the encoding marker. */
    class Preview internal constructor(
        val path: String,
        val find: String,
        val replace: String,
        val line: Int,
        val before: String,
        val after: String,
        internal val target: Stamp,
        internal val original: EditorFileCodec.Decoded,
    )

    internal data class Stamp(val path: Path, val key: Any?, val size: Long, val modified: FileTime)

    private val extensions = setOf(
        "py", "kt", "kts", "java", "js", "jsx", "ts", "tsx", "xml", "html", "css",
        "vue", "svelte", "go", "rs", "c", "h", "cpp", "cs", "swift", "dart", "rb",
        "php", "md", "json",
    )
    private val sensitive = listOf(
        "secret", "credential", "passwd", "password", "token", "privatekey", "apikey",
        "accesskey", "keystore", "serviceaccount", "googleservices", "signingconfig",
        "idrsa", "ided25519", "authkey", "firebaseadminsdk",
    )
    private val reservedNames = setOf("env", "key", "keys", "auth", "signing", "npmrc", "private")

    private inline fun <T> guarded(reason: Reason, block: () -> T): T = try {
        block()
    } catch (e: Failure) {
        throw e
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        throw Failure(reason)
    }

    private fun validatePath(path: String) {
        if (path.length !in 1..512) throw Failure(Reason.PATH)
        val parts = path.split('/')
        if (parts.size > 48 || WorkspaceIgnore.shouldSkip(path.lowercase()) ||
            parts.last().substringAfterLast('.', "").lowercase() !in extensions
        ) throw Failure(Reason.PATH)
        for (part in parts) {
            if (part.isBlank() || part.startsWith('.') || part.endsWith('.') ||
                part.trim() != part || part.toByteArray().size > 240 ||
                part.any { !it.isLetterOrDigit() && it !in "_-. +@" }
            ) throw Failure(Reason.PATH)
            val name = part.lowercase()
            val compact = name.filter { it.isLetterOrDigit() }
            if (sensitive.any { it in compact } || name.substringBefore('.') in reservedNames) {
                throw Failure(Reason.PATH)
            }
        }
    }

    /** Reject control and direction overrides that could disguise the displayed edit. */
    private fun validateText(text: String) {
        if (text.any { (it.isISOControl() && it != '\t' && it != '\n') ||
                it in '\u202a'..'\u202e' || it in '\u2066'..'\u2069' || it == '\uFEFF' ||
                it == '\u200e' || it == '\u200f' || it == '\u061c' } ||
            !Charsets.UTF_8.newEncoder().canEncode(text)
        ) throw Failure(Reason.TEXT)
    }

    private fun resolve(fs: WorkspaceFs, path: String): Stamp {
        if (fs !is FileFs) throw Failure(Reason.PATH)
        validatePath(path)
        val root = fs.shellRoot.canonicalFile.toPath()
        if (root.parent == null || Files.isSymbolicLink(fs.shellRoot.toPath())) throw Failure(Reason.PATH)
        val node = fs.resolve(path) as FileFsNode
        val target = node.file.toPath()
        if (target != root.resolve(path)) throw Failure(Reason.PATH)
        var parent = root
        for (part in path.split('/').dropLast(1)) {
            parent = parent.resolve(part)
            if (!Files.isDirectory(parent, NOFOLLOW_LINKS)) throw Failure(Reason.FILE)
        }
        val attrs = Files.readAttributes(target, BasicFileAttributes::class.java, NOFOLLOW_LINKS)
        if (!attrs.isRegularFile || node.relPath != path || attrs.size() > MAX_FILE_BYTES) {
            throw Failure(Reason.FILE)
        }
        // A second name could alias a file hidden by the path policy.
        if ("unix" in target.fileSystem.supportedFileAttributeViews() &&
            (Files.getAttribute(target, "unix:nlink", NOFOLLOW_LINKS) as Number).toLong() != 1L
        ) throw Failure(Reason.FILE)
        return Stamp(target, attrs.fileKey(), attrs.size(), attrs.lastModifiedTime())
    }

    private fun read(path: Path): ByteArray =
        Files.newInputStream(path, NOFOLLOW_LINKS).use {
            it.readEditorBytes(MAX_FILE_BYTES.toLong())
        }

    /** Linear even for a repeated near-match; overlapping matches count separately. */
    private fun uniqueIndex(text: String, find: String): Int {
        val prefix = IntArray(find.length)
        var j = 0
        for (i in 1 until find.length) {
            while (j > 0 && find[j] != find[i]) j = prefix[j - 1]
            if (find[j] == find[i]) j++
            prefix[i] = j
        }
        var index = -1
        j = 0
        for (i in text.indices) {
            while (j > 0 && find[j] != text[i]) j = prefix[j - 1]
            if (find[j] == text[i]) j++
            if (j == find.length) {
                if (index >= 0) throw Failure(Reason.MATCH)
                index = i + 1 - j
                j = prefix[j - 1]
            }
        }
        if (index < 0) throw Failure(Reason.MATCH)
        return index
    }

    fun preview(fs: WorkspaceFs, raw: String): Preview = guarded(Reason.FILE) {
        val doc = guarded(Reason.FORMAT) {
            if (raw.length > MAX_BYTES) throw Failure(Reason.FORMAT)
            ConfigDocument.parse(raw, "recipe.json", jsonc = false, maxBytes = MAX_BYTES)
        }
        if (doc.fields.keys != setOf("version", "path", "find", "replace") ||
            doc["version"]?.json?.toString() != "1"
        ) throw Failure(Reason.FORMAT)
        fun string(key: String) = doc[key]?.string() ?: throw Failure(Reason.FORMAT)
        fun snippet(key: String) = string(key).replace("\r\n", "\n").also(::validateText)
        val path = string("path")
        val find = snippet("find")
        val replace = snippet("replace")
        if (find.isBlank() || find == replace) throw Failure(Reason.FORMAT)

        val target = resolve(fs, path)
        val bytes = read(target.path)
        if (resolve(fs, path) != target) throw Failure(Reason.STALE)
        val original = EditorFileCodec.decode(bytes) ?: throw Failure(Reason.TEXT)
        validateText(original.text)
        if ("PRIVATE KEY-----" in original.text || "\"private_key\"" in original.text) {
            throw Failure(Reason.TEXT)
        }
        // The editor normalizes line endings. Refuse mixed or bare CR rather than
        // quietly rewriting bytes outside the selected match.
        if (!EditorFileCodec.encode(original, original.text).contentEquals(bytes)) throw Failure(Reason.TEXT)
        val start = uniqueIndex(original.text, find)
        val next = original.text.replaceRange(start, start + find.length, replace)
        if (EditorFileCodec.encode(original, next).size > MAX_FILE_BYTES) throw Failure(Reason.FILE)
        fun disk(text: String) = if (original.eol == "\n") text else text.replace("\n", original.eol)
        return@guarded Preview(
            path, disk(find), disk(replace), original.text.take(start).count { it == '\n' } + 1,
            disk(original.text), disk(next), target, original,
        )
    }

    /**
     * Caller obtains explicit consent for this exact preview and holds the workspace
     * idle gate while checking drafts and applying. The atomic rename is not a
     * cross-process compare-and-swap against unrelated writers.
     */
    fun apply(fs: WorkspaceFs, preview: Preview) {
        val bytes = EditorFileCodec.encode(preview.original, preview.after.replace("\r\n", "\n"))
        val expected = EditorFileCodec.encode(preview.original, preview.original.text)
        val target = preview.target.path

        fun verify() = guarded(Reason.FILE) {
            if (resolve(fs, preview.path) != preview.target ||
                !read(target).contentEquals(expected) ||
                resolve(fs, preview.path) != preview.target
            ) throw Failure(Reason.STALE)
        }

        verify()
        guarded(Reason.WRITE) {
            check(Files.isWritable(target))
            val posix = "posix" in target.fileSystem.supportedFileAttributeViews()
            val perms = if (posix) Files.getPosixFilePermissions(target, NOFOLLOW_LINKS) else null
            // FileFsNode.writeBytes follows symlinks for the general editor. Here the
            // reviewed lexical destination is fixed; never canonicalize it for writing.
            val temp = target.resolveSibling(".aether-recipe-" + UUID.randomUUID() + ".tmp")
            val channel = if (posix) FileChannel.open(
                temp, setOf(CREATE_NEW, WRITE, NOFOLLOW_LINKS),
                PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------")),
            ) else FileChannel.open(temp, CREATE_NEW, WRITE, NOFOLLOW_LINKS)
            var moved = false
            var tempKey: Any? = null
            fun sameTemp(): Boolean {
                val parent = temp.parent ?: return false
                if (parent.toFile().canonicalFile.toPath() != parent) return false
                val info = Files.readAttributes(temp, BasicFileAttributes::class.java, NOFOLLOW_LINKS)
                return info.isRegularFile && info.fileKey() == tempKey
            }
            try {
                channel.use {
                    tempKey = Files.readAttributes(temp, BasicFileAttributes::class.java, NOFOLLOW_LINKS).fileKey()
                    val buffer = ByteBuffer.wrap(bytes)
                    while (buffer.hasRemaining()) check(it.write(buffer) > 0)
                    it.force(true)
                }
                check(sameTemp() && read(temp).contentEquals(bytes))
                if (perms != null) {
                    checkNotNull(Files.getFileAttributeView(temp, PosixFileAttributeView::class.java, NOFOLLOW_LINKS))
                        .setPermissions(perms)
                }
                verify()
                check(sameTemp())
                Files.move(temp, target, ATOMIC_MOVE, REPLACE_EXISTING)
                moved = true
            } finally {
                if (!moved && Files.exists(temp, NOFOLLOW_LINKS) && sameTemp()) {
                    Files.deleteIfExists(temp)
                }
            }
        }
    }
}
