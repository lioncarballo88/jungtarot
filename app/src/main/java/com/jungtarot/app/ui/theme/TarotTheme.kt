package com.jungtarot.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * Identidad visual: negro profundo + dorado grabado, el lenguaje de los reversos
 * de mazos esotéricos clásicos.
 */
object TarotPalette {
    val accent = Color(0xFFD4A94E)
    val gold = Color(0xFFD4A94E)
    val goldLight = Color(0xFFE9CE8C)
    val goldDark = Color(0xFF9A7B2D)
    val goldBorder = Color(0x66D4A94E)

    val darkBackground = Color(0xFF0A0A0C)
    val darkSurface = Color(0xFF141419)
    val darkSurfaceVariant = Color(0xFF1C1C22)
    val darkOnSurface = Color(0xFFF2EAD8)
    val muted = Color(0xFFA79E8D)

    val lightBackground = Color(0xFFF7F2E7)
    val lightSurface = Color(0xFFFFFDF6)
    val lightSurfaceVariant = Color(0xFFEFE7D6)
    val lightOnBackground = Color(0xFF221D12)
    val lightMuted = Color(0xFF5C5344)
    val lightGold = Color(0xFF8C6D1F)
    val lightGoldBorder = Color(0x668C6D1F)
}

private val darkScheme: ColorScheme = darkColorScheme(
    primary = TarotPalette.gold,
    onPrimary = TarotPalette.darkBackground,
    primaryContainer = TarotPalette.darkSurfaceVariant,
    onPrimaryContainer = TarotPalette.goldLight,
    secondary = TarotPalette.goldLight,
    onSecondary = TarotPalette.darkBackground,
    tertiary = TarotPalette.goldDark,
    onTertiary = TarotPalette.darkOnSurface,
    background = TarotPalette.darkBackground,
    onBackground = TarotPalette.darkOnSurface,
    surface = TarotPalette.darkSurface,
    onSurface = TarotPalette.darkOnSurface,
    surfaceVariant = TarotPalette.darkSurfaceVariant,
    onSurfaceVariant = TarotPalette.muted,
    outline = TarotPalette.goldBorder,
    outlineVariant = TarotPalette.darkSurfaceVariant
)

private val lightScheme: ColorScheme = lightColorScheme(
    primary = TarotPalette.lightGold,
    onPrimary = Color.White,
    primaryContainer = TarotPalette.lightSurfaceVariant,
    onPrimaryContainer = TarotPalette.lightOnBackground,
    secondary = Color(0xFFA8853A),
    onSecondary = Color.White,
    tertiary = Color(0xFF6F5516),
    onTertiary = Color.White,
    background = TarotPalette.lightBackground,
    onBackground = TarotPalette.lightOnBackground,
    surface = TarotPalette.lightSurface,
    onSurface = TarotPalette.lightOnBackground,
    surfaceVariant = TarotPalette.lightSurfaceVariant,
    onSurfaceVariant = TarotPalette.lightMuted,
    outline = TarotPalette.lightGoldBorder,
    outlineVariant = TarotPalette.lightSurfaceVariant
)

@Composable
fun TarotTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) darkScheme else lightScheme,
        typography = TarotTypography,
        shapes = TarotShapes,
        content = content
    )
}
