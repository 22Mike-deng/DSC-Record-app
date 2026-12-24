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
 * 节日样式配色的补充验证（纯 JVM，不依赖 Android 运行时）。
 *
 * 重点钉死三件容易出错的事：
 * 1. 样式 × 模式 × 明暗的全组合都真的换色且主色可读；
 * 2. 优先级固定为「护眼底色 > 样式」「自定义 RGB 主色 > 样式主色」「媒体背景只透明化不冲色」；
 * 3. 自定义背景遮罩与同参数的实色底色完全一致，不能各算一套。
 */
class AppearanceStylePaletteTest {

    private val holidayStyles = listOf(AppearanceStyle.WINTER_SOLSTICE, AppearanceStyle.CHRISTMAS)

    /**
     * Compose 的 [Color] 把 alpha 量化到 8 位（0.90f 存成 230/255 ≈ 0.90196），
     * 比 alpha 必须留出量化误差；容差 0.005 足够区分 0.50 与 0.58 这类真实差异。
     */
    private val alphaTol = 0.005f

    @Test
    fun `节日样式在跟随系统白天夜间三模式下都换掉基础色板并保持可读`() {
        listOf(AppearanceMode.SYSTEM, AppearanceMode.LIGHT, AppearanceMode.DARK).forEach { mode ->
            listOf(true, false).forEach { systemDark ->
                val baseline = AppearanceColors.buildPalette(mode, null, systemDark, false)
                holidayStyles.forEach { style ->
                    val palette = AppearanceColors.buildPalette(mode, null, systemDark, false, style)
                    val label = "$mode/systemDark=$systemDark/$style"
                    assertNotEquals("$label 背景应与默认不同", baseline.background, palette.background)
                    assertNotEquals("$label 主色应与默认不同", baseline.primary, palette.primary)
                    assertNotEquals("$label 输入底应与默认不同", baseline.soft, palette.soft)
                    assertNotEquals("$label 线条色应与默认不同", baseline.line, palette.line)
                    assertNotEquals("$label 文字色应与默认不同", baseline.textPrimary, palette.textPrimary)
                    // 卡片色允许与默认一致（圣诞浅色刻意用纯白雪卡片），但整组色板不能完全等于默认
                    assertEquals("$label 明暗方向不能翻", baseline.isDark, palette.isDark)
                    assertReadable(palette)
                }
            }
        }
    }

    @Test
    fun `节日样式的浅色与深色是两套互不相同的色板`() {
        holidayStyles.forEach { style ->
            val light = AppearanceColors.buildPalette(AppearanceMode.LIGHT, null, false, false, style)
            val dark = AppearanceColors.buildPalette(AppearanceMode.DARK, null, false, false, style)
            assertTrue("$style 浅色不该被判成深色", !light.isDark)
            assertTrue("$style 深色应判成深色", dark.isDark)
            assertNotEquals(light.background, dark.background)
            assertNotEquals(light.surface, dark.surface)
            assertNotEquals(light.primary, dark.primary)
            assertNotEquals(light.textPrimary, dark.textPrimary)
            assertReadable(light)
            assertReadable(dark)
        }
    }

    @Test
    fun `护眼模式叠加节日样式时配色完全等于护眼基色板`() {
        listOf(true, false).forEach { systemDark ->
            AppearanceStyle.entries.forEach { style ->
                val eye = AppearanceColors.buildPalette(
                    AppearanceMode.EYE_CARE,
                    null,
                    systemDark,
                    false,
                    style,
                )
                assertEquals("护眼底色不随样式变化", EyeCareLiColors.background, eye.background)
                assertEquals("护眼卡片色不随样式变化", EyeCareLiColors.surface, eye.surface)
                assertEquals(EyeCareLiColors.soft, eye.soft)
                assertEquals(EyeCareLiColors.line, eye.line)
                assertEquals(EyeCareLiColors.primary, eye.primary)
                assertEquals(EyeCareLiColors.textPrimary, eye.textPrimary)
                assertEquals(false, eye.isDark)
            }
        }
    }

    @Test
    fun `自定义 RGB 主色在深色与护眼下也压过节日样式主色`() {
        // 亮度约 0.50 的种子：深色模式不会被提亮、浅色模式不会被压暗，可以直接比对
        val seed = AppearanceColors.rgbToArgb(0x8A, 0x6A, 0xD8)
        assertTrue(
            "种子亮度应落在不会被自动修正的区间（实际 ${AppearanceColors.luminance(seed)}）",
            AppearanceColors.luminance(seed) in 0.45f..0.72f,
        )

        holidayStyles.forEach { style ->
            val dark = AppearanceColors.buildPalette(AppearanceMode.DARK, seed, false, false, style)
            val darkStyle = AppearanceColors.buildPalette(AppearanceMode.DARK, null, false, false, style)
            assertEquals("$style 深色下主色应由自定义色决定", seed, dark.primary.toArgb())
            assertNotEquals("$style 主色不应等于样式自带的深色主色", darkStyle.primary, dark.primary)
            assertTrue("$style 深色下仍是深色色板", dark.isDark)
            assertNotEquals("$style 自定义色会按既有规则给底色轻微上色", darkStyle.background, dark.background)
            assertReadable(dark)

            val eye = AppearanceColors.buildPalette(AppearanceMode.EYE_CARE, seed, false, false, style)
            assertEquals("$style 护眼下主色应由自定义色决定", seed, eye.primary.toArgb())
            assertEquals("$style 护眼纸面底不可被动", EyeCareLiColors.background, eye.background)
            assertReadable(eye)
        }
    }

    @Test
    fun `自定义背景遮罩与同参数实色底色一致`() {
        val cases = listOf(
            AppearanceSettings(mode = AppearanceMode.LIGHT, style = AppearanceStyle.WINTER_SOLSTICE),
            AppearanceSettings(mode = AppearanceMode.LIGHT, style = AppearanceStyle.CHRISTMAS),
            AppearanceSettings(mode = AppearanceMode.DARK, style = AppearanceStyle.CHRISTMAS),
            AppearanceSettings(mode = AppearanceMode.SYSTEM, style = AppearanceStyle.WINTER_SOLSTICE),
            AppearanceSettings(mode = AppearanceMode.EYE_CARE, style = AppearanceStyle.CHRISTMAS),
            AppearanceSettings(mode = AppearanceMode.DARK, style = AppearanceStyle.WINTER_SOLSTICE, customColor = 0x306AC8),
            AppearanceSettings(mode = AppearanceMode.SYSTEM, style = AppearanceStyle.CHRISTMAS, customColor = 0xE05A5A),
        )
        listOf(true, false).forEach { systemDark ->
            cases.forEach { settings ->
                val solid = AppearanceColors.buildPalette(
                    mode = settings.mode,
                    customColor = settings.customColor,
                    systemDark = systemDark,
                    hasMediaBackground = false,
                    style = settings.style,
                )
                val scrim = AppearanceColors.scrimColor(settings, systemDark)
                val label = "${settings.mode}/${settings.style}/customColor=${settings.customColor}/systemDark=$systemDark"
                assertEquals(
                    "$label 遮罩色应等于同参数实色底色",
                    solid.background.toArgb(),
                    scrim.copy(alpha = 1f).toArgb(),
                )
                assertEquals(
                    "$label 深色遮罩更浓（深 0.58 / 浅 0.50）",
                    if (solid.isDark) 0.58f else 0.50f,
                    scrim.alpha,
                    alphaTol,
                )
            }
        }
    }

    @Test
    fun `叠加自定义背景后节日样式仍透明化且主色不被冲掉`() {
        listOf(AppearanceMode.LIGHT, AppearanceMode.DARK, AppearanceMode.EYE_CARE).forEach { mode ->
            holidayStyles.forEach { style ->
                val solid = AppearanceColors.buildPalette(mode, null, false, false, style)
                val media = AppearanceColors.buildPalette(mode, null, false, true, style)
                val label = "$mode/$style"
                assertEquals("$label 背景应透明露出媒体层", Color.Transparent, media.background)
                assertEquals("$label 主色不变", solid.primary, media.primary)
                assertEquals("$label 主色前景不变", solid.onPrimary, media.onPrimary)
                assertEquals("$label 文字色不变", solid.textPrimary, media.textPrimary)
                assertEquals("$label 卡片半透明", 0.90f, media.surface.alpha, alphaTol)
                assertEquals("$label 输入底半透明", 0.80f, media.soft.alpha, alphaTol)
                assertEquals("$label 线条半透明", 0.70f, media.line.alpha, alphaTol)
                assertEquals("$label 明暗方向不变", solid.isDark, media.isDark)
            }
        }
    }

    @Test
    fun `样式令牌补齐边框粗细与胶囊按钮约定`() {
        val default = LiStyles.of(AppearanceStyle.DEFAULT)
        val winter = LiStyles.of(AppearanceStyle.WINTER_SOLSTICE)
        val christmas = LiStyles.of(AppearanceStyle.CHRISTMAS)

        // 节日卡片的边框必须比默认更粗，否则「卡片边框样式」肉眼看不出来
        assertTrue("冬至卡片描边应比默认粗", winter.cardBorderWidth > default.cardBorderWidth)
        assertTrue("圣诞卡片描边应比默认粗", christmas.cardBorderWidth > default.cardBorderWidth)
        // 默认样式没有按钮描边，节日样式才有
        assertEquals(0f, default.buttonBorderWidth, 0.0001f)
        assertTrue("冬至主按钮应有描边", winter.buttonBorderWidth > 0f)
        assertTrue("圣诞主按钮应有描边", christmas.buttonBorderWidth > 0f)
        assertTrue("冬至主按钮描边色非空", winter.buttonBorderColor != null)
        assertTrue("圣诞主按钮描边色非空", christmas.buttonBorderColor != null)
        // 圣诞是胶囊按钮：主次按钮圆角一致且达到胶囊级
        assertEquals("圣诞主次按钮圆角应一致", christmas.primaryButtonRadius, christmas.secondaryButtonRadius)
        assertTrue("圣诞按钮圆角应达胶囊级（>=25dp）", christmas.primaryButtonRadius >= 25)
        assertEquals("冬至主次按钮圆角应一致", winter.primaryButtonRadius, winter.secondaryButtonRadius)
        assertTrue("冬至按钮圆角应小于默认（更收紧）", winter.primaryButtonRadius < default.primaryButtonRadius)
        // 首页渐变：两色不相同，三套样式互不相同，节假日不用默认紫
        listOf(default, winter, christmas).forEach { tokens ->
            assertEquals("渐变异色应有两端", 2, tokens.heroGradient.size)
            assertNotEquals("渐变两端不应相同", tokens.heroGradient[0], tokens.heroGradient[1])
        }
        assertEquals("三套样式渐变互不相同", 3, setOf(default.heroGradient, winter.heroGradient, christmas.heroGradient).size)
        // 卡片描边色：默认回落到线条色，节日两者也不相同
        assertNull("默认样式卡片描边应回落 colors.line", default.cardBorderColor)
        assertNotEquals("冬至与圣诞卡片描边色应可区分", winter.cardBorderColor, christmas.cardBorderColor)
        // 令牌自带样式标记，便于断言与排查
        assertEquals(AppearanceStyle.DEFAULT, default.style)
        assertEquals(AppearanceStyle.WINTER_SOLSTICE, winter.style)
        assertEquals(AppearanceStyle.CHRISTMAS, christmas.style)
    }

    @Test
    fun `三种样式的展示文案齐全且互不相同`() {
        assertEquals("只应有默认 + 两个节日样式", 3, AppearanceStyle.entries.size)
        assertEquals("样式名互不重复", 3, AppearanceStyle.entries.map { it.name }.toSet().size)
        assertEquals("样式展示名互不重复", 3, AppearanceStyle.entries.map { it.label }.toSet().size)
        assertEquals("样式说明互不重复", 3, AppearanceStyle.entries.map { it.description }.toSet().size)
        AppearanceStyle.entries.forEach { style ->
            assertTrue("${style.name} 缺少展示名", style.label.isNotBlank())
            assertTrue("${style.name} 缺少说明", style.description.isNotBlank())
        }
        assertEquals("冬至", AppearanceStyle.WINTER_SOLSTICE.label)
        assertEquals("圣诞节", AppearanceStyle.CHRISTMAS.label)
    }

    @Test
    fun `样式值往返存储且默认恒为默认样式`() {
        AppearanceStyle.entries.forEach { style ->
            assertEquals("存储值往返不应失真", style, AppearanceStyle.fromStored(style.name))
        }
        assertEquals("未存过样式时回落默认", AppearanceStyle.DEFAULT, AppearanceStyle.fromStored(null))
        assertEquals("展示名不是存储值", AppearanceStyle.DEFAULT, AppearanceStyle.fromStored("冬至"))
        assertEquals("空白不是存储值", AppearanceStyle.DEFAULT, AppearanceStyle.fromStored(" "))
        assertEquals("缺省设置就是默认样式", AppearanceStyle.DEFAULT, AppearanceSettings().style)

        AppearanceStyle.entries.forEach { style ->
            val normalized = AppearanceSettings(style = style, backgroundBlur = 99, backgroundOpacity = -1).normalized()
            assertEquals("归一化不应改样式", style, normalized.style)
            assertEquals(24, normalized.backgroundBlur)
            assertEquals(0, normalized.backgroundOpacity)
        }
    }

    /** 主色与前景色亮度差足够大，且前景色确实由 [AppearanceColors.onColorFor] 推出。 */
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
