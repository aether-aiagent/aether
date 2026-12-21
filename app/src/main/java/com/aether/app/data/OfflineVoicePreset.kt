package com.aether.app.data

import kotlinx.serialization.Serializable

/** Speaker indices refer to the exact pinned Supertonic 3 voice.bin. */
@Serializable
enum class OfflineVoicePreset(
    val speakerId: Int,
    val synthesisSteps: Int,
    val playbackPitch: Float = 1f,
) {
    NATURAL(7, 8), // M3, the first voice in the comparison.
    WARM(8, 8, .891f), // M4, down two semitones without slowing the rhythm.
    LOW(6, 8),  // M2
    ORIGINAL(0, 5), // Original F1; retain the original synthesis settings.
}
