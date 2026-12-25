package com.lirecord.note.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 系统内置背景的领域模型规则：编码白名单、URI 前缀往返、以及复用
 * [AppearanceSettings.backgroundUri] + `backgroundKind` 后的判定。
 */
class SystemBackgroundsTest {

    @Test
    fun `系统背景编码恰好是 001 到 005 且顺序固定`() {
        assertEquals(listOf("001", "002", "003", "004", "005"), SystemBackgrounds.codes)
        assertEquals("URI 前缀不能被随意改动", "sysbg://", SystemBackgrounds.URI_PREFIX)
    }

    @Test
    fun `uriFor 与 codeOf 可以往返且只认白名单编码`() {
        SystemBackgrounds.codes.forEach { code ->
            val uri = SystemBackgrounds.uriFor(code)
            assertEquals("sysbg://$code", uri)
            assertTrue("往返后编码应一致：$code", SystemBackgrounds.isSystemUri(uri))
            assertEquals(code, SystemBackgrounds.codeOf(uri))
        }
        listOf(
            "sysbg://006",
            "sysbg://000",
            "sysbg://001x",
            "sysbg://001/..",
            "sysbg://",
            "sysbg:// 001",
            "sysbg://010",
        ).forEach { bad ->
            assertNull("非法编码不得被当成系统背景：$bad", SystemBackgrounds.codeOf(bad))
        }
    }

    @Test
    fun `isSystemUri 只对 sysbg 前缀返回真`() {
        assertTrue(SystemBackgrounds.isSystemUri("sysbg://001"))
        assertTrue(SystemBackgrounds.isSystemUri("sysbg://005"))
        assertFalse(SystemBackgrounds.isSystemUri("content://media/external/images/media/1"))
        assertFalse(SystemBackgrounds.isSystemUri("https://example.com/a.jpg"))
        assertFalse(SystemBackgrounds.isSystemUri("file:///sdcard/a.jpg"))
        assertFalse(SystemBackgrounds.isSystemUri(""))
        assertFalse(SystemBackgrounds.isSystemUri(null))
    }

    @Test
    fun `系统背景复用 backgroundUri 与 IMAGE 类型即可视为已设置背景`() {
        val settings = AppearanceSettings(
            backgroundUri = SystemBackgrounds.uriFor("003"),
            backgroundKind = BackgroundKind.IMAGE,
        )
        assertTrue("有 URI 且有类型即视为已设置背景", settings.hasCustomBackground)
        assertTrue("系统背景必须被识别", settings.isSystemBackground)
        assertEquals("003", settings.systemBackgroundCode)
    }

    @Test
    fun `没有背景类型或不是系统 URI 时 systemBackgroundCode 为 null`() {
        // kind 为空：不算已设置背景
        val noKind = AppearanceSettings(
            backgroundUri = SystemBackgrounds.uriFor("001"),
            backgroundKind = null,
        )
        assertNull(noKind.systemBackgroundCode)
        assertFalse(noKind.isSystemBackground)

        // 视频背景：systemCode 取不到（即使是 sysbg 前缀）
        val video = AppearanceSettings(
            backgroundUri = SystemBackgrounds.uriFor("002"),
            backgroundKind = BackgroundKind.VIDEO,
        )
        assertNull("视频类型下不认为是系统图片背景", video.systemBackgroundCode)
        assertFalse(video.isSystemBackground)

        // 普通 content URI
        val content = AppearanceSettings(
            backgroundUri = "content://media/external/images/media/42",
            backgroundKind = BackgroundKind.IMAGE,
        )
        assertNull(content.systemBackgroundCode)
        assertFalse(content.isSystemBackground)

        // 空 URI / null URI
        val blank = AppearanceSettings(backgroundUri = "   ", backgroundKind = BackgroundKind.IMAGE)
        assertNull(blank.systemBackgroundCode)
        assertFalse(blank.isSystemBackground)

        val none = AppearanceSettings()
        assertNull(none.systemBackgroundCode)
        assertFalse(none.isSystemBackground)
    }

    @Test
    fun `未知系统编码不会让设置被误判为系统背景`() {
        val settings = AppearanceSettings(
            backgroundUri = SystemBackgrounds.uriFor("006"),
            backgroundKind = BackgroundKind.IMAGE,
        )
        assertTrue("它仍是已设置的自定义背景", settings.hasCustomBackground)
        assertNull(settings.systemBackgroundCode)
        assertFalse(settings.isSystemBackground)
    }
}
