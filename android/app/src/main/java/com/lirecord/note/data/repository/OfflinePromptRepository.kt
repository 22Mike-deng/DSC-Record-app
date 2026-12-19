package com.lirecord.note.data.repository

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.lirecord.note.data.backup.PromptBackupCodec
import com.lirecord.note.data.local.database.LiRecordDatabase
import com.lirecord.note.data.local.entity.PromptEntity
import com.lirecord.note.data.local.toDomain
import com.lirecord.note.domain.model.KeywordKind
import com.lirecord.note.domain.model.PROMPT_TITLE_MAX
import com.lirecord.note.domain.model.Prompt
import com.lirecord.note.domain.model.PromptFilter
import com.lirecord.note.domain.model.PromptInput
import com.lirecord.note.domain.model.PromptValidator
import com.lirecord.note.domain.repository.PromptImportSummary
import com.lirecord.note.domain.repository.PromptRepository
import com.lirecord.note.domain.repository.PromptSaveResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

/** 提示词库备份上限：与 Skills 备份一致，4 MB 足够几千条提示词，超出说明选错了文件。 */
private const val PROMPT_BACKUP_MAX_BYTES = 4L * 1024 * 1024

/**
 * 提示词库的本地实现（Room + SAF）。
 *
 * 列表过滤全部交给 [PromptFilter]：SQLite LIKE 只折叠 ASCII 大小写，
 * 多词 AND 也无法用单个 LIKE 表达；提示词数量级不大，内存过滤语义只有一处。
 */
class OfflinePromptRepository(
    private val context: Context,
    private val database: LiRecordDatabase,
) : PromptRepository {

    private val dao = database.promptDao()

    override fun observe(kind: KeywordKind, categoryCode: String): Flow<List<Prompt>> =
        dao.observe(kind.stored, categoryCode).map { rows -> rows.map { it.toDomain() } }

    override fun observeKind(kind: KeywordKind): Flow<List<Prompt>> =
        dao.observeKind(kind.stored).map { rows -> rows.map { it.toDomain() } }

    override suspend fun getPrompt(id: Long): Prompt? = dao.getById(id)?.toDomain()

    override suspend fun add(input: PromptInput): PromptSaveResult = save(input, existing = null)

    override suspend fun update(id: Long, input: PromptInput): PromptSaveResult {
        val existing = dao.getById(id)
            ?: return PromptSaveResult.Failure("提示词不存在或已被删除")
        return save(input, existing)
    }

    override suspend fun delete(id: Long): Boolean = try {
        dao.deleteById(id) > 0
    } catch (error: Exception) {
        false
    }

    override suspend fun deleteAll(ids: Set<Long>): Int = withContext(Dispatchers.IO) {
        if (ids.isEmpty()) {
            0
        } else {
            runCatching { dao.deleteByIds(ids.toList()) }.getOrDefault(0)
        }
    }

    override suspend fun clearCategory(kind: KeywordKind, categoryCode: String): Int =
        dao.clearCategory(kind.stored, categoryCode)

    override suspend fun countCategory(kind: KeywordKind, categoryCode: String): Int =
        dao.countCategory(kind.stored, categoryCode)

    /**
     * 导出提示词库专属备份。
     *
     * 全库所有大类一起导出（与当前 Tab 的筛选无关）；空库也允许导出 0 条，
     * 用户需要一个占位文件确认备份路径可用。
     */
    override suspend fun exportTo(uri: Uri): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val prompts = dao.getAllForBackup().map { it.toDomain() }
            val text = PromptBackupCodec.encode(prompts)
            val stream = context.contentResolver.openOutputStream(uri, "wt")
                ?: throw IllegalStateException("无法写入所选位置，请重新选择保存位置")
            stream.use { it.write(text.toByteArray(Charsets.UTF_8)) }
            prompts.size
        }
    }

    /**
     * 导入提示词库专属备份：校验 → 文件内去重 → 库内去重 → 整批事务写入。
     *
     * 整批包一个事务：中途写库失败整体回滚，不留下半份数据。
     * 提示词库没有 seed 标记，导入不会改动任何其他状态。
     */
    override suspend fun importFrom(uri: Uri): Result<PromptImportSummary> =
        withContext(Dispatchers.IO) {
            runCatching {
                val raw = readLimitedText(uri)
                val items = PromptBackupCodec.decode(raw)
                // 文件内重复也要拦住，否则同一份备份里抄两遍就会插两条
                val seen = HashSet<String>()
                database.withTransaction {
                    val now = System.currentTimeMillis()
                    var added = 0
                    var skipped = 0
                    var failed = 0
                    items.forEach { item ->
                        val cleaned = clean(item)
                        if (cleaned == null) {
                            failed++
                            return@forEach
                        }
                        if (!seen.add(cleaned.key)) {
                            skipped++
                            return@forEach
                        }
                        if (dao.countDuplicate(cleaned.kind, cleaned.category, cleaned.prompt, -1L) > 0) {
                            skipped++
                            return@forEach
                        }
                        dao.insert(
                            PromptEntity(
                                kind = cleaned.kind,
                                category = cleaned.category,
                                title = cleaned.title,
                                prompt = cleaned.prompt,
                                // 缺省 / 非正数视为旧文件，按导入时刻补齐，否则列表会排到 1970 年
                                createdAt = item.createdAt?.takeIf { it > 0 } ?: now,
                                updatedAt = now,
                            ),
                        )
                        added++
                    }
                    PromptImportSummary(added = added, skipped = skipped, failed = failed)
                }
            }
        }

    /**
     * 按导入规则清洗一条备份数据。
     *
     * 无法识别的大类、空子类、空提示词或超长提示词都返回 null（计入失败）；
     * 标题超长直接裁剪到上限，提示词只去首尾空白、内部换行原样保留。
     */
    private fun clean(item: com.lirecord.note.data.backup.PromptBackupItem): CleanedPrompt? {
        val kind = KeywordKind.entries.firstOrNull { it.stored == item.kind } ?: return null
        val category = item.category.trim()
        if (category.isEmpty()) return null
        val title = item.title.trim().take(PROMPT_TITLE_MAX)
        // 提示词只去首尾空白，内部换行与缩进必须原样保留
        val prompt = item.prompt.trim()
        val errors = PromptValidator.validate(
            PromptInput(title = title, kind = kind, categoryCode = category, prompt = prompt),
        )
        if (errors.hasError) return null
        return CleanedPrompt(
            kind = kind.stored,
            category = category,
            title = title,
            prompt = prompt,
            key = "${kind.stored}\u0000$category\u0000$prompt",
        )
    }

    private data class CleanedPrompt(
        val kind: String,
        val category: String,
        val title: String,
        val prompt: String,
        val key: String,
    )

    /**
     * 读取备份文件，超过 [PROMPT_BACKUP_MAX_BYTES] 立即中止。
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
                if (total > PROMPT_BACKUP_MAX_BYTES) {
                    throw IllegalStateException(
                        "备份文件过大（上限 ${PROMPT_BACKUP_MAX_BYTES / 1024 / 1024} MB），请确认选的是提示词库备份",
                    )
                }
                buffer.write(chunk, 0, read)
            }
            return buffer.toString("UTF-8")
        }
    }

    /** 新增与编辑共用的写入路径：校验 → 去重 → 落库。 */
    private suspend fun save(input: PromptInput, existing: PromptEntity?): PromptSaveResult {
        val errors = PromptValidator.validate(input)
        if (errors.hasError) {
            return PromptSaveResult.Invalid(errors.firstMessage ?: "请检查输入内容")
        }
        // 标题超长已在上面拦住，这里再 take 一次兜底；提示词只去首尾空白
        val title = input.title.trim().take(PROMPT_TITLE_MAX)
        val prompt = input.prompt.trim()
        val category = input.categoryCode.trim()

        return try {
            val excludeId = existing?.id ?: -1L
            if (dao.countDuplicate(input.kind.stored, category, prompt, excludeId) > 0) {
                return PromptSaveResult.Duplicate
            }
            val now = System.currentTimeMillis()
            if (existing == null) {
                val id = dao.insert(
                    PromptEntity(
                        kind = input.kind.stored,
                        category = category,
                        title = title,
                        prompt = prompt,
                        createdAt = now,
                        updatedAt = now,
                    ),
                )
                PromptSaveResult.Success(id)
            } else {
                dao.update(
                    existing.copy(
                        kind = input.kind.stored,
                        category = category,
                        title = title,
                        prompt = prompt,
                        updatedAt = now,
                    ),
                )
                PromptSaveResult.Success(existing.id)
            }
        } catch (error: Exception) {
            PromptSaveResult.Failure("保存失败，请重试")
        }
    }
}
