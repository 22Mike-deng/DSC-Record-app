package com.lirecord.note.data.backup

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class BackupFileNameTest {

    private val fixedTime = LocalDateTime.of(2026, 11, 29, 20, 5)

    @Test
    fun `单条记录使用标题和年月日时命名`() {
        val name = BackupFileName.suggest(
            scope = BackupScope.SingleRecord(1),
            label = "雪夜霓虹",
            now = fixedTime,
        )
        assertEquals("DSC-Record-雪夜霓虹-2026-11-29-20.lirecord.json", name)
    }

    @Test
    fun `分类与专辑同样使用名称命名`() {
        assertEquals(
            "DSC-Record-文章-2026-11-29-20.lirecord.json",
            BackupFileName.suggest(BackupScope.Category(1), "文章", fixedTime),
        )
        assertEquals(
            "DSC-Record-短剧001-2026-11-29-20.lirecord.json",
            BackupFileName.suggest(BackupScope.Album(1), "短剧001", fixedTime),
        )
    }

    @Test
    fun `名称里的非法字符会被替换`() {
        val name = BackupFileName.suggest(
            scope = BackupScope.SingleRecord(1),
            label = "a/b:c*d?e\"f<g>h|i",
            now = fixedTime,
        )
        assertEquals("DSC-Record-a-b-c-d-e-f-g-h-i-2026-11-29-20.lirecord.json", name)
        assertTrue(!name.contains("/") && !name.contains(":") && !name.contains("?"))
    }

    @Test
    fun `名称为空时回退到范围默认名`() {
        assertEquals(
            "DSC-Record-记录-2026-11-29-20.lirecord.json",
            BackupFileName.suggest(BackupScope.SingleRecord(1), "   ", fixedTime),
        )
        assertEquals(
            "DSC-Record-备份-2026-11-29-20.lirecord.json",
            BackupFileName.suggest(BackupScope.All, null, fixedTime),
        )
    }
}
