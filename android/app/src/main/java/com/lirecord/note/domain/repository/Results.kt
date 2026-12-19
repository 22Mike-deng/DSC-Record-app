package com.lirecord.note.domain.repository

/**
 * 分类 / 专辑写操作结果，用于界面区分“重名”“非法”与“成功”。
 */
sealed interface SaveResult {
    data class Success(val id: Long) : SaveResult
    data object DuplicateName : SaveResult
    data class Invalid(val message: String) : SaveResult
    data class Failure(val message: String) : SaveResult
}

sealed interface DeleteCategoryResult {
    data object Success : DeleteCategoryResult
    data class HasRecords(val recordCount: Int) : DeleteCategoryResult
    data class Failure(val message: String) : DeleteCategoryResult
}

sealed interface DeleteAlbumResult {
    data object Success : DeleteAlbumResult
    data class Failure(val message: String) : DeleteAlbumResult
}

/** 置顶 / 取消置顶结果，上限按「类型」分别计算。 */
sealed interface PinResult {
    data object Success : PinResult
    data class LimitReached(val limit: Int) : PinResult
    data class Failure(val message: String) : PinResult
}

/**
 * Skills 专属备份（[SkillRepository.importFrom]）的导入统计。
 *
 * 与全量备份的 [ImportSummary] 分开：Skills 备份只含 Skills，
 * 文案里不该出现「记录」这类与本次操作无关的字眼。
 */
data class SkillImportSummary(
    val added: Int,
    val skipped: Int,
    val failed: Int,
) {
    val message: String
        get() {
            val base = "导入完成：新增 $added 条，跳过 $skipped 条重复"
            // 全部成功时不提「失败」，避免无意义的尾缀吓到用户
            return if (failed == 0) base else "$base，失败 $failed 条"
        }
}

/**
 * 提示词写操作结果，界面据此区分「同子类重复」「字段非法」与「成功」。
 */
sealed interface PromptSaveResult {
    data class Success(val id: Long) : PromptSaveResult

    /** 同一 `(kind, category, prompt)` 已存在，不再写入。 */
    data object Duplicate : PromptSaveResult

    data class Invalid(val message: String) : PromptSaveResult

    data class Failure(val message: String) : PromptSaveResult
}

/**
 * 提示词库专属备份（[PromptRepository.importFrom]）的导入统计。
 *
 * 与应用全量备份的 [ImportSummary] 分开：提示词备份只含提示词，
 * 文案里用「提示词」作量词，用户才知道这次导入的是什么。
 */
data class PromptImportSummary(
    val added: Int,
    val skipped: Int,
    val failed: Int,
) {
    val message: String
        get() {
            val base = "导入完成：新增 $added 条提示词，跳过 $skipped 条重复"
            return if (failed == 0) base else "$base，失败 $failed 条"
        }
}

/**
 * 备份导入统计（FR-BACKUP-07）。
 *
 * [addedSkills] / [skippedSkills] / [addedPrompts] / [skippedPrompts] 默认为 0：
 * 旧备份（v1 没有 skills 段、v2 没有 prompts 段）导入后文案保持逐字不变。
 */
data class ImportSummary(
    val addedRecords: Int,
    val skippedRecords: Int,
    val failedRecords: Int,
    val addedSkills: Int = 0,
    val skippedSkills: Int = 0,
    val addedPrompts: Int = 0,
    val skippedPrompts: Int = 0,
) {
    val message: String
        get() {
            val base = "导入完成：新增 $addedRecords 条，跳过 $skippedRecords 条，失败 $failedRecords 条"
            // 只有备份里确实带 Skills 时才追加，避免旧备份的提示变长
            val withSkills = if (addedSkills + skippedSkills == 0) {
                base
            } else {
                "$base，Skills 新增 $addedSkills 条 / 跳过 $skippedSkills 条"
            }
            // 同理：v2 及以前的备份没有 prompts 段，文案不能多出尾巴
            return if (addedPrompts + skippedPrompts == 0) {
                withSkills
            } else {
                "$withSkills，提示词新增 $addedPrompts 条 / 跳过 $skippedPrompts 条"
            }
        }
}
