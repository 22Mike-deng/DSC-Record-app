package com.lirecord.note.domain.repository

import android.net.Uri
import com.lirecord.note.domain.model.KeywordKind
import com.lirecord.note.domain.model.Prompt
import com.lirecord.note.domain.model.PromptInput
import kotlinx.coroutines.flow.Flow

/**
 * 提示词库的读写与专属备份。
 *
 * 与 [KeywordRepository] 完全分开：提示词是整段保存的模板，
 * 有自己的子类目录与备份格式，两者数据互不混用。
 */
interface PromptRepository {

    /** 当前子类的提示词，按更新时间倒序。 */
    fun observe(kind: KeywordKind, categoryCode: String): Flow<List<Prompt>>

    /** 整个大类的提示词，供跨子类搜索使用。 */
    fun observeKind(kind: KeywordKind): Flow<List<Prompt>>

    suspend fun getPrompt(id: Long): Prompt?

    suspend fun add(input: PromptInput): PromptSaveResult

    suspend fun update(id: Long, input: PromptInput): PromptSaveResult

    suspend fun delete(id: Long): Boolean

    /** 多选删除，返回实际删除条数。 */
    suspend fun deleteAll(ids: Set<Long>): Int

    /** 清空某子类，返回实际删除条数。 */
    suspend fun clearCategory(kind: KeywordKind, categoryCode: String): Int

    suspend fun countCategory(kind: KeywordKind, categoryCode: String): Int

    /**
     * 导出提示词库专属备份（全库所有大类，空库也允许导出 0 条）。
     *
     * @return 成功时带导出条数。
     */
    suspend fun exportTo(uri: Uri): Result<Int>

    /**
     * 导入提示词库专属备份：校验 → 文件内去重 → 库内去重 → 整批事务写入。
     *
     * 只增不改；去重键为 `(kind, category, prompt)`。
     */
    suspend fun importFrom(uri: Uri): Result<PromptImportSummary>
}
