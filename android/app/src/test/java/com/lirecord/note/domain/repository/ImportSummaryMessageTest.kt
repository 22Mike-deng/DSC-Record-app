package com.lirecord.note.domain.repository

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 导入结果文案的向后兼容约束。
 *
 * 旧备份（formatVersion = 1，没有 skills 段）导入后，提示必须与 1.1.x **逐字一致**，
 * 否则既有断言与用户熟悉的文案都会变；只有备份里真的带 Skills 时才追加后缀。
 */
class ImportSummaryMessageTest {

    @Test
    fun `没有 skills 时文案与旧版本逐字一致`() {
        val summary = ImportSummary(addedRecords = 3, skippedRecords = 1, failedRecords = 2)
        assertEquals("导入完成：新增 3 条，跳过 1 条，失败 2 条", summary.message)
    }

    @Test
    fun `显式传 0 也不追加后缀`() {
        val summary = ImportSummary(
            addedRecords = 0,
            skippedRecords = 0,
            failedRecords = 0,
            addedSkills = 0,
            skippedSkills = 0,
        )
        assertEquals("导入完成：新增 0 条，跳过 0 条，失败 0 条", summary.message)
    }

    @Test
    fun `带 skills 时在旧文案后追加统计`() {
        val summary = ImportSummary(
            addedRecords = 3,
            skippedRecords = 1,
            failedRecords = 0,
            addedSkills = 2,
            skippedSkills = 4,
        )
        assertEquals(
            "导入完成：新增 3 条，跳过 1 条，失败 0 条，Skills 新增 2 条 / 跳过 4 条",
            summary.message,
        )
    }

    @Test
    fun `只有 skippedSkills 时也要追加`() {
        val summary = ImportSummary(
            addedRecords = 0,
            skippedRecords = 0,
            failedRecords = 0,
            addedSkills = 0,
            skippedSkills = 1,
        )
        assertEquals(
            "导入完成：新增 0 条，跳过 0 条，失败 0 条，Skills 新增 0 条 / 跳过 1 条",
            summary.message,
        )
    }

    @Test
    fun `默认参数让旧调用点无需改动`() {
        val legacy = ImportSummary(addedRecords = 1, skippedRecords = 0, failedRecords = 0)
        assertEquals(0, legacy.addedSkills)
        assertEquals(0, legacy.skippedSkills)
    }
}
