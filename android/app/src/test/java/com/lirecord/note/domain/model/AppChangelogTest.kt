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
    fun `最新一条是 1_3_1 且日期与内容对得上`() {
        val latest = AppChangelog.entries.first()

        assertEquals("最新版本应排在最前", "1.3.1", latest.version)
        assertEquals("1.3.1 的发版日期", "2026-12-24", latest.date)
        assertTrue(
            "1.3.1 的变更说明应提到背景透明度或模糊度",
            latest.highlights.any { it.contains("透明度") || it.contains("模糊") },
        )
        assertTrue(
            "1.3.1 的变更说明应提到导航间距或返回键",
            latest.highlights.any { it.contains("导航") || it.contains("返回") },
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
