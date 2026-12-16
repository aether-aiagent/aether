package com.aether.app.ui.chat.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.aether.app.core.ImageRef
import com.aether.app.core.response.RichResponse

private val AnswerMaxWidth = 720.dp

@Composable
internal fun AssistantAnswerBubble(
    text: String,
    streaming: Boolean = false,
    showPreviewChip: Boolean = false,
    onOpenUrl: ((String) -> Unit)? = null,
    onFollowUp: ((RichResponse.FollowUp) -> Unit)? = null,
    chatImages: Map<String, ImageRef>? = null,
) {
    if (text.isBlank() && !streaming) return
    AssistantBubbleSurface {
        AssistantText(
            text = text,
            streaming = streaming,
            showPreviewChip = showPreviewChip,
            onOpenUrl = onOpenUrl,
            onFollowUp = onFollowUp,
            chatImages = chatImages,
        )
    }
}

/** Prose sits directly on the conversation canvas in both streaming and saved answers. */
@Composable
internal fun AssistantBubbleSurface(content: @Composable () -> Unit) {
    Box(
        Modifier.widthIn(max = AnswerMaxWidth).fillMaxWidth().padding(top = 3.dp, bottom = 0.dp),
    ) { content() }
}
