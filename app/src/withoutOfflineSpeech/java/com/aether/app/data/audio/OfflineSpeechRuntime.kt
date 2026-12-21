package com.aether.app.data.audio

import java.io.File

internal class OfflineSpeechRuntime {
    @Suppress("UNUSED_PARAMETER")
    fun decode(dir: File, pcm: FloatArray, language: String = ""): String = error("Offline speech engine is not in this build")
    fun release() = Unit
    companion object { val available: Boolean get() = false }
}
