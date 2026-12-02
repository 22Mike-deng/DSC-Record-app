package com.lirecord.note.data.keyword

import com.lirecord.note.data.local.dao.AnalysisJobDao
import com.lirecord.note.data.local.entity.AnalysisJobEntity
import com.lirecord.note.domain.model.KeywordKind
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** 分析任务的持久化：重启后历史与结果都还在。 */
class AnalysisJobRepository(private val dao: AnalysisJobDao) {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    fun observe(): Flow<List<AnalysisJob>> =
        dao.observeRecent().map { rows -> rows.map { it.toDomain() } }

    suspend fun upsert(job: AnalysisJob) = dao.upsert(job.toEntity())

    suspend fun find(id: String): AnalysisJob? = dao.find(id)?.toDomain()

    suspend fun delete(id: String) = dao.delete(id)

    suspend fun clearFinished(): Int = dao.clearFinished()

    /**
     * 进程被杀时进行中的任务无法续跑，启动时统一标为失败，
     * 避免界面一直停在"分析中"。
     */
    suspend fun recoverInterrupted(): Int {
        val unfinished = dao.findUnfinished()
        unfinished.forEach { row ->
            dao.upsert(
                row.copy(
                    status = AnalysisJobStatus.FAILED.name,
                    finishedAt = System.currentTimeMillis(),
                    error = "应用已退出，任务中断，可重新提交",
                ),
            )
        }
        return unfinished.size
    }

    private fun AnalysisJobEntity.toDomain() = AnalysisJob(
        id = id,
        prompt = prompt,
        promptPreview = promptPreview,
        kinds = kinds.split(',').mapNotNull { KeywordKind.entries.firstOrNull { k -> k.name == it } }.toSet(),
        createdAt = createdAt,
        startedAt = startedAt,
        finishedAt = finishedAt,
        status = AnalysisJobStatus.entries.firstOrNull { it.name == status } ?: AnalysisJobStatus.FAILED,
        completedChunks = completedChunks,
        totalChunks = totalChunks,
        groups = decodeGroups(resultJson),
        error = error,
    )

    private fun AnalysisJob.toEntity() = AnalysisJobEntity(
        id = id,
        prompt = prompt,
        promptPreview = promptPreview,
        kinds = kinds.joinToString(",") { it.name },
        createdAt = createdAt,
        startedAt = startedAt,
        finishedAt = finishedAt,
        status = status.name,
        completedChunks = completedChunks,
        totalChunks = totalChunks,
        resultJson = encodeGroups(groups),
        error = error,
    )

    private fun encodeGroups(groups: List<AnalyzedGroup>): String? {
        if (groups.isEmpty()) return null
        val stored = groups.map { group ->
            StoredGroup(
                kind = group.kind.name,
                code = group.categoryCode,
                label = group.categoryLabel,
                items = group.items,
            )
        }
        return json.encodeToString(StoredGroups.serializer(), StoredGroups(stored))
    }

    private fun decodeGroups(raw: String?): List<AnalyzedGroup> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            json.decodeFromString(StoredGroups.serializer(), raw).groups.mapNotNull { stored ->
                val kind = KeywordKind.entries.firstOrNull { it.name == stored.kind } ?: return@mapNotNull null
                AnalyzedGroup(
                    kind = kind,
                    categoryCode = stored.code,
                    categoryLabel = stored.label,
                    items = stored.items,
                )
            }
        }.getOrDefault(emptyList())
    }

    @Serializable
    private data class StoredGroup(
        val kind: String,
        val code: String,
        val label: String,
        val items: List<String>,
    )

    @Serializable
    private data class StoredGroups(val groups: List<StoredGroup> = emptyList())
}
