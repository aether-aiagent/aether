package com.aether.app.ui.chat

import org.junit.Assert.assertEquals
import org.junit.Test

class LiveUtteranceFilterTest {
    @Test fun ignoresNoiseAndQuietAgreement() {
        for (text in listOf("", "…", "Угу.", "мгм", "uh-huh")) {
            assertEquals(LiveInterrupt.IGNORE, LiveUtteranceFilter.interruption(text, "другой ответ", false))
        }
    }

    @Test fun loudAgreementStopsWithoutSendingIt() {
        assertEquals(LiveInterrupt.STOP_ONLY, LiveUtteranceFilter.interruption("Угу!", "другой ответ", true))
    }

    @Test fun shortRealWordsAndPrefacedRequestsRemainValid() {
        for (text in listOf("нет", "да", "стой", "угу, открой настройки", "no", "uh-huh show me")) {
            assertEquals(LiveInterrupt.SEND_SPEECH, LiveUtteranceFilter.interruption(text, "другой ответ", false))
        }
    }

    @Test fun suppressesRecognizedAssistantEcho() {
        assertEquals(LiveInterrupt.IGNORE, LiveUtteranceFilter.interruption("громкое эхо!", "тут громкое эхо не принимается", true))
        assertEquals(LiveInterrupt.IGNORE, LiveUtteranceFilter.interruption("угу", "он сказал угу вчера", true))
    }

    @Test fun requiresEvidenceForUnclearBackgroundWords() {
        assertEquals(LiveInterrupt.IGNORE, LiveUtteranceFilter.interruption("стол", "", false))
        assertEquals(LiveInterrupt.IGNORE, LiveUtteranceFilter.interruption("открыть проект", "", true, .19f))
        assertEquals(LiveInterrupt.SEND_SPEECH, LiveUtteranceFilter.interruption("повтори", "", false, .82f))
        assertEquals(LiveInterrupt.SEND_SPEECH, LiveUtteranceFilter.interruption("спросить", "", false))
    }
}
