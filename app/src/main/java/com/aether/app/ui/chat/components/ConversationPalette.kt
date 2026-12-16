package com.aether.app.ui.chat.components

import androidx.compose.ui.graphics.Color

/** Conversation colors stay readable across wallpaper and custom accent choices. */
internal object ConversationPalette {
    // White prose, not cyan on white: role fills and action colors are independent.
    val OutgoingBubble = Color(0xFF032838)
    val User = Color(0xFF062A3A)
    val Assistant = Color(0xFF303030)
    val Text = Color.White
    val Accent = Color(0xFF45C7FF)
    val Canvas = Color.Black
    val Action = Color(0xFF00A4EE)
    val ActionInk = Color(0xFF081A22)
}
