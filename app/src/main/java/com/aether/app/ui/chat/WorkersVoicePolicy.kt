package com.aether.app.ui.chat

internal object WorkersVoicePolicy {
    const val FAST_PAUSE_MS = 850
    const val RELAXED_PAUSE_MS = 2_000
    private val endpoint = Regex("^https://api\\.cloudflare\\.com/client/v4/accounts/([0-9a-fA-F]{32})/ai/v1/?$")
    fun accountFromEndpoint(url: String): String? = endpoint.matchEntire(url)?.groupValues?.get(1)
    fun silenceMs(value: Int): Int = if (value > 1_000) RELAXED_PAUSE_MS else FAST_PAUSE_MS
}
