package com.aether.app.sharing

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.security.KeyPairGenerator
import java.security.KeyStore
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class SharedTlsTest {
    @Test fun acceptsRsaAndEcWithoutRetainingTheInputBuffer() {
        for (algorithm in listOf("EC", "RSA")) {
            SharedTlsFixture.withIdentity(algorithm = algorithm) { bytes, password ->
                val expected = password.copyOf()
                var buffer: ByteArray? = null
                val stream = object : java.io.ByteArrayInputStream(bytes) {
                    override fun read(b: ByteArray, off: Int, len: Int): Int {
                        buffer = b
                        return super.read(b, off, minOf(127, len))
                    }
                }
                val tls = SharedTls.load(stream, password)
                assertEquals("TLS", tls.protocol)
                assertArrayEquals(expected, password) // Caller controls its lifetime.
                expected.fill('\u0000')
                assertFalse(requireNotNull(buffer).any { it != 0.toByte() })
            }
        }
    }

    @Test fun publicModeRequiresExactIpSubjectAlternativeName() {
        val expected = requireNotNull(SharedPublicAddress.parse("8.8.4.4"))
        SharedTlsFixture.withIdentity(ipSan = expected.ip) { bytes, password ->
            assertEquals("TLS", SharedTls.load(bytes.inputStream(), password, expected).protocol)
            val another = requireNotNull(SharedPublicAddress.parse("8.8.4.5"))
            assertThrows(SharedPublicIdentityMismatch::class.java) {
                SharedTls.load(bytes.inputStream(), password, another)
            }
        }
        SharedTlsFixture.withIdentity(extra = listOf("-ext", "SAN=DNS:localhost")) { bytes, password ->
            assertThrows(SharedPublicIdentityMismatch::class.java) {
                SharedTls.load(bytes.inputStream(), password, expected)
            }
        }
    }

    @Test fun rejectsWrongPasswordAndDamagedIdentity() {
        SharedTlsFixture.withIdentity { bytes, password ->
            reject(bytes, "not the password".toCharArray())
            reject(bytes, charArrayOf())
            reject(bytes.copyOf(bytes.size / 2), password)
            val corrupt = bytes.clone()
            corrupt[corrupt.size / 2] = (corrupt[corrupt.size / 2].toInt() xor 1).toByte()
            reject(corrupt, password)
        }
    }

    @Test fun rejectsMissingMultipleOrMismatchedKeysAndNonPfxFiles() {
        SharedTlsFixture.withIdentity { bytes, password ->
            val store = KeyStore.getInstance("PKCS12").apply { load(bytes.inputStream(), password) }
            val key = store.getKey("server", password)
            val chain = store.getCertificateChain("server")
            fun invalid(type: String = "PKCS12", edit: KeyStore.() -> Unit) {
                val temp = KeyStore.getInstance(type).apply { load(null, password); edit() }
                val data = ByteArrayOutputStream().apply { temp.store(this, password) }
                reject(data.toByteArray(), password)
            }
            invalid { setCertificateEntry("cert", chain.first()) }
            invalid {
                setKeyEntry("one", key, password, chain)
                setKeyEntry("two", key, password, chain)
            }
            invalid {
                val other = KeyPairGenerator.getInstance("EC").apply { initialize(256) }.generateKeyPair()
                setKeyEntry("other", other.private, password, chain)
            }
            invalid("JKS") { setKeyEntry("server", key, password, chain) }
        }
    }

    @Test fun rejectsExpiredFutureWrongUsageAndCaIdentities() {
        val variants = listOf(
            listOf("-startdate", "2000/01/01 00:00:00"),
            listOf("-startdate", "+2d"),
            listOf("-ext", "EKU=clientAuth"),
            listOf("-ext", "KU=keyEncipherment"),
            listOf("-ext", "BC=ca:true")
        )
        for (extra in variants) {
            SharedTlsFixture.withIdentity(extra = extra) { bytes, password -> reject(bytes, password) }
        }
    }

    @Test fun capsInputAtOneByteOverLimitAndDoesNotLeakProviderErrors() {
        val password = "fixture-only".toCharArray()
        var consumed = 0
        val infinite = object : InputStream() {
            override fun read(): Int = error("Expected bounded bulk reads")
            override fun read(b: ByteArray, off: Int, len: Int): Int {
                consumed += len
                check(consumed <= SharedTls.MAX_BYTES + 1)
                return len
            }
        }
        assertThrows(IllegalArgumentException::class.java) { SharedTls.load(infinite, password) }
        assertEquals(SharedTls.MAX_BYTES + 1, consumed)
        val broken = object : InputStream() {
            override fun read(): Int = throw IOException("private-document-name")
        }
        val error = assertThrows(IllegalArgumentException::class.java) { SharedTls.load(broken, password) }
        assertNull(error.cause)
        assertFalse(error.message.orEmpty().contains("private-document-name"))
        reject(byteArrayOf(), password)
    }

    private fun reject(bytes: ByteArray, password: CharArray) {
        assertThrows(IllegalArgumentException::class.java) { SharedTls.load(bytes.inputStream(), password) }
    }
}
