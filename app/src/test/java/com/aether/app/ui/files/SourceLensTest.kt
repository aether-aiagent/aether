package com.aether.app.ui.files

import org.junit.Assert.*
import org.junit.Test

class SourceLensTest {
    @Test fun sourceAndDocs() {
        for (path in listOf("src/App.kt", "docs/Обзор.MD", "@workspaces/project/docs/index.rst"))
            assertTrue(path, SourceLens.accepts(path))
    }

    @Test fun exclusions() {
        for (path in listOf("data.zip", ".env.ts", "src/Secrets.kt", "auth/credentials.py", "../x.kt",
            ".ssh/config.kt", "src/key.pem", "vendor.min.js", "api_key.ts", "service-account.py"))
            assertFalse(path, SourceLens.accepts(path))
    }

    @Test fun lexicalRank() {
        val definition = SourceLens.score("module.kt", "internal class Widget {", "Widget")
        val filename = SourceLens.score("src/Widget.kt", "build(Widget)", "widget")
        val mention = SourceLens.score("docs.md", "Use Widget", "Widget")
        assertTrue(definition > filename && filename > mention)
    }
    @Test fun extensionIsLiteralAndOptional() {
        assertTrue(SourceLens.matchesExtension("src/App.KT", " .kt "))
        assertTrue(SourceLens.matchesExtension("src/App.kt", ""))
        assertFalse(SourceLens.matchesExtension("src/App.kts", ".kt"))
        for (input in listOf("*.kt", "../kt", "kt,py", ".", "verylongsuffix")) {
            assertFalse(input, SourceLens.validExtensionFilter(input))
            assertFalse(input, SourceLens.matchesExtension("src/App.kt", input))
        }
    }

    @Test fun wholeTermUsesUnicodeIdentifierBoundariesAndLiteralText() {
        val text = "widget widget_1 xwidget виджетwidget (Widget) widget2"
        val whole = SourceLens.literalExpression("widget", matchCase = false, wholeTerm = true)
        assertEquals(listOf("widget", "Widget"), whole.findAll(text).map { it.value }.toList())
        val punctuation = SourceLens.literalExpression("a.b", matchCase = true, wholeTerm = true)
        assertEquals(listOf("a.b"), punctuation.findAll("x a.b axb A.b").map { it.value }.toList())
        assertTrue(SourceLens.literalExpression("виджет", false, true).containsMatchIn("Класс Виджет."))
    }
}
