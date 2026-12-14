package com.lirecord.note.data.repository

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.lirecord.note.data.backup.SkillsBackupCodec
import com.lirecord.note.data.backup.SkillsBackupItem
import com.lirecord.note.data.local.database.LiRecordDatabase
import com.lirecord.note.data.local.datastore.SkillsSeedStore
import com.lirecord.note.data.local.entity.SkillEntity
import com.lirecord.note.data.local.toDomain
import com.lirecord.note.domain.model.Skill
import com.lirecord.note.domain.model.SkillCategoryCount
import com.lirecord.note.domain.model.SkillFilter
import com.lirecord.note.domain.model.SkillInput
import com.lirecord.note.domain.model.SkillValidator
import com.lirecord.note.domain.repository.SkillImportSummary
import com.lirecord.note.domain.repository.SkillRepository
import com.lirecord.note.domain.repository.SkillSaveResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

private const val SAMPLE_NAME = "漫剧老李 Skill"
private const val SAMPLE_CATEGORY = "视频"
private const val SAMPLE_PROMPT = "安装这个skill：https://github.com/lixiaoxiao9888-create/manju-laoli-skill.git"
private const val SAMPLE_SOURCE = "https://github.com/lixiaoxiao9888-create/manju-laoli-skill.git"

/** Skills 备份上限：几百条提示词最多几百 KB，4 MB 足够，超出说明选错了文件。 */
private const val BACKUP_MAX_BYTES = 4L * 1024 * 1024

class OfflineSkillRepository(
    private val context: Context,
    private val database: LiRecordDatabase,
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

    /**
     * 导出 Skills 专属备份。
     *
     * 空库也允许导出（导出 0 条）：用户需要一个「占位文件」确认备份路径可用，
     * 而禁用入口反而让人以为功能坏了。
     */
    override suspend fun exportTo(uri: Uri): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val skills = dao.getAllForBackup().map { it.toDomain() }
            val text = SkillsBackupCodec.encode(skills)
            val stream = context.contentResolver.openOutputStream(uri, "wt")
                ?: throw IllegalStateException("无法写入所选位置，请重新选择保存位置")
            stream.use { it.write(text.toByteArray(Charsets.UTF_8)) }
            skills.size
        }
    }

    /**
     * 导入 Skills 专属备份：校验 → 文件内去重 → 库内去重 → 插入。
     *
     * 整批包一个事务：Skills 备份是「一次性恢复」，中途失败留下半份数据，
     * 用户重试时会看到大量「跳过重复」，反而搞不清到底导了什么。
     */
    override suspend fun importFrom(uri: Uri): Result<SkillImportSummary> =
        withContext(Dispatchers.IO) {
            runCatching {
                val raw = readLimitedText(uri)
                val items = SkillsBackupCodec.decode(raw)
                // 文件内重复也要拦住，否则同一份备份里抄两遍就会插两条
                val seen = HashSet<String>()
                database.withTransaction {
                    val now = System.currentTimeMillis()
                    var added = 0
                    var skipped = 0
                    var failed = 0
                    items.forEach { item ->
                        val cleaned = clean(item) ?: run { failed++; return@forEach }
                        if (!seen.add(cleaned.key)) {
                            skipped++
                            return@forEach
                        }
                        if (dao.countDuplicate(cleaned.name, cleaned.prompt, cleaned.source.orEmpty(), -1L) > 0) {
                            skipped++
                            return@forEach
                        }
                        dao.insert(
                            SkillEntity(
                                name = cleaned.name,
                                category = cleaned.category,
                                prompt = cleaned.prompt,
                                sourceUrl = cleaned.source,
                                favorite = if (item.favorite) 1 else 0,
                                // 置顶不做上限，时间原样恢复，排序结果与导出端一致
                                pinnedAt = item.pinnedAt,
                                // 缺省 / 0 视为旧文件，按导入时刻补齐，否则列表会排到 1970 年
                                createdAt = item.createdAt?.takeIf { it > 0 } ?: now,
                                updatedAt = now,
                            ),
                        )
                        added++
                    }
                    SkillImportSummary(added = added, skipped = skipped, failed = failed)
                }
            }
        }

    /** 按导入规则清洗一条备份数据；字段非法（超长、空名称等）返回 null 由调用方计入失败。 */
    private fun clean(item: SkillsBackupItem): CleanedSkill? {
        val name = item.name.trim()
        val category = item.category.trim()
        // 提示词只去首尾空白，内部换行与缩进必须原样保留
        val prompt = item.prompt.trim()
        val source = item.sourceUrl?.trim()?.takeIf { it.isNotEmpty() }
        val errors = SkillValidator.validate(
            SkillInput(name = name, category = category, prompt = prompt, sourceUrl = source),
        )
        if (errors.hasError) return null
        return CleanedSkill(
            name = name,
            category = category,
            prompt = prompt,
            source = source,
            key = "$name\u0000$prompt\u0000${source.orEmpty()}",
        )
    }

    private data class CleanedSkill(
        val name: String,
        val category: String,
        val prompt: String,
        val source: String?,
        val key: String,
    )

    /**
     * 读取备份文件，超过 [BACKUP_MAX_BYTES] 立即中止。
     *
     * 边读边计数而不是先读全量：用户选成几百 MB 的视频时，
     * 一次性 `readBytes` 会把内存撑爆，提示也来得太晚。
     */
    private fun readLimitedText(uri: Uri): String {
        val input = context.contentResolver.openInputStream(uri)
            ?: throw IllegalStateException("无法读取所选文件")
        input.use { stream ->
            val buffer = ByteArrayOutputStream()
            val chunk = ByteArray(64 * 1024)
            var total = 0L
            while (true) {
                val read = stream.read(chunk)
                if (read < 0) break
                total += read
                if (total > BACKUP_MAX_BYTES) {
                    throw IllegalStateException(
                        "备份文件过大（上限 ${BACKUP_MAX_BYTES / 1024 / 1024} MB），请确认选的是 Skills 备份",
                    )
                }
                buffer.write(chunk, 0, read)
            }
            return buffer.toString("UTF-8")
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
