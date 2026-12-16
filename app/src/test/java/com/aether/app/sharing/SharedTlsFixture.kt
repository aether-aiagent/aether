package com.aether.app.sharing

import java.io.File
import java.nio.file.Files
import java.util.UUID
import java.util.concurrent.TimeUnit

/** JVM tests only. No private key, keystore file or password is shipped in the app. */
internal object SharedTlsFixture {
    private val testPass = UUID.randomUUID().toString()
    val password: CharArray get() = testPass.toCharArray()

    fun pkcs12(): ByteArray {
        lateinit var result: ByteArray
        withIdentity { bytes, _ -> result = bytes.clone() }
        return result
    }

    fun withIdentity(
        algorithm: String = "EC",
        extra: List<String> = emptyList(),
        ipSan: String = "127.0.0.1",
        block: (ByteArray, CharArray) -> Unit
    ) {
        val directory = Files.createTempDirectory("aether-test-identity").toFile()
        val file = File(directory, "server.p12")
        val keytool = File(System.getProperty("java.home"), "bin/keytool")
        val password = SharedTlsFixture.password
        try {
            val command = listOf(
                keytool.absolutePath, "-genkeypair", "-noprompt", "-alias", "server",
                "-keystore", file.absolutePath, "-storetype", "PKCS12",
                "-storepass:env", "AETHER_TEST_PASSWORD", "-keypass:env", "AETHER_TEST_PASSWORD",
                "-keyalg", algorithm, "-keysize", if (algorithm == "RSA") "2048" else "256",
                "-validity", "7", "-dname", "CN=localhost", "-ext", "SAN=DNS:localhost,IP:$ipSan"
            ) + extra
            val process = ProcessBuilder(command).apply {
                environment()["AETHER_TEST_PASSWORD"] = testPass
                redirectErrorStream(true)
            }.start()
            try {
                check(process.waitFor(30, TimeUnit.SECONDS)) { "Test keytool timed out" }
                check(process.exitValue() == 0) { "Test keytool failed" }
            } finally {
                if (process.isAlive) process.destroyForcibly()
                process.inputStream.close()
                process.outputStream.close()
                process.errorStream.close()
            }
            val bytes = file.readBytes()
            try { block(bytes, password) } finally { bytes.fill(0) }
        } finally {
            password.fill('\u0000')
            file.delete()
            directory.delete()
        }
    }
}
