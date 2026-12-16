package com.aether.app.ui.projects

import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.NoSuchFileException
import java.nio.file.Path
import java.nio.file.attribute.BasicFileAttributes

internal enum class PreflightEntry { FILE, DIRECTORY, MISSING }

internal data class ProjectPreflight(
    val manifests: List<String>,
    val testFolders: List<String>,
    val instructions: List<String>,
)

private val manifestChecks = listOf(
    "settings.gradle", "settings.gradle.kts", "build.gradle", "build.gradle.kts",
    "app/build.gradle", "app/build.gradle.kts", "pom.xml", "package.json",
    "pyproject.toml", "requirements.txt", "Cargo.toml", "go.mod",
    "Package.swift", "pubspec.yaml", "CMakeLists.txt", "Makefile", "Dockerfile",
)
private val testChecks = listOf(
    "test", "tests", "spec", "__tests__", "src/test", "src/androidTest",
    "app/src/test", "app/src/androidTest",
)
private val instructionChecks = listOf(
    "AGENTS.md", "CLAUDE.md", "GEMINI.md", ".github/copilot-instructions.md",
    ".cursor/rules",
)

/** Fixed candidates only: no directory listing, globbing or file reads. */
internal fun detectProjectPreflight(stat: (String) -> PreflightEntry): ProjectPreflight =
    ProjectPreflight(
        manifests = manifestChecks.filter { stat(it) == PreflightEntry.FILE },
        testFolders = testChecks.filter { stat(it) == PreflightEntry.DIRECTORY },
        instructions = instructionChecks.filter {
            stat(it) == if (it == ".cursor/rules") PreflightEntry.DIRECTORY else PreflightEntry.FILE
        },
    )

internal fun readLocalProjectPreflight(root: Path): ProjectPreflight {
    return detectProjectPreflight { relative ->
        var parent = root
        var result = PreflightEntry.MISSING
        val parts = relative.split('/')
        for ((index, part) in parts.withIndex()) {
            parent = parent.resolve(part)
            val attributes = try {
                Files.readAttributes(parent, BasicFileAttributes::class.java, NOFOLLOW_LINKS)
            } catch (_: NoSuchFileException) {
                break
            }
            if (index < parts.lastIndex && !attributes.isDirectory) break
            if (index == parts.lastIndex) result = when {
                attributes.isRegularFile -> PreflightEntry.FILE
                attributes.isDirectory -> PreflightEntry.DIRECTORY
                else -> PreflightEntry.MISSING
            }
        }
        result
    }
}
