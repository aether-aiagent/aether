package com.aether.app.data
import com.aether.app.agent.PermissionMode
import org.junit.Assert.assertEquals
import org.junit.Test
class StoredPermissionModeTest {
    @Test fun explicitSavedModesArePreserved() {
        for (mode in PermissionMode.entries) assertEquals(mode, restoreStoredPermissionMode(mode.name))
    }
    @Test fun malformedStoredModeFailsClosed() {
        assertEquals(PermissionMode.CONFIRM_ALL, restoreStoredPermissionMode("obsolete"))
        assertEquals(PermissionMode.CONFIRM_ALL, restoreStoredPermissionMode(""))
    }
    @Test fun noStoredValueUsesCurrentDefault() {
        assertEquals(AppSettings().permissionMode, restoreStoredPermissionMode(null))
    }
}
