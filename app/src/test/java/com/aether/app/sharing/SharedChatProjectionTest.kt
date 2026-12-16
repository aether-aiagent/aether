package com.aether.app.sharing

import com.aether.app.artifacts.ChatArtifact
import com.aether.app.core.ChatHistoryReceipt
import com.aether.app.core.ChatMessage
import com.aether.app.core.GenerationMetadata
import com.aether.app.core.ImageData
import com.aether.app.core.ImageRef
import com.aether.app.core.ProviderMessageState
import com.aether.app.core.Role
import com.aether.app.core.SettingsReceipt
import com.aether.app.core.StorageAccessReceipt
import com.aether.app.core.SuppliedMemory
import com.aether.app.core.ToolCallData
import com.aether.app.core.response.CodeRequests
import com.aether.app.ui.chat.FileAttachments
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SharedChatProjectionTest {
    // Match RunManager's ordinary initial ID, AgentEngine.assistantMessage and the Room readback.
    private fun user(turn: String = "turn", text: String = "Вопрос") =
        ChatMessage(Role.USER, text, turnId = turn, id = "$turn-user", createdAt = 1)

    private fun answer(turn: String = "turn", text: String = "Ответ") =
        ChatMessage(Role.ASSISTANT, text, turnId = turn, id = "$turn-reply", createdAt = 2, generationMs = 1)

    private val promptOnly = listOf(SharedChatLine(true, "Вопрос"))

    @Test fun onlyLastCommittedAnswerAndPromptAreProjected() {
        val answer = answer().copy(
            thinking = "hidden reasoning",
            generation = GenerationMetadata(
                model = "private model", reasoningSetting = "private setting",
                followUps = listOf("private chip"),
                state = ProviderMessageState("provider", "endpoint", "model", "format"),
            ),
        )
        val rows = listOf(user(), answer(text = "progress").copy(id = "earlier"), answer)
        assertEquals(promptOnly + SharedChatLine(false, "Ответ"), sharedChatLines(rows))
        assertEquals(promptOnly, sharedChatLines(rows, activeTurnId = "turn"))
        assertTrue(sharedChatLines(emptyList()).isEmpty())
    }

    @Test fun internalOrAmbiguousPromptsNeverAuthorizeAnAnswer() {
        val rows = listOf(
            user().copy(id = "internal-chat-continuation-id"),
            user().copy(id = "live-id"), user().copy(id = "steer-id"), user().copy(id = "queued"),
            user().copy(turnId = null), user().copy(id = null), user().copy(createdAt = 0),
            user().copy(isError = true), user(text = "  "),
        )
        rows.forEach { assertTrue(sharedChatLines(listOf(it, answer())).isEmpty()) }
        assertTrue(sharedChatLines(listOf(answer())).isEmpty())
        assertTrue(sharedChatLines(listOf(user(), user().copy(id = "other"), answer())).isEmpty())
    }

    @Test fun suppressesPrivateContextEvenWhenTheAnswerItselfLooksOrdinary() {
        val rows = listOf(
            answer().copy(role = Role.SYSTEM), answer().copy(role = Role.TOOL),
            answer().copy(toolCallId = "subagent"), answer().copy(toolName = "read_file"),
            answer().copy(toolCalls = listOf(ToolCallData("id", "search_chats", "private args"))),
            answer().copy(generation = GenerationMetadata(suppliedMemories = listOf(SuppliedMemory("id", "memory")))),
            answer().copy(generation = GenerationMetadata(settings = SettingsReceipt())),
            answer().copy(generation = GenerationMetadata(storageAccess = StorageAccessReceipt("private path"))),
            answer().copy(generation = GenerationMetadata(chatHistory = ChatHistoryReceipt(emptyList()))),
            answer().copy(artifact = ChatArtifact("id", "revision", "title", "<p>hidden</p>")),
            answer().copy(isError = true),
        )
        rows.forEach { context ->
            assertEquals(promptOnly, sharedChatLines(listOf(user(), context.copy(id = "ctx"), answer())))
        }
        assertEquals(promptOnly, sharedChatLines(listOf(user(), answer().copy(generationMs = 0))))
    }

    @Test fun dropsWholeAttachedTurnsEvenWithNestedFencesOrUnclosedMetadata() {
        val inline = FileAttachments.inlineBlock("name.txt", "text/plain", "1 KB", "one\n```\nhidden tail", null)
        val binary = FileAttachments.workspaceNote("notes", "application/pdf", "1 MB", "private path")
        val rows = listOf(
            user(text = "Вопрос\n\n$inline"), user(text = binary),
            user(text = "[[aether-response]]\nprivate context"),
            user(text = "[[aether-concept]]\nprivate title\n[[/aether-concept]]\n\nvisible"),
            user().copy(images = listOf(ImageRef("photo.jpg", "image/jpeg"))),
            user().copy(imageData = listOf(ImageData("image/png", "private image"))),
        )
        rows.forEach { assertTrue(sharedChatLines(listOf(it, answer())).isEmpty()) }
    }

    @Test fun excludesExpandedCommandsAndPresentationPayloads() {
        listOf(
            requireNotNull(CodeRequests.prompt("/tour", "private path")),
            "[IMPORTANT: The user has invoked the \"plan\" skill.\nprivate skill",
            "my goal\n\nThis is a goal. Keep working until it is fully done",
            "Goal resumed.\n\nKeep working toward the goal: ...",
            "<live_mode_conversation>private speech",
        ).forEach { assertTrue(sharedChatLines(listOf(user(text = it), answer())).isEmpty()) }
        listOf(
            "draft\n```aether-ui\nprivate card", "  {\"type\":\"chats\",\"ids\":[\"other\"]}",
            "text\n::followups\n- hidden", "text::web-preview{target=\"private\"}",
            "![photo](aether-image:img_1)", "[check](check:private)", "<THINK>internal</THINK>answer",
        ).forEach { assertEquals(promptOnly, sharedChatLines(listOf(user(), answer(text = it)))) }
    }

    @Test fun checksForRecognizableSecretsBeforeClipping() {
        listOf(
            "a".repeat(4_200) + " Bearer sample-value", "пароль: пример",
            "api_key = short", "ghp_" + "z".repeat(24), "password=not-for-sharing",
        ).forEach { assertTrue(sharedChatLines(listOf(user(text = it), answer())).isEmpty()) }
    }

    @Test fun rejectsMismatchedPreviewControlCharactersButPreservesEmojiAndNewlines() {
        listOf("x\u202Ey", "x\u2066y", "x\u0000y", "x\ud800y", "x\udc00y").forEach {
            assertTrue(sharedChatLines(listOf(user(text = it))).isEmpty())
        }
        val text = "Привет 🙂\nمرحبا"
        assertEquals(text, sharedChatLines(listOf(user(text = text))).single().text)
    }

    @Test fun respectsSourceWindowUnicodeAndBudgets() {
        val messages = List(70) { user("t$it", "m$it") }
        assertEquals((10..69).map { "m$it" }, sharedChatLines(messages).map { it.text })
        val capped = sharedChatLines(List(60) { user("t$it", "x".repeat(4094) + "🙂" + it) })
        assertTrue(capped.isNotEmpty())
        assertTrue(capped.sumOf { it.text.length } <= 48_000)
        assertTrue(capped.all { it.text == "x".repeat(4094) + "…" })
        assertTrue(sharedChatLines(listOf(user(text = "x".repeat(16_385)))).isEmpty())
        val history = listOf(user(), answer()) + List(59) { user("other$it", "ok") }
        assertTrue(sharedChatLines(history).all { it.owner })
        val full = List(12) { listOf(user("id$it", "a".repeat(4096)), answer("id$it", "b".repeat(4096))) }.flatten()
        val bounded = sharedChatLines(full)
        assertEquals(10, bounded.size)
        assertTrue(bounded.first().owner)
    }
}
