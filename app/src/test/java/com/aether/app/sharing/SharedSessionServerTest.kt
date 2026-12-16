package com.aether.app.sharing

import java.io.IOException
import java.net.InetAddress
import java.net.Socket
import java.security.KeyStore
import java.util.Base64
import java.util.concurrent.atomic.AtomicInteger
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocket
import javax.net.ssl.TrustManagerFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class SharedSessionServerTest {
    private companion object {
        const val PASSWORD = "test only: 12345"
        const val PAGE = "<html><body>Привет</body></html>"
        val loopback: InetAddress = InetAddress.getByName("127.0.0.1")

        // Trust only the temporary test certificate, including hostname checks.
        val contexts: Pair<SSLContext, SSLContext> by lazy {
            val identity = SharedTlsFixture.pkcs12()
            val pass = SharedTlsFixture.password
            try {
                val server = SharedTls.load(identity.inputStream(), pass)
                val store = KeyStore.getInstance("PKCS12").apply { load(identity.inputStream(), pass) }
                val trust = KeyStore.getInstance(KeyStore.getDefaultType()).apply {
                    load(null, null)
                    setCertificateEntry("test", store.getCertificate("server"))
                }
                val factory = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm())
                factory.init(trust)
                val client = SSLContext.getInstance("TLS").apply { init(null, factory.trustManagers, null) }
                server to client
            } finally {
                identity.fill(0)
                pass.fill('\u0000')
            }
        }
    }

    private fun open(render: () -> String = { PAGE }): SharedSessionServer {
        val secret = PASSWORD.toCharArray()
        val host = SharedSessionServer(contexts.first, secret, render, port = 0)
        secret.fill('\u0000')
        assertEquals(0, host.boundPort)
        assertEquals(0, host.activeViewers())
        host.start()
        assertTrue(host.boundPort > 0)
        return host
    }

    private fun request(
        server: SharedSessionServer,
        credentials: String? = "aether:$PASSWORD",
        line: String = "GET / HTTP/1.1",
        protocol: String = "TLSv1.2",
        extra: String = "",
        host: String = "127.0.0.1",
    ): String {
        val socket = contexts.second.socketFactory.createSocket(loopback, server.boundPort) as SSLSocket
        return socket.use {
            it.soTimeout = 5_000
            it.enabledProtocols = arrayOf(protocol)
            it.sslParameters = it.sslParameters.apply { endpointIdentificationAlgorithm = "HTTPS" }
            it.startHandshake()
            assertEquals(protocol, it.session.protocol)
            val headers = buildString {
                append("$line\r\nHost: $host\r\n")
                if (credentials != null) {
                    append("Authorization: Basic ")
                    append(Base64.getEncoder().encodeToString(credentials.toByteArray()))
                    append("\r\n")
                }
                append(extra)
                append("\r\n")
            }
            it.outputStream.write(headers.toByteArray())
            it.outputStream.flush()
            it.inputStream.readBytes().toString(Charsets.UTF_8)
        }
    }

    @Test fun publicModeRequiresLongerPasswordAndMatchingHttpAuthority() {
        val address = requireNotNull(SharedPublicAddress.parse("8.8.4.4"))
        assertThrows(IllegalArgumentException::class.java) {
            SharedSessionServer(contexts.first, PASSWORD.toCharArray(), { PAGE }, 0, address)
        }
        val secret = "public fixture only 123456"
        SharedSessionServer(contexts.first, secret.toCharArray(), { PAGE }, 0, address).use { server ->
            server.start()
            assertTrue(request(server, "aether:$secret", host = address.authority).startsWith("HTTP/1.1 200"))
            assertTrue(request(server, "aether:$secret", host = address.ip).startsWith("HTTP/1.1 400"))
            assertTrue(request(server, "aether:$secret", host = "127.0.0.1:6779").startsWith("HTTP/1.1 400"))
            val unauthorized = request(server, null, host = address.authority)
            assertTrue(unauthorized.startsWith("HTTP/1.1 401"))
            assertFalse(unauthorized.contains(PAGE))
        }
    }

    @Test fun challengeAndOnlyAuthenticatedSnapshotWithSecurityHeaders() {
        val calls = AtomicInteger()
        open { calls.incrementAndGet(); PAGE }.use { server ->
            val challenge = request(server, null)
            assertTrue(challenge.startsWith("HTTP/1.1 401 "))
            assertTrue(challenge.contains("WWW-Authenticate: Basic realm=\"Aether Session\""))
            assertTrue(request(server, "wrong:$PASSWORD").startsWith("HTTP/1.1 401 "))
            assertTrue(request(server, "aether:wrong").startsWith("HTTP/1.1 401 "))
            assertEquals(0, calls.get())
            assertEquals(0, server.activeViewers())
            for (protocol in listOf("TLSv1.2", "TLSv1.3")) {
                val reply = request(server, protocol = protocol)
                assertTrue(reply.startsWith("HTTP/1.1 200 "))
                assertEquals(PAGE, reply.substringAfter("\r\n\r\n"))
                assertTrue(reply.contains("Content-Length: ${PAGE.toByteArray().size}\r\n"))
                assertTrue(reply.contains("Cache-Control: no-store"))
                assertTrue(reply.contains("Content-Security-Policy: default-src 'none';"))
                assertTrue(reply.contains("X-Frame-Options: DENY"))
                assertTrue(reply.contains("Cross-Origin-Resource-Policy: same-origin"))
                assertFalse(reply.contains(PASSWORD))
            }
            assertEquals(2, calls.get())
            assertEquals(1, server.activeViewers())
        }
    }

    @Test fun onlyGetRootIsServed() {
        val calls = AtomicInteger()
        open { calls.incrementAndGet(); PAGE }.use { server ->
            assertTrue(request(server, line = "POST / HTTP/1.1").startsWith("HTTP/1.1 405 "))
            assertTrue(request(server, line = "GET /favicon.ico HTTP/1.1").startsWith("HTTP/1.1 404 "))
            assertTrue(request(server, line = "GET /?page=2 HTTP/1.1").startsWith("HTTP/1.1 404 "))
            assertTrue(request(server, extra = "Authorization: Basic duplicate\r\n").startsWith("HTTP/1.1 400 "))
            assertEquals(0, calls.get())
            assertEquals(0, server.activeViewers())
        }
    }

    @Test fun temporaryRateLimitIsLocalToOneSession() {
        open().use { server ->
            repeat(6) { assertTrue(request(server, "aether:wrong").startsWith("HTTP/1.1 401 ")) }
            val result = request(server)
            assertTrue(result.startsWith("HTTP/1.1 429 "))
            assertTrue(result.contains("Retry-After: 60"))
            assertEquals(0, server.activeViewers())
        }
        open().use { assertTrue(request(it).startsWith("HTTP/1.1 200 ")) }
    }

    @Test fun rendererFailuresAndOversizedUtf8PagesFailClosed() {
        val calls = AtomicInteger()
        open {
            if (calls.incrementAndGet() == 1) error("private reason")
            "Ж".repeat(600_000)
        }.use { server ->
            repeat(2) {
                val result = request(server)
                assertTrue(result.startsWith("HTTP/1.1 500 "))
                assertEquals("", result.substringAfter("\r\n\r\n"))
                assertFalse(result.contains("private reason"))
            }
            assertEquals(0, server.activeViewers())
        }
    }

    @Test fun closeStopsListeningAndInvalidatesClientsAndViewerCount() {
        val server = open()
        val port = server.boundPort
        server.use {
            assertTrue(request(server).startsWith("HTTP/1.1 200 "))
            Socket(loopback, port).use { pending ->
                pending.soTimeout = 3_000
                server.close()
                val ended = try { pending.inputStream.read() == -1 } catch (_: java.net.SocketException) { true }
                assertTrue(ended)
            }
        }
        assertEquals(0, server.boundPort)
        assertEquals(0, server.activeViewers())
        assertThrows(IllegalStateException::class.java) { server.start() }
        assertThrows(IOException::class.java) { Socket(loopback, port).close() }
    }

    @Test fun rejectInvalidPasswordsBeforeBinding() {
        for (invalid in listOf("short", " ".repeat(20), "a".repeat(129), "0123456789\nX", "пароль 12345678")) {
            assertThrows(IllegalArgumentException::class.java) {
                SharedSessionServer(contexts.first, invalid.toCharArray(), { PAGE }, port = 0)
            }
        }
        SharedSessionServer(contexts.first, "123456789012".toCharArray(), { PAGE }, port = 0).use {
            assertEquals(0, it.boundPort)
        }
    }
}
