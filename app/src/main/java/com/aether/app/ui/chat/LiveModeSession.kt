package com.aether.app.ui.chat

import androidx.compose.runtime.Immutable
import com.aether.app.AppContainer
import com.aether.app.R
import com.aether.app.agent.LiveDelegateError
import com.aether.app.agent.LiveDelegateStart
import com.aether.app.agent.LiveDelegateTarget
import com.aether.app.agent.LiveExchange
import com.aether.app.agent.LiveMode
import com.aether.app.agent.LiveTranscript
import com.aether.app.agent.SideContext
import com.aether.app.agent.SideEvent
import com.aether.app.agent.SubagentStatus
import com.aether.app.core.ChatMessage
import com.aether.app.core.Role
import com.aether.app.core.ToolCallData
import com.aether.app.core.response.RichResponse
import com.aether.app.data.AppSettings
import com.aether.app.data.LiveModeAccess
import com.aether.app.data.audio.OfflineSpeechModels
import com.aether.app.data.audio.OfflineSpeechRuntime
import com.aether.app.data.audio.OfflineTtsModels
import com.aether.app.data.audio.SpeechText
import com.aether.app.data.audio.TtsPhase
import com.aether.app.llm.ProviderConfig
import com.aether.app.llm.effectiveApiKey
import com.aether.app.tools.ToolResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID

enum class LivePhase { STARTING, LISTENING, THINKING, SPEAKING, PAUSED }

@Immutable
data class LiveUi(
    val phase: LivePhase = LivePhase.STARTING,
    val exchanges: List<LiveExchange> = emptyList(),
    /** What the user just said, while the reply is on its way. */
    val asking: String? = null,
    val streaming: String = "",
    /** Name of the tool the live model is using right now. */
    val tool: String? = null,
    val model: String = "",
    val access: LiveModeAccess = LiveModeAccess.READ,
    val error: String? = null,
    val notice: String? = null,
    val localConversation: Boolean = false,
    val workersAiCall: Boolean = false,
    val relaySuggestion: String? = null,
)

/**
 * One Live Mode conversation on a chat. Listening, the live model, speech
 * output and saving the transcript all run here; the overlay only renders
 * [state] and the listener's levels.
 */
class LiveModeSession(
    private val c: AppContainer,
    private val scope: CoroutineScope,
    private val sessionId: String,
    /** The chat's own model, used when Live Mode has no model of its own. */
    private val chatProvider: () -> ProviderConfig?,
    private val maxContextTokens: Int,
    /** Sends a message to the main agent exactly as the composer would. */
    private val sendToAgent: (String) -> Boolean,
    private val profile: com.aether.app.data.ChatAgentProfile? = null,
    private val requestedWorkersAiCall: Boolean = false,
) {
    private val liveId = UUID.randomUUID().toString()
    private val _state = MutableStateFlow(LiveUi())
    val state: StateFlow<LiveUi> = _state.asStateFlow()
    internal val relayRuns = c.runManager.liveDelegates(sessionId)
    internal val relayProviders = c.providers.providers
    internal val relayCatalogs = c.providers.catalogs
    internal val relaySettings = c.settings.settings

    private var workersAiConnection: WorkersAiVoiceCall.Connection? = null
    private var workersAiCall = false

    val listener = LiveListener(
        c.appContext,
        scope,
        // Live Mode transcribes with Groq Whisper; the key lives in the Groq
        // provider slot now, with the legacy single-key value as a fallback.
        groqKey = { workersAiConnection?.token ?: c.keys.voiceApiKey(com.aether.app.data.audio.VoicePresets.GROQ) ?: c.keys.groqApiKey() },
        transcribe = { file, key, model ->
            val current = workersAiConnection
            if (model == WorkersAiVoiceCall.STT_MODEL) {
                if (current == null) Result.failure(IllegalStateException("Call closed"))
                else WorkersAiVoiceCall.transcribe(current, file)
            } else com.aether.app.data.audio.GroqWhisperClient.transcribe(file, key, model)
        },
    )

    private val bargeIn = LiveBargeIn(c.appContext, scope)
    private var settings = AppSettings()
    private var context: SideContext? = null
    private var transcript: String? = null
    /** The live model's own conversation, tool rounds included. */
    private val conversation = mutableListOf<ChatMessage>()
    private var startup: Job? = null
    private var turn: Job? = null
    private var replyCount = 0
    private var closed = false

    fun start() {
        if (closed || _state.value.phase != LivePhase.STARTING) return
        cancelStartup()
        // Lifecycle callbacks and microphone operations run on Main. Publish the
        // job before starting it, even if every provider lookup is synchronous.
        val pending = scope.launch(Dispatchers.Main.immediate, start = CoroutineStart.LAZY) {
            val owner = coroutineContext[Job]
            try {
                val snapshot = c.settings.settings.first()
                val live = snapshot.liveMode
                check(live.workersAiCall == requestedWorkersAiCall) {
                    c.appContext.getString(R.string.aether_live_workers_ai_mode_changed)
                }
                if (requestedWorkersAiCall) {
                    val connection = WorkersAiVoiceCall.connection(c)
                        ?: error(c.appContext.getString(R.string.aether_live_workers_ai_missing))
                    val speechReady = withContext(Dispatchers.IO) {
                        !live.speakReplies || (OfflineSpeechRuntime.available && OfflineTtsModels.ready(c.appContext))
                    }
                    check(speechReady) { c.appContext.getString(R.string.aether_live_local_synthesis_required) }
                    if (!isActive || startup !== owner || closed || _state.value.phase != LivePhase.STARTING) return@launch
                    settings = snapshot
                    workersAiCall = true
                    workersAiConnection = connection
                    _state.update { it.copy(workersAiCall = true, model = "Workers AI · GPT-OSS 20B", access = LiveModeAccess.TALK) }
                    WorkersAiVoiceCall.playStartCue()
                    if (!isActive || startup !== owner || closed || _state.value.phase != LivePhase.STARTING) return@launch
                    _state.update { it.copy(phase = LivePhase.LISTENING) }
                    listener.start(
                        useGroq = true, model = WorkersAiVoiceCall.STT_MODEL, silence = WorkersVoicePolicy.silenceMs(live.silenceMs),
                        onUtterance = ::answer, useOffline = false,
                    )
                    return@launch
                }
                val local = live.localConversation
                _state.update { it.copy(localConversation = local) }
                val access = if (local) LiveModeAccess.TALK else live.access
                val provider = if (local) requireLocalConversationProvider(c, live.speakReplies) else resolveProvider(live.providerId, live.model)
                val key = withContext(Dispatchers.IO) {
                    if (provider.id == com.aether.app.llm.AetherProvider.ID) c.providers.aetherApiKey()
                    else provider.effectiveApiKey(c.providers.apiKey(provider.id))
                }
                check(key.isNotBlank() || com.aether.app.local.LocalModelCatalog.isLocal(provider.id)) {
                    c.appContext.getString(R.string.btw_error_no_key)
                }
                val (ctx, chat) = c.runManager.liveContext(
                    sessionId, provider, key, if (local) 2048 else maxContextTokens, access, profile.takeUnless { local },
                )
                if (!isActive || startup !== owner || closed || _state.value.phase != LivePhase.STARTING) return@launch
                settings = snapshot
                context = if (local) ctx.copy(
                    options = ctx.options.copy(maxOutputTokens = LOCAL_CONVERSATION_MAX_OUTPUT),
                    systemPrompt = ctx.systemPrompt + "\nReply in the language of the latest user message. " +
                        "You are a local voice model. Do not claim to launch workers or send messages. " +
                        "The app can send a reviewed brief when the user chooses that action.",
                ) else ctx
                transcript = if (local) null else chat
                _state.update { it.copy(model = if (local) provider.name else ctx.config.model, access = access) }
                listen()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!isActive || startup !== owner || closed || _state.value.phase == LivePhase.PAUSED) return@launch
                listener.pause()
                _state.update { it.copy(phase = LivePhase.PAUSED, error = e.message ?: c.appContext.getString(R.string.live_error_generic)) }
            } finally {
                if (startup === owner) startup = null
            }
        }
        startup = pending
        pending.start()
    }

    private fun cancelStartup() {
        val pending = startup
        startup = null
        pending?.cancel()
    }

    private suspend fun resolveProvider(providerId: String?, model: String?): ProviderConfig {
        if (providerId != null) {
            val saved = c.providers.providers.first().firstOrNull { it.id == providerId }
                ?: error(c.appContext.getString(R.string.live_error_model_missing))
            return saved.copy(model = model?.takeIf { it.isNotBlank() } ?: saved.model)
        }
        return chatProvider() ?: error(c.appContext.getString(R.string.ui_no_provider_configured_add_one_from_the))
    }

    private fun listen() {
        if (closed || context == null || _state.value.phase != LivePhase.STARTING) return
        _state.update { it.copy(phase = LivePhase.LISTENING) }
        listener.start(
            useGroq = !settings.liveMode.localConversation && settings.voiceEngine != AppSettings.VOICE_ENGINE_INBUILT,
            model = settings.groqWhisperModel,
            silence = settings.liveMode.silenceMs,
            onUtterance = ::answer,
            useOffline = settings.liveMode.localConversation || settings.liveMode.offlineRecognition,
        )
    }

    /** Microphone back on after a reply, a stop or a pause. */
    fun resume() {
        if (closed) return
        if (!workersAiCall && context == null) { _state.update { it.copy(error = null, phase = LivePhase.STARTING) }; start(); return }
        bargeIn.stop()
        turn?.cancel()
        c.tts.stop()
        _state.update { it.copy(phase = LivePhase.LISTENING, asking = null, streaming = "", tool = null, error = null) }
        listener.resume()
    }

    fun pause() {
        cancelStartup()
        bargeIn.stop()
        turn?.cancel()
        c.tts.stop()
        listener.pause()
        _state.update { it.copy(phase = LivePhase.PAUSED, asking = null, streaming = "", tool = null) }
    }

    /** Tapping the orb: stop talking or thinking and listen, or start listening when paused. */
    fun interrupt() {
        when (_state.value.phase) {
            LivePhase.LISTENING -> pause()
            LivePhase.STARTING -> Unit
            else -> resume()
        }
    }

    private fun answer(text: String) {
        if (closed || _state.value.phase != LivePhase.LISTENING) return
        if (workersAiCall) { answerWorkersAi(text); return }
        val ctx = context ?: return
        if (settings.liveMode.localConversation) pruneLocalHistory()
        // An interrupted turn left no reply; join the words so the request keeps alternating roles.
        val last = conversation.lastOrNull()
        if (last?.role == Role.USER) conversation[conversation.lastIndex] = last.copy(text = last.text + "\n\n" + text)
        else conversation += ChatMessage(role = Role.USER, text = text)
        val base = conversation.size
        _state.update {
            it.copy(phase = LivePhase.THINKING, asking = text, streaming = "", tool = null, error = null, notice = null,
                relaySuggestion = if (settings.liveMode.localConversation) LiveVoiceNotes.suggestedBrief(text) ?: it.relaySuggestion else null)
        }
        turn = scope.launch {
            var reply = ""
            var failure: String? = null
            try {
                val request = if (settings.liveMode.localConversation) {
                    val notes = LiveVoiceNotes.outputAsData(
                        relayRuns.first().filter { it.status == SubagentStatus.COMPLETED }.takeLast(2).map { it.output },
                    )
                    conversation.mapIndexed { index, message ->
                        val said = message.text.takeLast(LOCAL_CONVERSATION_MESSAGE_CHARS)
                        message.copy(text = if (index == conversation.lastIndex) {
                            // The normal small-model path intentionally omits the system role.
                            // Keep this compact hint in the local request even when agent context is off.
                            "Reply to the user's speech in one or two short sentences in its language. " +
                                "You cannot send tasks or run tools yourself.\n\n" +
                                (if (notes.isNotEmpty()) "$notes\n\n" else "") + "User's speech:\n$said"
                        } else said)
                    }
                } else LiveMode.requestMessages(transcript, conversation)
                c.runManager.askLive(ctx, request, ::intercept).collect { event ->
                    when (event) {
                        is SideEvent.Text -> _state.update { it.copy(streaming = it.streaming + event.text) }
                        is SideEvent.AssistantCommitted -> {
                            conversation += event.message
                            if (event.message.toolCalls.isEmpty()) reply = event.message.text.trim()
                            _state.update { it.copy(streaming = "") }
                        }
                        is SideEvent.ToolStarted -> _state.update { it.copy(tool = event.call.name) }
                        is SideEvent.ToolFinished -> {
                            conversation += event.message
                            _state.update { it.copy(tool = null) }
                        }
                        is SideEvent.Failed -> failure = event.message
                        is SideEvent.Finished -> if (reply.isEmpty()) failure = event.reason
                        else -> Unit
                    }
                }
            } catch (e: CancellationException) {
                // Stopped mid-reply: keep what was said so the transcript stays honest.
                reply = reply.ifEmpty { _state.value.streaming.trim() }
                rollBack(base)
                record(text, reply, partial = true)
                throw e
            } catch (e: Exception) {
                failure = e.message ?: c.appContext.getString(R.string.live_error_generic)
            }
            if (failure != null) rollBack(base)
            record(text, reply, partial = false)
            if (failure != null && reply.isEmpty()) {
                _state.update { it.copy(phase = LivePhase.PAUSED, asking = null, streaming = "", tool = null, error = failure) }
                return@launch
            }
            speakThenListen(reply)
        }
    }

    private fun answerWorkersAi(text: String) {
        val connection = workersAiConnection ?: return
        val heard = text.trim().take(WorkersAiVoiceCall.MAX_TURN_CHARS)
        if (heard.isBlank()) { listener.resume(); return }
        _state.update { it.copy(phase = LivePhase.THINKING, error = null, notice = null) }
        turn = scope.launch {
            val reply = try {
                WorkersAiVoiceCall.reply(connection, conversation.toList(), heard)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                if (!closed && _state.value.phase == LivePhase.THINKING) _state.update {
                    it.copy(phase = LivePhase.PAUSED, error = c.appContext.getString(R.string.aether_live_workers_ai_answer_failed))
                }
                return@launch
            }
            if (!isActive || closed || _state.value.phase != LivePhase.THINKING) return@launch
            conversation += ChatMessage(role = Role.USER, text = heard)
            conversation += ChatMessage(role = Role.ASSISTANT, text = reply)
            while (conversation.size > 6) conversation.subList(0, 2).clear()
            speakThenListen(reply)
        }
    }

    /** Keep complete recent turns only; the 0.5B model has a small prompt budget. */
    private fun pruneLocalHistory() {
        while (conversation.size > 2 && conversation[0].role == Role.USER && conversation[1].role == Role.ASSISTANT) {
            conversation.subList(0, 2).clear()
        }
    }

    /** Drops a half-finished tool round, which a later request could not replay. */
    private fun rollBack(size: Int) {
        while (conversation.size > size) conversation.removeAt(conversation.lastIndex)
    }

    private fun record(user: String, reply: String, partial: Boolean) {
        if (reply.isNotEmpty() && conversation.lastOrNull()?.role != Role.ASSISTANT)
            conversation += ChatMessage(role = Role.ASSISTANT, text = reply)
        val exchanges = _state.value.exchanges + LiveExchange(user, reply)
        _state.update { it.copy(exchanges = exchanges, asking = null, streaming = "", tool = null,
            notice = if (partial) null else it.notice) }
        c.runManager.saveLiveTranscript(sessionId, liveId, exchanges)
    }

    private suspend fun speakThenListen(
        reply: String, explicitlyRequested: Boolean = false, resumeMic: Boolean = true,
    ) {
        val speakable = (settings.liveMode.speakReplies || explicitlyRequested) &&
            SpeechText.isSpeakable(SpeechText.forSpeech(RichResponse.plainText(reply)))
        if (speakable) {
            val id = "live-$liveId-${replyCount++}"
            _state.update { it.copy(phase = LivePhase.SPEAKING) }
            val offlineSpeech = workersAiCall || settings.liveMode.localConversation || settings.liveMode.offlineSynthesis
            c.tts.enqueueAuto(id, reply, offline = offlineSpeech)
            // Groq needs a moment to synthesize before playback starts.
            try {
                val timeout = if (offlineSpeech) 60_000L else SPEECH_START_TIMEOUT_MS
                val started = withTimeoutOrNull(timeout) {
                    c.tts.state.first { it.messageId == id && it.phase != TtsPhase.IDLE }
                }
                if (started != null) {
                    val playing = if (started.phase == TtsPhase.SPEAKING) started else
                        c.tts.state.first { it.messageId != id || it.phase != TtsPhase.PREPARING }
                    if (resumeMic && playing.messageId == id && playing.phase == TtsPhase.SPEAKING && !workersAiCall && settings.liveMode.voiceInterruptions) {
                        val spoken = SpeechText.forSpeech(RichResponse.plainText(reply))
                        bargeIn.start(id, spoken) { heard ->
                            val current = c.tts.state.value
                            if (!closed && _state.value.phase == LivePhase.SPEAKING &&
                                current.messageId == id && current.phase == TtsPhase.SPEAKING) {
                                turn?.cancel()
                                c.tts.stop()
                                _state.update { it.copy(phase = LivePhase.LISTENING) }
                                listener.resume(initialPhrase = heard)
                            }
                        }
                    }
                    c.tts.state.first { it.messageId != id || it.phase == TtsPhase.IDLE }
                } else if (c.tts.state.value.messageId == id) {
                    c.tts.stop()
                }
            } finally {
                bargeIn.stop(id)
            }
        }
        if (!closed && _state.value.phase != LivePhase.PAUSED) {
            _state.update { it.copy(phase = if (resumeMic) LivePhase.LISTENING else LivePhase.PAUSED) }
            if (resumeMic) listener.resume()
        }
    }

    private suspend fun intercept(call: ToolCallData): ToolResult? {
        if (call.name != LiveMode.START_TASK_TOOL) return null
        if (settings.liveMode.localConversation || settings.liveMode.access != LiveModeAccess.START_TASKS) return ToolResult(false,
            "Starting tasks is turned off in Live Mode settings. Tell the user to send the plan from the chat.")
        val brief = LiveMode.briefFrom(call.argumentsJson)
            ?: return ToolResult(false, "brief is required: describe the task for the main agent.")
        return if (handOff(brief)) ToolResult(true, "The main agent has the task and is starting on it.")
        else ToolResult(false, "The chat could not take the task right now. Tell the user to send it from the chat.")
    }

    internal val relayReady: Boolean get() = !closed && settings.liveMode.localConversation && context != null

    internal suspend fun submitRelay(target: LiveDelegateTarget, brief: String): LiveDelegateStart {
        if (!relayReady || !c.settings.settings.first().liveMode.localConversation)
            return LiveDelegateStart.Rejected(LiveDelegateError.UNAVAILABLE)
        val result = c.runManager.startLiveDelegate(sessionId, target, brief)
        if (result is LiveDelegateStart.Started) _state.update { it.copy(relaySuggestion = null) }
        return result
    }

    internal suspend fun stopRelay(id: String) {
        if (relayReady) c.runManager.stopLiveDelegate(sessionId, id)
    }

    /** The only spoken path for a result: the user taps its playback control. */
    internal fun readRelayAloud(text: String) {
        val phase = _state.value.phase
        if (!relayReady || (phase != LivePhase.LISTENING && phase != LivePhase.PAUSED) || text.isBlank()) return
        val wasListening = phase == LivePhase.LISTENING
        if (wasListening) listener.pause()
        _state.update { it.copy(phase = LivePhase.THINKING) }
        turn = scope.launch {
            val available = withContext(Dispatchers.IO) { OfflineTtsModels.ready(c.appContext) }
            if (available) speakThenListen(text.take(1600), explicitlyRequested = true, resumeMic = wasListening)
            else {
                _state.update { it.copy(phase = phase,
                    notice = c.appContext.getString(R.string.aether_live_local_synthesis_required)) }
                if (wasListening) listener.resume()
            }
        }
    }

    /** Sends the plan from the overlay button, phrased for the main agent. */
    fun sendPlan() {
        if (_state.value.localConversation) return
        scope.launch {
            val ok = handOff(c.appContext.getString(R.string.live_handoff_default_brief))
            _state.update { it.copy(notice = c.appContext.getString(if (ok) R.string.live_handoff_sent else R.string.live_handoff_failed)) }
        }
    }

    /**
     * The main agent reads the conversation from the chat. When a task is
     * still running the saved transcript waits for it, so the message carries
     * the conversation itself instead.
     */
    private suspend fun handOff(brief: String): Boolean {
        val exchanges = _state.value.exchanges
        val running = c.runManager.isRunning(sessionId)
        val message = if (running && exchanges.isNotEmpty()) brief + "\n\n" + LiveTranscript.format(exchanges) else brief
        if (!running && exchanges.isNotEmpty()) c.runManager.saveLiveTranscript(sessionId, liveId, exchanges)?.join()
        return withContext(Dispatchers.Main.immediate) { sendToAgent(message) }
    }

    fun close() {
        if (closed) return
        closed = true
        workersAiConnection = null
        conversation.clear()
        cancelStartup()
        turn?.cancel()
        bargeIn.stop()
        listener.release()
        c.tts.stop()
    }

    companion object {
        internal const val LOCAL_VOICE_MODEL = "qwen-05b"
        private const val LOCAL_CONVERSATION_MAX_OUTPUT = 128
        private const val LOCAL_CONVERSATION_MESSAGE_CHARS = 440
        private const val SPEECH_START_TIMEOUT_MS = 20_000L
    }
}

/** Shared with the microphone permission entry point: missing weights fail closed. */
internal suspend fun requireLocalConversationProvider(c: AppContainer, speakReplies: Boolean): ProviderConfig = withContext(Dispatchers.IO) {
    val app = c.appContext
    check(com.aether.app.local.nativeOrNull != null) { app.getString(R.string.aether_live_local_engine_required) }
    val provider = c.localModels.configs().firstOrNull { it.id == com.aether.app.local.LocalModelCatalog.PROVIDER_PREFIX + LiveModeSession.LOCAL_VOICE_MODEL }
        ?: error(app.getString(R.string.aether_live_local_weights_required))
    check(OfflineSpeechRuntime.available && OfflineSpeechModels.ready(app)) {
        app.getString(R.string.aether_live_local_recognition_required)
    }
    check(!speakReplies || OfflineTtsModels.ready(app)) { app.getString(R.string.aether_live_local_synthesis_required) }
    provider
}

