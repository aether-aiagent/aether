package com.aether.app.ui.chat

import android.graphics.Rect
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.aether.app.R
import com.aether.app.agent.AgentMode
import com.aether.app.agent.PermissionMode
import com.aether.app.agent.ThinkingLevel
import com.aether.app.data.ConversationConfig
import com.aether.app.data.ConversationKind
import com.aether.app.ui.LocalDesktopLayout
import com.aether.app.ui.chat.components.MainHeader
import com.aether.app.ui.theme.AetherTheme
import java.util.concurrent.atomic.AtomicReference
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ReportBugHeaderDeviceTest {
    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()

    @Test fun reportBugUsesOnlyThePublicIssueUrlAndKeepsNarrowHeaderActions() {
        val chat = ConversationConfig(kind = ConversationKind.CHAT)
        val dot = ConversationConfig(dotMode = true)
        val code = ConversationConfig()
        val cases = listOf(chat to false, dot to false, code to false, chat to true, code to true)
        val opened = AtomicReference<String?>()
        val recorder = object : UriHandler {
            override fun openUri(uri: String) { opened.set(uri) }
        }
        ActivityScenario.launch(ChatListTestActivity::class.java).use { scenario ->
            for ((conversation, desktop) in cases) {
                opened.set(null)
                lateinit var label: String
                lateinit var overflow: String
                lateinit var voice: String
                var minTargetPx = 0
                scenario.onActivity { activity ->
                    label = activity.getString(R.string.aether_report_bug)
                    overflow = activity.getString(if (desktop) R.string.ui_conversation_actions else R.string.ui_more_options)
                    voice = activity.getString(R.string.live_start)
                    minTargetPx = (48 * activity.resources.displayMetrics.density).toInt() - 1
                    activity.setContent {
                        CompositionLocalProvider(LocalDesktopLayout provides desktop, LocalUriHandler provides recorder) {
                            AetherTheme(dynamicColor = false) {
                                Box(Modifier.width(320.dp)) {
                                    MainHeader(
                                        sessionTitle = "Private fixture chat",
                                        busy = false,
                                        pickerLabel = "Private fixture model",
                                        mode = AgentMode.ACT,
                                        thinkingLevel = ThinkingLevel.OFF,
                                        thinkingLevels = emptyList(),
                                        permissionMode = PermissionMode.CONFIRM_ALL,
                                        canUndo = false,
                                        onOpenDrawer = {},
                                        onPickModel = {},
                                        onOpenTerminal = {},
                                        onSetThinking = {},
                                        onSetPermission = {},
                                        onSetMode = {},
                                        onOpenContext = {},
                                        onOpenUndo = {},
                                        onOpenFiles = {},
                                        onOpenGitHub = {},
                                        conversation = conversation,
                                        workspaceName = "Private fixture workspace",
                                        compactMobileChrome = !desktop,
                                        modelInComposer = !desktop,
                                        onLive = {},
                                    )
                                }
                            }
                        }
                    }
                }
                val action = awaitAction(label)
                val bounds = Rect().also { action.getBoundsInScreen(it) }
                assertTrue("Report button is at least 48dp: $bounds", bounds.width() >= minTargetPx && bounds.height() >= minTargetPx)
                awaitAction(overflow)
                if (!desktop && (conversation.isChat || conversation.isDot)) awaitAction(voice)
                assertTrue(action.performAction(AccessibilityNodeInfo.ACTION_CLICK))
                val deadline = SystemClock.uptimeMillis() + 3_000
                while (opened.get() == null && SystemClock.uptimeMillis() < deadline) SystemClock.sleep(20)
                assertEquals("https://github.com/aether-aiagent/aether/issues", opened.get())
            }
        }
    }

    private fun awaitAction(label: String): AccessibilityNodeInfo {
        fun find(node: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
            if (node == null) return null
            if (node.contentDescription?.toString() == label) {
                var candidate: AccessibilityNodeInfo? = node
                while (candidate != null && !candidate.isClickable) candidate = candidate.parent
                if (candidate?.isVisibleToUser == true) return candidate
            }
            for (index in 0 until node.childCount) find(node.getChild(index))?.let { return it }
            return null
        }
        val automation = instrumentation.uiAutomation
        val deadline = SystemClock.uptimeMillis() + 5_000
        while (SystemClock.uptimeMillis() < deadline) {
            instrumentation.waitForIdleSync()
            if (android.os.Build.VERSION.SDK_INT >= 33) automation.clearCache()
            find(automation.rootInActiveWindow)?.let { return it }
            SystemClock.sleep(25)
        }
        error("No clickable header action: $label")
    }
}
