// Phone colour scheme and typography: white canvas, Kite orange accent.
// Part of Kitewatch. See ARCHITECTURE.md for how the pieces fit together.
package com.mukheshv.kitewatch.mobile

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight

val KiteOrange = Color(0xFFF4511E)
val Ink = Color(0xFF1F2328)
val Muted = Color(0xFF6B7280)
val Hairline = Color(0xFFECEEF1)
val Gain = Color(0xFF16A34A)

// Always light: white canvas, orange accent. Surface containers are pinned to neutral greys
// so Material's default purple tint never leaks into cards and dialogs.
private val Scheme = lightColorScheme(
    primary = KiteOrange,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFEDE6),
    onPrimaryContainer = Color(0xFF8A2A0A),
    secondary = KiteOrange,
    background = Color.White,
    onBackground = Ink,
    surface = Color.White,
    onSurface = Ink,
    surfaceVariant = Color(0xFFF6F7F9),
    onSurfaceVariant = Muted,
    surfaceTint = Color.White,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFAFAFB),
    surfaceContainer = Color(0xFFF6F7F9),
    surfaceContainerHigh = Color.White,
    surfaceContainerHighest = Color(0xFFF1F2F4),
    outline = Color(0xFFD9DCE1),
    outlineVariant = Hairline,
    error = Color(0xFFD93025),
)

private val Type = Typography().run {
    copy(
        headlineSmall = headlineSmall.copy(fontWeight = FontWeight.Bold),
        titleLarge = titleLarge.copy(fontWeight = FontWeight.SemiBold),
        titleMedium = titleMedium.copy(fontWeight = FontWeight.SemiBold),
        labelLarge = labelLarge.copy(fontWeight = FontWeight.SemiBold),
    )
}

@Composable
fun KiteTheme(content: @Composable () -> Unit) = MaterialTheme(colorScheme = Scheme, typography = Type, content = content)
