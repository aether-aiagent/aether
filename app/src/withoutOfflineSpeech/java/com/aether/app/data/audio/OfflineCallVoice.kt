package com.aether.app.data.audio

import com.aether.app.data.OfflineVoicePreset
import java.io.File

@Suppress("UNUSED_PARAMETER")
internal class OfflineCallVoice(dir: File) {
    fun writeWav(text: String, language: String, speed: Float, preset: OfflineVoicePreset, out: File): Unit =
        error("Offline speech engine is not in this build")
    fun release() = Unit
}
