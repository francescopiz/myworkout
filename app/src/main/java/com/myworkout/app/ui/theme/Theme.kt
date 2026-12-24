package com.myworkout.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val OledDarkColorScheme = darkColorScheme(
    primary = Emerald,
    onPrimary = OnEmerald,
    primaryContainer = EmeraldDim,
    onPrimaryContainer = Emerald,
    secondary = OledTextSecondary,
    onSecondary = OledBlack,
    secondaryContainer = OledSurfaceVariant,
    onSecondaryContainer = OledTextPrimary,
    background = OledBlack,
    onBackground = OledTextPrimary,
    surface = OledSurface,
    onSurface = OledTextPrimary,
    surfaceVariant = OledSurfaceVariant,
    onSurfaceVariant = OledTextSecondary,
    surfaceContainerLowest = OledBlack,
    surfaceContainerLow = OledSurface,
    surfaceContainer = OledSurfaceVariant,
    surfaceContainerHigh = OledSurfaceHighest,
    surfaceContainerHighest = OledSurfaceHighest,
    outline = OledOutline,
    outlineVariant = OledOutlineVariant,
    error = CoralError,
    onError = Color(0xFF2A0000),
    errorContainer = CoralErrorBg,
    onErrorContainer = CoralError,
)

@Composable
fun MyWorkoutTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = OledDarkColorScheme,
        typography = MyWorkoutTypography,
        content = content,
    )
}
