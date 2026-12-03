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
 * 备份导入统计（FR-BACKUP-07）。
 */
data class ImportSummary(
    val addedRecords: Int,
    val skippedRecords: Int,
    val failedRecords: Int,
) {
    val message: String
        get() = "导入完成：新增 $addedRecords 条，跳过 $skippedRecords 条，失败 $failedRecords 条"
}
