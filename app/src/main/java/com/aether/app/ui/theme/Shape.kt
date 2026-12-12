package com.aether.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/**
 * Corner radii for the flat, professional look.
 *
 * Tighter than the M3 Expressive defaults: cards and sheets sit at 12–16dp
 * (calmer than the old 22–28dp squircles), small controls at 6–8dp.
 * True pills (composer, chips) are still created inline with CircleShape.
 */
val AetherShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)
