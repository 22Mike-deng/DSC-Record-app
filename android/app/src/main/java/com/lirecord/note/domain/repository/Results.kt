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
 * 备份导入统计（FR-BACKUP-07）。
 *
 * [addedSkills] / [skippedSkills] 默认为 0，旧备份（v1，没有 skills 段）导入后文案保持原样。
 */
data class ImportSummary(
    val addedRecords: Int,
    val skippedRecords: Int,
    val failedRecords: Int,
    val addedSkills: Int = 0,
    val skippedSkills: Int = 0,
) {
    val message: String
        get() {
            val base = "导入完成：新增 $addedRecords 条，跳过 $skippedRecords 条，失败 $failedRecords 条"
            // 只有备份里确实带 Skills 时才追加，避免旧备份的提示变长
            return if (addedSkills + skippedSkills == 0) {
                base
            } else {
                "$base，Skills 新增 $addedSkills 条 / 跳过 $skippedSkills 条"
            }
        }
}
