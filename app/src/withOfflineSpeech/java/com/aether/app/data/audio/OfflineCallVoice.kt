package com.aether.app.data.audio

import com.k2fsa.sherpa.onnx.GenerationConfig
import com.k2fsa.sherpa.onnx.OfflineTts
import com.k2fsa.sherpa.onnx.OfflineTtsConfig
import com.k2fsa.sherpa.onnx.OfflineTtsModelConfig
import com.k2fsa.sherpa.onnx.OfflineTtsSupertonicModelConfig
import com.aether.app.data.OfflineVoicePreset
import java.io.File

internal class OfflineCallVoice(private val dir: File) {
    private fun path(name: String) = File(dir, name).absolutePath
    private val tts = OfflineTts(config = OfflineTtsConfig(
        model = OfflineTtsModelConfig(
            supertonic = OfflineTtsSupertonicModelConfig(
                durationPredictor = path("duration_predictor.int8.onnx"),
                textEncoder = path("text_encoder.int8.onnx"),
                vectorEstimator = path("vector_estimator.int8.onnx"),
                vocoder = path("vocoder.int8.onnx"),
                ttsJson = path("tts.json"),
                unicodeIndexer = path("unicode_indexer.bin"),
                voiceStyle = path("voice.bin"),
            ), numThreads = 2, provider = "cpu",
        ),
    ))

    fun writeWav(text: String, language: String, speed: Float, preset: OfflineVoicePreset, out: File) {
        val audio = tts.generateWithConfig(text, GenerationConfig(
            sid = preset.speakerId,
            speed = speed.coerceIn(.75f, 1.4f),
            numSteps = preset.synthesisSteps,
            extra = mapOf("lang" to language),
        ))
        try { check(audio.samples.isNotEmpty() && audio.save(out.absolutePath)) }
        finally { audio.samples.fill(0f) }
    }

    fun release() = tts.release()
}
