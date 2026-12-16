package com.aether.app.ui.common

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.aether.app.R

/** Scalable monogram shared with the adaptive launcher icon. */
@Composable
fun AetherMark(size: Dp, modifier: Modifier = Modifier) {
    val tile = RoundedCornerShape(size * 0.28f)
    Box(
        modifier = modifier
            .size(size)
            .background(Color(0xFF09090B), tile)
            .border(1.dp, Color(0xFF37373C), tile),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(R.drawable.ic_aether_mark),
            contentDescription = null,
            modifier = Modifier.size(size * 0.82f),
        )
    }
}
