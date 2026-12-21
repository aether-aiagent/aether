package com.aether.app.data.audio

import com.k2fsa.sherpa.onnx.OfflineModelConfig
import com.k2fsa.sherpa.onnx.OfflineRecognizer
import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig
import com.k2fsa.sherpa.onnx.OfflineWhisperModelConfig
import java.io.File

internal class OfflineSpeechRuntime {
    private var model: OfflineRecognizer? = null

    @Synchronized fun decode(dir: File, pcm: FloatArray, language: String = ""): String {
        val recognizer = model ?: OfflineRecognizer(
            config = OfflineRecognizerConfig(
                modelConfig = OfflineModelConfig(
                    whisper = OfflineWhisperModelConfig(
                        encoder = File(dir, "small-encoder.int8.onnx").absolutePath,
                        decoder = File(dir, "small-decoder.int8.onnx").absolutePath,
                        language = "",
                        task = "transcribe",
                    ),
                    tokens = File(dir, "small-tokens.txt").absolutePath,
                    numThreads = 2,
                    provider = "cpu",
                ),
            ),
        ).also { model = it }
        val stream = recognizer.createStream()
        return try {
            if (language in setOf("ru", "en")) stream.setOption("language", language)
            OfflineSpeechSignal.normalizeQuiet(pcm)
            stream.acceptWaveform(pcm, 16_000)
            recognizer.decode(stream)
            recognizer.getResult(stream).text.trim()
        } finally { stream.release() }
    }

    @Synchronized fun release() { model?.release(); model = null }

    companion object {
        val available: Boolean
            get() = runCatching { System.loadLibrary("sherpa-onnx-jni") }.isSuccess
    }
}
