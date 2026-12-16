package com.aether.app.plugins

import com.aether.app.plugins.LocalEditRecipe.Reason
import com.aether.app.workspace.FileFs
import com.aether.app.workspace.WorkspaceFs
import java.nio.file.Files
import java.nio.file.attribute.FileTime
import java.nio.file.attribute.PosixFilePermissions
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class LocalEditRecipeTest {
    @get:Rule val folder = TemporaryFolder()
    private val fs by lazy { FileFs(folder.newFolder()) }

    private fun recipe(path: String = "main.py", find: String = "old", replace: String = "new") =
        buildJsonObject {
            put("version", 1)
            put("path", path)
            put("find", find)
            put("replace", replace)
        }.toString()

    private fun refused(reason: Reason, block: () -> Unit) {
        val thrown = assertThrows(LocalEditRecipe.Failure::class.java) { block() }
        assertEquals(reason, thrown.reason)
    }

    @Test fun previewIsReadOnlyAndReplacementIsLiteral() {
        val path = "Мой проект/src/main.py"
        val file = fs.resolve(path)
        val before = "# test\nprint('old.*')"
        val after = "# test\nprint('new $1')"
        file.writeText(before)
        val preview = LocalEditRecipe.preview(fs, recipe(path, "old.*", "new $1"))
        assertEquals(path, preview.path)
        assertEquals(2, preview.line)
        assertEquals(before, preview.before)
        assertEquals(after, preview.after)
        assertEquals(before, file.readText())
        LocalEditRecipe.apply(fs, preview)
        assertEquals(after, file.readText())
        refused(Reason.STALE) { LocalEditRecipe.apply(fs, preview) }
    }

    @Test fun preservesBomEncodingCrlfAndTrailingNewline() {
        val before = "begin\r\nold\r\nvalue\r\nend\r\n"
        val after = "begin\r\nновое\r\nзначение\r\nend\r\n"
        for (encoding in listOf(Charsets.UTF_8, Charsets.UTF_16LE, Charsets.UTF_16BE)) {
            val file = fs.shellRoot.resolve("Main.kt")
            file.writeBytes(("\uFEFF" + before).toByteArray(encoding))
            val preview = LocalEditRecipe.preview(fs, recipe("Main.kt", "old\nvalue", "новое\r\nзначение"))
            assertEquals("old\r\nvalue", preview.find)
            assertEquals("новое\r\nзначение", preview.replace)
            assertEquals(before, preview.before)
            assertEquals(after, preview.after)
            LocalEditRecipe.apply(fs, preview)
            assertArrayEquals(("\uFEFF" + after).toByteArray(encoding), file.readBytes())
        }
    }

    @Test fun editsSourceAndLayoutsWithoutImplicitExecution() {
        for (path in listOf("src/task.kts", "res/layout/screen.xml", "assets/app.tsx")) {
            fs.resolve(path).writeText("one old line\n")
            val preview = LocalEditRecipe.preview(fs, recipe(path, "old ", ""))
            LocalEditRecipe.apply(fs, preview)
            assertEquals("one line\n", fs.resolve(path).readText())
        }
    }

    @Test fun rejectsUnknownFieldsDuplicateEscapedKeysAndLooseJson() {
        val raw = recipe()
        for (invalid in listOf(
            raw.replace(":1,", ":\"1\","),
            raw.replace(":1,", ":2,"),
            raw.replace(":1,", ":1.0,"),
            raw.replace("\"new\"", "null"),
            raw.replace("\"new\"", "[]"),
            raw.replace("{", """{"p\u0061th":"other.py","""),
            raw.replace("{", """{"hook":"test","""),
            raw.replace("{", "{/* comment */"),
            raw.replace("}", ",}"),
            raw + raw, "[]", "{}", recipe(find = ""), recipe(find = " "), recipe(replace = "old"),
            recipe(replace = "я".repeat(LocalEditRecipe.MAX_BYTES / 2)),
        )) {
            refused(Reason.FORMAT) { LocalEditRecipe.preview(fs, invalid) }
        }
        assertEquals(0, fs.shellRoot.list()!!.size)
    }

    @Test fun rejectsHiddenIgnoredSensitiveAndNonRelativePaths() {
        for (bad in listOf(
            "", "/", "/absolute.xml", "C:/file.py", "../main.py", "src/../main.py",
            "./file.kt", "src//main.py", "src\\main.py", "src/main.py ", ".env.py",
            ".git/config.py", ".aether/memory.md", "build/code.kt", "node_modules/ui.ts",
            "src/ApiKeys.kt", "credenTials.json", "secrets/main.py", "res/google-services.json",
            "src/\u202emain.py", "src/file\u0000.kt", "app.apk", "run.sh",
        )) {
            refused(Reason.PATH) { LocalEditRecipe.preview(fs, recipe(path = bad)) }
        }
        assertEquals(0, fs.shellRoot.list()!!.size)
    }

    @Test fun rejectsOtherProvidersMissingFilesAndDirectories() {
        val wrapper = object : WorkspaceFs by fs {}
        refused(Reason.PATH) { LocalEditRecipe.preview(wrapper, recipe()) }
        refused(Reason.FILE) { LocalEditRecipe.preview(fs, recipe("src/missing.py")) }
        assertFalse(fs.shellRoot.resolve("src").exists())
        fs.shellRoot.resolve("main.py").mkdir()
        refused(Reason.FILE) { LocalEditRecipe.preview(fs, recipe()) }
    }

    @Test fun rejectsInternalAndExternalLinksEvenAfterPreview() {
        val root = fs.shellRoot.toPath()
        val outside = folder.newFolder().toPath()
        val external = Files.writeString(outside.resolve("main.py"), "old")
        val own = Files.writeString(root.resolve("main.py"), "old")
        Files.createSymbolicLink(root.resolve("alias.py"), own)
        Files.createSymbolicLink(root.resolve("src"), outside)
        refused(Reason.FILE) { LocalEditRecipe.preview(fs, recipe("alias.py")) }
        refused(Reason.FILE) { LocalEditRecipe.preview(fs, recipe("src/main.py")) }
        val preview = LocalEditRecipe.preview(fs, recipe())
        Files.delete(own)
        Files.createSymbolicLink(own, external)
        refused(Reason.FILE) { LocalEditRecipe.apply(fs, preview) }
        assertEquals("old", Files.readString(external))
        assertTrue(Files.isSymbolicLink(own))
    }

    @Test fun rejectsPrivateKeyMaterialAndHardLinkedAliases() {
        val root = fs.shellRoot.toPath()
        val file = Files.writeString(root.resolve("main.py"), "old\n-----BEGIN PRIVATE KEY-----")
        refused(Reason.TEXT) { LocalEditRecipe.preview(fs, recipe()) }
        org.junit.Assume.assumeTrue("unix" in root.fileSystem.supportedFileAttributeViews())
        Files.writeString(file, "old")
        Files.createLink(root.resolve(".hidden"), file)
        refused(Reason.FILE) { LocalEditRecipe.preview(fs, recipe()) }
        assertEquals("old", Files.readString(file))
    }

    @Test fun rejectsStaleEditsEvenIfOnlyEncodingOrWorkspaceChanged() {
        val original = fs.shellRoot.resolve("main.py")
        original.writeText("old\n")
        val preview = LocalEditRecipe.preview(fs, recipe())
        val other = FileFs(folder.newFolder())
        other.resolve("main.py").writeText("old\n")
        refused(Reason.STALE) { LocalEditRecipe.apply(other, preview) }
        assertEquals("old\n", other.resolve("main.py").readText())
        for (changed in listOf("old\r\n", "\uFEFFold\n", "other old\n")) {
            original.writeText(changed)
            refused(Reason.STALE) { LocalEditRecipe.apply(fs, preview) }
            assertEquals(changed, original.readText())
        }
        assertTrue(original.delete())
        refused(Reason.FILE) { LocalEditRecipe.apply(fs, preview) }
        assertFalse(original.exists())
    }

    @Test fun rejectsAmbiguousOverlappingAndMissingMatches() {
        fs.resolve("main.py").writeText("ababa")
        for (find in listOf("a", "aba", "aba ", "ABA", "ababab")) {
            refused(Reason.MATCH) { LocalEditRecipe.preview(fs, recipe(find = find)) }
        }
        val preview = LocalEditRecipe.preview(fs, recipe(find = "baba"))
        assertEquals("anew", preview.after)
        assertEquals("ababa", fs.resolve("main.py").readText())
    }

    @Test fun keepsExecutableAndNonExecutableModesAndLeavesNoTemporaryFiles() {
        val path = fs.shellRoot.resolve("main.py").toPath()
        org.junit.Assume.assumeTrue("posix" in path.fileSystem.supportedFileAttributeViews())
        for (mode in listOf("rwxr-x---", "rw-r-----")) {
            Files.writeString(path, "old")
            val permissions = PosixFilePermissions.fromString(mode)
            Files.setPosixFilePermissions(path, permissions)
            LocalEditRecipe.apply(fs, LocalEditRecipe.preview(fs, recipe()))
            assertEquals(permissions, Files.getPosixFilePermissions(path))
            assertEquals("new", Files.readString(path))
            assertEquals(listOf("main.py"), fs.shellRoot.list()!!.toList())
        }
    }

    @Test fun rejectsRetimestampedFileEvenWhenContentStillMatches() {
        val path = Files.writeString(fs.shellRoot.resolve("main.py").toPath(), "old")
        val preview = LocalEditRecipe.preview(fs, recipe())
        Files.setLastModifiedTime(path, FileTime.fromMillis(1000L))
        refused(Reason.STALE) { LocalEditRecipe.apply(fs, preview) }
        assertEquals("old", Files.readString(path))
        assertEquals(listOf("main.py"), fs.shellRoot.list()!!.toList())
    }

    @Test fun rejectsBinaryMixedEndingsBidiAndControlCharacters() {
        for (bytes in listOf(
            byteArrayOf(0xC0.toByte(), 0x80.toByte()),
            "old\u0000".toByteArray(), "old\r\nline\n".toByteArray(),
            "old\r".toByteArray(), "old\u202e".toByteArray(),
        )) {
            fs.resolve("main.py").writeBytes(bytes)
            refused(Reason.TEXT) { LocalEditRecipe.preview(fs, recipe()) }
        }
        fs.resolve("main.py").writeText("old")
        for (edit in listOf("\u0000", "\u202e", "\u2066", "\u001b[0m", "x\ry")) {
            refused(Reason.TEXT) { LocalEditRecipe.preview(fs, recipe(replace = edit)) }
        }
    }

    @Test fun enforcesByteBoundsForInputAndOutput() {
        val atLimit = "old" + "x".repeat(LocalEditRecipe.MAX_FILE_BYTES - 3)
        val file = fs.resolve("main.py")
        file.writeText(atLimit)
        refused(Reason.FILE) { LocalEditRecipe.preview(fs, recipe(replace = "два")) }
        val preview = LocalEditRecipe.preview(fs, recipe())
        assertEquals(LocalEditRecipe.MAX_FILE_BYTES, preview.after.length)
        file.writeText(atLimit + "x")
        refused(Reason.FILE) { LocalEditRecipe.preview(fs, recipe()) }
        refused(Reason.FILE) { LocalEditRecipe.apply(fs, preview) }
        assertEquals(atLimit + "x", file.readText())
    }
}
