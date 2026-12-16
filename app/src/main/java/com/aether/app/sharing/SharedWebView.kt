package com.aether.app.sharing

/** An already-authorized plain-text message. Never pass raw chat or settings records here. */
internal data class SharedChatLine(val owner: Boolean, val text: String)

/** The guest sees one immutable snapshot. No scripts, external resources or write controls. */
internal object SharedWebView {
    private const val MAX_MESSAGES = 60
    private const val MAX_LINE = 4096
    private const val MAX_TEXT = 48_000
    private const val MAX_TITLE = 160
    private const val REFRESH_SECONDS = 7

    fun render(title: String, lines: List<SharedChatLine>, language: String, dark: Boolean): String {
        val ru = language.take(3).lowercase() in setOf("ru", "ru-", "ru_")
        val session = if (ru) "Общая сессия" else "Shared session"
        val readOnly = if (ru) "Только чтение" else "Read only"
        val host = if (ru) "Владелец" else "Host"
        val latest = if (ru) "К последнему" else "Go to latest"
        val notice = if (ru) {
            "Последние сообщения · Обновление каждые $REFRESH_SECONDS с. Владелец видит число активных IP-адресов."
        } else {
            "Recent messages · Refreshes every $REFRESH_SECONDS s. The host sees a count of active IP addresses."
        }

        // Bound before escaping. At most six UTF-8 bytes per input code unit, plus fixed markup.
        var first = lines.size
        var remaining = MAX_TEXT
        while (first > 0 && lines.size - first < MAX_MESSAGES) {
            val cost = minOf(lines[first - 1].text.length, MAX_LINE)
            if (cost > remaining) break
            remaining -= cost
            first--
        }
        return buildString {
            append(
                """
                <!doctype html>
                <html lang="${if (ru) "ru" else "en"}" class="${if (dark) "dark" else "light"}">
                <head>
                <meta charset="utf-8">
                <meta name="viewport" content="width=device-width, initial-scale=1">
                <meta name="referrer" content="no-referrer">
                <meta name="robots" content="noindex, nofollow, noarchive">
                <meta name="format-detection" content="telephone=no">
                <meta http-equiv="refresh" content="$REFRESH_SECONDS">
                <title>Aether · $session</title>
                <style>$css</style>
                </head>
                <body>
                <header>
                <strong>
                <svg viewBox="0 0 24 24" width="25" height="25" aria-hidden="true" fill="currentColor">
                <path d="M2,20 10.25,2 13.75,2 17.05,9.2 13.4,10.88 12,7.83 6.42,20 Z M15.8,16.12 19.45,14.44 22,20 17.58,20 Z M11,13.8 22,8.74 20,12.5 9,17.56 Z"/>
                </svg>Aether</strong>
                <span class="badge">$readOnly</span>
                </header>
                <main>
                <div class="bar"><span>$session</span>${if (lines.isNotEmpty()) """<a href="#latest">$latest ↓</a>""" else ""}</div>
                <h1 dir="auto">
                """.trimIndent(),
            )
            text(title.take(MAX_TITLE + 1).ifBlank { session }, MAX_TITLE)
            append("</h1><p class=\"note\">$notice</p>")
            if (lines.isEmpty()) {
                append(if (ru) "<p>Пока нет сообщений.</p>" else "<p>No messages yet.</p>")
            }
            for (index in first until lines.size) {
                val line = lines[index]
                append(if (line.owner) """<article class="owner">""" else "<article>")
                append("<h2>").append(if (line.owner) host else "Aether").append("</h2>")
                append("""<div class="message" dir="auto">""")
                text(line.text, MAX_LINE)
                append("</div></article>")
            }
            append("""<div id="latest"></div></main></body></html>""")
        }
    }

    // Text nodes only: values are never copied into attributes, URLs, CSS or the tab title.
    private fun StringBuilder.text(value: String, limit: Int) {
        val end = minOf(value.length, limit)
        var i = 0
        while (i < end) {
            when (val c = value[i++]) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                '\'' -> append("&#39;")
                '\n', '\r', '\t' -> append(c)
                in '\u202a'..'\u202e', in '\u2066'..'\u2069' -> append('\uFFFD')
                else -> when {
                    c.isHighSurrogate() && i < end && value[i].isLowSurrogate() -> append(c).append(value[i++])
                    c.isHighSurrogate() && i == end && end < value.length -> break
                    c.isSurrogate() || c.isISOControl() -> append('\uFFFD')
                    else -> append(c)
                }
            }
        }
        if (value.length > end) append('…')
    }

    // Monochrome Studio palette and the same vector mark as ic_aether_mark.xml.
    private val css = """
        .dark{color-scheme:dark;--bg:#0a0a0a;--fg:#f4f4f4;--dim:#b3b3b3;--line:#333;--panel:#1b1b1b}
        .light{color-scheme:light;--bg:#fff;--fg:#191919;--dim:#555;--line:#d7d7d7;--panel:#f2f2f2}
        *{box-sizing:border-box}
        body{max-width:49rem;margin:auto;padding:0 clamp(16px,5vw,36px) 2rem;
             background:var(--bg);color:var(--fg);font:1rem/1.6 system-ui,sans-serif;overflow-wrap:anywhere}
        header,.bar,strong{display:flex;align-items:center;gap:.5rem;flex-wrap:wrap}
        header,.bar{justify-content:space-between}
        header{padding:1.15rem 0;border-bottom:1px solid var(--line)}
        strong{font-size:1.15rem;letter-spacing:-.03em}
        .badge{border:1px solid var(--line);border-radius:2rem;padding:.28rem .7rem;font-size:.81rem}
        .bar,.note,h2{color:var(--dim);font-size:.875rem}
        .bar{margin-top:1.5rem;min-height:44px}
        a{color:var(--fg);padding:.7rem 0;text-underline-offset:.25em}
        h1{font-size:clamp(1.5rem,5vw,2rem);line-height:1.2;letter-spacing:-.03em;margin:.35rem 0 .7rem}
        .note{margin:0 0 2rem}
        article{margin:1.6rem 0}
        h2{margin:0 0 .4rem;font-weight:600}
        .message{white-space:pre-wrap;tab-size:4;unicode-bidi:plaintext}
        .owner{width:fit-content;max-width:92%;margin-left:auto;background:var(--panel);
               border-radius:1.2rem 1.2rem .35rem 1.2rem;padding:.9rem 1.1rem}
    """.trimIndent()
}
