package com.aether.app.data.audio

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.net.URI
import java.security.MessageDigest
import javax.net.ssl.HttpsURLConnection

internal data class VerifiedVoiceFile(val name: String, val size: Long, val sha: String)

internal class VerifiedVoicePack(
    private val repo: String,
    private val packName: String,
    private val files: List<VerifiedVoiceFile>,
) {
    private val marker = ".verified-v1"
    private val lock = Mutex()
    val totalBytes: Long = files.sumOf { it.size }
    fun folder(context: Context) = File(context.noBackupFilesDir, "voice-models/$packName")
    fun ready(context: Context): Boolean {
        val dir = folder(context)
        return File(dir, marker).isFile && files.all { File(dir, it.name).let { f -> f.isFile && f.length() == it.size } }
    }

    suspend fun download(context: Context, progress: suspend (Long) -> Unit) = lock.withLock {
        withContext(Dispatchers.IO) {
            val dir = folder(context)
            check(dir.mkdirs() || dir.isDirectory)
            if (ready(context)) { progress(totalBytes); return@withContext }
            var completed = 0L
            for (file in files) {
                val dest = File(dir, file.name)
                val temp = File(dir, file.name + ".partial")
                if (!verified(dest, file)) {
                    try {
                        fetch(file, temp, completed, progress)
                        check(temp.renameTo(dest))
                    } finally { temp.delete() }
                }
                completed += file.size
                progress(completed)
            }
            File(dir, marker).writeText("verified\n")
        }
    }

    private fun verified(dest: File, file: VerifiedVoiceFile): Boolean {
        if (!dest.isFile || dest.length() != file.size) return false
        val digest = MessageDigest.getInstance("SHA-256")
        dest.inputStream().use { input ->
            val buf = ByteArray(64 * 1024)
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                digest.update(buf, 0, n)
            }
        }
        return digest.digest().toHex() == file.sha
    }

    private suspend fun fetch(file: VerifiedVoiceFile, temp: File, base: Long, progress: suspend (Long) -> Unit) {
        var uri = URI.create("$repo/${file.name}")
        repeat(6) {
            val host = uri.host.orEmpty().lowercase(java.util.Locale.ROOT)
            require(uri.scheme == "https" && uri.userInfo == null && (uri.port == -1 || uri.port == 443) &&
                (host == "huggingface.co" || host.endsWith(".huggingface.co") || host.endsWith(".hf.co")))
            val conn = uri.toURL().openConnection() as HttpsURLConnection
            conn.instanceFollowRedirects = false
            conn.connectTimeout = 12_000
            conn.readTimeout = 20_000
            try {
                val code = conn.responseCode
                if (code in listOf(301, 302, 303, 307, 308)) {
                    uri = uri.resolve(conn.getHeaderField("Location") ?: error("Missing redirect"))
                    return@repeat
                }
                check(code == 200)
                val digest = MessageDigest.getInstance("SHA-256")
                var bytes = 0L
                var notified = 0L
                conn.inputStream.use { input -> temp.outputStream().use { output ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val n = input.read(buf)
                        if (n < 0) break
                        bytes += n
                        check(bytes <= file.size)
                        digest.update(buf, 0, n)
                        output.write(buf, 0, n)
                        if (bytes - notified >= 1_048_576) { progress(base + bytes); notified = bytes }
                    }
                } }
                check(bytes == file.size && digest.digest().toHex() == file.sha)
                return
            } finally { conn.disconnect() }
        }
        error("Too many model download redirects")
    }

    private fun ByteArray.toHex() = joinToString("") { "%02x".format(it.toInt() and 255) }
}

internal val OfflineSpeechModels = VerifiedVoicePack(
    "https://huggingface.co/csukuangfj/sherpa-onnx-whisper-small/resolve/8f3c18b358db4d1f2fc1eae49d75cd20989e4309",
    "whisper-small-int8",
    listOf(
        VerifiedVoiceFile("small-encoder.int8.onnx", 112442483, "4cbe7b22fa9026b843b60a68640c747de05bafb1a11b57edc0e66c232d9f33a9"),
        VerifiedVoiceFile("small-decoder.int8.onnx", 262226114, "acad50b5c782696e91b55914cc5ab4f756f1532f76e22aa6fc615f39fb69a8ee"),
        VerifiedVoiceFile("small-tokens.txt", 816730, "b34b360dbb493e781e479794586d661700670d65564001f23024971d1f2fa126"),
    ),
)

internal val OfflineTtsModels = VerifiedVoicePack(
    "https://huggingface.co/csukuangfj2/sherpa-onnx-supertonic-3-tts-int8-2026-05-11/resolve/cca5a0e6c96e1d2c720986bf7e75fcc81dee3ae4",
    "supertonic-3-int8",
    listOf(
        VerifiedVoiceFile("duration_predictor.int8.onnx", 3700147, "c3eb91414d5ff8a7a239b7fe9e34e7e2bf8a8140d8375ffb14718b1c639325db"),
        VerifiedVoiceFile("text_encoder.int8.onnx", 36416150, "c7befd5ea8c3119769e8a6c1486c4edc6a3bc8365c67621c881bbb774b9902ff"),
        VerifiedVoiceFile("tts.json", 8253, "42078d3aef1cd43ab43021f3c54f47d2d75ceb4e75f627f118890128b06a0d09"),
        VerifiedVoiceFile("unicode_indexer.bin", 262144, "8402ca48e5189a8950138580b0fff64db6f072f24ac07cd54ba8b2fbb9883b30"),
        VerifiedVoiceFile("vector_estimator.int8.onnx", 78400833, "20cd86fa5c6effedfda0e7cffe5b0569ca401c440a0c3a1d72bf39286c0db3fd"),
        VerifiedVoiceFile("vocoder.int8.onnx", 25991073, "e923d60f53f95eb1ce235f1dc33ec56d9c057823c96fa6f8acf98f32b0da6152"),
        VerifiedVoiceFile("voice.bin", 517168, "67d5209b0ee8ce6c74105ffbe12fe6a7628aea3b4ba2fcb308a4a67938a93ce8"),
    ),
)
