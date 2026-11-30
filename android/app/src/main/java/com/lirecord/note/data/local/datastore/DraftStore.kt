package com.lirecord.note.data.local.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.lirecord.note.domain.model.RecordType
import kotlinx.coroutines.flow.first
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** 未保存的编辑草稿。不是正式记录，不进入列表、搜索和备份。 */
@Serializable
data class DraftPayload(
    val type: String = RecordType.IMAGE.name,
    val title: String = "",
    val contentUrl: String = "",
    val imageUrls: List<String> = emptyList(),
    val prompt: String = "",
    val categoryId: Long? = null,
    val albumId: Long? = null,
) {
    val recordType: RecordType
        get() = RecordType.fromStored(type)
}

private val Context.draftDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "lirecord_drafts",
)

/**
 * 草稿按“新增 + 类型”或“记录 ID”隔离（《02-技术方案》8）：
 * 新增图片 → `new_IMAGE`；编辑 12 号记录 → `record_12`。
 */
class DraftStore(private val context: Context) {

    private val json = Json { ignoreUnknownKeys = true }

    suspend fun load(draftKey: String): DraftPayload? = try {
        val raw = context.draftDataStore.data.first()[keyOf(draftKey)] ?: return null
        json.decodeFromString(DraftPayload.serializer(), raw)
    } catch (error: Exception) {
        null
    }

    suspend fun save(draftKey: String, payload: DraftPayload) {
        try {
            context.draftDataStore.edit { preferences ->
                preferences[keyOf(draftKey)] = json.encodeToString(DraftPayload.serializer(), payload)
            }
        } catch (error: Exception) {
            // 草稿写入失败不应阻塞编辑流程
        }
    }

    suspend fun clear(draftKey: String) {
        try {
            context.draftDataStore.edit { preferences -> preferences.remove(keyOf(draftKey)) }
        } catch (error: Exception) {
            // 忽略：草稿属于非关键数据
        }
    }

    private fun keyOf(draftKey: String) = stringPreferencesKey("draft_$draftKey")
}
