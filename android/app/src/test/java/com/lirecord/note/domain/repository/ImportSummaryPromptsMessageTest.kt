package com.lirecord.note.domain.repository

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 全量备份 v3 新增 `addedPrompts` / `skippedPrompts` 后的文案兼容约束。
 *
 * v1 / v2 旧备份没有 `prompts` 段，导入后提示必须与 1.2.1 **逐字一致**；
 * 只有备份里真的带提示词时才追加「提示词」统计，且必须排在 Skills 统计之后。
 */
class ImportSummaryPromptsMessageTest {

    @Test
    fun `没有 prompts 时文案与 1_2_1 逐字一致`() {
        val summary = ImportSummary(addedRecords = 3, skippedRecords = 1, failedRecords = 2)
        assertEquals("导入完成：新增 3 条，跳过 1 条，失败 2 条", summary.message)
    }

    @Test
    fun `显式把 prompts 计数写成 0 也不追加后缀`() {
        val summary = ImportSummary(
            addedRecords = 3,
            skippedRecords = 1,
            failedRecords = 2,
            addedPrompts = 0,
            skippedPrompts = 0,
        )
        assertEquals("导入完成：新增 3 条，跳过 1 条，失败 2 条", summary.message)
    }

    @Test
    fun `只有 skills 的 v2 文案仍然逐字不变`() {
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
    fun `带 prompts 时在末尾追加提示词统计`() {
        val summary = ImportSummary(
            addedRecords = 3,
            skippedRecords = 1,
            failedRecords = 0,
            addedPrompts = 5,
            skippedPrompts = 2,
        )
        assertEquals(
            "导入完成：新增 3 条，跳过 1 条，失败 0 条，提示词新增 5 条 / 跳过 2 条",
            summary.message,
        )
    }

    @Test
    fun `同时带 skills 与 prompts 时提示词排在 Skills 之后`() {
        val summary = ImportSummary(
            addedRecords = 0,
            skippedRecords = 0,
            failedRecords = 0,
            addedSkills = 1,
            skippedSkills = 2,
            addedPrompts = 3,
            skippedPrompts = 4,
        )
        assertEquals(
            "导入完成：新增 0 条，跳过 0 条，失败 0 条，Skills 新增 1 条 / 跳过 2 条，提示词新增 3 条 / 跳过 4 条",
            summary.message,
        )
    }

    @Test
    fun `只有 skippedPrompts 时也要追加`() {
        val summary = ImportSummary(
            addedRecords = 0,
            skippedRecords = 0,
            failedRecords = 0,
            addedPrompts = 0,
            skippedPrompts = 1,
        )
        assertEquals(
            "导入完成：新增 0 条，跳过 0 条，失败 0 条，提示词新增 0 条 / 跳过 1 条",
            summary.message,
        )
    }

    @Test
    fun `默认参数让旧调用点无需改动`() {
        val legacy = ImportSummary(addedRecords = 1, skippedRecords = 0, failedRecords = 0)
        assertEquals(0, legacy.addedPrompts)
        assertEquals(0, legacy.skippedPrompts)
    }

    // ---------------------------------------------------------------- 提示词库专属备份文案

    @Test
    fun `提示词库备份的文案不出现记录字样`() {
        val summary = PromptImportSummary(added = 2, skipped = 1, failed = 0)

        assertEquals("导入完成：新增 2 条提示词，跳过 1 条重复", summary.message)
    }

    @Test
    fun `提示词库备份有失败时追加失败条数`() {
        val summary = PromptImportSummary(added = 0, skipped = 0, failed = 3)

        assertEquals("导入完成：新增 0 条提示词，跳过 0 条重复，失败 3 条", summary.message)
    }
}
