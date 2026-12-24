package com.lirecord.note.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.lirecord.note.domain.model.AppearanceMode
import kotlin.math.roundToInt

/**
 * 外观配色计算：模式基色 + RGB 自定义强调色 + 自定义背景半透明化。
 *
 * 全部用纯整数 ARGB 运算（不依赖 Android 资源），便于在 JVM 单测里验证对比度与派生规则。
 */
object AppearanceColors {

    /** RGB 选择器的默认起始颜色（与浅色主题主色一致）。 */
    const val DEFAULT_RGB = 0x6558E8

    fun rgbToArgb(r: Int, g: Int, b: Int): Int =
        (0xFF shl 24) or (clamp(r) shl 16) or (clamp(g) shl 8) or clamp(b)

    fun argbToHex(argb: Int): String = "#%06X".format(argb and 0xFFFFFF)

    fun redOf(argb: Int): Int = (argb shr 16) and 0xFF
    fun greenOf(argb: Int): Int = (argb shr 8) and 0xFF
    fun blueOf(argb: Int): Int = argb and 0xFF

    /** 相对亮度（0 黑 ~ 1 白），用于挑前景色。 */
    fun luminance(argb: Int): Float {
        val r = redOf(argb)
        val g = greenOf(argb)
        val b = blueOf(argb)
        return (0.299f * r + 0.587f * g + 0.114f * b) / 255f
    }

    /** 混色：返回 base 与 tint 的线性混合，[tintWeight] 为 tint 占比（0..1）。 */
    fun blend(base: Int, tint: Int, tintWeight: Float): Int {
        val w = tintWeight.coerceIn(0f, 1f)
        val r = (redOf(base) * (1 - w) + redOf(tint) * w).roundToInt().coerceIn(0, 255)
        val g = (greenOf(base) * (1 - w) + greenOf(tint) * w).roundToInt().coerceIn(0, 255)
        val b = (blueOf(base) * (1 - w) + blueOf(tint) * w).roundToInt().coerceIn(0, 255)
        return rgbToArgb(r, g, b)
    }

    /** 放在某个主色上的前景色：亮底用深字，暗底用白字。 */
    fun onColorFor(argb: Int): Int =
        if (luminance(argb) > 0.62f) 0xFF1F2328.toInt() else 0xFFFFFFFF.toInt()

    /**
     * 生成最终配色。
     *
     * @param hasMediaBackground 有自定义图片/视频背景时，背景透明露出媒体层，
     *        卡片/输入底等 surface/soft 降低不透明度形成「毛玻璃」；根布局另叠一层半透明遮罩保证可读。
     */
    fun buildPalette(
        mode: AppearanceMode,
        customColor: Int?,
        systemDark: Boolean,
        hasMediaBackground: Boolean,
    ): LiColors {
        val dark: Boolean
        val eyeCare: Boolean
        val base: LiColors
        when (mode) {
            AppearanceMode.SYSTEM -> {
                dark = systemDark
                eyeCare = false
                base = if (dark) DarkLiColors else LightLiColors
            }
            AppearanceMode.LIGHT -> {
                dark = false
                eyeCare = false
                base = LightLiColors
            }
            AppearanceMode.DARK -> {
                dark = true
                eyeCare = false
                base = DarkLiColors
            }
            AppearanceMode.EYE_CARE -> {
                dark = false
                eyeCare = true
                base = EyeCareLiColors
            }
        }
        val seeded = if (customColor == null) base else applySeed(base, customColor, dark, eyeCare)
        if (!hasMediaBackground) return seeded
        return seeded.copy(
            background = Color.Transparent,
            surface = seeded.surface.copy(alpha = 0.90f),
            soft = seeded.soft.copy(alpha = 0.80f),
            line = seeded.line.copy(alpha = 0.70f),
        )
    }

    /** 自定义背景上方的遮罩色：用当前模式的底色半透明压住画面，保证文字对比度。 */
    fun scrimColor(settings: com.lirecord.note.domain.model.AppearanceSettings, systemDark: Boolean): Color {
        val base = buildPalette(settings.mode, settings.customColor, systemDark, hasMediaBackground = false)
        return base.background.copy(alpha = if (base.isDark) 0.58f else 0.50f)
    }

    private fun applySeed(base: LiColors, seed: Int, dark: Boolean, eyeCare: Boolean): LiColors {
        val argb = (0xFF shl 24) or (seed and 0xFFFFFF)
        return when {
            // 护眼：纸面底色保持不动，只换强调色，避免破坏低刺激的暖纸色底
            eyeCare -> {
                val primary = if (luminance(argb) > 0.62f) blend(argb, 0xFF000000.toInt(), 0.32f) else argb
                base.copy(
                    primary = Color(primary),
                    onPrimary = Color(onColorFor(primary)),
                    primarySoft = Color(blend(0xFFFFFFFF.toInt(), argb, 0.14f)),
                )
            }
            dark -> {
                // 深色模式里过暗的种子要提亮，否则按钮/图标在黑底上看不清
                val primary = if (luminance(argb) < 0.45f) blend(argb, 0xFFFFFFFF.toInt(), 0.35f) else argb
                val background = blend(base.background.toArgb(), argb, 0.12f)
                val surface = blend(base.surface.toArgb(), argb, 0.12f)
                val soft = blend(base.soft.toArgb(), argb, 0.16f)
                val line = blend(base.line.toArgb(), argb, 0.20f)
                base.copy(
                    background = Color(background),
                    surface = Color(surface),
                    soft = Color(soft),
                    line = Color(line),
                    primary = Color(primary),
                    onPrimary = Color(onColorFor(primary)),
                    primarySoft = Color(blend(background, argb, 0.28f)),
                )
            }
            else -> {
                // 浅色系：过亮的种子压暗一点，保证白字/浅底上有足够对比
                val primary = if (luminance(argb) > 0.72f) blend(argb, 0xFF000000.toInt(), 0.32f) else argb
                base.copy(
                    background = Color(blend(base.background.toArgb(), argb, 0.06f)),
                    surface = Color(blend(base.surface.toArgb(), argb, 0.03f)),
                    soft = Color(blend(base.soft.toArgb(), argb, 0.09f)),
                    line = Color(blend(base.line.toArgb(), argb, 0.12f)),
                    primary = Color(primary),
                    onPrimary = Color(onColorFor(primary)),
                    primarySoft = Color(blend(0xFFFFFFFF.toInt(), argb, 0.16f)),
                )
            }
        }
    }

    private fun clamp(v: Int): Int = v.coerceIn(0, 255)
}
