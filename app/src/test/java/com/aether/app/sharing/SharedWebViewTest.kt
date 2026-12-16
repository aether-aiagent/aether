package com.aether.app.sharing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SharedWebViewTest {
    @Test fun textIsPlainAndNeverUsedForNavigationOrBrowserHistory() {
        val name = "Review <A> & 'B' \"C\""
        val html = SharedWebView.render(name, listOf(SharedChatLine(true, "List<Int>\n\t3 > 2 & 1 < 2")), "en", true)
        assertTrue("Review &lt;A&gt; &amp; &#39;B&#39; &quot;C&quot;" in html)
        assertTrue("List&lt;Int&gt;\n\t3 &gt; 2 &amp; 1 &lt; 2" in html)
        assertFalse(name in html)
        assertTrue("<title>Aether · Shared session</title>" in html)
        assertTrue("""<meta http-equiv="refresh" content="7">""" in html)
        assertEquals(1, Regex("href=").findAll(html).count())
        assertTrue("""href="#latest"""" in html)
        for (marker in listOf("<script", "<form", "<iframe", "src=", "url(", "https:", "http:")) {
            assertFalse(marker, marker in html.lowercase())
        }
    }

    @Test fun emptyGuestViewUsesOnlySupportedLocaleAndTheme() {
        val ru = SharedWebView.render("", emptyList(), "RU-ru", false)
        assertTrue("""<html lang="ru" class="light">""" in ru)
        assertTrue("Только чтение" in ru && "Пока нет сообщений." in ru)
        assertFalse("href=" in ru)
        val en = SharedWebView.render(" ", emptyList(), "unknown locale", true)
        assertTrue("""<html lang="en" class="dark">""" in en)
        assertTrue("Read only" in en && "No messages yet." in en)
        assertFalse("unknown locale" in en)
    }

    @Test fun showsOnlyRecentMessagesInConversationOrder() {
        val lines = (1..80).map { SharedChatLine(it % 2 == 1, "message-$it!") }
        val html = SharedWebView.render("Notes", lines, "ru", true)
        assertEquals(60, Regex("<article").findAll(html).count())
        assertFalse("message-20!" in html)
        assertTrue(html.indexOf("message-21!") >= 0)
        assertTrue(html.indexOf("message-21!") < html.indexOf("message-80!"))
        assertTrue("<h2>Владелец</h2>" in html && "<h2>Aether</h2>" in html)
    }

    @Test fun heavyTextIsCappedBeforeEscapingAndPrefersNewerMessages() {
        val large = SharedChatLine(true, "\"".repeat(200_000))
        val lines = List(100) { large } + SharedChatLine(false, "newest")
        val html = SharedWebView.render(large.text, lines, "en", false)
        assertTrue("newest" in html)
        assertTrue("&quot;…" in html)
        assertEquals(12, Regex("<article").findAll(html).count())
        assertTrue(html.toByteArray().size < 320_000)
        assertTrue(html.endsWith("</body></html>"))
    }

    @Test fun handlesUnicodeAndTruncationWithoutSplittingPairs() {
        val lines = listOf(
            SharedChatLine(false, "Список ✓ 👋\u0001\u202e"),
            SharedChatLine(true, "x".repeat(4095) + "👋"),
            SharedChatLine(false, "end\uD800"),
        )
        val html = SharedWebView.render("🙂", lines, "ru_RU", true)
        assertTrue("Список ✓ 👋��" in html)
        assertTrue("xxx…</div>" in html)
        assertTrue("end�</div>" in html)
        assertTrue(Charsets.UTF_8.newEncoder().canEncode(html))
    }
}
