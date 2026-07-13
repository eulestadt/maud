package com.maud.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private val Ink = Color(0xFF1A1714)
private val Cream = Color(0xFFF3EDE3)
private val Olive = Color(0xFF3F5B45)
private val Clay = Color(0xFFB85C38)
private val Mist = Color(0xFFE7DFD2)

private val LightColors = lightColorScheme(
    primary = Olive,
    onPrimary = Cream,
    secondary = Clay,
    onSecondary = Cream,
    background = Cream,
    onBackground = Ink,
    surface = Mist,
    onSurface = Ink,
)

private val DarkColors = darkColorScheme(
    primary = Olive,
    onPrimary = Cream,
    secondary = Clay,
    onSecondary = Cream,
    background = Ink,
    onBackground = Cream,
    surface = Color(0xFF2A2622),
    onSurface = Cream,
)

private val MaudTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Bold,
        fontSize = 40.sp,
        lineHeight = 44.sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 28.sp,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
    ),
)

@Composable
fun MaudTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        typography = MaudTypography,
        content = content,
    )
}
