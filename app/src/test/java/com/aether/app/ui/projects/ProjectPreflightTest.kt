package com.aether.app.ui.projects

import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProjectPreflightTest {
    @Test
    fun fixedBoundedCandidatesAndCorrectKinds() {
        val paths = mutableListOf<String>()
        val results = detectProjectPreflight {
            paths += it
            when (it) {
                "build.gradle.kts", "AGENTS.md" -> PreflightEntry.FILE
                "package.json", "tests", "app/src/test", ".cursor/rules", "CLAUDE.md" -> PreflightEntry.DIRECTORY
                "spec" -> PreflightEntry.FILE
                else -> PreflightEntry.MISSING
            }
        }
        assertEquals(ProjectPreflight(listOf("build.gradle.kts"), listOf("tests", "app/src/test"),
            listOf("AGENTS.md", ".cursor/rules")), results)
        assertEquals(paths.distinct(), paths)
        assertTrue(paths.size <= 32)
        assertTrue(paths.none { ".." in it || it.startsWith("/") || it == ".env" })
    }

    @Test
    fun readsMetadataOnlyAndSkipsLeafAndAncestorSymlinks() {
        val root = Files.createTempDirectory("project-check")
        val external = Files.createTempDirectory("project-check-external")
        try {
            Files.createDirectories(root.resolve("src/test"))
            Files.createDirectories(external.resolve("src/test"))
            Files.writeString(external.resolve("guide.md"), "never read")
            Files.writeString(root.resolve("pyproject.toml"), "not parsed")
            Files.createSymbolicLink(root.resolve("AGENTS.md"), external.resolve("guide.md"))
            Files.createSymbolicLink(root.resolve("app"), external)
            assertEquals(ProjectPreflight(listOf("pyproject.toml"), listOf("src/test"), emptyList()),
                readLocalProjectPreflight(root))
        } finally {
            Files.walk(root).use { items -> items.sorted(Comparator.reverseOrder()).forEach(Files::delete) }
            external.toFile().walkBottomUp().forEach { it.delete() }
        }
    }
}
