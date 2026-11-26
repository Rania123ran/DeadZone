package com.deadzone.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Navy900 = Color(0xFF0B1220)
val Navy800 = Color(0xFF131E30)
val Navy700 = Color(0xFF1C2A40)
val NavyBorder = Color(0xFF2A3A51)

// Restrained outdoor expedition lime accent & steel palette
val ExpeditionLime = Color(0xFFD4F63D)
val ExpeditionLimeDark = Color(0xFF1F2B0C)
val ExpeditionLimeGlow = Color(0x33D4F63D)
val SteelBlueSurface = Color(0xFF111A29)
val SteelBlueElevated = Color(0xFF162337)
val SteelBlueBorder = Color(0xFF23364F)

val BluePrimary = Color(0xFF3B82F6)
val BlueAccent = Color(0xFF1D4ED8)
val EmeraldGreen = Color(0xFF10B981)
val EmeraldBg = Color(0xFF12382F)
val AmberWarning = Color(0xFFF59E0B)
val AmberBg = Color(0xFF3B2C16)
val RedError = Color(0xFFEF4444)
val RedBg = Color(0xFF46232A)

val SlateText = Color(0xFFAAB9CF)
val LightText = Color(0xFFF8FAFC)
val DarkText = Color(0xFF111827)

private val DarkColorScheme = darkColorScheme(
    primary = BluePrimary,
    onPrimary = Color.White,
    secondary = EmeraldGreen,
    onSecondary = Color.White,
    background = Navy900,
    onBackground = LightText,
    surface = Navy800,
    onSurface = LightText,
    surfaceVariant = Navy700,
    onSurfaceVariant = SlateText,
    outline = NavyBorder,
    error = RedError,
    onError = Color.White
)

private val LightColorScheme = lightColorScheme(
    primary = BlueAccent,
    onPrimary = Color.White,
    secondary = EmeraldGreen,
    onSecondary = Color.White,
    background = Color(0xFFF8FAFC),
    onBackground = DarkText,
    surface = Color.White,
    onSurface = DarkText,
    surfaceVariant = Color(0xFFEEF2F7),
    onSurfaceVariant = Color(0xFF526176),
    outline = Color(0xFFDCE4EE),
    error = RedError,
    onError = Color.White
)

@Composable
fun DeadZoneTheme(
    darkTheme: Boolean = true, // Default to Dark Theme per DeadZone palette
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        content = content
    )
}
