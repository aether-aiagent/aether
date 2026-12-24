package com.aether.app.local

import com.aether.app.llm.FallbackFailureKind
import com.aether.app.llm.fallbackFailureKind
import org.junit.Assert.*
import org.junit.Test

class LocalRuntimeGuardTest {
    @Test fun unsupportedAbiSkipsBothNativeLoaders() {
        var calls = 0
        assertFalse(probeLocalBackend({ false }, { calls++ }, { calls++; true }))
        assertEquals(0, calls)
    }

    @Test fun missingLibraryNeverAttemptsCpuRegistration() {
        var calls = 0
        assertFalse(probeLocalBackend({ true }, { throw UnsatisfiedLinkError() }, { calls++; true }))
        assertEquals(0, calls)
    }

    @Test fun cpuUnavailableOrMissingJniDoesNotClaimReady() {
        assertFalse(probeLocalBackend({ true }, {}, { false }))
        assertFalse(probeLocalBackend({ true }, {}, { throw NoClassDefFoundError() }))
        assertFalse(probeLocalBackend({ true }, { throw SecurityException() }, { true }))
        assertTrue(probeLocalBackend({ true }, {}, { true }))
    }

    @Test fun unsupportedBuildCachesFailureWithoutCrashingLaterRequests() {
        for (error in listOf(UnsatisfiedLinkError(), NoClassDefFoundError(),
                ExceptionInInitializerError(), SecurityException())) {
            var attempts = 0
            val runtime = optionalRuntime<Any> { attempts++; throw error }
            assertNull(runtime.value)
            assertNull(runtime.value)
            assertEquals(1, attempts)
        }
    }

    @Test fun availableRuntimeLoadsExactlyOnce() {
        var attempts = 0
        val runtime = optionalRuntime { attempts++; Any() }
        assertNotNull(runtime.value)
        assertSame(runtime.value, runtime.value)
        assertEquals(1, attempts)
    }

    @Test fun missingNativeRuntimeIsNotACloudFallbackTrigger() {
        val failure = localRuntimeFailure()
        assertEquals("local_runtime_unavailable", failure.errorCode)
        assertEquals(false, failure.retryable)
        assertEquals(FallbackFailureKind.TERMINAL, fallbackFailureKind(failure))
    }

    @Test(expected = IllegalArgumentException::class)
    fun unrelatedFailuresAreNotMasked() {
        optionalRuntime<Any> { throw IllegalArgumentException("unrelated") }.value
    }
}
