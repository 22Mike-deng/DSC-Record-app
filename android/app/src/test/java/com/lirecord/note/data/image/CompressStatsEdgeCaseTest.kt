package com.lirecord.note.data.image

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * [CompressStats] 的边界测试，与 [CompressStatsTest] 互补。
 *
 * 只覆盖「临界值 / 脏输入 / 极端量级 / 委托一致性」这类容易出事的路径，
 * 不重复验证常规文案与四舍五入规则。
 */
class CompressStatsEdgeCaseTest {

    @Test
    fun `体积单位切换的临界字节值`() {
        // 1023 仍在 B 段
        assertEquals("1023 B", CompressStats.formatSize(1023))
        // 1024 刚刚进入 KB 段
        assertEquals("1 KB", CompressStats.formatSize(1024))
        // 1 MiB 刚刚进入 MB 段，保留两位小数
        assertEquals("1.00 MB", CompressStats.formatSize(1024L * 1024L))
        // 1 MiB - 1 仍按 KB 展示，四舍五入后是 1024 KB（与改造前实现一致，不做修正）
        assertEquals("1024 KB", CompressStats.formatSize(1024L * 1024L - 1))
    }

    @Test
    fun `超大体积不会溢出成负数或科学计数法`() {
        val text = CompressStats.formatSize(Long.MAX_VALUE)

        assertTrue("应继续用 MB 展示，实际[$text]", text.endsWith(" MB"))
        assertFalse("不应出现负号，实际[$text]", text.startsWith("-"))
        assertFalse("不应出现科学计数法，实际[$text]", text.contains('E') || text.contains('e'))
    }

    @Test
    fun `只有 1 字节的预估也要带波浪号`() {
        assertEquals("~1 B", CompressStats.formatEstimate(1))
    }

    @Test
    fun `原图体积缺失或非法时百分比退化为 0 而不是除零`() {
        assertEquals(0, CompressStats.savedPercent(0, 0))
        assertEquals(0, CompressStats.savedPercent(0, 500))
        assertEquals(0, CompressStats.savedPercent(-1024, 500))
        assertEquals("省 0%", CompressStats.savedLabel(0, 500))
        assertEquals("省 0%", CompressStats.savedLabel(-1, 1))
    }

    @Test
    fun `压缩结果为空视为全损`() {
        assertEquals(100, CompressStats.savedPercent(2048, 0))
        assertEquals("省 100%", CompressStats.savedLabel(2048, 0))
    }

    @Test
    fun `压缩后翻倍变大时给出超过一百的增大比例`() {
        assertEquals(-200, CompressStats.savedPercent(1000, 3000))
        assertEquals("增大 200%", CompressStats.savedLabel(1000, 3000))
    }

    @Test
    fun `极端压缩比不会让 Int 溢出崩掉`() {
        val percent = CompressStats.savedPercent(1L, Long.MAX_VALUE)

        // 结果只是展示用，只要求不抛异常、仍是负数（变大）
        assertTrue("应判定为变大，实际[$percent]", percent <= 0)
    }

    @Test
    fun `德语文案下小数分隔符仍是点而不是逗号`() {
        // formatSize 固定 Locale.US，避免跟随系统区域把 1.50 MB 写成 1,50 MB
        val original = Locale.getDefault()
        try {
            Locale.setDefault(Locale.GERMANY)

            assertEquals("1.50 MB", CompressStats.formatSize(1_572_864))
            assertEquals("~1.50 MB", CompressStats.formatEstimate(1_572_864))
            assertEquals("2 KB", CompressStats.formatSize(2048))
            assertEquals("0 B", CompressStats.formatSize(0))
        } finally {
            Locale.setDefault(original)
        }
    }

    @Test
    fun `ImageCompressor 的 formatSize 委托后与 CompressStats 完全一致`() {
        val samples = listOf(0L, 1L, 999L, 1024L, 1536L, 1_048_576L, 88_888_888L, Long.MAX_VALUE)

        samples.forEach { bytes ->
            assertEquals(
                "bytes=$bytes 的文案应完全一致",
                CompressStats.formatSize(bytes),
                ImageCompressor.formatSize(bytes),
            )
        }
    }
}
