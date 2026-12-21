package com.aether.app.ui.common

import org.junit.Assert.*
import org.junit.Test

class SshScopeChoiceTest {
    @Test fun explicitRemoteFolder() {
        assertTrue(validSshScopeInput("/root/kaminet"))
        assertTrue(canSaveSshScope("/root/kaminet", "/root/kaminet", false))
        assertFalse(validSshScopeInput("kaminet"))
        assertFalse(validSshScopeInput("/root\u0000"))
    }

    @Test fun notYetVerifiedCannotBeSaved() {
        assertFalse(canSaveSshScope("/root", "/root/kaminet", false))
        assertFalse(canSaveSshScope("/root", "/", true))
    }

    @Test fun rootNeedsItsOwnConsent() {
        assertFalse(canSaveSshScope("/", "/", false))
        assertTrue(canSaveSshScope("/", "/", true))
        assertFalse(canSaveSshScope("/", "/root/..", true))
    }
}
