package com.lirecord.note.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider

@Composable
fun LiRecordTheme(
    colors: LiColors = if (isSystemInDarkTheme()) DarkLiColors else LightLiColors,
    style: LiStyle = LocalLiStyle.current,
    content: @Composable () -> Unit,
) {
    val scheme = if (colors.isDark) {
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

    // 配色与形状一起下发：页面里用 LocalLiColors 取色、用 LocalLiStyle 取圆角/描边
    CompositionLocalProvider(
        LocalLiColors provides colors,
        LocalLiStyle provides style,
    ) {
        MaterialTheme(
            colorScheme = scheme,
            typography = LiTypography,
            shapes = LiShapes,
            content = content,
        )
    }
}
