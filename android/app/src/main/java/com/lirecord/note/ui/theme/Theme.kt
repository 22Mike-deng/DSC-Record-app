package com.lirecord.note.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider

@Composable
fun LiRecordTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colors = if (darkTheme) DarkLiColors else LightLiColors

    val scheme = if (darkTheme) {
        darkColorScheme(
            primary = colors.primary,
            onPrimary = colors.onPrimary,
            primaryContainer = colors.primarySoft,
            onPrimaryContainer = colors.primary,
            background = colors.background,
            onBackground = colors.textPrimary,
            surface = colors.surface,
            onSurface = colors.textPrimary,
            surfaceVariant = colors.soft,
            onSurfaceVariant = colors.textSecondary,
            outline = colors.line,
            outlineVariant = colors.line,
            error = colors.danger,
            onError = colors.onPrimary,
        )
    } else {
        lightColorScheme(
            primary = colors.primary,
            onPrimary = colors.onPrimary,
            primaryContainer = colors.primarySoft,
            onPrimaryContainer = colors.primary,
            background = colors.background,
            onBackground = colors.textPrimary,
            surface = colors.surface,
            onSurface = colors.textPrimary,
            surfaceVariant = colors.soft,
            onSurfaceVariant = colors.textSecondary,
            outline = colors.line,
            outlineVariant = colors.line,
            error = colors.danger,
            onError = colors.onPrimary,
        )
    }

    CompositionLocalProvider(LocalLiColors provides colors) {
        MaterialTheme(
            colorScheme = scheme,
            typography = LiTypography,
            shapes = LiShapes,
            content = content,
        )
    }
}
