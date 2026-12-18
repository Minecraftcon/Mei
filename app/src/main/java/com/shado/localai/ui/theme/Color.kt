package com.shado.localai.ui.theme

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

/**
 * Four global reactive color tokens imported across the app.
 * Updating any token triggers recomposition wherever it is read.
 */
object AppColors {
    var bg by mutableStateOf(Color(0xFF000000))
    var surface by mutableStateOf(Color(0xFF141518))
    var text by mutableStateOf(Color(0xFFF5F5F7))
    var accent by mutableStateOf(Color(0xFFA8C7FA))
}

val ObsidianBackground = Color(0xFF0B0E14)
val SlateSurface = Color(0xFF121620)
val SlateSurfaceVariant = Color(0xFF1C2230)
val SlateSurfaceHigh = Color(0xFF252D3F)

val AccentPrimary = Color(0xFF7C9BFF)
val OnAccentPrimary = Color(0xFF0A1B4D)
val AccentPrimaryContainer = Color(0xFF1E3266)
val OnAccentPrimaryContainer = Color(0xFFD9E2FF)

val AccentSecondary = Color(0xFF4DD0E1)
val OnAccentSecondary = Color(0xFF00363D)
val AccentSecondaryContainer = Color(0xFF004F58)
val OnAccentSecondaryContainer = Color(0xFF97F0FF)

val TextPrimary = Color(0xFFE6E9F0)
val TextSecondary = Color(0xFF9AA3B5)
val OutlineSubtle = Color(0xFF2C3447)
val ErrorRed = Color(0xFFFF6B6B)
