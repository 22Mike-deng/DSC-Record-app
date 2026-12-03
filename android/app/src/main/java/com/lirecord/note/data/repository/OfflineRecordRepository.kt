package com.lirecord.note.data.repository

import com.lirecord.note.data.local.RecordImageUrls
import com.lirecord.note.data.image.LocalImageStore
import com.lirecord.note.data.local.database.LiRecordDatabase
import com.lirecord.note.data.local.entity.CreationRecordEntity
import com.lirecord.note.data.local.toDomain
import com.lirecord.note.domain.model.MAX_IMAGES
import com.lirecord.note.domain.model.MAX_PINNED
import com.lirecord.note.domain.model.RecordCounts
import com.lirecord.note.domain.model.RecordDetails
import com.lirecord.note.domain.model.RecordInput
import com.lirecord.note.domain.model.RecordQuery
import com.lirecord.note.domain.model.RecordType
import com.lirecord.note.domain.repository.PinResult
import com.lirecord.note.domain.repository.RecordRepository
import com.lirecord.note.domain.repository.SaveResult
import com.lirecord.note.domain.validation.RecordValidator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

class OfflineRecordRepository(
    private val database: LiRecordDatabase,
    /** 可选：传入后删除记录时会顺带清理私有目录里的本地图片。 */
    private val context: android.content.Context? = null,
) : RecordRepository {

    private val recordDao = database.recordDao()
    private val categoryDao = database.categoryDao()
    private val albumDao = database.albumDao()

    override fun observeRecords(query: RecordQuery): Flow<List<RecordDetails>> =
        recordDao.observeRecords(
            type = query.type?.name,
            categoryId = query.categoryId,
            albumId = if (query.withoutAlbum) null else query.albumId,
            withoutAlbum = if (query.withoutAlbum) 1 else 0,
            keyword = escapeLike(query.keyword),
        ).map { rows -> rows.map { it.toDomain() } }

    override fun observeRecent(type: RecordType?, limit: Int): Flow<List<RecordDetails>> =
        recordDao.observeRecent(type?.name, limit)
            .map { rows -> rows.map { it.toDomain() } }

    override fun observeCounts(): Flow<RecordCounts> = combine(
        recordDao.observeTotalCount(),
        recordDao.observeCountByType(RecordType.IMAGE.name),
        recordDao.observeCountByType(RecordType.VIDEO.name),
    ) { total, images, videos -> RecordCounts(total = total, images = images, videos = videos) }

    override fun observeRecord(id: Long): Flow<RecordDetails?> =
        recordDao.observeRecord(id).map { it?.toDomain() }

    override suspend fun getRecord(id: Long): RecordDetails? = recordDao.getRecord(id)?.toDomain()

    override suspend fun createRecord(input: RecordInput): SaveResult {
        val prepared = prepare(input) ?: return SaveResult.Invalid(
            RecordValidator.validate(input).firstMessage ?: "请检查输入内容",
        )
        val now = System.currentTimeMillis()
        return try {
            val id = recordDao.insert(
                CreationRecordEntity(
                    recordType = prepared.type,
                    title = prepared.title,
                    contentUrl = prepared.contentUrl,
                    imageUrls = RecordImageUrls.encode(prepared.imageUrls),
                    prompt = prepared.prompt,
                    categoryId = prepared.categoryId,
                    albumId = prepared.albumId,
                    createdAt = now,
                    updatedAt = now,
                ),
            )
            SaveResult.Success(id)
        } catch (error: Exception) {
            SaveResult.Failure("保存失败，请重试")
        }
    }

    override suspend fun updateRecord(id: Long, input: RecordInput): SaveResult {
        val current = recordDao.getRecord(id) ?: return SaveResult.Failure("记录不存在或已被删除")
        val prepared = prepare(input) ?: return SaveResult.Invalid(
            RecordValidator.validate(input).firstMessage ?: "请检查输入内容",
        )
        return try {
            recordDao.update(
                current.record.copy(
                    // 类型创建后不可修改（D-04 / 6.4）
                    recordType = current.record.recordType,
                    title = prepared.title,
                    contentUrl = prepared.contentUrl,
                    imageUrls = RecordImageUrls.encode(prepared.imageUrls),
                    prompt = prepared.prompt,
                    categoryId = prepared.categoryId,
                    albumId = prepared.albumId,
                    updatedAt = System.currentTimeMillis(),
                ),
            )
            // 被替换/移除的本地图片及时清理，别让私有目录越攒越多
            if (context != null) {
                val before = listOf(current.record.contentUrl) +
                    RecordImageUrls.decode(current.record.imageUrls)
                val after = (listOf(prepared.contentUrl) + prepared.imageUrls).toSet()
                LocalImageStore.deleteAll(context, before.filterNot { it in after })
            }
            SaveResult.Success(id)
        } catch (error: Exception) {
            SaveResult.Failure("保存失败，请重试")
        }
    }

    override suspend fun deleteRecord(id: Long): Boolean =
        try {
            // 先取出图片地址，删完行之后再清文件，避免记录没了文件还留着
            val existing = recordDao.getRecord(id)?.record
            val deleted = recordDao.deleteById(id) > 0
            if (deleted && existing != null && context != null) {
                LocalImageStore.deleteAll(
                    context,
                    listOf(existing.contentUrl) + RecordImageUrls.decode(existing.imageUrls),
                )
            }
            deleted
        } catch (error: Exception) {
            false
        }

    override suspend fun countByCategory(categoryId: Long): Int = recordDao.countByCategory(categoryId)

    override suspend fun setPinned(id: Long, pinned: Boolean): PinResult = try {
        val current = recordDao.getRecord(id)
        if (current == null) {
            PinResult.Failure("记录不存在或已被删除")
        } else if (!pinned) {
            recordDao.setPinnedAt(id, null)
            PinResult.Success
        } else if (current.record.pinnedAt != null) {
            // 已经置顶：保持原置顶顺序，不刷新时间
            PinResult.Success
        } else {
            val pinnedCount = recordDao.countPinned(current.record.recordType.name)
            if (pinnedCount >= MAX_PINNED) {
                PinResult.LimitReached(MAX_PINNED)
            } else {
                recordDao.setPinnedAt(id, System.currentTimeMillis())
                PinResult.Success
            }
        }
    } catch (error: Exception) {
        PinResult.Failure("操作失败，请重试")
    }

    /** 校验通过并确认外键引用有效后返回清洗过的字段。 */
    private suspend fun prepare(input: RecordInput): Prepared? {
        if (RecordValidator.validate(input).hasError) return null
        val categoryId = input.categoryId ?: return null
        if (categoryDao.getById(categoryId) == null) return null
        val albumId = input.albumId?.takeIf { albumDao.getById(it) != null }
        return Prepared(
            type = input.type,
            title = input.title.trim(),
            contentUrl = input.contentUrl.trim(),
            imageUrls = if (input.type == RecordType.IMAGE) {
                input.imageUrls
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .distinct()
                    .take(MAX_IMAGES - 1)
            } else {
                emptyList()
            },
            prompt = input.prompt.trim(),
            categoryId = categoryId,
            albumId = albumId,
        )
    }

    private data class Prepared(
        val type: RecordType,
        val title: String,
        val contentUrl: String,
        val imageUrls: List<String>,
        val prompt: String,
        val categoryId: Long,
        val albumId: Long?,
    )

    companion object {
        /**
         * LIKE 通配符转义，避免用户输入的 `%`、`_` 被当作通配符
         * （《03-数据库设计》10.1）。
         */
        fun escapeLike(raw: String): String? {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) return null
            return trimmed
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_")
        }
    }
}
