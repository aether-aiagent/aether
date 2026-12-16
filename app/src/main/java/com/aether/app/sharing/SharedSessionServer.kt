package com.aether.app.sharing

import java.io.Closeable
import java.io.IOException
import java.io.InputStream
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.ScheduledThreadPoolExecutor
import java.util.concurrent.SynchronousQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocket

/**
 * One explicitly started, read-only HTTPS session. The renderer is a bounded local
 * snapshot, not an API: no request data, filesystem paths or commands reach it.
 * The caller owns and clears the password array immediately after construction.
 */
internal class SharedSessionServer(
    private val tls: SSLContext,
    password: CharArray,
    private val render: () -> String,
    private val port: Int = 6779,
    private val publicAddress: SharedPublicAddress? = null,
) : Closeable {
    init {
        require(port == 0 || port in 1024..65535)
        val minPasswordLength = if (publicAddress == null) 12 else 20
        require(password.size in minPasswordLength..128 && password.all { it in ' '..'~' } && password.any { it != ' ' })
    }

    private val salt = ByteArray(32).also { SecureRandom().nextBytes(it) }
    private val verifier = passwordVerifier(password)
    private val traffic = SessionTraffic()
    private val clients = mutableSetOf<Socket>()
    private lateinit var protocols: Array<String>
    private lateinit var ciphers: Array<String>
    private val workers = ThreadPoolExecutor(4, 4, 0, TimeUnit.SECONDS, SynchronousQueue()) {
        Thread(it, "Aether-share-request").apply { isDaemon = true }
    }
    private val deadlines = ScheduledThreadPoolExecutor(1) {
        Thread(it, "Aether-share-timeout").apply { isDaemon = true }
    }.apply { removeOnCancelPolicy = true }
    private var closed = false
    @Volatile private var listener: ServerSocket? = null

    val boundPort: Int get() = listener?.localPort?.coerceAtLeast(0) ?: 0
    fun activeViewers(): Int = traffic.activeViewers()

    @Synchronized
    fun start() {
        check(!closed && listener == null) { "Session cannot be restarted" }
        try {
            protocols = tls.supportedSSLParameters.protocols.filter {
                it == "TLSv1.2" || it == "TLSv1.3"
            }.also { check(it.isNotEmpty()) }.toTypedArray()
            ciphers = tls.serverSocketFactory.defaultCipherSuites.filter {
                it.startsWith("TLS_AES_") || it.startsWith("TLS_CHACHA20_") ||
                    (it.startsWith("TLS_ECDHE_") && ("_GCM_" in it || "_CHACHA20_" in it))
            }.also { check(it.isNotEmpty()) }.toTypedArray()
            // Retain the underlying transport, never its streams. Stop/timeout can
            // interrupt blocked TLS I/O directly without waiting for close_notify.
            val server = ServerSocket()
            listener = server
            // Ephemeral test ports never expose a listener beyond loopback.
            val address = if (port == 0) "127.0.0.1" else "0.0.0.0"
            server.bind(InetSocketAddress(InetAddress.getByName(address), port), 8)
            Thread({ accept(server) }, "Aether-share-listener").apply { isDaemon = true; start() }
        } catch (failure: Throwable) {
            close()
            throw failure
        }
    }

    private fun accept(server: ServerSocket) {
        try {
            while (!server.isClosed) {
                val socket = server.accept()
                var accepted = false
                try {
                    accepted = dispatch(socket)
                } finally {
                    if (!accepted) socket.closeQuietly()
                }
            }
        } catch (_: Exception) {
            // Expected on close. Listener or permission failure also ends the session.
        } finally {
            close()
        }
    }

    @Synchronized
    private fun dispatch(socket: Socket): Boolean {
        val address = socket.inetAddress as? Inet4Address ?: return false
        if (closed || (publicAddress == null && !SharedPublicAddress.privatePeer(address))) return false
        // Per-session pseudonyms only; ignore any forwarded address headers.
        val peer = Base64.getEncoder().encodeToString(digest(address.address))
        if (!traffic.admit(peer)) return false
        clients.add(socket)
        return try {
            workers.execute {
                try {
                    // Absolute deadline as well as an inactivity timeout. No queued clients.
                    val deadline = deadlines.schedule({ socket.closeQuietly() }, 10, TimeUnit.SECONDS)
                    try {
                        val secure = tls.socketFactory.createSocket(
                            socket, socket.inetAddress.hostAddress, socket.port, true,
                        ) as SSLSocket
                        secure.use {
                            it.useClientMode = false
                            it.enabledProtocols = protocols
                            it.enabledCipherSuites = ciphers
                            it.soTimeout = 4_000
                            it.startHandshake()
                            val status = request(it.inputStream, peer)
                            if (listener != null && reply(it, status)) traffic.viewed(peer)
                        }
                    } finally {
                        deadline.cancel(false)
                    }
                } catch (_: Exception) {
                    // Disconnects, rejected TLS and shutdown are private; never log peer data.
                } finally {
                    socket.closeQuietly()
                    synchronized(this) { clients.remove(socket) }
                }
            }
            true
        } catch (_: RejectedExecutionException) {
            clients.remove(socket)
            false
        }
    }

    private fun digest(bytes: ByteArray, offset: Int = 0, length: Int = bytes.size): ByteArray =
        MessageDigest.getInstance("SHA-256").apply {
            update(salt)
            update(bytes, offset, length)
        }.digest()

    // Compare the canonical RFC 7617 token itself, without decoding the incoming
    // credentials to a String. Only a salted verifier survives initialization.
    private fun passwordVerifier(password: CharArray): ByteArray {
        val raw = "aether:".toByteArray(Charsets.US_ASCII).copyOf(7 + password.size)
        try {
            password.forEachIndexed { index, c -> raw[7 + index] = c.code.toByte() }
            val encoded = Base64.getEncoder().encode(raw)
            return try { digest(encoded) } finally { encoded.fill(0) }
        } finally {
            raw.fill(0)
        }
    }

    private fun request(input: InputStream, peer: String): Status {
        val bytes = ByteArray(16 * 1024)
        try {
            var used = 0
            var start = 0
            var lines = 0
            var host = false
            var authStart = -1
            var authEnd = -1
            while (used < bytes.size) {
                val n = input.read(bytes, used, bytes.size - used)
                if (n <= 0) return Status.BAD
                val end = used + n
                while (used < end) {
                    val ch = bytes[used++].toInt()
                    if (ch != 10) {
                        if (ch !in 32..126 && ch != 13 && ch != 9) return Status.BAD
                        if (used > 1 && bytes[used - 2].toInt() == 13) return Status.BAD
                        continue
                    }
                    val stop = used - 2 // Exclude the CRLF.
                    if (stop < start || bytes[stop].toInt() != 13 || ++lines > 100) return Status.BAD
                    if (lines == 1) {
                        val line = String(bytes, start, stop, Charsets.US_ASCII)
                        if (!line.startsWith("GET ")) return Status.METHOD
                        if (line != "GET / HTTP/1.1") return Status.MISSING
                    } else if (stop == start) {
                        if (!host || used != end) return Status.BAD
                        if (authStart < 0) return Status.AUTH
                        val basic = authEnd - authStart in 7..186 &&
                            String(bytes, authStart, 6, Charsets.US_ASCII).equals("Basic ", ignoreCase = true)
                        val valid = basic && MessageDigest.isEqual(
                            verifier, digest(bytes, authStart + 6, authEnd - authStart - 6),
                        )
                        return traffic.authenticate(peer, valid)
                    } else {
                        var colon = start
                        while (colon < stop && bytes[colon].toInt() != 58) colon++
                        if (colon == start || colon == stop) return Status.BAD
                        val name = String(bytes, start, colon - start, Charsets.US_ASCII)
                        if (!name.all { it.isLetterOrDigit() || it == '-' || it == '_' }) return Status.BAD
                        var value = colon + 1
                        while (value < stop && (bytes[value].toInt() == 9 || bytes[value].toInt() == 32)) value++
                        when (name.lowercase()) {
                            "host" -> {
                                if (host || value == stop) return Status.BAD
                                if (publicAddress != null &&
                                    String(bytes, value, stop - value, Charsets.US_ASCII) != publicAddress.authority
                                ) return Status.BAD
                                host = true
                            }
                            "authorization" -> {
                                if (authStart >= 0) return Status.BAD
                                authStart = value
                                authEnd = stop
                            }
                            "content-length" -> if (stop - value != 1 || bytes[value].toInt() != 48) return Status.BAD
                            "transfer-encoding", "expect", "upgrade" -> return Status.BAD
                        }
                    }
                    start = used
                }
            }
            return Status.BAD
        } finally {
            bytes.fill(0)
        }
    }

    private fun reply(socket: SSLSocket, status: Status): Boolean {
        val body = if (status == Status.OK) {
            val html = try { render() } catch (_: Exception) { return reply(socket, Status.ERROR) }
            if (html.length > MAX_BODY) return reply(socket, Status.ERROR)
            html.toByteArray(Charsets.UTF_8).also {
                if (it.size > MAX_BODY) return reply(socket, Status.ERROR)
            }
        } else ByteArray(0)
        val head = buildString {
            append("HTTP/1.1 ${status.line}\r\nConnection: close\r\n")
            append("Content-Type: text/html; charset=utf-8\r\nContent-Length: ${body.size}\r\n")
            append("Cache-Control: no-store, private\r\nPragma: no-cache\r\n")
            append("Content-Security-Policy: default-src 'none'; style-src 'unsafe-inline'; ")
            append("base-uri 'none'; frame-ancestors 'none'; form-action 'none'\r\n")
            append("X-Content-Type-Options: nosniff\r\nX-Frame-Options: DENY\r\n")
            append("Referrer-Policy: no-referrer\r\nCross-Origin-Resource-Policy: same-origin\r\n")
            when (status) {
                Status.AUTH -> append("WWW-Authenticate: Basic realm=\"Aether Session\"\r\n")
                Status.METHOD -> append("Allow: GET\r\n")
                Status.LIMIT -> append("Retry-After: 60\r\n")
                else -> Unit
            }
            append("\r\n")
        }
        try {
            socket.outputStream.apply {
                write(head.toByteArray(Charsets.US_ASCII))
                write(body)
                flush()
            }
            return status == Status.OK
        } finally {
            body.fill(0)
        }
    }

    override fun close() {
        val resources = synchronized(this) {
            if (closed) return
            closed = true
            val pending = listOfNotNull<Closeable>(listener) + clients
            listener = null
            clients.clear()
            traffic.close()
            verifier.fill(0)
            salt.fill(0)
            pending
        }
        resources.forEach { it.closeQuietly() }
        deadlines.shutdownNow()
        workers.shutdownNow()
    }

    private fun Closeable.closeQuietly() {
        try { close() } catch (_: IOException) { }
    }

    private companion object {
        const val MAX_BODY = 1024 * 1024
    }
}

private enum class Status(val line: String) {
    OK("200 OK"), BAD("400 Bad Request"), AUTH("401 Unauthorized"), MISSING("404 Not Found"),
    METHOD("405 Method Not Allowed"), LIMIT("429 Too Many Requests"), ERROR("500 Internal Server Error"),
}

/** Bounded, memory-only counters. A shared network address counts as one viewer. */
private class SessionTraffic {
    private class Counts(var connections: Int = 0, var failures: Int = 0)
    private var closed = false
    private var window = System.nanoTime()
    private val totals = Counts()
    private val peers = mutableMapOf<String, Counts>()
    private val viewers = mutableMapOf<String, Long>()

    @Synchronized
    fun admit(peer: String): Boolean {
        if (closed) return false
        val now = System.nanoTime()
        if (now - window >= TimeUnit.MINUTES.toNanos(1)) {
            peers.clear()
            totals.connections = 0
            totals.failures = 0
            window = now
        }
        if (totals.connections >= 400 || (peer !in peers && peers.size >= 96)) return false
        val counts = peers.getOrPut(peer) { Counts() }
        if (counts.connections >= 90) return false
        counts.connections++
        totals.connections++
        return true
    }

    @Synchronized
    fun authenticate(peer: String, valid: Boolean): Status {
        val counts = peers[peer] ?: return Status.LIMIT
        if (closed || counts.failures >= 6 || totals.failures >= 32) return Status.LIMIT
        if (valid) return Status.OK
        counts.failures++
        totals.failures++
        return Status.AUTH
    }

    @Synchronized
    fun viewed(peer: String) {
        if (closed) return
        // A 20-second interval overlaps at most two 96-address admission windows.
        if (activeViewers() < 192 || peer in viewers) viewers[peer] = System.nanoTime()
    }

    @Synchronized
    fun activeViewers(): Int {
        val now = System.nanoTime()
        viewers.entries.removeAll { now - it.value >= TimeUnit.SECONDS.toNanos(20) }
        return viewers.size
    }

    @Synchronized
    fun close() {
        closed = true
        peers.clear()
        viewers.clear()
    }
}
