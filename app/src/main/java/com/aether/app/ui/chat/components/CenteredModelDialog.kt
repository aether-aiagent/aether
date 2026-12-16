package com.aether.app.ui.chat.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.aether.app.ui.common.hostedDialog

/** A centered, width-bounded window whose height is constrained by the available viewport. */
@Composable
internal fun CenteredModelDialog(
    onDismiss: () -> Unit,
    color: Color = MaterialTheme.colorScheme.surfaceContainer,
    content: @Composable () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val dark = colors.surface.luminance() < .45f
    Dialog(onDismissRequest = onDismiss, properties = hostedDialog()) {
        Surface(
            modifier = Modifier.widthIn(max = 460.dp).fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            border = BorderStroke(1.dp, if (dark) Color(0xFF484848) else colors.outlineVariant),
            color = color,
            contentColor = colors.onSurface,
            content = content,
        )
    }
}
