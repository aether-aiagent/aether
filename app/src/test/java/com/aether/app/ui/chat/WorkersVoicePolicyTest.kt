package com.aether.app.ui.chat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WorkersVoicePolicyTest {
    private val account = "a".repeat(32)
    private val url = "https://api.cloudflare.com/client/v4/accounts/$account/ai/v1"
    @Test fun officialEndpointOnly() {
        assertEquals(account, WorkersVoicePolicy.accountFromEndpoint(url))
        assertEquals(account, WorkersVoicePolicy.accountFromEndpoint("$url/"))
        listOf(
            url.replace("https:", "http:"),
            url.replace("api.cloudflare.com", "api.cloudflare.com.invalid"),
            url.replace("api.cloudflare.com", "api.cloudflare.com@invalid.test"),
            url.replace(account, "a".repeat(31)),
            "$url?token=bad",
            "$url/../",
        ).forEach { assertNull(WorkersVoicePolicy.accountFromEndpoint(it)) }
    }

    @Test fun endpointingUsesOnlyTwoModes() {
        assertEquals(850, WorkersVoicePolicy.silenceMs(850))
        assertEquals(2_000, WorkersVoicePolicy.silenceMs(2_000))
        assertEquals(850, WorkersVoicePolicy.silenceMs(Int.MIN_VALUE))
        assertEquals(2_000, WorkersVoicePolicy.silenceMs(Int.MAX_VALUE))
    }
}
