package com.lirecord.note.data.image

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 压缩体积展示与节省百分比计算。
 *
 * 这层是纯 Kotlin，不需要 Android 运行时，所以直接跑 JVM 单测。
 */
class CompressStatsTest {

    @Test
    fun `体积文案按量级切换 B KB MB`() {
        assertEquals("0 B", CompressStats.formatSize(0))
        assertEquals("512 B", CompressStats.formatSize(512))
        assertEquals("2 KB", CompressStats.formatSize(2048))
        assertEquals("1.50 MB", CompressStats.formatSize(1_572_864))
    }

    @Test
    fun `非法体积按 0 处理不会出现负数文案`() {
        assertEquals("0 B", CompressStats.formatSize(-1))
    }

    @Test
    fun `预估文案带波浪号且未算出时显示占位`() {
        assertEquals(CompressStats.UNKNOWN, CompressStats.formatEstimate(0))
        assertEquals(CompressStats.UNKNOWN, CompressStats.formatEstimate(-5))
        assertEquals("~2 KB", CompressStats.formatEstimate(2048))
    }

    @Test
    fun `节省百分比四舍五入且变大时为负`() {
        assertEquals(78, CompressStats.savedPercent(1000, 220))
        assertEquals(-12, CompressStats.savedPercent(1000, 1120))
        // 原图体积无效时不做除法，直接返回 0
        assertEquals(0, CompressStats.savedPercent(0, 500))
        // 0.996 → 100%，而不是截断成 99
        assertEquals(100, CompressStats.savedPercent(1000, 4))
    }

    @Test
    fun `节省文案区分省与增大`() {
        assertEquals("省 78%", CompressStats.savedLabel(1000, 220))
        assertEquals("增大 12%", CompressStats.savedLabel(1000, 1120))
        assertEquals("省 0%", CompressStats.savedLabel(1000, 1000))
    }
}
