package com.lirecord.note.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * 取自 UI 原型的色彩系统。Material 3 的 ColorScheme 只承载通用语义，
 * 分类强调色等业务色通过 [LiColors] 暴露。
 */
@Immutable
data class LiColors(
    val isDark: Boolean,
    val background: Color,
    val surface: Color,
    val soft: Color,
    val line: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textFaint: Color,
    val primary: Color,
    val onPrimary: Color,
    val primarySoft: Color,
    val success: Color,
    val successSoft: Color,
    val danger: Color,
    val dangerSoft: Color,
    val blue: Color,
    val blueSoft: Color,
    val amber: Color,
    val amberSoft: Color,
    val green: Color,
    val greenSoft: Color,
)

val LightLiColors = LiColors(
    isDark = false,
    background = Color(0xFFF6F7FB),
    surface = Color(0xFFFFFFFF),
    soft = Color(0xFFF0F2F8),
    line = Color(0xFFE9EBF3),
    textPrimary = Color(0xFF191C2D),
    textSecondary = Color(0xFF767C92),
    textFaint = Color(0xFFA2A7B8),
    primary = Color(0xFF6558E8),
    onPrimary = Color(0xFFFFFFFF),
    primarySoft = Color(0xFFEEEBFF),
    success = Color(0xFF2E9D76),
    successSoft = Color(0xFFE7F6F0),
    danger = Color(0xFFD95563),
    dangerSoft = Color(0xFFFCECEF),
    blue = Color(0xFF4F7DF3),
    blueSoft = Color(0xFFEBF1FF),
    amber = Color(0xFFD89035),
    amberSoft = Color(0xFFFFF4E2),
    green = Color(0xFF3D9B7A),
    greenSoft = Color(0xFFE7F5EF),
)

val DarkLiColors = LiColors(
    isDark = true,
    background = Color(0xFF11131C),
    surface = Color(0xFF1A1D29),
    soft = Color(0xFF222635),
    line = Color(0xFF2B2F40),
    textPrimary = Color(0xFFF4F5FB),
    textSecondary = Color(0xFFA1A7BA),
    textFaint = Color(0xFF6D7387),
    primary = Color(0xFF9287FF),
    onPrimary = Color(0xFF141226),
    primarySoft = Color(0xFF2A264A),
    success = Color(0xFF65C7A4),
    successSoft = Color(0xFF19352D),
    danger = Color(0xFFF08A96),
    dangerSoft = Color(0xFF3B2229),
    blue = Color(0xFF82A6FF),
    blueSoft = Color(0xFF1E2B49),
    amber = Color(0xFFF0BC72),
    amberSoft = Color(0xFF3A2F20),
    green = Color(0xFF6BC5A4),
    greenSoft = Color(0xFF19352D),
)

/**
 * 护眼模式：暖纸色底、墨绿强调，压低蓝光刺激，长时间阅读不刺眼。
 * 结构与 [LightLiColors] 对齐，业务页无需区分模式。
 */
val EyeCareLiColors = LiColors(
    isDark = false,
    background = Color(0xFFF3EFE0),
    surface = Color(0xFFFBF8EC),
    soft = Color(0xFFEAE6D4),
    line = Color(0xFFDCD7C3),
    textPrimary = Color(0xFF33372C),
    textSecondary = Color(0xFF6B7060),
    textFaint = Color(0xFF989C8B),
    primary = Color(0xFF4F7F52),
    onPrimary = Color(0xFFFFFFFF),
    primarySoft = Color(0xFFE1EBDD),
    success = Color(0xFF3F8F6C),
    successSoft = Color(0xFFE0EFE7),
    danger = Color(0xFFC25B57),
    dangerSoft = Color(0xFFF6E4E0),
    blue = Color(0xFF4E7FB5),
    blueSoft = Color(0xFFE3ECF2),
    amber = Color(0xFFB58A3C),
    amberSoft = Color(0xFFF4EAD2),
    green = Color(0xFF4F8F6A),
    greenSoft = Color(0xFFE2EFE5),
)

val LocalLiColors = staticCompositionLocalOf { LightLiColors }

/** 分类与专辑按 ID 轮换 4 种强调色，与原型一致。 */
enum class AccentTone { Violet, Blue, Green, Amber }

fun toneOf(id: Long): AccentTone {
    val index = ((id - 1).mod(4L)).toInt()
    return AccentTone.entries[index]
}

@Composable
fun toneMain(tone: AccentTone): Color {
    val colors = LocalLiColors.current
    return when (tone) {
        AccentTone.Violet -> colors.primary
        AccentTone.Blue -> colors.blue
        AccentTone.Green -> colors.green
        AccentTone.Amber -> colors.amber
    }
}

@Composable
fun toneSoft(tone: AccentTone): Color {
    val colors = LocalLiColors.current
    return when (tone) {
        AccentTone.Violet -> colors.primarySoft
        AccentTone.Blue -> colors.blueSoft
        AccentTone.Green -> colors.greenSoft
        AccentTone.Amber -> colors.amberSoft
    }
}
