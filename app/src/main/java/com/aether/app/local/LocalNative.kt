package com.aether.app.local

import androidx.annotation.Keep

@Keep
object LocalNative {
    // A missing .so is expected on some Termux/ABI combinations. Never poison
    // this JVM class: direct and repeated checks must give the same answer.
    internal val backendReady: Boolean = probeLocalBackend(
        { android.os.Process.is64Bit() },
        { System.loadLibrary("aether_local") },
        { loadBackend("libggml-cpu.so") },
    )
    external fun loadBackend(path: String): Boolean
    external fun gpuDevice(): String
    external fun releaseCachedModel()
    external fun isModelCached(path: ByteArray): Boolean
    external fun cachedModelPath(): String
    external fun loadModel(handle: Long, path: ByteArray, gpu: Boolean)
    external fun benchmark(handle: Long, path: ByteArray, gpu: Boolean, threads: Int, promptThreads: Int, callback: BenchmarkCallback, prompt: ByteArray = "What is 17 + 25? Reply with only the number.".toByteArray(Charsets.UTF_8)): ByteArray
    external fun create(): Long
    external fun isCancelled(handle: Long): Boolean
    external fun cancel(handle: Long)
    external fun destroy(handle: Long)
    external fun generateChat(handle: Long, path: ByteArray, projector: ByteArray, request: ByteArray,
        images: Array<ByteArray>, context: Int, input: Int, output: Int, threads: Int, promptThreads: Int, gpu: Boolean, cacheKey: ByteArray, callback: ChatCallback): ByteArray
    external fun convertSafetensors(handle: Long, directory: ByteArray, output: ByteArray, threads: Int)
    external fun generate(
        handle: Long,
        path: ByteArray,
        roles: Array<String>,
        contents: Array<ByteArray>,
        context: Int,
        input: Int,
        output: Int,
        threads: Int,
        callback: Callback,
    ): IntArray

    @Keep
    interface Callback {
        fun onToken(bytes: ByteArray): Boolean
    }

    @Keep
    interface ChatCallback {
        fun onEvent(bytes: ByteArray): Boolean
        fun onWarning(bytes: ByteArray): Boolean
    }
    @Keep
    interface BenchmarkCallback {
        fun onOutput(bytes: ByteArray): Boolean = true
        fun onProgress(phase: String, tokens: Int, seconds: Double): Boolean
    }
}

internal fun probeLocalBackend(is64Bit: () -> Boolean, loadLibrary: () -> Unit, loadCpuBackend: () -> Boolean): Boolean = try {
    if (!is64Bit()) false else {
        loadLibrary()
        loadCpuBackend()
    }
} catch (_: LinkageError) {
    false
} catch (_: SecurityException) {
    false
}

internal const val NO_LOCAL_RUNTIME =
    "Local inference is unavailable. Install an Aether build with native libraries for this device."

internal class LocalRuntimeUnavailable(cause: Throwable? = null) : IllegalStateException(NO_LOCAL_RUNTIME, cause)

// A failed JVM object initializer can throw UnsatisfiedLinkError on first use
// but NoClassDefFoundError on later attempts. Remember that this APK cannot run it.
internal fun <T : Any> optionalRuntime(load: () -> T): Lazy<T?> = lazy {
    try {
        load()
    } catch (_: LinkageError) {
        null
    } catch (_: SecurityException) {
        null
    }
}

private val runtime = optionalRuntime { LocalNative }
@Volatile private var incompatibleRuntime = false
internal val nativeOrNull: LocalNative?
    get() = runtime.value?.takeIf { it.backendReady && !incompatibleRuntime }

internal fun requireLocalRuntime(): LocalNative = nativeOrNull ?: throw LocalRuntimeUnavailable()

// Do not dlopen a previously unused runtime just because Android asks us to free memory.
internal fun <T> Lazy<T?>.ifInitialized(): T? = if (isInitialized()) value else null

// A library can load and still lack a JNI entry point. Treat that as the same
// terminal, local-only failure as a missing library, not as a retryable network error.
internal inline fun <T> nativeCall(block: () -> T): T = try {
    block()
} catch (error: LinkageError) {
    rejectLocalRuntime(error)
}

internal fun rejectLocalRuntime(error: LinkageError): Nothing {
    incompatibleRuntime = true
    throw LocalRuntimeUnavailable(error)
}

// Keep cleanup callable on an already-created handle even if the active
// operation discovered a missing JNI symbol and disabled subsequent requests.
internal inline fun <T> nativeCleanup(fallback: T, block: () -> T): T = try {
    nativeCall(block)
} catch (_: LocalRuntimeUnavailable) {
    fallback
}

internal fun releaseWarmRuntime() {
    val loaded = runtime.ifInitialized() ?: return
    if (loaded.backendReady) nativeCleanup(Unit) { loaded.releaseCachedModel() }
}
