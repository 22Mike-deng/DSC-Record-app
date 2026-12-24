package com.lirecord.note.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.lirecord.note.domain.model.AppearanceMode
import com.lirecord.note.domain.model.AppearanceSettings
import com.lirecord.note.domain.model.AppearanceStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * 内置节日样式的纯 JVM 测试：形状令牌表、存储值回落、节日配色，以及护眼模式与 RGB 自定义色的优先级。
 *
 * 全部不依赖 Android 运行时（不碰 Uri / Room / Compose 渲染）。
 */
class LiStyleTest {

    // ---- 1. 形状令牌 ----

    @Test
    fun `默认样式沿用历史圆角 边框与紫渐变`() {
        val style = LiStyles.of(AppearanceStyle.DEFAULT)
        assertEquals(AppearanceStyle.DEFAULT, style.style)
        assertEquals(16, style.cardRadius)
        assertEquals(1f, style.cardBorderWidth, 0.001f)
        assertNull(style.cardBorderColor)
        assertEquals(16, style.primaryButtonRadius)
        assertEquals(16, style.secondaryButtonRadius)
        assertEquals(0f, style.buttonBorderWidth, 0.001f)
        assertNull(style.buttonBorderColor)
        assertEquals(listOf(Color(0xFF7B6BFF), Color(0xFF5B4DE0)), style.heroGradient)
    }

    @Test
    fun `冬至样式给出更圆的卡片 暖金描边与收紧的按钮圆角`() {
        val winter = LiStyles.of(AppearanceStyle.WINTER_SOLSTICE)
        val default = LiStyles.of(AppearanceStyle.DEFAULT)

        assertEquals(AppearanceStyle.WINTER_SOLSTICE, winter.style)
        assertEquals(18, winter.cardRadius)
        assertEquals(1.5f, winter.cardBorderWidth, 0.001f)
        assertEquals(Color(0xFFD9A25F), winter.cardBorderColor)
        assertEquals(14, winter.primaryButtonRadius)
        assertEquals(14, winter.secondaryButtonRadius)
        assertEquals(1f, winter.buttonBorderWidth, 0.001f)
        assertEquals(Color(0xFFD9A25F), winter.buttonBorderColor)
        assertEquals(listOf(Color(0xFFD99A5B), Color(0xFF8A5A33)), winter.heroGradient)

        // 与默认样式逐项可区分
        assertNotEquals(default.cardRadius, winter.cardRadius)
        assertNotEquals(default.cardBorderColor, winter.cardBorderColor)
        assertNotEquals(default.primaryButtonRadius, winter.primaryButtonRadius)
        assertNotEquals(default.buttonBorderWidth, winter.buttonBorderWidth)
        assertNotEquals(default.heroGradient, winter.heroGradient)
    }

    @Test
    fun `圣诞样式给出胶囊按钮 金色描边与红绿渐变`() {
        val christmas = LiStyles.of(AppearanceStyle.CHRISTMAS)
        val default = LiStyles.of(AppearanceStyle.DEFAULT)

        assertEquals(AppearanceStyle.CHRISTMAS, christmas.style)
        assertEquals(14, christmas.cardRadius)
        assertEquals(1.5f, christmas.cardBorderWidth, 0.001f)
        assertEquals(Color(0xFFD4A24C), christmas.cardBorderColor)
        assertEquals(25, christmas.primaryButtonRadius)
        assertEquals(25, christmas.secondaryButtonRadius)
        assertEquals(1.5f, christmas.buttonBorderWidth, 0.001f)
        assertEquals(Color(0xFFF0C36A), christmas.buttonBorderColor)
        assertEquals(listOf(Color(0xFFC0453F), Color(0xFF1F5E44)), christmas.heroGradient)

        assertNotEquals(default.cardRadius, christmas.cardRadius)
        assertNotEquals(default.cardBorderColor, christmas.cardBorderColor)
        assertNotEquals(default.primaryButtonRadius, christmas.primaryButtonRadius)
        assertNotEquals(default.buttonBorderWidth, christmas.buttonBorderWidth)
        assertNotEquals(default.heroGradient, christmas.heroGradient)
    }

    @Test
    fun `三种样式的令牌互不相同`() {
        val all = AppearanceStyle.entries.map { LiStyles.of(it) }
        assertEquals(AppearanceStyle.entries.size, all.map { it.cardRadius to it.primaryButtonRadius }.toSet().size)
        assertEquals(AppearanceStyle.entries.size, all.map { it.heroGradient }.toSet().size)
    }

    // ---- 2. 存储值还原 ----

    @Test
    fun `样式从存储值还原 未知或空值回落默认`() {
        assertEquals(AppearanceStyle.DEFAULT, AppearanceStyle.fromStored("DEFAULT"))
        assertEquals(AppearanceStyle.WINTER_SOLSTICE, AppearanceStyle.fromStored("WINTER_SOLSTICE"))
        assertEquals(AppearanceStyle.CHRISTMAS, AppearanceStyle.fromStored("CHRISTMAS"))
        assertEquals(AppearanceStyle.DEFAULT, AppearanceStyle.fromStored(null))
        assertEquals(AppearanceStyle.DEFAULT, AppearanceStyle.fromStored(""))
        assertEquals(AppearanceStyle.DEFAULT, AppearanceStyle.fromStored("HALLOWEEN"))
        assertEquals(AppearanceStyle.DEFAULT, AppearanceStyle.fromStored("christmas"))
    }

    // ---- 3. 设置模型 ----

    @Test
    fun `外观设置默认样式为默认 归一化不改样式`() {
        assertEquals(AppearanceStyle.DEFAULT, AppearanceSettings().style)
        val custom = AppearanceSettings(
            mode = AppearanceMode.DARK,
            style = AppearanceStyle.CHRISTMAS,
            backgroundOpacity = 999,
            backgroundBlur = -10,
        ).normalized()
        assertEquals(AppearanceStyle.CHRISTMAS, custom.style)
        assertEquals(AppearanceMode.DARK, custom.mode)
        assertEquals(100, custom.backgroundOpacity)
        assertEquals(0, custom.backgroundBlur)
    }

    // ---- 4. 节日配色 ----

    @Test
    fun `省略样式参数时配色与历史版本完全一致`() {
        assertEquals(
            LightLiColors,
            AppearanceColors.buildPalette(AppearanceMode.LIGHT, null, systemDark = true, hasMediaBackground = false),
        )
        assertEquals(
            DarkLiColors,
            AppearanceColors.buildPalette(AppearanceMode.DARK, null, systemDark = false, hasMediaBackground = false),
        )
        assertEquals(
            EyeCareLiColors,
            AppearanceColors.buildPalette(AppearanceMode.EYE_CARE, null, systemDark = true, hasMediaBackground = false),
        )
        assertEquals(
            DarkLiColors,
            AppearanceColors.buildPalette(AppearanceMode.SYSTEM, null, systemDark = true, hasMediaBackground = false),
        )
        assertEquals(
            LightLiColors,
            AppearanceColors.buildPalette(AppearanceMode.SYSTEM, null, systemDark = false, hasMediaBackground = false),
        )
        // 显式传 DEFAULT 与省略等价
        assertEquals(
            LightLiColors,
            AppearanceColors.buildPalette(
                AppearanceMode.LIGHT,
                null,
                systemDark = false,
                hasMediaBackground = false,
                style = AppearanceStyle.DEFAULT,
            ),
        )
    }

    @Test
    fun `冬至样式替换浅色与深色基础色板且主色可读`() {
        val light = AppearanceColors.buildPalette(
            AppearanceMode.LIGHT,
            null,
            systemDark = false,
            hasMediaBackground = false,
            style = AppearanceStyle.WINTER_SOLSTICE,
        )
        val dark = AppearanceColors.buildPalette(
            AppearanceMode.SYSTEM,
            null,
            systemDark = true,
            hasMediaBackground = false,
            style = AppearanceStyle.WINTER_SOLSTICE,
        )

        assertNotEquals(LightLiColors.background, light.background)
        assertNotEquals(LightLiColors.primary, light.primary)
        assertEquals(Color(0xFFF6EFE4), light.background)
        assertEquals(Color(0xFFB5763A), light.primary)
        assertEquals(false, light.isDark)
        assertReadable(light)

        assertNotEquals(DarkLiColors.background, dark.background)
        assertNotEquals(DarkLiColors.primary, dark.primary)
        assertEquals(Color(0xFF17130F), dark.background)
        assertEquals(Color(0xFFE0A45F), dark.primary)
        assertTrue("SYSTEM 深色下节日样式仍需是深色色板", dark.isDark)
        assertReadable(dark)
    }

    @Test
    fun `圣诞样式替换浅色与深色基础色板且主色可读`() {
        val light = AppearanceColors.buildPalette(
            AppearanceMode.SYSTEM,
            null,
            systemDark = false,
            hasMediaBackground = false,
            style = AppearanceStyle.CHRISTMAS,
        )
        val dark = AppearanceColors.buildPalette(
            AppearanceMode.DARK,
            null,
            systemDark = false,
            hasMediaBackground = false,
            style = AppearanceStyle.CHRISTMAS,
        )

        assertNotEquals(LightLiColors.background, light.background)
        assertNotEquals(LightLiColors.primary, light.primary)
        assertEquals(Color(0xFFF4F7F4), light.background)
        assertEquals(Color(0xFFC0453F), light.primary)
        assertEquals(false, light.isDark)
        assertReadable(light)

        assertNotEquals(DarkLiColors.background, dark.background)
        assertNotEquals(DarkLiColors.primary, dark.primary)
        assertEquals(Color(0xFF0F1512), dark.background)
        assertEquals(Color(0xFFE36B63), dark.primary)
        assertTrue(dark.isDark)
        assertReadable(dark)
    }

    @Test
    fun `护眼模式叠加节日样式仍保留暖纸底色`() {
        AppearanceStyle.entries.forEach { style ->
            val eye = AppearanceColors.buildPalette(
                AppearanceMode.EYE_CARE,
                null,
                systemDark = true,
                hasMediaBackground = false,
                style = style,
            )
            assertEquals("护眼模式底色不随样式变化", EyeCareLiColors.background, eye.background)
            assertEquals(EyeCareLiColors.primary, eye.primary)
            assertEquals(false, eye.isDark)
        }
    }

    @Test
    fun `RGB 自定义主色优先于节日样式主色`() {
        val seed = AppearanceColors.rgbToArgb(0x30, 0x6A, 0xC8)
        AppearanceStyle.entries.forEach { style ->
            val palette = AppearanceColors.buildPalette(
                AppearanceMode.LIGHT,
                seed,
                systemDark = false,
                hasMediaBackground = false,
                style = style,
            )
            assertEquals("自定义主色应压过样式主色", seed, palette.primary.toArgb())
            assertNotEquals(LightLiColors.primary, palette.primary)
            assertReadable(palette)
        }
    }

    @Test
    fun `节日配色叠加自定义背景后底色透明且主色不变`() {
        val solid = AppearanceColors.buildPalette(
            AppearanceMode.LIGHT,
            null,
            systemDark = false,
            hasMediaBackground = false,
            style = AppearanceStyle.CHRISTMAS,
        )
        val withMedia = AppearanceColors.buildPalette(
            AppearanceMode.LIGHT,
            null,
            systemDark = false,
            hasMediaBackground = true,
            style = AppearanceStyle.CHRISTMAS,
        )
        assertEquals(Color.Transparent, withMedia.background)
        assertEquals(solid.primary, withMedia.primary)
        assertEquals(solid.textPrimary, withMedia.textPrimary)
        assertTrue(withMedia.surface.alpha in 0.5f..0.99f)
    }

    @Test
    fun `自定义背景遮罩带节日样式时用节日底色`() {
        val settings = AppearanceSettings(style = AppearanceStyle.WINTER_SOLSTICE)
        val scrim = AppearanceColors.scrimColor(settings, systemDark = false)
        assertEquals(Color(0xFFF6EFE4).toArgb(), scrim.copy(alpha = 1f).toArgb())
        assertTrue(scrim.alpha in 0.3f..0.8f)

        val darkSettings = AppearanceSettings(mode = AppearanceMode.DARK, style = AppearanceStyle.CHRISTMAS)
        val darkScrim = AppearanceColors.scrimColor(darkSettings, systemDark = false)
        assertEquals(Color(0xFF0F1512).toArgb(), darkScrim.copy(alpha = 1f).toArgb())
    }

    /** 主色与前景色亮度差足够大，保证按钮上的文字可读。 */
    private fun assertReadable(palette: LiColors) {
        val primaryLum = AppearanceColors.luminance(palette.primary.toArgb())
        val onPrimaryLum = AppearanceColors.luminance(palette.onPrimary.toArgb())
        assertTrue(
            "主色与前景色亮度差应大于 0.25（primary=$primaryLum onPrimary=$onPrimaryLum）",
            abs(primaryLum - onPrimaryLum) > 0.25f,
        )
        assertEquals(AppearanceColors.onColorFor(palette.primary.toArgb()), palette.onPrimary.toArgb())
    }
}
