package com.lirecord.note.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.lirecord.note.domain.model.AppearanceMode
import com.lirecord.note.domain.model.AppearanceSettings
import com.lirecord.note.domain.model.BackgroundKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppearanceColorsTest {

    @Test
    fun `rgb 转 argb 会夹紧越界值并带全不透明 alpha`() {
        assertEquals(0xFF000000.toInt(), AppearanceColors.rgbToArgb(-5, 0, 0))
        assertEquals(0xFFFFFFFF.toInt(), AppearanceColors.rgbToArgb(300, 300, 300))
        assertEquals(0xFF123456.toInt(), AppearanceColors.rgbToArgb(0x12, 0x34, 0x56))
    }

    @Test
    fun `argb 转十六进制只保留 rgb`() {
        assertEquals("#6558E8", AppearanceColors.argbToHex(0xFF6558E8.toInt()))
        assertEquals("#000000", AppearanceColors.argbToHex(AppearanceColors.rgbToArgb(0, 0, 0)))
    }

    @Test
    fun `亮度与前景色随底色明暗切换`() {
        assertEquals(0f, AppearanceColors.luminance(0xFF000000.toInt()), 0.001f)
        assertEquals(1f, AppearanceColors.luminance(0xFFFFFFFF.toInt()), 0.001f)
        assertEquals(0xFF1F2328.toInt(), AppearanceColors.onColorFor(0xFFFFFFFF.toInt()))
        assertEquals(0xFFFFFFFF.toInt(), AppearanceColors.onColorFor(0xFF000000.toInt()))
    }

    @Test
    fun `混色按权重线性插值`() {
        val mid = AppearanceColors.blend(0xFF000000.toInt(), 0xFFFFFFFF.toInt(), 0.5f)
        assertEquals(128, AppearanceColors.redOf(mid))
        assertEquals(128, AppearanceColors.greenOf(mid))
        assertEquals(128, AppearanceColors.blueOf(mid))
        assertEquals(0xFF000000.toInt(), AppearanceColors.blend(0xFF000000.toInt(), 0xFFFFFFFF.toInt(), 0f))
        assertEquals(0xFFFFFFFF.toInt(), AppearanceColors.blend(0xFF000000.toInt(), 0xFFFFFFFF.toInt(), 1f))
    }

    @Test
    fun `默认主题色与浅色主题主色一致`() {
        assertEquals(0xFF6558E8.toInt(), AppearanceColors.rgbToArgb(0x65, 0x58, 0xE8))
        assertEquals(
            AppearanceColors.rgbToArgb(0x65, 0x58, 0xE8),
            LightLiColors.primary.toArgb(),
        )
    }

    @Test
    fun `外观设置背景参数默认值正确且越界会被夹紧`() {
        val defaults = AppearanceSettings()
        assertEquals(100, defaults.backgroundOpacity)
        assertEquals(0, defaults.backgroundBlur)
        val normalized = defaults.copy(backgroundOpacity = 200, backgroundBlur = 99).normalized()
        assertEquals(100, normalized.backgroundOpacity)
        assertEquals(24, normalized.backgroundBlur)
        val low = defaults.copy(backgroundOpacity = -5, backgroundBlur = -3).normalized()
        assertEquals(0, low.backgroundOpacity)
        assertEquals(0, low.backgroundBlur)
    }

    @Test
    fun `四种模式产生各自可区分的配色`() {
        val light = AppearanceColors.buildPalette(AppearanceMode.LIGHT, null, systemDark = true, hasMediaBackground = false)
        val dark = AppearanceColors.buildPalette(AppearanceMode.DARK, null, systemDark = false, hasMediaBackground = false)
        val eye = AppearanceColors.buildPalette(AppearanceMode.EYE_CARE, null, systemDark = true, hasMediaBackground = false)
        val systemWhenDark = AppearanceColors.buildPalette(AppearanceMode.SYSTEM, null, systemDark = true, hasMediaBackground = false)
        val systemWhenLight = AppearanceColors.buildPalette(AppearanceMode.SYSTEM, null, systemDark = false, hasMediaBackground = false)

        assertFalse(light.isDark)
        assertTrue(dark.isDark)
        assertFalse(eye.isDark)
        assertEquals(DarkLiColors, systemWhenDark)
        assertEquals(LightLiColors, systemWhenLight)
        // 显式模式不受系统深浅影响
        assertEquals(LightLiColors, light)
        assertEquals(DarkLiColors, dark)
        assertEquals(EyeCareLiColors.background, eye.background)
        assertNotEquals(light.background, eye.background)
    }

    @Test
    fun `浅色模式自定义 RGB 改变主色与背景且前景色保证对比`() {
        val seed = AppearanceColors.rgbToArgb(0xE0, 0x5A, 0x5A)
        val palette = AppearanceColors.buildPalette(AppearanceMode.LIGHT, seed, systemDark = false, hasMediaBackground = false)

        assertNotEquals(LightLiColors.primary, palette.primary)
        assertNotEquals(LightLiColors.background, palette.background)
        val onPrimaryLum = AppearanceColors.luminance(palette.onPrimary.toArgb())
        val primaryLum = AppearanceColors.luminance(palette.primary.toArgb())
        assertTrue("前景与主色亮度应拉开差距", kotlin.math.abs(onPrimaryLum - primaryLum) > 0.25f)
    }

    @Test
    fun `过亮的种子会被压暗以避免浅底白字`() {
        val palette = AppearanceColors.buildPalette(
            AppearanceMode.LIGHT,
            AppearanceColors.rgbToArgb(255, 250, 210),
            systemDark = false,
            hasMediaBackground = false,
        )
        val primary = palette.primary.toArgb()
        assertTrue("过亮种子应被压暗", AppearanceColors.luminance(primary) < AppearanceColors.luminance(0xFFFFFAD2.toInt()))
        assertEquals(AppearanceColors.onColorFor(primary), palette.onPrimary.toArgb())
        val diff = kotlin.math.abs(
            AppearanceColors.luminance(palette.onPrimary.toArgb()) - AppearanceColors.luminance(primary),
        )
        assertTrue("压暗后前景与主色仍需有对比度", diff > 0.25f)
    }

    @Test
    fun `深色模式过暗的种子会被提亮`() {
        val seed = AppearanceColors.rgbToArgb(0x10, 0x14, 0x30)
        val palette = AppearanceColors.buildPalette(AppearanceMode.DARK, seed, systemDark = true, hasMediaBackground = false)
        val primary = palette.primary.toArgb()
        assertTrue("深色模式种子应被提亮", AppearanceColors.luminance(primary) > AppearanceColors.luminance(seed))
        assertTrue(palette.isDark)
    }

    @Test
    fun `护眼模式选 RGB 时保留暖纸底色只换强调色`() {
        val seed = AppearanceColors.rgbToArgb(0x30, 0x6A, 0xC8)
        val palette = AppearanceColors.buildPalette(AppearanceMode.EYE_CARE, seed, systemDark = true, hasMediaBackground = false)
        assertEquals(EyeCareLiColors.background, palette.background)
        assertEquals(EyeCareLiColors.surface, palette.surface)
        assertEquals(seed, palette.primary.toArgb())
        assertFalse(palette.isDark)
    }

    @Test
    fun `有自定义背景时底色透明且卡片与输入底半透明`() {
        val solid = AppearanceColors.buildPalette(AppearanceMode.LIGHT, null, systemDark = false, hasMediaBackground = false)
        val withMedia = AppearanceColors.buildPalette(AppearanceMode.LIGHT, null, systemDark = false, hasMediaBackground = true)

        assertEquals(1f, solid.background.alpha, 0.001f)
        assertEquals(1f, solid.surface.alpha, 0.001f)
        assertEquals(Color.Transparent, withMedia.background)
        assertTrue(withMedia.surface.alpha in 0.5f..0.99f)
        assertTrue(withMedia.soft.alpha in 0.4f..0.99f)
        // 文字与主色不因背景变化
        assertEquals(solid.primary, withMedia.primary)
        assertEquals(solid.textPrimary, withMedia.textPrimary)
        assertFalse(withMedia.isDark)
    }

    @Test
    fun `自定义背景遮罩使用对应模式的底色且半透明`() {
        val settings = AppearanceSettings(mode = AppearanceMode.DARK, backgroundKind = BackgroundKind.IMAGE, backgroundUri = "content://x")
        val scrim = AppearanceColors.scrimColor(settings, systemDark = false)
        assertTrue(scrim.alpha in 0.3f..0.8f)
        assertEquals(DarkLiColors.background.toArgb(), scrim.copy(alpha = 1f).toArgb())

        val eye = AppearanceColors.scrimColor(AppearanceSettings(mode = AppearanceMode.EYE_CARE), systemDark = true)
        assertEquals(EyeCareLiColors.background.toArgb(), eye.copy(alpha = 1f).toArgb())
    }
}
