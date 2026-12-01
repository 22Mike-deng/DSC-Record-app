package com.lirecord.note.data.local.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/**
 * 搜索历史独立一个 DataStore 文件，避免和草稿、模型配置互相干扰。
 */
private val Context.searchHistoryDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "lirecord_search_history",
)

/**
 * 最近搜索词的持久化。
 *
 * 排序、去重、上限淘汰等规则全部委托给 [SearchHistoryRules]，
 * 这里只做 JSON 编解码与读写异常兜底——历史丢失不应影响搜索本身。
 */
class SearchHistoryStore(private val context: Context) {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }
    private val serializer = ListSerializer(HistoryEntry.serializer())

    /** 观察历史词表（原始顺序即按最近使用倒序，展示排序由调用方决定）。 */
    fun observe(): Flow<List<HistoryEntry>> = context.searchHistoryDataStore.data
        .map { preferences -> decode(preferences[ENTRIES_KEY]) }
        // 文件损坏或读盘异常时退回空历史：历史丢失不该影响搜索本身。
        .catch { emit(emptyList()) }

    /** 记一次搜索。空白词直接忽略。 */
    suspend fun record(keyword: String) {
        if (SearchHistoryRules.normalize(keyword).isEmpty()) return
        try {
            context.searchHistoryDataStore.edit { preferences ->
                val current = decode(preferences[ENTRIES_KEY])
                val next = SearchHistoryRules.merge(
                    existing = current,
                    keyword = keyword,
                    now = System.currentTimeMillis(),
                )
                preferences[ENTRIES_KEY] = encode(next)
            }
        } catch (error: Exception) {
            // 历史属于非关键数据，写失败不打断搜索流程
        }
    }

    /** 清空全部历史。 */
    suspend fun clear() {
        try {
            context.searchHistoryDataStore.edit { preferences ->
                preferences.remove(ENTRIES_KEY)
            }
        } catch (error: Exception) {
            // 忽略：清空失败时保留原数据即可
        }
    }

    private fun decode(raw: String?): List<HistoryEntry> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching { json.decodeFromString(serializer, raw) }
            .getOrDefault(emptyList())
            .filter { it.keyword.isNotBlank() }
    }

    private fun encode(entries: List<HistoryEntry>): String =
        json.encodeToString(serializer, entries)

    private companion object {
        val ENTRIES_KEY = stringPreferencesKey("entries")
    }
}
