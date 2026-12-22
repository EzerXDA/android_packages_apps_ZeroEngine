/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package com.fakhrads.zeroengine.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat

/**
 * Serene Editorial M3 Expressive surface & monotone Monet tokens matching ZeroDolby so both
 * ZeroOne system apps look and feel like one cohesive family.
 */
@Immutable
data class SerenePalette(
    val isDark: Boolean,
    val canvas: Color,
    val card: Color,
    val well: Color,
    val wellElevated: Color,
    val heroStart: Color,
    val heroEnd: Color,
    val heroOffStart: Color,
    val heroOffEnd: Color,
    val heroOnContent: Color,
    val heroPillBg: Color,
    val heroEmblemBg: Color,
    val tonalActive: Color,
    val dockContainer: Color,
    val dockBorder: Color,
)

private val LocalSerenePalette = staticCompositionLocalOf {
    SerenePalette(
        isDark = true,
        canvas = Color(0xFF0A0C0E),
        card = Color(0xFF121619),
        well = Color(0xFF181D21),
        wellElevated = Color(0xFF1F262B),
        heroStart = Color(0xFF1F3C42),
        heroEnd = Color(0xFF14262B),
        heroOffStart = Color(0xFF1A1F23),
        heroOffEnd = Color(0xFF13171A),
        heroOnContent = Color(0xFFF0F4F5),
        heroPillBg = Color(0x520A0C0E),
        heroEmblemBg = Color(0x6E0A0C0E),
        tonalActive = Color(0xFF1A2F35),
        dockContainer = Color(0xE8151A1D),
        dockBorder = Color(0x14FFFFFF),
    )
}

object SereneTheme {
    val palette: SerenePalette
        @Composable get() = LocalSerenePalette.current
}

private fun buildSerenePalette(scheme: ColorScheme, dark: Boolean): SerenePalette {
    return if (dark) {
        val canvas = lerp(Color(0xFF0A0C0E), scheme.surface, 0.25f)
        val card = lerp(Color(0xFF121619), scheme.surfaceContainerLow, 0.45f)
        val well = lerp(Color(0xFF181D21), scheme.surfaceContainerHigh, 0.45f)
        val wellElevated = lerp(Color(0xFF1F262B), scheme.surfaceContainerHighest, 0.45f)
        val heroStart = lerp(scheme.primaryContainer, canvas, 0.18f)
        val heroEnd = lerp(scheme.primaryContainer, canvas, 0.56f)
        val tonalActive = lerp(scheme.primaryContainer, card, 0.45f)
        SerenePalette(
            isDark = true,
            canvas = canvas,
            card = card,
            well = well,
            wellElevated = wellElevated,
            heroStart = heroStart,
            heroEnd = heroEnd,
            heroOffStart = well,
            heroOffEnd = card,
            heroOnContent = Color(0xFFF0F4F5),
            heroPillBg = Color.Black.copy(alpha = 0.34f),
            heroEmblemBg = Color.Black.copy(alpha = 0.44f),
            tonalActive = tonalActive,
            dockContainer = lerp(card, well, 0.55f).copy(alpha = 0.94f),
            dockBorder = Color.White.copy(alpha = 0.08f),
        )
    } else {
        val canvas = scheme.surfaceContainer
        val card = scheme.surfaceContainerLowest
        val well = scheme.surfaceContainerLow
        val wellElevated = scheme.surfaceContainerHigh
        val heroStart = lerp(scheme.primaryContainer, Color.White, 0.08f)
        val heroEnd = lerp(scheme.primaryContainer, scheme.surfaceContainerLow, 0.28f)
        val tonalActive = scheme.primaryContainer.copy(alpha = 0.56f)
        SerenePalette(
            isDark = false,
            canvas = canvas,
            card = card,
            well = well,
            wellElevated = wellElevated,
            heroStart = heroStart,
            heroEnd = heroEnd,
            heroOffStart = wellElevated,
            heroOffEnd = well,
            heroOnContent = scheme.onPrimaryContainer,
            heroPillBg = Color.White.copy(alpha = 0.62f),
            heroEmblemBg = Color.White.copy(alpha = 0.78f),
            tonalActive = tonalActive,
            dockContainer = scheme.surfaceContainerLowest.copy(alpha = 0.95f),
            dockBorder = scheme.outlineVariant.copy(alpha = 0.28f),
        )
    }
}

// Same serene shapes and type scale as ZeroDolby, so the two apps look like one family
private val ExpressiveShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

private val ZeroTypography = Typography(
    displaySmall = TextStyle(
        fontWeight = FontWeight.SemiBold, fontSize = 34.sp, lineHeight = 40.sp, letterSpacing = (-0.8).sp
    ),
    headlineLarge = TextStyle(
        fontWeight = FontWeight.SemiBold, fontSize = 32.sp, lineHeight = 38.sp, letterSpacing = (-0.6).sp
    ),
    headlineMedium = TextStyle(
        fontWeight = FontWeight.SemiBold, fontSize = 28.sp, lineHeight = 34.sp, letterSpacing = (-0.4).sp
    ),
    headlineSmall = TextStyle(
        fontWeight = FontWeight.SemiBold, fontSize = 22.sp, lineHeight = 28.sp, letterSpacing = (-0.2).sp
    ),
    titleLarge = TextStyle(
        fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 26.sp, letterSpacing = (-0.15).sp
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp, letterSpacing = (-0.1).sp
    ),
    titleSmall = TextStyle(
        fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp, letterSpacing = 0.sp
    ),
    bodyLarge = TextStyle(fontSize = 15.sp, lineHeight = 22.sp, letterSpacing = 0.1.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, letterSpacing = 0.15.sp),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.2.sp),
    labelLarge = TextStyle(
        fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp, letterSpacing = 0.1.sp
    ),
    labelMedium = TextStyle(
        fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.2.sp
    ),
    labelSmall = TextStyle(
        fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 15.sp, letterSpacing = 0.2.sp
    )
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ZeroTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val context = LocalContext.current
    val colorScheme = if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    val serene = buildSerenePalette(colorScheme, darkTheme)

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            window.statusBarColor = Color.Transparent.toArgb()
            window.navigationBarColor = Color.Transparent.toArgb()
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    CompositionLocalProvider(LocalSerenePalette provides serene) {
        MaterialExpressiveTheme(
            colorScheme = colorScheme,
            motionScheme = MotionScheme.expressive(),
            shapes = ExpressiveShapes,
            typography = ZeroTypography,
        ) {
            // Without this, text and icons outside a Surface are black, also in the dark theme.
            CompositionLocalProvider(
                LocalContentColor provides MaterialTheme.colorScheme.onBackground,
                content = content,
            )
        }
    }
}
