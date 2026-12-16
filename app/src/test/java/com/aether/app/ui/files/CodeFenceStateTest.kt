package com.aether.app.ui.files

import org.junit.Assert.*
import org.junit.Test

class CodeFenceStateTest {
    private val kotlin = requireNotNull(CodeTokenizer.langForName("kotlin title=example"))
    private val python = requireNotNull(CodeTokenizer.langForName("python3"))
    private val code = CodeTokenizer.FenceState.CODE

    @Test fun blockCommentsCrossLinesWithoutTreatingUriAsComment() {
        val first = CodeTokenizer.tokenizeFenceLine(kotlin, "val url = \"https://example.test/\"; /* start", code)
        assertEquals(CodeTokenizer.FenceState.BLOCK_COMMENT, first.nextState)
        assertTrue(first.tokens.any { it.type == TokenType.STRING })
        val inside = CodeTokenizer.tokenizeFenceLine(kotlin, "val ignored = 5", first.nextState)
        assertEquals(listOf(TokenType.COMMENT), inside.tokens.map { it.type })
        val next = CodeTokenizer.tokenizeFenceLine(kotlin, "end */ val count = 1", inside.nextState)
        assertEquals(code, next.nextState)
        assertEquals(Token(0, 6, TokenType.COMMENT), next.tokens.first())
        assertTrue(next.tokens.any { it.type == TokenType.KEYWORD })
    }

    @Test fun pythonTripleQuotedTextKeepsHashLiteralUntilClosingQuote() {
        val first = CodeTokenizer.tokenizeFenceLine(python, "s = \"\"\"hello", code)
        assertEquals(CodeTokenizer.FenceState.TRIPLE_DOUBLE, first.nextState)
        val inside = CodeTokenizer.tokenizeFenceLine(python, "# это не комментарий", first.nextState)
        assertEquals(listOf(TokenType.STRING), inside.tokens.map { it.type })
        val end = CodeTokenizer.tokenizeFenceLine(python, "\"\"\" # normal comment", inside.nextState)
        assertEquals(code, end.nextState)
        assertEquals(listOf(TokenType.STRING, TokenType.COMMENT), end.tokens.map { it.type })
    }

    @Test fun markupCommentDoesNotBreakTagHighlightingAfterIt() {
        val html = requireNotNull(CodeTokenizer.langForName("html"))
        val first = CodeTokenizer.tokenizeFenceLine(html, "<!-- start", code)
        val end = CodeTokenizer.tokenizeFenceLine(html, "--><b>done</b>", first.nextState)
        assertEquals(code, end.nextState)
        assertTrue(end.tokens.any { it.type == TokenType.HTML_TAG })
    }
}
