package com.lirecord.note.domain.repository

import com.lirecord.note.domain.model.Skill
import com.lirecord.note.domain.model.SkillCategoryCount
import com.lirecord.note.domain.model.SkillInput
import kotlinx.coroutines.flow.Flow

/** Skill 写操作结果，界面据此区分「重名提示词」「字段非法」与「成功」。 */
sealed interface SkillSaveResult {
    data class Success(val id: Long) : SkillSaveResult

    /** `name + prompt + sourceUrl` 与已有条目完全一致，不再写入。 */
    data object Duplicate : SkillSaveResult

    data class Invalid(val message: String) : SkillSaveResult

    data class Failure(val message: String) : SkillSaveResult
}

/**
 * Skills 的读写。列表用 Flow 订阅，写操作返回结果而不是抛异常。
 */
interface SkillRepository {

    /**
     * 列表流。类别过滤在数据库侧完成；[query] 按「名称 / 提示词 / 来源」模糊匹配，
     * 关键词（含多词 AND、非 ASCII 大小写）全部由
     * [com.lirecord.note.domain.model.SkillFilter] 在内存中过滤，避免 SQL LIKE 的大小写折叠差异。
     */
    fun observeSkills(category: String?, query: String = ""): Flow<List<Skill>>

    /** 全库类别分布：按条数降序、同数按名称升序。 */
    fun observeCategories(): Flow<List<SkillCategoryCount>>

    /** 总条数，用于标题副文案与首页统计。 */
    fun observeCount(): Flow<Int>

    suspend fun getSkill(id: Long): Skill?

    suspend fun add(input: SkillInput): SkillSaveResult

    suspend fun update(id: Long, input: SkillInput): SkillSaveResult

    suspend fun delete(id: Long): Boolean

    /** 置顶传当前时间，取消置顶清空。本次不做置顶条数上限。 */
    suspend fun setPinned(id: Long, pinned: Boolean): Boolean

    suspend fun setFavorite(id: Long, favorite: Boolean): Boolean

    /**
     * 导出 Skills 专属备份到 [uri]。
     *
     * 只含 Skills，与设置页的全量备份（分类 / 专辑 / 作品）无关，两者文件格式互不识别。
     *
     * @return 成功时带导出条数（可以为 0：空库也允许导出）。
     */
    suspend fun exportTo(uri: android.net.Uri): Result<Int>

    /**
     * 从 [uri] 导入 Skills 专属备份。
     *
     * 只增不改：按 `(name, prompt, sourceUrl)` 去重（含同一文件内的重复），
     * 收藏 / 置顶 / 创建时间等展示字段原样恢复。整批一个事务，任何一条写库失败整体回滚。
     */
    suspend fun importFrom(uri: android.net.Uri): Result<SkillImportSummary>

    /**
     * 首次安装或从旧版本升级后补种示例 Skill。
     *
     * 用 DataStore 的 `skills_seeded` 标记保证只种一次：用户删掉示例后不会再被加回来；
     * 老版本升级上来的空表也会补种一次。
     */
    suspend fun seedSampleIfNeeded()
}
