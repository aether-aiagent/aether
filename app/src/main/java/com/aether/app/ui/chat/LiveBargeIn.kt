package com.aether.app.ui.chat

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** An opt-in local listener used only while this session's own TTS is speaking. */
internal class LiveBargeIn(private val context: Context, private val scope: CoroutineScope) {
    private var recognizer: SpeechRecognizer? = null
    private var owner: String? = null
    private var pending: Job? = null
    private var opened = 0

    fun start(id: String, assistantSpeech: String, onInterrupt: (String?) -> Unit) {
        stop()
        if (Build.VERSION.SDK_INT < 31 || !SpeechRecognizer.isOnDeviceRecognitionAvailable(context)) return
        val sr = runCatching { SpeechRecognizer.createOnDeviceSpeechRecognizer(context) }.getOrNull() ?: return
        owner = id
        recognizer = sr
        opened = 0
        val echoReference = LiveUtteranceFilter.normalize(assistantSpeech)
        var floor = 0f
        var peaks = 0
        fun restart(wait: Long) {
            if (owner != id || opened >= 12) { stop(id); return }
            pending?.cancel()
            pending = scope.launch {
                delay(wait)
                if (owner == id) {
                    opened++
                    peaks = 0
                    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                        putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                        putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
                        putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                        putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 450L)
                    }
                    runCatching { sr.startListening(intent) }.onFailure { stop(id) }
                }
            }
        }
        sr.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) = Unit
            override fun onBeginningOfSpeech() = Unit
            override fun onBufferReceived(buffer: ByteArray?) = Unit
            override fun onEndOfSpeech() = Unit
            override fun onPartialResults(partialResults: Bundle?) = Unit
            override fun onEvent(eventType: Int, params: Bundle?) = Unit
            override fun onRmsChanged(rmsdB: Float) {
                if (owner != id || !rmsdB.isFinite()) return
                if (rmsdB >= maxOf(7f, floor + 5f)) peaks++
                else floor = (floor * .88f + rmsdB * .12f).coerceIn(-4f, 9f)
            }
            override fun onResults(results: Bundle?) {
                if (owner != id) return
                val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty().trim()
                val confidence = results?.getFloatArray(SpeechRecognizer.CONFIDENCE_SCORES)?.firstOrNull()
                    ?.takeIf { it.isFinite() && it in 0f..1f }
                when (LiveUtteranceFilter.interruption(text, echoReference, loud = peaks >= 2, confidence = confidence)) {
                    LiveInterrupt.IGNORE -> restart(150)
                    LiveInterrupt.STOP_ONLY -> { stop(id); onInterrupt(null) }
                    LiveInterrupt.SEND_SPEECH -> { stop(id); onInterrupt(text) }
                }
            }
            override fun onError(error: Int) {
                if (owner != id) return
                when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT,
                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> restart(400)
                    else -> stop(id)
                }
            }
        })
        restart(80)
    }

    /** Discard late callbacks; destroy the recognizer before resuming the ordinary listener. */
    fun stop(id: String? = null) {
        if (id != null && id != owner) return
        owner = null
        pending?.cancel()
        pending = null
        val sr = recognizer
        recognizer = null
        if (sr != null) {
            runCatching { sr.cancel() }
            runCatching { sr.destroy() }
        }
    }
}
