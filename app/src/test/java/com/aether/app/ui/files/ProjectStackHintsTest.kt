package com.aether.app.ui.files

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProjectStackHintsTest {
    @Test fun coexistingStacksHaveStableOrder() {
        val files = listOf("go.mod", "Dockerfile", "pyproject.toml", "Cargo.toml", "build.gradle.kts")
        val expected = listOf("Gradle", "Python", "Rust", "Go", "Docker")
        for (order in listOf(files, files.reversed())) {
            assertEquals(expected, projectStackHints(order.asSequence()).keys.toList())
        }
    }

    @Test fun exactBasenamesOnly() {
        assertTrue(projectStackHints(sequenceOf("sub/go.mod", "Package.json", "Cargo.toml.bak",
            "Dockerfile\n", "pom.xml.txt", "README.md")).isEmpty())
    }

    @Test fun deduplicatesEvidence() {
        assertEquals(mapOf("Python" to listOf("pyproject.toml", "requirements.txt")),
            projectStackHints(sequenceOf("requirements.txt", "pyproject.toml", "requirements.txt")))
    }

    @Test fun gradleDoesNotImplyAndroidOrKotlinApplication() {
        assertEquals(listOf("Gradle"), projectStackHints(sequenceOf("settings.gradle.kts")).keys.toList())
    }
}
