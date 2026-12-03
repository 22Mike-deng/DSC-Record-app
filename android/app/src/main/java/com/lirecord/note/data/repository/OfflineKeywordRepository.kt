package com.lirecord.note.data.repository

import android.content.Context
import android.net.Uri
import com.lirecord.note.data.local.database.LiRecordDatabase
import com.lirecord.note.data.local.entity.KeywordEntity
import com.lirecord.note.domain.model.Keyword
import com.lirecord.note.domain.model.KeywordCatalog
import com.lirecord.note.domain.model.KeywordKind
import com.lirecord.note.domain.repository.KeywordRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.Instant

class OfflineKeywordRepository(
    private val context: Context,
    private val database: LiRecordDatabase,
) : KeywordRepository {

    private val dao = database.keywordDao()

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        encodeDefaults = true
        prettyPrint = true
    }

    override fun observe(kind: KeywordKind, categoryCode: String): Flow<List<Keyword>> =
        dao.observe(kind.stored, categoryCode).map { rows -> rows.map { it.toDomain() } }

    override fun observeKind(kind: KeywordKind): Flow<List<Keyword>> =
        dao.observeKind(kind.stored).map { rows -> rows.map { it.toDomain() } }

    override fun observeCount(kind: KeywordKind, categoryCode: String): Flow<Int> =
        dao.observeCount(kind.stored, categoryCode)

    override suspend fun existingTexts(kind: KeywordKind, categoryCode: String): List<String> =
        dao.texts(kind.stored, categoryCode)

    override suspend fun add(kind: KeywordKind, categoryCode: String, text: String): Boolean {
        val cleaned = prepare(text) ?: return false
        return dao.insertAll(listOf(entity(kind, categoryCode, cleaned))).firstOrNull() != -1L
    }

    override suspend fun addAll(
        kind: KeywordKind,
        categoryCode: String,
        texts: List<String>,
    ): Int = withContext(Dispatchers.IO) {
        val items = texts.mapNotNull(::prepare)
            .distinctBy { it.lowercase() }
            .map { entity(kind, categoryCode, it) }
        if (items.isEmpty()) return@withContext 0
        dao.insertAll(items).count { it != -1L }
    }

    override suspend fun delete(id: Long) = dao.delete(id)

    override suspend fun deleteAll(ids: List<Long>): Int = withContext(Dispatchers.IO) {
        if (ids.isEmpty()) 0 else dao.deleteByIds(ids)
    }

    override suspend fun clearCategory(kind: KeywordKind, categoryCode: String): Int =
        dao.clearCategory(kind.stored, categoryCode)

    override suspend fun exportTo(uri: Uri): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val all = dao.all()
            val bundle = KeywordBackupBundle(
                exportedAt = Instant.now().toString(),
                keywords = all.map {
                    KeywordBackupItem(it.kind, it.category, it.text)
                },
            )
            val text = json.encodeToString(KeywordBackupBundle.serializer(), bundle)
            val stream = context.contentResolver.openOutputStream(uri, "wt")
                ?: throw IllegalStateException("无法写入所选位置，请重新选择保存位置")
            stream.use { it.write(text.toByteArray(Charsets.UTF_8)) }
            all.size
        }
    }

    override suspend fun importFrom(uri: Uri): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val raw = context.contentResolver.openInputStream(uri)?.use { stream ->
                stream.readBytes().toString(Charsets.UTF_8)
            } ?: throw IllegalStateException("无法读取所选文件")

            val bundle = try {
                json.decodeFromString(KeywordBackupBundle.serializer(), raw)
            } catch (error: Exception) {
                throw IllegalStateException("文件不是词云库备份 JSON")
            }

            val items = bundle.keywords.mapNotNull { item ->
                val cleaned = prepare(item.text) ?: return@mapNotNull null
                val kind = KeywordKind.fromStored(item.kind)
                val code = item.category.ifBlank { "OTHER" }
                entity(kind, code, cleaned)
            }
            if (items.isEmpty()) return@runCatching 0
            dao.insertAll(items).count { it != -1L }
        }
    }

    private fun entity(kind: KeywordKind, categoryCode: String, text: String) = KeywordEntity(
        kind = kind.stored,
        category = categoryCode,
        text = text,
        createdAt = System.currentTimeMillis(),
    )

    /** 统一清洗入口：去空白、去重逻辑依赖长度与大小写，所以先规整。 */
    private fun prepare(raw: String): String? {
        val text = raw.trim().replace(Regex("\\s{2,}"), " ")
        if (text.isEmpty()) return null
        return text.take(KeywordCatalog.TEXT_MAX).trim().ifEmpty { null }
    }

    private fun KeywordEntity.toDomain() = Keyword(
        id = id,
        kind = KeywordKind.fromStored(kind),
        categoryCode = category,
        text = text,
    )
}

@Serializable
private data class KeywordBackupItem(
    val kind: String,
    val category: String,
    val text: String,
)

@Serializable
private data class KeywordBackupBundle(
    val formatVersion: Int = 1,
    val exportedAt: String,
    val keywords: List<KeywordBackupItem> = emptyList(),
)
