package com.lirecord.note.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppChangelogTest {

    @Test
    fun `更新记录按版本从新到旧排列`() {
        val versions = AppChangelog.entries.map { it.version }
        val sortedDescending = versions.sortedWith { a, b -> compareVersion(b, a) }
        assertEquals("更新记录必须按版本倒序，最新的排在最前", sortedDescending, versions)
    }

    @Test
    fun `版本号不重复且每条都有变更说明`() {
        val versions = AppChangelog.entries.map { it.version }
        assertEquals("版本号不能重复", versions.size, versions.toSet().size)

        AppChangelog.entries.forEach { release ->
            assertTrue("${release.version} 缺少变更说明", release.highlights.isNotEmpty())
            assertTrue("${release.version} 的日期格式应为 yyyy-MM-dd", DATE_PATTERN.matches(release.date))
        }
    }

    @Test
    fun `最新一条是 1_3_3 且日期与内容对得上`() {
        val latest = AppChangelog.entries.first()

        assertEquals("最新版本应排在最前", "1.3.3", latest.version)
        assertEquals("1.3.3 的发版日期", "2026-12-25", latest.date)
        assertTrue(
            "1.3.3 的变更说明应提到系统背景与内置 5 张图",
            latest.highlights.any { it.contains("系统背景") || it.contains("内置 5 张") },
        )
        assertTrue(
            "1.3.3 的变更说明应给出 001~005 编码范围",
            latest.highlights.any { it.contains("001~005") },
        )
        assertTrue(
            "1.3.3 的变更说明应提到系统背景同样支持透明度与模糊度",
            latest.highlights.any { it.contains("透明度") && it.contains("模糊") },
        )
        assertEquals("1.3.3 应按三条说明发版", 3, latest.highlights.size)
    }

    @Test
    fun `1_3_3 不许覆盖掉 1_3_2 与 1_3_1 的既有变更说明`() {
        // 新版本追加在最前，旧版本整体后移一位，内容不能丢
        val previous = AppChangelog.entries[1]
        assertEquals("上一条应是 1.3.2，没被覆盖", "1.3.2", previous.version)
        assertEquals("1.3.2 的日期", "2026-12-24", previous.date)
        assertEquals("1.3.2 应仍保留三条说明", 3, previous.highlights.size)
        assertTrue(
            "1.3.2 的变更说明应提到导航返回键可拖动与初始位置",
            previous.highlights.any { it.contains("导航") && it.contains("返回") && it.contains("拖动") },
        )
        assertTrue(
            "1.3.2 的变更说明应提到外观页改为可收起/展开的模块",
            previous.highlights.any { it.contains("外观") && it.contains("展开") },
        )
        assertTrue(
            "1.3.2 的变更说明应提到冬至与圣诞节内置样式",
            previous.highlights.any { it.contains("冬至") && it.contains("圣诞") },
        )

        val older = AppChangelog.entries[2]
        assertEquals("再上一条仍是 1.3.1，没被覆盖", "1.3.1", older.version)
        assertEquals("1.3.1 的日期", "2026-12-24", older.date)
        assertTrue(
            "1.3.1 仍保留透明度与模糊度说明",
            older.highlights.any { it.contains("透明度") || it.contains("模糊") },
        )
        assertTrue(
            "1.3.1 仍保留导航间距说明",
            older.highlights.any { it.contains("导航") || it.contains("返回") },
        )
    }

    /** 逐段比较版本号，缺失段按 0 处理（1.0 与 1.0.0 等价）。 */
    private fun compareVersion(left: String, right: String): Int {
        val a = left.split('.').map { it.toIntOrNull() ?: 0 }
        val b = right.split('.').map { it.toIntOrNull() ?: 0 }
        for (index in 0 until maxOf(a.size, b.size)) {
            val diff = a.getOrElse(index) { 0 }.compareTo(b.getOrElse(index) { 0 })
            if (diff != 0) return diff
        }
        return 0
    }

    private companion object {
        val DATE_PATTERN = Regex("""\d{4}-\d{2}-\d{2}""")
    }
}
