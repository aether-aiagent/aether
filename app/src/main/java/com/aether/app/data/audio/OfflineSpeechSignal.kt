package com.aether.app.data.audio

import kotlin.math.abs
import kotlin.math.sqrt

/** PCM16 RMS gate with a short hangover so natural syllable gaps don't reset onset. */
internal class OfflineSpeechGate(private val minRms: Float = 95f) {
    private var floor = 48f
    private var onset = 0
    private var gap = 0
    var started = false
        private set

    fun frame(rms: Float, samples: Int): Boolean {
        val active = rms > maxOf(minRms, floor * 2.35f + 24f)
        if (active) {
            onset += samples
            gap = 0
            if (onset >= 1_920) started = true
        } else if (!started) {
            gap += samples
            if (gap >= 1_440) onset = 0
            floor = (floor * .95f + rms * .05f).coerceIn(24f, 4_000f)
        }
        return active
    }
}
internal object OfflineSpeechSignal {
    fun rms(pcm: FloatArray): Float {
        if (pcm.isEmpty()) return 0f
        return sqrt(pcm.sumOf { it.toDouble() * it } / pcm.size).toFloat()
    }

    /** Boost quiet but real audio, never amplify a nearly silent recording. */
    fun normalizeQuiet(pcm: FloatArray) {
        if (rms(pcm) < .0008f) return
        val peak = pcm.maxOfOrNull(::abs) ?: return
        if (peak <= 0f) return
        val gain = (.6f / peak).coerceIn(1f, 6f)
        if (gain > 1f) for (i in pcm.indices) pcm[i] *= gain
    }
}
