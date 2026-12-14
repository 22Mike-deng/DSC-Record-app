package com.lirecord.note.data.repository

import com.lirecord.note.data.local.database.LiRecordDatabase
import com.lirecord.note.data.local.datastore.SkillsSeedStore
import com.lirecord.note.data.local.entity.SkillEntity
import com.lirecord.note.data.local.toDomain
import com.lirecord.note.domain.model.Skill
import com.lirecord.note.domain.model.SkillCategoryCount
import com.lirecord.note.domain.model.SkillFilter
import com.lirecord.note.domain.model.SkillInput
import com.lirecord.note.domain.model.SkillValidator
import com.lirecord.note.domain.repository.SkillRepository
import com.lirecord.note.domain.repository.SkillSaveResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private const val SAMPLE_NAME = "漫剧老李 Skill"
private const val SAMPLE_CATEGORY = "视频"
private const val SAMPLE_PROMPT = "安装这个skill：https://github.com/lixiaoxiao9888-create/manju-laoli-skill.git"
private const val SAMPLE_SOURCE = "https://github.com/lixiaoxiao9888-create/manju-laoli-skill.git"

class OfflineSkillRepository(
    database: LiRecordDatabase,
    private val seedStore: SkillsSeedStore,
) : SkillRepository {

    private val dao = database.skillDao()

    /**
     * 补种互斥锁。
     *
     * Application 启动与 Skills 页面进入都会触发一次补种，若两者同时判断「未种过 + 表为空」，
     * 就会插出两条示例。容器里只有这一个仓储实例，用 Mutex 串行化即可彻底避免。
     */
    private val seedMutex = Mutex()

    override fun observeSkills(category: String?, query: String): Flow<List<Skill>> =
        dao.observeSkills(category)
            .map { rows -> rows.map { it.toDomain() } }
            // 关键词全部交给 SkillFilter：SQLite 的 LIKE 只折叠 ASCII 大小写（Ärger / ärger 搜不到），
            // 多词 AND 也无法用单个 LIKE 表达。Skills 只有几百条，全量过滤代价可忽略，语义还只有一处。
            .map { skills -> SkillFilter.filter(skills, query) }

    override fun observeCategories(): Flow<List<SkillCategoryCount>> =
        dao.observeCategories().map { rows -> rows.map { it.toDomain() } }

    override fun observeCount(): Flow<Int> = dao.observeCount()

    override suspend fun getSkill(id: Long): Skill? = dao.getById(id)?.toDomain()

    override suspend fun add(input: SkillInput): SkillSaveResult = save(input, existing = null)

    override suspend fun update(id: Long, input: SkillInput): SkillSaveResult {
        val existing = dao.getById(id)
            ?: return SkillSaveResult.Failure("Skill 不存在或已被删除")
        return save(input, existing)
    }

    override suspend fun delete(id: Long): Boolean = try {
        dao.deleteById(id) > 0
    } catch (error: Exception) {
        false
    }

    override suspend fun setPinned(id: Long, pinned: Boolean): Boolean = try {
        val current = dao.getById(id)
        // 已置顶时保持原置顶顺序，不刷新时间，避免列表无谓跳动
        val pinnedAt = when {
            current == null -> return false
            !pinned -> null
            current.pinnedAt != null -> current.pinnedAt
            else -> System.currentTimeMillis()
        }
        dao.setPinnedAt(id, pinnedAt) > 0
    } catch (error: Exception) {
        false
    }

    override suspend fun setFavorite(id: Long, favorite: Boolean): Boolean = try {
        dao.setFavorite(id, if (favorite) 1 else 0) > 0
    } catch (error: Exception) {
        false
    }

    override suspend fun seedSampleIfNeeded() {
        if (seedStore.isSeeded()) return
        seedMutex.withLock {
            // 拿锁后再确认一次：并发的另一个调用可能刚刚种完
            if (seedStore.isSeeded()) return
            runCatching {
                // 表里已经有内容说明用户自己先建过，不打扰；标记仍然要写，避免以后误种
                if (dao.countAll() == 0) {
                    val now = System.currentTimeMillis()
                    dao.insert(
                        SkillEntity(
                            name = SAMPLE_NAME,
                            category = SAMPLE_CATEGORY,
                            prompt = SAMPLE_PROMPT,
                            sourceUrl = SAMPLE_SOURCE,
                            favorite = 0,
                            pinnedAt = null,
                            createdAt = now,
                            updatedAt = now,
                        ),
                    )
                }
                seedStore.markSeeded()
            }
        }
    }

    /** 新增与编辑共用的写入路径：校验 → 去重 → 落库。 */
    private suspend fun save(input: SkillInput, existing: SkillEntity?): SkillSaveResult {
        val errors = SkillValidator.validate(input)
        if (errors.hasError) {
            return SkillSaveResult.Invalid(errors.firstMessage ?: "请检查输入内容")
        }
        val name = input.name.trim()
        val category = input.category.trim()
        // 提示词只去首尾空白，内部换行与缩进原样保留
        val prompt = input.prompt.trim()
        val source = input.sourceUrl?.trim()?.takeIf { it.isNotEmpty() }

        return try {
            val excludeId = existing?.id ?: -1L
            if (dao.countDuplicate(name, prompt, source.orEmpty(), excludeId) > 0) {
                return SkillSaveResult.Duplicate
            }
            val now = System.currentTimeMillis()
            if (existing == null) {
                val id = dao.insert(
                    SkillEntity(
                        name = name,
                        category = category,
                        prompt = prompt,
                        sourceUrl = source,
                        favorite = 0,
                        pinnedAt = null,
                        createdAt = now,
                        updatedAt = now,
                    ),
                )
                SkillSaveResult.Success(id)
            } else {
                dao.update(
                    existing.copy(
                        name = name,
                        category = category,
                        prompt = prompt,
                        sourceUrl = source,
                        updatedAt = now,
                    ),
                )
                SkillSaveResult.Success(existing.id)
            }
        } catch (error: Exception) {
            SkillSaveResult.Failure("保存失败，请重试")
        }
    }
}
