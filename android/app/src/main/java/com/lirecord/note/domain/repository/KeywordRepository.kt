package com.lirecord.note.domain.repository

import android.net.Uri
import com.lirecord.note.domain.model.Keyword
import com.lirecord.note.domain.model.KeywordKind
import kotlinx.coroutines.flow.Flow

/** 词云库关键词的读写与备份。 */
interface KeywordRepository {

    fun observe(kind: KeywordKind, categoryCode: String): Flow<List<Keyword>>

    /** 整个大类的关键词，供搜索使用。 */
    fun observeKind(kind: KeywordKind): Flow<List<Keyword>>

    fun observeCount(kind: KeywordKind, categoryCode: String): Flow<Int>

    /** 当前子类已有关键词，用于导入前算重复。 */
    suspend fun existingTexts(kind: KeywordKind, categoryCode: String): List<String>

    /** @return false 表示已存在（被去重）。 */
    suspend fun add(kind: KeywordKind, categoryCode: String, text: String): Boolean

    /** @return 实际写入条数（重复项不计）。 */
    suspend fun addAll(kind: KeywordKind, categoryCode: String, texts: List<String>): Int

    suspend fun delete(id: Long)

    /** 批量删除（多选删除用），返回实际删除条数。 */
    suspend fun deleteAll(ids: List<Long>): Int

    suspend fun clearCategory(kind: KeywordKind, categoryCode: String): Int

    suspend fun exportTo(uri: Uri): Result<Int>

    /** @return 新增条数。 */
    suspend fun importFrom(uri: Uri): Result<Int>
}
