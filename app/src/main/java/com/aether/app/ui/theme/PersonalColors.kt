package com.aether.app.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import com.aether.app.data.CustomThemePalette
import com.aether.app.data.PalettePack
import com.aether.app.data.ThemePalette
import com.materialkolor.dynamicColorScheme

internal fun CustomThemePalette.colorScheme(dark: Boolean): ColorScheme {
    // MaterialKolor can tint neutral seeds. Only opt in for a new, imported gray pack.
    // Previously saved palettes and colorful packs keep the existing generation path.
    if (id.startsWith(PalettePack.ID_PREFIX) &&
        listOfNotNull(primary, secondary, tertiary).all { PalettePack.neutral(it) }
    ) {
        val base = ThemePalette.STUDIO.colorScheme(dark)
        val fixed = ThemePalette.STUDIO.colorScheme(true)
        val main = Color(PalettePack.grayAccent(primary, dark))
        return base.copy(
            primary = main, surfaceTint = main,
            secondary = Color(PalettePack.grayAccent(secondary ?: 0xFFA3A3A3, dark)),
            tertiary = Color(PalettePack.grayAccent(tertiary ?: 0xFF737373, dark)),
            tertiaryContainer = if (dark) base.tertiaryContainer else base.secondaryContainer,
            onTertiaryContainer = if (dark) base.onTertiaryContainer else base.onSecondaryContainer,
            primaryFixed = fixed.primaryFixed, primaryFixedDim = fixed.primaryFixedDim,
            onPrimaryFixed = fixed.onPrimaryFixed, onPrimaryFixedVariant = fixed.onPrimaryFixedVariant,
            secondaryFixed = fixed.secondaryFixed, secondaryFixedDim = fixed.secondaryFixedDim,
            onSecondaryFixed = fixed.onSecondaryFixed, onSecondaryFixedVariant = fixed.onSecondaryFixedVariant,
            tertiaryFixed = fixed.tertiaryFixed, tertiaryFixedDim = fixed.tertiaryFixedDim,
            onTertiaryFixed = fixed.onTertiaryFixed, onTertiaryFixedVariant = fixed.onTertiaryFixedVariant,
        )
    }
    return dynamicColorScheme(
        seedColor = Color(primary), isDark = dark,
        secondary = secondary?.let { Color(it) }, tertiary = tertiary?.let { Color(it) },
    )
}

internal fun canvasColorScheme(seed: Long, dark: Boolean): ColorScheme = dynamicColorScheme(Color(seed), isDark = dark)
