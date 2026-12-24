package com.lirecord.note.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.lirecord.note.domain.model.AppearanceMode
import com.lirecord.note.domain.model.AppearanceSettings
import com.lirecord.note.domain.model.AppearanceStyle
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
     * @param style 内置样式（节日主题）。默认 [AppearanceStyle.DEFAULT] 时结果与历史版本逐字段一致；
     *        节日样式只替换基础色板，之后仍按「RGB 自定义主色 → 自定义背景透明化」的顺序处理，
     *        所以自定义主色始终优先于样式主色。护眼模式保留暖纸底色，样式只影响形状/描边/装饰。
     */
    fun buildPalette(
        mode: AppearanceMode,
        customColor: Int?,
        systemDark: Boolean,
        hasMediaBackground: Boolean,
        style: AppearanceStyle = AppearanceStyle.DEFAULT,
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
        // 节日样式只换色板：护眼模式刻意保持暖纸底色（低刺激优先），仅形状与装饰生效
        val styled = if (style == AppearanceStyle.DEFAULT || eyeCare) {
            base
        } else {
            holidayPalette(style, dark)
        }
        val seeded = if (customColor == null) styled else applySeed(styled, customColor, dark, eyeCare)
        if (!hasMediaBackground) return seeded
        return seeded.copy(
            background = Color.Transparent,
            surface = seeded.surface.copy(alpha = 0.90f),
            soft = seeded.soft.copy(alpha = 0.80f),
            line = seeded.line.copy(alpha = 0.70f),
        )
    }

    /** 自定义背景上方的遮罩色：用当前模式的底色半透明压住画面，保证文字对比度。 */
    fun scrimColor(settings: AppearanceSettings, systemDark: Boolean): Color {
        val base = buildPalette(
            mode = settings.mode,
            customColor = settings.customColor,
            systemDark = systemDark,
            hasMediaBackground = false,
            style = settings.style,
        )
        return base.background.copy(alpha = if (base.isDark) 0.58f else 0.50f)
    }

    /** 节日样式色板：与当前明暗方向保持一致，主色前景由 [onColorFor] 保证对比度。 */
    private fun holidayPalette(style: AppearanceStyle, dark: Boolean): LiColors = when (style) {
        AppearanceStyle.DEFAULT -> if (dark) DarkLiColors else LightLiColors
        AppearanceStyle.WINTER_SOLSTICE -> if (dark) WinterSolsticeDark else WinterSolsticeLight
        AppearanceStyle.CHRISTMAS -> if (dark) ChristmasDark else ChristmasLight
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

    // ---- 节日样式色板：与 LiColors 字段一一对应，主色前景统一由 onColorFor 推出 ----

    /** 冬至浅色：米白底 + 暖金主色。 */
    private val WinterSolsticeLight = LiColors(
        isDark = false,
        background = Color(0xFFF6EFE4),
        surface = Color(0xFFFFFBF2),
        soft = Color(0xFFEFE4D2),
        line = Color(0xFFE4D3BC),
        textPrimary = Color(0xFF2E251C),
        textSecondary = Color(0xFF7A6A58),
        textFaint = Color(0xFFA3947F),
        primary = Color(0xFFB5763A),
        onPrimary = Color(onColorFor(0xFFB5763A.toInt())),
        primarySoft = Color(0xFFF4E4CD),
        success = Color(0xFF4F8F6A),
        successSoft = Color(0xFFE2EFE5),
        danger = Color(0xFFC25B57),
        dangerSoft = Color(0xFFF6E4E0),
        blue = Color(0xFF4E7FB5),
        blueSoft = Color(0xFFE3ECF2),
        amber = Color(0xFFB58A3C),
        amberSoft = Color(0xFFF4EAD2),
        green = Color(0xFF4F8F6A),
        greenSoft = Color(0xFFE2EFE5),
    )

    /** 冬至深色：暖墨底 + 提亮暖金主色。 */
    private val WinterSolsticeDark = LiColors(
        isDark = true,
        background = Color(0xFF17130F),
        surface = Color(0xFF211B15),
        soft = Color(0xFF2B231B),
        line = Color(0xFF3A3025),
        textPrimary = Color(0xFFF6EEE3),
        textSecondary = Color(0xFFBCAE9B),
        textFaint = Color(0xFF84796A),
        primary = Color(0xFFE0A45F),
        onPrimary = Color(onColorFor(0xFFE0A45F.toInt())),
        primarySoft = Color(0xFF3A2B1B),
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

    /** 圣诞浅色：雪白底 + 圣诞红主色 + 松绿辅助色。 */
    private val ChristmasLight = LiColors(
        isDark = false,
        background = Color(0xFFF4F7F4),
        surface = Color(0xFFFFFFFF),
        soft = Color(0xFFEEF2EE),
        line = Color(0xFFE1E8E1),
        textPrimary = Color(0xFF1E2620),
        textSecondary = Color(0xFF6C766E),
        textFaint = Color(0xFF9BA49C),
        primary = Color(0xFFC0453F),
        onPrimary = Color(onColorFor(0xFFC0453F.toInt())),
        primarySoft = Color(0xFFFBE7E4),
        success = Color(0xFF2E7D5B),
        successSoft = Color(0xFFE3F1EA),
        danger = Color(0xFFC0453F),
        dangerSoft = Color(0xFFFBE7E4),
        blue = Color(0xFF4F7DF3),
        blueSoft = Color(0xFFEBF1FF),
        amber = Color(0xFFD4A24C),
        amberSoft = Color(0xFFFFF4E2),
        green = Color(0xFF2E7D5B),
        greenSoft = Color(0xFFE3F1EA),
    )

    /** 圣诞深色：松绿墨底 + 提亮圣诞红主色。 */
    private val ChristmasDark = LiColors(
        isDark = true,
        background = Color(0xFF0F1512),
        surface = Color(0xFF17201A),
        soft = Color(0xFF1E2A22),
        line = Color(0xFF2A3A2F),
        textPrimary = Color(0xFFF2F6F2),
        textSecondary = Color(0xFFA9B8AD),
        textFaint = Color(0xFF75857A),
        primary = Color(0xFFE36B63),
        onPrimary = Color(onColorFor(0xFFE36B63.toInt())),
        primarySoft = Color(0xFF3A201E),
        success = Color(0xFF6FC59B),
        successSoft = Color(0xFF1B3327),
        danger = Color(0xFFF08A96),
        dangerSoft = Color(0xFF3B2229),
        blue = Color(0xFF82A6FF),
        blueSoft = Color(0xFF1E2B49),
        amber = Color(0xFFE8BE74),
        amberSoft = Color(0xFF3A2F20),
        green = Color(0xFF6FC59B),
        greenSoft = Color(0xFF1B3327),
    )
}
