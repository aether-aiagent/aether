package com.aether.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf

/** Only the mounted conversation may open its hub or save its draft before starting Aether. */
internal class SidebarShortcuts(
    val projects: () -> Unit,
    val scheduled: () -> Unit,
    val providers: () -> Unit,
    val drawerShowing: () -> Boolean = { false },
) {
    class Screen(
        val isDot: Boolean,
        val isMore: Boolean,
        val more: () -> Unit,
        val dot: (() -> Unit)?,
        val home: (() -> Unit)?,
        val newChat: (() -> Unit)?,
    )
    var screen by mutableStateOf<Screen?>(null)
    var dismissMoreOnResume by mutableStateOf(false)
    var openMoreOnResume by mutableStateOf(false)
}

internal val LocalSidebarShortcuts = staticCompositionLocalOf<SidebarShortcuts?> { null }

@Composable
internal fun BindSidebarShortcuts(
    isDot: Boolean,
    onMore: () -> Unit,
    onDot: (() -> Unit)?,
    isMore: Boolean = false,
    onHome: (() -> Unit)? = null,
    onNewChat: (() -> Unit)? = null,
) {
    val host = LocalSidebarShortcuts.current ?: return
    val more by rememberUpdatedState(onMore)
    val dot by rememberUpdatedState(onDot)
    val home by rememberUpdatedState(onHome)
    val newChat by rememberUpdatedState(onNewChat)
    val canDot = onDot != null
    val canHome = onHome != null
    val canNew = onNewChat != null
    DisposableEffect(host, isDot, isMore, canDot, canHome, canNew) {
        val screen = SidebarShortcuts.Screen(
            isDot, isMore, { more() },
            if (canDot) ({ dot?.invoke(); Unit }) else null,
            if (canHome) ({ home?.invoke(); Unit }) else null,
            if (canNew) ({ newChat?.invoke(); Unit }) else null,
        )
        host.screen = screen
        onDispose {
            if (host.screen === screen) host.screen = null
        }
    }
}
