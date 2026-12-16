package com.aether.app.sharing

import java.io.ByteArrayInputStream
import java.io.InputStream
import java.security.KeyStore
import java.security.PrivateKey
import java.security.SecureRandom
import java.security.Signature
import java.security.cert.X509Certificate
import java.security.interfaces.ECPublicKey
import java.security.interfaces.RSAPublicKey
import java.util.concurrent.CancellationException
import javax.net.ssl.KeyManagerFactory
import javax.net.ssl.SSLContext

/** Imports one owner-selected server identity, never a set of client trust anchors.
 * Call on an IO dispatcher. The caller closes the source and clears the password.
 */
internal class SharedPublicIdentityMismatch : IllegalArgumentException("The certificate has no matching IPv4 SAN")

internal object SharedTls {
    const val MAX_BYTES = 512 * 1024
    private const val SERVER_AUTH = "1.3.6.1.5.5.7.3.1"
    private const val ANY_USAGE = "2.5.29.37.0"

    fun load(
        source: InputStream, password: CharArray, publicAddress: SharedPublicAddress? = null,
    ): SSLContext {
        val bytes = ByteArray(MAX_BYTES + 1)
        try {
            require(password.isNotEmpty())
            var length = 0
            while (length < bytes.size) {
                val n = source.read(bytes, length, minOf(8192, bytes.size - length))
                if (n == -1) break
                require(n > 0)
                length += n
            }
            // Some JVM providers accept JKS via getInstance("PKCS12"). A PFX must
            // begin with the ASN.1 SEQUENCE tag; let the provider parse its contents.
            require(length in 1..MAX_BYTES && bytes[0] == 0x30.toByte())
            val store = KeyStore.getInstance("PKCS12")
            store.load(ByteArrayInputStream(bytes, 0, length), password)
            val alias = store.aliases().asSequence().filter(store::isKeyEntry).single()
            val key = store.getKey(alias, password) as? PrivateKey ?: error("No private key")
            val chain = requireNotNull(store.getCertificateChain(alias))
            require(chain.size in 1..12)
            val certificates = chain.map { (it as X509Certificate).apply { checkValidity() } }
            certificates.zipWithNext().forEach { (child, issuer) ->
                require(child.issuerX500Principal == issuer.subjectX500Principal)
                require(issuer.basicConstraints >= 0)
                child.verify(issuer.publicKey)
            }
            val leaf = certificates.first()
            verifyPair(key, leaf)
            if (publicAddress != null && leaf.subjectAlternativeNames.orEmpty().none {
                    it.size >= 2 && it[0] == 7 && it[1] == publicAddress.ip
                }) throw SharedPublicIdentityMismatch()
            val factory = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm())
            factory.init(store, password)
            // Default trust managers. The viewer must verify the hostname and CA
            // independently; loading a server identity does not establish that trust.
            return SSLContext.getInstance("TLS").apply { init(factory.keyManagers, null, null) }
        } catch (mismatch: SharedPublicIdentityMismatch) {
            throw mismatch
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (interrupted: InterruptedException) {
            Thread.currentThread().interrupt()
            throw interrupted
        } catch (_: Exception) {
            // Provider exceptions can contain aliases, document URIs and key data.
            throw IllegalArgumentException("Invalid PKCS#12 server identity or password")
        } finally {
            bytes.fill(0)
        }
    }

    private fun verifyPair(key: PrivateKey, leaf: X509Certificate) {
        require(leaf.basicConstraints < 0) // Never host with a CA signing key.
        leaf.keyUsage?.let { require(it.firstOrNull() == true) } // digitalSignature
        leaf.extendedKeyUsage?.let { require(SERVER_AUTH in it || ANY_USAGE in it) }
        val algorithm = when (val publicKey = leaf.publicKey) {
            is RSAPublicKey -> {
                require(publicKey.modulus.bitLength() >= 2048)
                "SHA256withRSA"
            }
            is ECPublicKey -> {
                require(publicKey.params.order.bitLength() >= 256)
                "SHA256withECDSA"
            }
            else -> error("Unsupported server key")
        }
        // A keystore can pair a certificate with an unrelated key of the same type.
        val challenge = ByteArray(32).also { SecureRandom().nextBytes(it) }
        val signature = Signature.getInstance(algorithm)
        signature.initSign(key)
        signature.update(challenge)
        val proof = signature.sign()
        signature.initVerify(leaf.publicKey)
        signature.update(challenge)
        require(signature.verify(proof))
    }
}
