package com.aether.app.local

import org.junit.Assert.*
import org.junit.Test

class NativeLifecycleTest {
    @Test fun memoryPressureDoesNotLoadAnIdleRuntime() {
        var probes = 0
        val runtime = optionalRuntime { probes++; Any() }
        repeat(3) { assertNull(runtime.ifInitialized()) }
        assertEquals(0, probes)
        val warmed = runtime.value
        assertSame(warmed, runtime.ifInitialized())
        assertEquals(1, probes)
    }

    @Test fun missingDriverIsCachedAndSafeToRelease() {
        var probes = 0
        val unavailable = optionalRuntime<Any> { probes++; throw UnsatisfiedLinkError() }
        repeat(3) { assertNull(unavailable.value); assertNull(unavailable.ifInitialized()) }
        assertEquals(1, probes)
    }

    @Test fun loadedButMissingEntryPointBecomesLocalFailure() {
        val error = UnsatisfiedLinkError("unresolved symbol")
        val result = runCatching { nativeCall { throw error } }.exceptionOrNull()
        assertTrue(result is LocalRuntimeUnavailable)
        assertSame(error, result?.cause)
    }

    @Test fun missingCleanupSymbolReturnsFallback() {
        assertEquals("none", nativeCleanup("none") { throw NoClassDefFoundError() })
        assertEquals("ok", nativeCleanup("none") { "ok" })
    }

    @Test(expected = IllegalArgumentException::class)
    fun cleanupDoesNotHideOtherErrors() {
        nativeCleanup(Unit) { throw IllegalArgumentException("invalid state") }
    }
}
