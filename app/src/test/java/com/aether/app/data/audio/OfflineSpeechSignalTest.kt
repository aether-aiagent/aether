package com.aether.app.data.audio

import org.junit.Assert.*
import org.junit.Test

class OfflineSpeechSignalTest {
    @Test fun idleNoiseDoesNotStartSpeech() {
        val gate = OfflineSpeechGate()
        repeat(90) { assertFalse(gate.frame(40f, 480)) }
        assertFalse(gate.started)
    }

    @Test fun quietSyllablesCanStartDespiteShortGaps() {
        val gate = OfflineSpeechGate()
        repeat(10) { gate.frame(45f, 480) }
        repeat(2) {
            assertTrue(gate.frame(190f, 480))
            assertFalse(gate.frame(45f, 480))
        }
        repeat(2) { gate.frame(190f, 480) }
        assertTrue(gate.started)
    }

    @Test fun briefNoisePopDoesNotStartSpeech() {
        val gate = OfflineSpeechGate()
        gate.frame(1_000f, 480)
        repeat(8) { gate.frame(40f, 480) }
        assertFalse(gate.started)
    }

    @Test fun normalizationPreservesSilenceAndBoostsQuietInput() {
        val silence = FloatArray(640)
        OfflineSpeechSignal.normalizeQuiet(silence)
        assertEquals(0f, OfflineSpeechSignal.rms(silence), 0f)
        val quiet = FloatArray(640) { if (it % 2 == 0) .02f else -.02f }
        OfflineSpeechSignal.normalizeQuiet(quiet)
        assertEquals(.12f, OfflineSpeechSignal.rms(quiet), .0001f)
    }
}
