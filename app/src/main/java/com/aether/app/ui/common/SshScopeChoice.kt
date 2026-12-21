package com.aether.app.ui.common

internal fun validSshScopeInput(value: String): Boolean =
    value.trim().startsWith('/') && value.none(Char::isISOControl)

internal fun canSaveSshScope(verifiedPath: String, enteredPath: String, confirmedRoot: Boolean): Boolean =
    validSshScopeInput(enteredPath) && enteredPath.trim() == verifiedPath &&
        (verifiedPath != "/" || confirmedRoot)
