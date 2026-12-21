package com.aether.app.data.audio

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlin.math.sqrt

/** Bounded PCM microphone input, no audio files or network. Initial speech is kept in a short ring. */
internal object OfflineMic {
    private const val RATE = 16_000
    private const val FRAME = 480
    private const val MAX = RATE * 28
    @SuppressLint("MissingPermission") // The Live entry point asks for RECORD_AUDIO before creating a session.
    suspend fun capture(quietMs: Int, idleTimeoutMs: Int?, fixedDurationMs: Int? = null, update: suspend (Float, Boolean) -> Unit): FloatArray {
        val fixedSamples = fixedDurationMs?.coerceIn(1_000, 10_000)?.let { RATE * it / 1000 }
        val min = AudioRecord.getMinBufferSize(RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        check(min > 0)
        val mic = AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, RATE, AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT, maxOf(min, FRAME * 8))
        try {
            check(mic.state == AudioRecord.STATE_INITIALIZED)
            mic.startRecording()
            check(mic.recordingState == AudioRecord.RECORDSTATE_RECORDING)
            val chunk = ShortArray(FRAME)
            val prefix = ShortArray(RATE / 3)
            val samples = FloatArray(MAX)
            var cursor = 0
            var preSize = 0
            var size = 0
            val gate = OfflineSpeechGate()
            var quietSamples = 0
            var speaking = false
            var idleSamples = 0
            while (size < MAX) {
                currentCoroutineContext().ensureActive()
                val count = mic.read(chunk, 0, chunk.size, AudioRecord.READ_BLOCKING)
                check(count >= 0)
                if (count == 0) continue
                var squares = 0.0
                for (i in 0 until count) squares += chunk[i].toDouble() * chunk[i]
                val rms = sqrt(squares / count).toFloat()
                if (fixedSamples != null) {
                    for (i in 0 until minOf(count, fixedSamples - size)) samples[size++] = chunk[i] / 32768f
                    update((rms / 5_000f).coerceIn(0f, 1f), true)
                    if (size >= fixedSamples) break
                    continue
                }
                val active = gate.frame(rms, count)
                if (!speaking) {
                    for (i in 0 until count) {
                        prefix[cursor] = chunk[i]
                        cursor = (cursor + 1) % prefix.size
                        preSize = (preSize + 1).coerceAtMost(prefix.size)
                    }
                    idleSamples += count
                    if (idleTimeoutMs != null && !active && !gate.started && idleSamples >= RATE * idleTimeoutMs / 1000)
                        return FloatArray(0)
                    if (gate.started) {
                        speaking = true
                        val start = (cursor - preSize + prefix.size) % prefix.size
                        for (i in 0 until preSize) samples[size++] = prefix[(start + i) % prefix.size] / 32768f
                    }
                } else {
                    for (i in 0 until minOf(count, MAX - size)) samples[size++] = chunk[i] / 32768f
                    quietSamples = if (active) 0 else quietSamples + count
                    if (quietSamples >= RATE * quietMs.coerceIn(600, 3000) / 1000) break
                }
                update((rms / 5_000f).coerceIn(0f, 1f), speaking)
            }
            // Keep a small tail for recognition, not three seconds of silence.
            return samples.copyOf((size - (quietSamples - RATE / 5).coerceAtLeast(0)).coerceAtLeast(0))
        } finally {
            runCatching { mic.stop() }
            mic.release()
        }
    }
}
