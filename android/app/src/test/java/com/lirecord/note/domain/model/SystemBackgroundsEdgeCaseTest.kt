package com.lirecord.note.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 系统内置背景的边界补充（QA 独立验证）：重点打畸形 / 伪造 URI、背景类型错配、
 * 以及透明度 / 模糊度归一化与 `copy` 后的判定一致性，确认不会崩溃也不会误判。
 *
 * 约定：`isSystemUri` 只看 `sysbg://` 前缀（不校验白名单），
 * 白名单校验统一由 `codeOf` 负责，`systemBackgroundCode` 只认 `IMAGE` 类型。
 */
class SystemBackgroundsEdgeCaseTest {

    // ---- codeOf：白名单是唯一入口，畸形输入一律 null ----

    @Test
    fun `codeOf 对畸形或伪造的 URI 一律返回 null`() {
        listOf(
            null,
            "",
            " ",
            "   ",
            "sysbg:",
            "sysbg:/001",
            "sysbg:///001",
            "sysbg://",
            "sysbg:// ",
            "sysbg://001x",
            "sysbg://001/../",
            "sysbg://001/",
            "sysbg://001/002",
            "sysbg://001 ",
            " sysbg://001",
            "\tsysbg://001",
            "sysbg://001\n",
            "SYSBG://001",
            "SysBg://001",
            "sysbg://001?x=1",
            "sysbg://001#frag",
            "sysbg://001,002",
            "sysbg://001&002",
            "content://sysbg://001",
            "xsysbg://001",
            "sysbg://006",
            "sysbg://000",
            "sysbg://01",
            "sysbg://0001",
            "sysbg://-01",
            "sysbg:// 001",
            "content://media/external/images/media/42",
            "https://example.com/sysbg.jpg",
            "file:///sdcard/sysbg.jpg",
        ).forEach { bad ->
            assertNull("不得被当成系统背景：[$bad]", SystemBackgrounds.codeOf(bad))
        }
    }

    @Test
    fun `codeOf 只在完整前缀加白名单编码时命中`() {
        SystemBackgrounds.codes.forEach { code ->
            assertEquals(code, SystemBackgrounds.codeOf("sysbg://$code"))
        }
        // 前缀被截断 / 编码被追加字符都要拒绝
        assertNull(SystemBackgrounds.codeOf("sysbg://00"))
        assertNull(SystemBackgrounds.codeOf("sysbg://0011"))
        assertNull(SystemBackgrounds.codeOf("sysbg://0055"))
    }

    @Test
    fun `isSystemUri 只看前缀不管白名单`() {
        assertTrue("前缀正确即视为系统 scheme，即使编码不在白名单", SystemBackgrounds.isSystemUri("sysbg://006"))
        assertTrue(SystemBackgrounds.isSystemUri("sysbg://"))
        assertTrue("前缀之后是空的也算前缀匹配", SystemBackgrounds.isSystemUri("sysbg:// "))
        assertFalse("大小写不同不算前缀", SystemBackgrounds.isSystemUri("SYSBG://001"))
        assertFalse("缺少双斜杠不算前缀", SystemBackgrounds.isSystemUri("sysbg:/001"))
        assertFalse("前面多字符不算前缀", SystemBackgrounds.isSystemUri("xsysbg://001"))
        assertFalse(SystemBackgrounds.isSystemUri(""))
        assertFalse(SystemBackgrounds.isSystemUri(null))
        // isSystemUri 命中但 codeOf 拒绝：真正判定永远走 codeOf
        assertTrue(SystemBackgrounds.isSystemUri("sysbg://006"))
        assertNull(SystemBackgrounds.codeOf("sysbg://006"))
    }

    @Test
    fun `uriFor 不做白名单校验但生成的非法编码仍会被 codeOf 拒绝`() {
        assertEquals("sysbg://006", SystemBackgrounds.uriFor("006"))
        assertNull("uriFor 不是合法化的后门", SystemBackgrounds.codeOf(SystemBackgrounds.uriFor("006")))
        assertEquals("sysbg://", SystemBackgrounds.uriFor(""))
        assertNull(SystemBackgrounds.codeOf(SystemBackgrounds.uriFor("")))
        assertEquals("sysbg://001", SystemBackgrounds.uriFor("001"))
    }

    @Test
    fun `编码表是五个三位数字且互不重复`() {
        assertEquals(5, SystemBackgrounds.codes.size)
        assertEquals("编码不能重复", 5, SystemBackgrounds.codes.toSet().size)
        SystemBackgrounds.codes.forEach { code ->
            assertTrue("编码应为三位数字：$code", Regex("""\d{3}""").matches(code))
            assertEquals("编码应与排序一致：$code", code, code.toInt().toString().padStart(3, '0'))
        }
        assertEquals("顺序必须是从小到大（001 → 005）", SystemBackgrounds.codes.sorted(), SystemBackgrounds.codes)
    }

    // ---- AppearanceSettings.systemBackgroundCode：类型必须匹配 ----

    @Test
    fun `五张系统背景在 IMAGE 类型下都能被识别并保持原编码`() {
        SystemBackgrounds.codes.forEach { code ->
            val settings = AppearanceSettings(
                backgroundUri = SystemBackgrounds.uriFor(code),
                backgroundKind = BackgroundKind.IMAGE,
            )
            assertTrue("系统背景应视为已设置背景：$code", settings.hasCustomBackground)
            assertTrue("系统背景必须被识别：$code", settings.isSystemBackground)
            assertEquals("编码不能被改写：$code", code, settings.systemBackgroundCode)
            assertEquals("URI 原样保留", "sysbg://$code", settings.backgroundUri)
        }
    }

    @Test
    fun `VIDEO 类型下即使 URI 带 sysbg 前缀也不算系统背景`() {
        SystemBackgrounds.codes.forEach { code ->
            val settings = AppearanceSettings(
                backgroundUri = SystemBackgrounds.uriFor(code),
                backgroundKind = BackgroundKind.VIDEO,
            )
            assertTrue("仍算已设置背景（走视频分支）", settings.hasCustomBackground)
            assertNull("视频类型不得走包内静态图分支：$code", settings.systemBackgroundCode)
            assertFalse(settings.isSystemBackground)
        }
    }

    @Test
    fun `kind 为空或 URI 为空时都不算系统背景`() {
        val noKind = AppearanceSettings(
            backgroundUri = SystemBackgrounds.uriFor("001"),
            backgroundKind = null,
        )
        assertFalse("没有类型不算已设置背景", noKind.hasCustomBackground)
        assertNull(noKind.systemBackgroundCode)
        assertFalse(noKind.isSystemBackground)

        val noUri = AppearanceSettings(backgroundUri = null, backgroundKind = BackgroundKind.IMAGE)
        assertFalse(noUri.hasCustomBackground)
        assertNull(noUri.systemBackgroundCode)
        assertFalse(noUri.isSystemBackground)

        val default = AppearanceSettings()
        assertFalse(default.hasCustomBackground)
        assertNull(default.systemBackgroundCode)
        assertFalse(default.isSystemBackground)
        assertNull("默认设置没有背景 URI", default.backgroundUri)
        assertNull("默认设置没有背景类型", default.backgroundKind)
    }

    @Test
    fun `自定义图片与视频 URI 不会被误判为系统背景`() {
        listOf(
            "content://media/external/images/media/42",
            "content://com.android.providers.media.documents/document/image%3A1234",
            "https://example.com/a.jpg",
            "file:///sdcard/DCIM/a.jpg",
            "sysbg:/001",
            "SYSBG://001",
            "sysbg://006",
            "sysbg://",
            "sysbg://001x",
            "sysbg://001/../",
        ).forEach { uri ->
            val settings = AppearanceSettings(backgroundUri = uri, backgroundKind = BackgroundKind.IMAGE)
            assertNull("不应识别为系统背景：$uri", settings.systemBackgroundCode)
            assertFalse("不应识别为系统背景：$uri", settings.isSystemBackground)
            assertTrue("但仍是已设置的自定义背景：$uri", settings.hasCustomBackground)
        }
    }

    // ---- hasCustomBackground：语义与旧版本一致 ----

    @Test
    fun `hasCustomBackground 语义保持不变`() {
        assertFalse(AppearanceSettings(backgroundUri = null, backgroundKind = null).hasCustomBackground)
        assertFalse("只有 URI 没有类型不算", AppearanceSettings(backgroundUri = "content://a/1", backgroundKind = null).hasCustomBackground)
        assertFalse("只有类型没有 URI 不算", AppearanceSettings(backgroundUri = null, backgroundKind = BackgroundKind.IMAGE).hasCustomBackground)
        assertFalse("空白 URI 不算", AppearanceSettings(backgroundUri = "   ", backgroundKind = BackgroundKind.IMAGE).hasCustomBackground)
        assertFalse("空串 URI 不算", AppearanceSettings(backgroundUri = "", backgroundKind = BackgroundKind.VIDEO).hasCustomBackground)
        assertTrue(AppearanceSettings(backgroundUri = "content://a/1", backgroundKind = BackgroundKind.IMAGE).hasCustomBackground)
        assertTrue(AppearanceSettings(backgroundUri = "content://a/1", backgroundKind = BackgroundKind.VIDEO).hasCustomBackground)
        assertTrue(
            "系统背景沿用同一判定",
            AppearanceSettings(
                backgroundUri = SystemBackgrounds.uriFor("004"),
                backgroundKind = BackgroundKind.IMAGE,
            ).hasCustomBackground,
        )
    }

    // ---- normalized()：只夹数值，不动背景 URI / 类型 / 系统背景判定 ----

    @Test
    fun `normalized 只夹透明度与模糊度且不影响系统背景`() {
        val base = AppearanceSettings(
            backgroundUri = SystemBackgrounds.uriFor("004"),
            backgroundKind = BackgroundKind.IMAGE,
            backgroundOpacity = 500,
            backgroundBlur = 999,
        )
        val normalized = base.normalized()
        assertEquals(AppearanceSettings.OPACITY_MAX, normalized.backgroundOpacity)
        assertEquals(AppearanceSettings.BLUR_MAX, normalized.backgroundBlur)
        assertEquals("归一化不得改动背景 URI", base.backgroundUri, normalized.backgroundUri)
        assertEquals("归一化不得改动背景类型", BackgroundKind.IMAGE, normalized.backgroundKind)
        assertEquals("归一化后系统背景编码不变", "004", normalized.systemBackgroundCode)
        assertTrue(normalized.isSystemBackground)

        val negative = base.copy(backgroundOpacity = -10, backgroundBlur = -1).normalized()
        assertEquals(AppearanceSettings.OPACITY_MIN, negative.backgroundOpacity)
        assertEquals(AppearanceSettings.BLUR_MIN, negative.backgroundBlur)
        assertEquals("004", negative.systemBackgroundCode)

        val inRange = base.copy(backgroundOpacity = 37, backgroundBlur = 8).normalized()
        assertEquals("范围内数值原样保留", 37, inRange.backgroundOpacity)
        assertEquals("范围内数值原样保留", 8, inRange.backgroundBlur)
        assertEquals("004", inRange.systemBackgroundCode)
    }

    @Test
    fun `模式 样式 主题色 透明度 模糊度都不影响系统背景判定`() {
        val settings = AppearanceSettings(
            mode = AppearanceMode.DARK,
            customColor = 0x112233,
            backgroundUri = SystemBackgrounds.uriFor("005"),
            backgroundKind = BackgroundKind.IMAGE,
            backgroundOpacity = 0,
            backgroundBlur = 24,
            style = AppearanceStyle.CHRISTMAS,
        )
        assertEquals("005", settings.systemBackgroundCode)
        assertTrue(settings.isSystemBackground)
        assertTrue("透明度调到 0 也仍是已设置背景（仍应显示滑块与移除按钮）", settings.hasCustomBackground)

        val eyeCare = settings.copy(mode = AppearanceMode.EYE_CARE, style = AppearanceStyle.WINTER_SOLSTICE)
        assertEquals("005", eyeCare.systemBackgroundCode)
        assertEquals("换模式/样式后 URI 不受影响", "sysbg://005", eyeCare.backgroundUri)
    }

    // ---- copy：切换背景位时判定必须同步翻转 ----

    @Test
    fun `copy 切换类型或 URI 时系统背景判定同步翻转`() {
        val system = AppearanceSettings(
            backgroundUri = SystemBackgrounds.uriFor("002"),
            backgroundKind = BackgroundKind.IMAGE,
        )
        assertEquals("002", system.systemBackgroundCode)

        val toVideo = system.copy(backgroundKind = BackgroundKind.VIDEO)
        assertNull("改成视频后不再算系统图片背景", toVideo.systemBackgroundCode)
        assertFalse(toVideo.isSystemBackground)

        val toContent = system.copy(backgroundUri = "content://media/external/images/media/8")
        assertNull("换成自定义图片后不再算系统背景", toContent.systemBackgroundCode)
        assertTrue("仍是已设置的自定义背景", toContent.hasCustomBackground)

        val toOtherSystem = system.copy(backgroundUri = SystemBackgrounds.uriFor("005"))
        assertEquals("换成另一张系统背景应取新编码", "005", toOtherSystem.systemBackgroundCode)

        val toCleared = system.copy(backgroundUri = null, backgroundKind = null)
        assertFalse(toCleared.hasCustomBackground)
        assertNull(toCleared.systemBackgroundCode)
    }
}
