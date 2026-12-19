package com.lirecord.note.data.backup

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.lirecord.note.data.local.RecordImageUrls
import com.lirecord.note.data.local.database.LiRecordDatabase
import com.lirecord.note.domain.repository.BackupExporter

import com.lirecord.note.data.local.entity.AlbumEntity
import com.lirecord.note.data.local.entity.CategoryEntity
import com.lirecord.note.data.local.entity.CreationRecordEntity
import com.lirecord.note.data.local.entity.PromptEntity
import com.lirecord.note.data.local.entity.SkillEntity
import com.lirecord.note.domain.model.ImageRef
import com.lirecord.note.domain.model.KeywordKind
import com.lirecord.note.domain.model.PROMPT_TITLE_MAX
import com.lirecord.note.domain.model.PromptInput
import com.lirecord.note.domain.model.PromptValidator
import com.lirecord.note.domain.model.RecordType
import com.lirecord.note.domain.model.SkillInput
import com.lirecord.note.domain.model.SkillValidator
import com.lirecord.note.domain.repository.ImportSummary
import com.lirecord.note.domain.validation.NameValidator
import com.lirecord.note.domain.validation.RecordValidator
import com.lirecord.note.domain.model.MAX_IMAGES
import com.lirecord.note.domain.model.RecordInput
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.ByteArrayOutputStream
import java.time.Instant

/**
 * 本地 JSON 备份（FR-BACKUP-01～07 / 《02-技术方案》9）。
 *
 * - 导出：读取快照 → 序列化 → 通过系统文档 URI 写入。
 * - 导入：限长读取 → 解析 → 逐项校验 → 单事务合并写入，异常整体回滚。
 */
class JsonBackupRepository(
    private val context: Context,
    private val database: LiRecordDatabase,
) : BackupExporter {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
    }

    override suspend fun exportTo(
        uri: Uri,
        scope: BackupScope,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val bundle = buildBundle(scope)
            val text = json.encodeToString(BackupBundle.serializer(), bundle)
            val stream = context.contentResolver.openOutputStream(uri, "wt")
                ?: throw BackupException("无法写入所选位置，请重新选择保存位置")
            stream.use { it.write(text.toByteArray(Charsets.UTF_8)) }
            Unit
        }
    }

    suspend fun importFrom(uri: Uri): Result<ImportSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val text = readLimitedText(uri)
            val bundle = try {
                json.decodeFromString(BackupBundle.serializer(), text)
            } catch (error: Exception) {
                throw BackupException("文件不是有效的 DSC-Record 备份 JSON")
            }
            if (bundle.formatVersion > BackupBundle.CURRENT_FORMAT_VERSION) {
                // 只拒绝「比本机更新」的格式；v1 旧备份没有 skills 段，按空集合继续导入
                throw BackupException("备份格式版本 ${bundle.formatVersion} 不受支持")
            }
            merge(bundle)
        }
    }

    /**
     * 按范围组装备份内容。
     *
     * 子集导出只保留命中的记录，以及这些记录引用到的分类与专辑，
     * 否则导入时会因为外键缺失被判定为结构错误。
     */
    private suspend fun buildBundle(scope: BackupScope): BackupBundle {
        val allCategories = database.categoryDao().getAllForBackup()
        val allAlbums = database.albumDao().getAllForBackup()
        val allRecords = database.recordDao().getAllForBackup()

        val records = when (scope) {
            BackupScope.All -> allRecords
            is BackupScope.SingleRecord -> allRecords.filter { it.id == scope.recordId }
            is BackupScope.Category -> allRecords.filter { it.categoryId == scope.categoryId }
            is BackupScope.Album -> allRecords.filter { it.albumId == scope.albumId }
        }
        if (scope != BackupScope.All && records.isEmpty()) {
            throw BackupException("这个范围里没有可导出的记录")
        }

        val usedCategoryIds = records.mapNotNull { it.categoryId }.toSet()
        val usedAlbumIds = records.mapNotNull { it.albumId }.toSet()
        val categories = if (scope == BackupScope.All) {
            allCategories
        } else {
            allCategories.filter { it.id in usedCategoryIds }
        }
        val albums = if (scope == BackupScope.All) {
            allAlbums
        } else {
            allAlbums.filter { it.id in usedAlbumIds }
        }

        // 用户按筛选/单项导出时只带相关记录，Skills 是全库概念，只在整库备份里出现
        val skills = if (scope == BackupScope.All) database.skillDao().getAllForBackup() else emptyList()
        // 提示词库同理：只在整库备份里出现，子集导出不带
        val prompts = if (scope == BackupScope.All) database.promptDao().getAllForBackup() else emptyList()

        return BackupBundle(
            formatVersion = BackupBundle.CURRENT_FORMAT_VERSION,
            exportedAt = Instant.now().toString(),
            categories = categories.map {
                BackupCategory(it.id, it.name, it.createdAt, it.updatedAt)
            },
            albums = albums.map {
                BackupAlbum(it.id, it.name, it.createdAt, it.updatedAt)
            },
            records = records.map { record ->
                // 本地图片的文件只在本机，备份带不走，用占位符标明「这里原本有张图」
                val extras = RecordImageUrls.decode(record.imageUrls)
                BackupRecord(
                    id = record.id,
                    recordType = record.recordType.name,
                    title = record.title,
                    contentUrl = record.contentUrl.toBackupUrl(1),
                    imageUrls = extras.mapIndexed { index, url -> url.toBackupUrl(index + 2) },
                    prompt = record.prompt,
                    categoryId = record.categoryId,
                    albumId = record.albumId,
                    createdAt = record.createdAt,
                    updatedAt = record.updatedAt,
                )
            },
            skills = skills.map { skill ->
                BackupSkill(
                    name = skill.name,
                    category = skill.category,
                    prompt = skill.prompt,
                    sourceUrl = skill.sourceUrl,
                    favorite = skill.favorite != 0,
                    pinnedAt = skill.pinnedAt,
                    createdAt = skill.createdAt,
                )
            },
            prompts = prompts.map { prompt ->
                BackupPrompt(
                    title = prompt.title,
                    kind = prompt.kind,
                    category = prompt.category,
                    prompt = prompt.prompt,
                    createdAt = prompt.createdAt,
                )
            },
        )
    }

    /**
     * 全程单事务。任何结构性错误抛出异常 → 整体回滚；
     * 单条记录字段不合法则计入 failed，不阻断其余记录导入。
     */
    private suspend fun merge(bundle: BackupBundle): ImportSummary {
        val categoryNames = LinkedHashMap<Long, String>()
        bundle.categories.forEach { category ->
            if (category.id <= 0) throw BackupException("备份中存在无效的分类 ID")
            val name = category.name.trim()
            if (NameValidator.validateCategoryName(name) != null) {
                throw BackupException("备份中存在无效的分类名称")
            }
            if (categoryNames.put(category.id, name) != null) {
                throw BackupException("备份中存在重复的分类 ID")
            }
        }

        val albumNames = LinkedHashMap<Long, String>()
        bundle.albums.forEach { album ->
            if (album.id <= 0) throw BackupException("备份中存在无效的专辑 ID")
            val name = album.name.trim()
            if (NameValidator.validateAlbumName(name) != null) {
                throw BackupException("备份中存在无效的专辑名称")
            }
            if (albumNames.put(album.id, name) != null) {
                throw BackupException("备份中存在重复的专辑 ID")
            }
        }

        var failed = 0
        val accepted = mutableListOf<BackupRecord>()
        bundle.records.forEach { record ->
            val type = when (record.recordType) {
                RecordType.IMAGE.name -> RecordType.IMAGE
                RecordType.VIDEO.name -> RecordType.VIDEO
                else -> null
            }
            val structurallyValid = type != null &&
                categoryNames.containsKey(record.categoryId) &&
                (record.albumId == null || albumNames.containsKey(record.albumId)) &&
                record.createdAt >= 0 &&
                record.updatedAt >= record.createdAt &&
                RecordValidator.validate(
                    RecordInput(
                        type = type,
                        title = record.title,
                        contentUrl = record.contentUrl,
                        prompt = record.prompt,
                        categoryId = record.categoryId,
                        albumId = record.albumId,
                    ),
                ).hasError.not()
            if (structurallyValid) accepted.add(record) else failed++
        }

        var added = 0
        var skipped = 0
        var addedSkills = 0
        var skippedSkills = 0
        var addedPrompts = 0
        var skippedPrompts = 0

        database.withTransaction {
            val categoryIds = HashMap<Long, Long>()
            categoryNames.forEach { (backupId, name) ->
                val existing = database.categoryDao().findByName(name)
                categoryIds[backupId] = existing?.id ?: database.categoryDao().insert(
                    CategoryEntity(
                        name = name,
                        createdAt = nowOrFallback(bundle, backupId, true),
                        updatedAt = nowOrFallback(bundle, backupId, true),
                    ),
                )
            }

            val albumIds = HashMap<Long, Long>()
            albumNames.forEach { (backupId, name) ->
                val existing = database.albumDao().findByName(name)
                albumIds[backupId] = existing?.id ?: database.albumDao().insert(
                    AlbumEntity(
                        name = name,
                        createdAt = nowOrFallback(bundle, backupId, false),
                        updatedAt = nowOrFallback(bundle, backupId, false),
                    ),
                )
            }

            accepted.forEach { record ->
                val categoryId = categoryIds[record.categoryId]
                    ?: throw BackupException("备份中的分类引用无效")
                val albumId = record.albumId?.let { albumIds[it] }
                val type = RecordType.fromStored(record.recordType)
                val duplicate = database.recordDao().countIdentical(
                    type = type.name,
                    title = record.title.trim(),
                    url = record.contentUrl.trim(),
                    prompt = record.prompt.trim(),
                    categoryId = categoryId,
                    albumId = albumId ?: -1L,
                    createdAt = record.createdAt,
                )
                if (duplicate > 0) {
                    skipped++
                } else {
                    database.recordDao().insert(
                        CreationRecordEntity(
                        recordType = type,
                        title = record.title.trim(),
                        contentUrl = record.contentUrl.trim(),
                        imageUrls = RecordImageUrls.encode(
                            record.imageUrls
                                .map { it.trim() }
                                .filter { it.isNotEmpty() }
                                .distinct()
                                .take(MAX_IMAGES - 1),
                        ),
                        prompt = record.prompt.trim(),
                            categoryId = categoryId,
                            albumId = albumId,
                            createdAt = record.createdAt,
                            updatedAt = record.updatedAt,
                        ),
                    )
                    added++
                }
            }

            // Skills 按 (name, prompt, sourceUrl) 去重，只增不改；
            // 字段不合法的条目直接跳过，不阻断其余 Skill 导入。
            val skillDao = database.skillDao()
            bundle.skills.forEach { skill ->
                val input = SkillInput(
                    name = skill.name,
                    category = skill.category,
                    prompt = skill.prompt,
                    sourceUrl = skill.sourceUrl,
                )
                if (SkillValidator.validate(input).hasError) {
                    skippedSkills++
                    return@forEach
                }
                val name = skill.name.trim()
                val category = skill.category.trim()
                val prompt = skill.prompt.trim()
                val source = skill.sourceUrl?.trim()?.takeIf { it.isNotEmpty() }
                if (skillDao.countDuplicate(name, prompt, source.orEmpty(), -1L) > 0) {
                    skippedSkills++
                    return@forEach
                }
                val createdAt = skill.createdAt?.takeIf { it >= 0 } ?: System.currentTimeMillis()
                skillDao.insert(
                    SkillEntity(
                        name = name,
                        category = category,
                        prompt = prompt,
                        sourceUrl = source,
                        favorite = if (skill.favorite) 1 else 0,
                        pinnedAt = skill.pinnedAt?.takeIf { it >= 0 },
                        createdAt = createdAt,
                        updatedAt = createdAt,
                    ),
                )
                addedSkills++
            }

            // 提示词按 (kind, category, prompt) 去重，只增不改；
            // 大类 / 子类无效或提示词为空的条目计入失败，不阻断其余提示词导入。
            val promptDao = database.promptDao()
            val seenPrompts = HashSet<String>()
            bundle.prompts.forEach { item ->
                val kind = KeywordKind.entries.firstOrNull { it.stored == item.kind }
                val category = item.category.trim()
                val title = item.title.trim().take(PROMPT_TITLE_MAX)
                val prompt = item.prompt.trim()
                if (kind == null || category.isEmpty() ||
                    PromptValidator.validate(
                        PromptInput(title = title, kind = kind, categoryCode = category, prompt = prompt),
                    ).hasError
                ) {
                    failed++
                    return@forEach
                }
                // 文件内重复与库内重复都跳过，避免同一份备份反复导入出现两遍
                val key = "${kind.stored}\u0000$category\u0000$prompt"
                if (!seenPrompts.add(key) ||
                    promptDao.countDuplicate(kind.stored, category, prompt, -1L) > 0
                ) {
                    skippedPrompts++
                    return@forEach
                }
                val createdAt = item.createdAt?.takeIf { it > 0 } ?: System.currentTimeMillis()
                promptDao.insert(
                    PromptEntity(
                        kind = kind.stored,
                        category = category,
                        title = title,
                        prompt = prompt,
                        createdAt = createdAt,
                        updatedAt = createdAt,
                    ),
                )
                addedPrompts++
            }
        }

        return ImportSummary(
            addedRecords = added,
            skippedRecords = skipped,
            failedRecords = failed,
            addedSkills = addedSkills,
            skippedSkills = skippedSkills,
            addedPrompts = addedPrompts,
            skippedPrompts = skippedPrompts,
        )
    }

    /** 本地图片在备份里统一换成占位符；网络链接原样保留。 */
    private fun String.toBackupUrl(index: Int): String = ImageRef.toBackupUrl(this, index)

    /** 分类/专辑时间缺失时回退到导入时刻，避免写入负数或倒序时间。 */
    private fun nowOrFallback(bundle: BackupBundle, backupId: Long, isCategory: Boolean): Long {
        val source = if (isCategory) {
            bundle.categories.firstOrNull { it.id == backupId }?.createdAt
        } else {
            bundle.albums.firstOrNull { it.id == backupId }?.createdAt
        }
        return source?.takeIf { it >= 0 } ?: System.currentTimeMillis()
    }

    private fun readLimitedText(uri: Uri): String {
        val input = context.contentResolver.openInputStream(uri)
            ?: throw BackupException("无法读取所选文件")
        input.use { stream ->
            val buffer = ByteArrayOutputStream()
            val chunk = ByteArray(64 * 1024)
            var total = 0L
            while (true) {
                val read = stream.read(chunk)
                if (read < 0) break
                total += read
                if (total > MAX_BYTES) {
                    throw BackupException("备份文件超过 ${MAX_BYTES / 1024 / 1024} MB，已停止读取")
                }
                buffer.write(chunk, 0, read)
            }
            return buffer.toString("UTF-8")
        }
    }

    private companion object {
        const val MAX_BYTES = 8L * 1024 * 1024
    }
}
