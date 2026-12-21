package com.aether.app.ui.chat.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.CompositionLocalProvider
import com.aether.app.ui.chat.LocalTranscriptProse
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.aether.app.core.ImageRef
import com.aether.app.core.response.RichResponse
import com.aether.app.ui.chat.AnswerSettleGate
import com.aether.app.ui.theme.LocalLiteEffects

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
    val lite = LocalLiteEffects.current
    val context = LocalContext.current
    val gate = remember { AnswerSettleGate() }
    val settle = remember { Animatable(1f) }
    var settling by remember { mutableStateOf(false) }
    LaunchedEffect(streaming, lite, context) {
        // Don't even query the system setting for history that never streamed here.
        if (gate.advance(streaming, !lite) && allowResponseMotion(context, lite)) {
            settle.snapTo(0f)
            settling = true
            try { settle.animateTo(1f, tween(185, easing = FastOutSlowInEasing)) }
            finally { settling = false }
        }
    }
    AssistantBubbleSurface {
        val settleLayer = if (settling) Modifier.graphicsLayer {
            val progress = settle.value
            alpha = .87f + .13f * progress
            translationY = (1f - progress) * 3.dp.toPx()
        } else Modifier
        AssistantText(
            modifier = settleLayer,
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
    ) {
        CompositionLocalProvider(LocalTranscriptProse provides true, content = content)
    }
}
