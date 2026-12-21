package com.aether.app.ui.chat

import android.media.AudioManager
import android.media.ToneGenerator
import com.aether.app.AppContainer
import com.aether.app.core.ChatMessage
import com.aether.app.core.Role
import com.aether.app.llm.OpenAiCompatProvider
import com.aether.app.llm.ProviderConfig
import com.aether.app.llm.ProviderType
import com.aether.app.llm.RequestOptions
import com.aether.app.llm.StreamEvent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.File
import java.io.IOException
import java.util.Base64
import java.util.concurrent.TimeUnit

/** Explicit call mode. Fixed HTTPS Cloudflare endpoints; private chat history and tools stay out. */
internal object WorkersAiVoiceCall {
    const val REPLY_MODEL = "@cf/openai/gpt-oss-20b"
    const val STT_MODEL = "@cf/openai/whisper-large-v3-turbo"
    private const val MAX_REPLY_CHARS = 1_200
    const val MAX_TURN_CHARS = 1_800
    private const val MAX_AUDIO_BYTES = 2 * 1024 * 1024
    private const val MAX_ASR_RESPONSE = 512L * 1024
    internal class Connection(val account: String, val token: String)
    private val client = OkHttpClient.Builder().followRedirects(false).followSslRedirects(false)
        .connectTimeout(10, TimeUnit.SECONDS).callTimeout(24, TimeUnit.SECONDS).build()
    private val llm = OpenAiCompatProvider(client, Json)

    suspend fun connection(c: AppContainer): Connection? = withContext(Dispatchers.IO) {
        c.providers.providers.first().asSequence().filter { it.enabled && it.type == ProviderType.OPENAI_COMPAT }
            .mapNotNull { saved ->
                val account = WorkersVoicePolicy.accountFromEndpoint(saved.baseUrl) ?: return@mapNotNull null
                val token = c.providers.apiKey(saved.id)?.trim()?.takeIf(String::isNotEmpty) ?: return@mapNotNull null
                Connection(account, token)
            }.firstOrNull()
    }

    suspend fun transcribe(connection: Connection, file: File): Result<String> = try {
        val audio = withContext(Dispatchers.IO) {
            require(file.isFile && file.length() in 1L..MAX_AUDIO_BYTES.toLong())
            file.readBytes().also { require(it.size in 1..MAX_AUDIO_BYTES) }
        }
        val payload = buildJsonObject {
            put("audio", Base64.getEncoder().encodeToString(audio))
            put("task", "transcribe")
        }
        val req = Request.Builder()
            .url("https://api.cloudflare.com/client/v4/accounts/${connection.account}/ai/run/$STT_MODEL")
            .header("Authorization", "Bearer ${connection.token}")
            .post(payload.toString().toRequestBody("application/json".toMediaType()))
            .build()
        Result.success(suspendCancellableCoroutine { cont ->
            val call = client.newCall(req)
            cont.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    cont.resumeWith(Result.failure(IOException("Workers AI ASR connection failed")))
                }
                override fun onResponse(call: Call, response: Response) {
                    response.use { result ->
                        val parsed = runCatching {
                            check(result.isSuccessful)
                            val data = Json.parseToJsonElement(result.peekBody(MAX_ASR_RESPONSE + 1)
                                .bytes().also { check(it.size.toLong() <= MAX_ASR_RESPONSE) }
                                .toString(Charsets.UTF_8)) as? JsonObject
                            val text = ((data?.get("result") as? JsonObject)?.get("text") as? JsonPrimitive)?.contentOrNull
                            text.orEmpty().trim().take(MAX_TURN_CHARS)
                        }.recoverCatching { throw IOException("Workers AI could not transcribe this turn") }
                        cont.resumeWith(parsed)
                    }
                }
            })
        })
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun reply(connection: Connection, history: List<ChatMessage>, latest: String): String = withTimeoutOrNull(24_000L) {
        withContext(Dispatchers.IO) {
            val config = ProviderConfig("workers-ai-voice-call", "Workers AI", ProviderType.OPENAI_COMPAT,
                "https://api.cloudflare.com/client/v4/accounts/${connection.account}/ai/v1", REPLY_MODEL)
            val request = history.takeLast(6).filter { it.role == Role.USER || it.role == Role.ASSISTANT }
                .map { ChatMessage(role = it.role, text = it.text.take(MAX_TURN_CHARS)) } +
                ChatMessage(role = Role.USER, text = latest.take(MAX_TURN_CHARS))
            val answer = StringBuilder()
            val prompt = "You are Aether in a spoken conversation. Answer in the user's language with one or two short, " +
                "natural sentences. Lead with the answer and do not claim to use tools or see other chats."
            fun accept(event: StreamEvent) {
                when (event) {
                    is StreamEvent.TextDelta -> answer.append(event.text.take(MAX_REPLY_CHARS - answer.length))
                    is StreamEvent.Batch -> event.events.forEach(::accept)
                    is StreamEvent.Failure -> throw IllegalStateException("Workers AI reply failed")
                    else -> Unit
                }
            }
            llm.streamChat(config, connection.token, prompt, request, emptyList(), RequestOptions(maxOutputTokens = 640))
                .collect { accept(it) }
            answer.toString().trim().takeIf(String::isNotEmpty) ?: error("Workers AI returned no answer")
        }
    } ?: error("Workers AI timed out")

    /** Play a short cue before opening the microphone; don't change system audio settings. */
    suspend fun playStartCue() {
        val tone = runCatching { ToneGenerator(AudioManager.STREAM_MUSIC, 27) }.getOrNull() ?: return
        try {
            if (tone.startTone(ToneGenerator.TONE_PROP_BEEP, 105)) delay(135)
        } finally {
            tone.release()
        }
    }
}
