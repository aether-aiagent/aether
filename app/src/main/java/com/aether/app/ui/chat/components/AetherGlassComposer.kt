package com.aether.app.ui.chat.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.aether.app.R
import com.aether.app.ui.theme.fastSpatialSpec

/** A single untextured plane keeps the placeholder and cursor clear over scrolling content. */
@Composable
internal fun AetherGlassComposerShell(
    shape: RoundedCornerShape,
    focused: Boolean,
    cancelling: Boolean,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.surface.luminance() < .45f
    val tint = if (dark) Color(0xFF2F2F2F) else scheme.surfaceContainerHigh
    val outline = when {
        cancelling -> scheme.error
        dark && focused -> Color(0xFF777F83)
        dark -> Color(0xFF444444)
        focused -> scheme.onSurface.copy(alpha = .12f)
        else -> scheme.onSurface.copy(alpha = .065f)
    }
    Box(modifier.background(tint, shape).border(1.dp, outline, shape))
}

/** The glyph rotates, not the 48 dp hit area or its TalkBack label. */
@Composable
internal fun AetherGlassComposerPlus(open: Boolean, inMeter: Boolean = false) {
    val angle by animateFloatAsState(
        if (open) 45f else 0f, fastSpatialSpec(), label = "composer plus angle",
    )
    val ink = if (open) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface
    Box(
        Modifier.size(if (inMeter) 30.dp else 34.dp),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painterResource(R.drawable.ic_chat_plus), null,
            Modifier.size(27.dp).graphicsLayer { rotationZ = angle }, tint = ink,
        )
    }
}
