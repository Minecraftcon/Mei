package com.shado.localai.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.ui.unit.isSpecified
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontFamily

private val DarkColorScheme = darkColorScheme(
    primary = AccentPrimary,
    onPrimary = OnAccentPrimary,
    primaryContainer = AccentPrimaryContainer,
    onPrimaryContainer = OnAccentPrimaryContainer,
    secondary = AccentSecondary,
    onSecondary = OnAccentSecondary,
    secondaryContainer = AccentSecondaryContainer,
    onSecondaryContainer = OnAccentSecondaryContainer,
    background = ObsidianBackground,
    onBackground = TextPrimary,
    surface = SlateSurface,
    onSurface = TextPrimary,
    surfaceVariant = SlateSurfaceVariant,
    onSurfaceVariant = TextSecondary,
    surfaceContainerHigh = SlateSurfaceHigh,
    outline = OutlineSubtle,
    error = ErrorRed,
)

private val XColorScheme = darkColorScheme(
    primary = androidx.compose.ui.graphics.Color(0xFFA8C7FA),
    onPrimary = androidx.compose.ui.graphics.Color(0xFF061326),
    primaryContainer = androidx.compose.ui.graphics.Color(0xFF152742),
    onPrimaryContainer = androidx.compose.ui.graphics.Color(0xFFD9E6FF),
    secondary = androidx.compose.ui.graphics.Color(0xFFF5F5F7),
    onSecondary = androidx.compose.ui.graphics.Color(0xFF000000),
    secondaryContainer = androidx.compose.ui.graphics.Color(0xFF1A1B1E),
    onSecondaryContainer = androidx.compose.ui.graphics.Color(0xFFF5F5F7),
    background = androidx.compose.ui.graphics.Color(0xFF000000),
    onBackground = androidx.compose.ui.graphics.Color(0xFFF5F5F7),
    surface = androidx.compose.ui.graphics.Color(0xFF0D0E10),
    onSurface = androidx.compose.ui.graphics.Color(0xFFF5F5F7),
    surfaceVariant = androidx.compose.ui.graphics.Color(0xFF16181C),
    onSurfaceVariant = androidx.compose.ui.graphics.Color(0xFFA8ACB3),
    surfaceContainerHigh = androidx.compose.ui.graphics.Color(0xFF1F2023),
    outline = androidx.compose.ui.graphics.Color(0xFF2F3136),
    error = ErrorRed,
)

private fun androidx.compose.ui.text.TextStyle.scaled(factor: Float): androidx.compose.ui.text.TextStyle =
    copy(
        fontSize = if (fontSize.isSpecified) fontSize * factor else fontSize,
        lineHeight = if (lineHeight.isSpecified) lineHeight * factor else lineHeight
    )

private val DefaultTypography = Typography()
private val GeminiTypography = Typography(
    displayLarge = DefaultTypography.displayLarge.scaled(1.1f),
    displayMedium = DefaultTypography.displayMedium.scaled(1.1f),
    displaySmall = DefaultTypography.displaySmall.scaled(1.1f),
    headlineLarge = DefaultTypography.headlineLarge.scaled(1.1f),
    headlineMedium = DefaultTypography.headlineMedium.scaled(1.1f),
    headlineSmall = DefaultTypography.headlineSmall.scaled(1.1f),
    titleLarge = DefaultTypography.titleLarge.scaled(1.1f),
    titleMedium = DefaultTypography.titleMedium.scaled(1.1f),
    titleSmall = DefaultTypography.titleSmall.scaled(1.1f),
    bodyLarge = DefaultTypography.bodyLarge.scaled(1.1f),
    bodyMedium = DefaultTypography.bodyMedium.scaled(1.1f),
    bodySmall = DefaultTypography.bodySmall.scaled(1.1f),
    labelLarge = DefaultTypography.labelLarge.scaled(1.1f),
    labelMedium = DefaultTypography.labelMedium.scaled(1.1f),
    labelSmall = DefaultTypography.labelSmall.scaled(1.1f)
)
private val MonoTypography = Typography(
    displayLarge = DefaultTypography.displayLarge.copy(fontFamily = FontFamily.Monospace),
    displayMedium = DefaultTypography.displayMedium.copy(fontFamily = FontFamily.Monospace),
    displaySmall = DefaultTypography.displaySmall.copy(fontFamily = FontFamily.Monospace),
    headlineLarge = DefaultTypography.headlineLarge.copy(fontFamily = FontFamily.Monospace),
    headlineMedium = DefaultTypography.headlineMedium.copy(fontFamily = FontFamily.Monospace),
    headlineSmall = DefaultTypography.headlineSmall.copy(fontFamily = FontFamily.Monospace),
    titleLarge = DefaultTypography.titleLarge.copy(fontFamily = FontFamily.Monospace),
    titleMedium = DefaultTypography.titleMedium.copy(fontFamily = FontFamily.Monospace),
    titleSmall = DefaultTypography.titleSmall.copy(fontFamily = FontFamily.Monospace),
    bodyLarge = DefaultTypography.bodyLarge.copy(fontFamily = FontFamily.Monospace),
    bodyMedium = DefaultTypography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
    bodySmall = DefaultTypography.bodySmall.copy(fontFamily = FontFamily.Monospace),
    labelLarge = DefaultTypography.labelLarge.copy(fontFamily = FontFamily.Monospace),
    labelMedium = DefaultTypography.labelMedium.copy(fontFamily = FontFamily.Monospace),
    labelSmall = DefaultTypography.labelSmall.copy(fontFamily = FontFamily.Monospace),
)

val LocalUseGeminiStyle = androidx.compose.runtime.staticCompositionLocalOf { false }

@Composable
fun appIcon(
    lucide: androidx.compose.ui.graphics.vector.ImageVector,
    material: androidx.compose.ui.graphics.vector.ImageVector
): androidx.compose.ui.graphics.vector.ImageVector =
    if (LocalUseGeminiStyle.current) material else lucide

@Composable
fun LocalAITheme(
    uiStyle: com.shado.localai.ui.UiStyle = com.shado.localai.ui.UiStyle.CLASSIC,
    content: @Composable () -> Unit
) {
    val useGeminiStyle = uiStyle == com.shado.localai.ui.UiStyle.GEMINI
    val colorScheme = if (uiStyle == com.shado.localai.ui.UiStyle.X) XColorScheme else DarkColorScheme
    val typography = when (uiStyle) {
        com.shado.localai.ui.UiStyle.DEFAULT -> DefaultTypography
        com.shado.localai.ui.UiStyle.GEMINI -> GeminiTypography
        com.shado.localai.ui.UiStyle.CLASSIC -> MonoTypography
        com.shado.localai.ui.UiStyle.X -> DefaultTypography
    }
    androidx.compose.runtime.CompositionLocalProvider(LocalUseGeminiStyle provides useGeminiStyle) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            content = content
        )
    }
}
