package com.aether.app.core.response

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Coalesces text deltas only; do not use across tool or message boundaries. */
fun Flow<String>.bufferStreamingText(intervalMs: Long = 32L): Flow<String> = channelFlow {
    require(intervalMs > 0)
    val mutex = Mutex()
    val pending = StringBuilder()
    suspend fun flush() {
        mutex.withLock {
            if (pending.isNotEmpty()) {
                send(pending.toString())
                pending.clear()
            }
        }
    }
    val ticker = launch {
        while (true) {
            delay(intervalMs)
            flush()
        }
    }
    try {
        collect { chunk -> mutex.withLock { pending.append(chunk) } }
    } finally {
        ticker.cancel()
    }
    ticker.join()
    flush()
}
