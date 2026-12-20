package com.lirecord.note.data.local.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.lirecord.note.domain.model.CategoryPins
import com.lirecord.note.domain.model.KeywordCategory
import com.lirecord.note.domain.model.KeywordKind
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

private val Context.keywordCategoryDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "lirecord_keyword_categories",
)

/** 自定义子类（内置子类仍在代码里，这里只存用户新增的）。 */
@Serializable
data class CustomCategory(val code: String, val label: String)

/**
 * 词云库子类：内置的固定，用户可以自己加。
 *
 * 自定义子类的 code 以 `CUSTOM_` 开头，避免与内置编码冲突。
 */
class KeywordCategoryStore(private val context: Context) {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val serializer = ListSerializer(CustomCategory.serializer())
    private val pinnedSerializer = ListSerializer(String.serializer())

    /** 各用户置顶的子类 code（最新置顶在前），仅存 code，排序时再对照当前子类列表。 */
    fun observePinned(): Flow<Map<KeywordKind, List<String>>> =
        context.keywordCategoryDataStore.data.map { preferences ->
            KeywordKind.entries.associateWith { kind -> decodePinned(preferences[PinnedKey(kind)]) }
        }

    /**
     * 置顶 / 取消置顶子类，返回操作后是否置顶。
     *
     * 置顶只记录 code，不复制子类本身：以后删除该子类时会被一并清掉，不会出现幽灵项。
     */
    suspend fun togglePinned(kind: KeywordKind, code: String): Boolean {
        var pinnedNow = false
        context.keywordCategoryDataStore.edit { preferences ->
            val current = decodePinned(preferences[PinnedKey(kind)])
            val next = CategoryPins.toggle(current, code)
            pinnedNow = code in next
            preferences[PinnedKey(kind)] = json.encodeToString(pinnedSerializer, next)
        }
        return pinnedNow
    }

    fun observe(): Flow<Map<KeywordKind, List<KeywordCategory>>> =
        context.keywordCategoryDataStore.data.map { preferences ->
            KeywordKind.entries.associateWith { kind ->
                decode(preferences[Key(kind)]).map { KeywordCategory(it.code, it.label) }
            }
        }

    suspend fun add(kind: KeywordKind, label: String): KeywordCategory? {
        val name = label.trim().take(12)
        if (name.isEmpty()) return null
        var created: KeywordCategory? = null
        context.keywordCategoryDataStore.edit { preferences ->
            val current = decode(preferences[Key(kind)])
            if (current.any { it.label == name }) return@edit
            val code = "CUSTOM_" + name.hashCode().toString().replace("-", "n")
            val next = current + CustomCategory(code, name)
            created = KeywordCategory(code, name)
            preferences[Key(kind)] = json.encodeToString(serializer, next)
        }
        return created
    }

    suspend fun remove(kind: KeywordKind, code: String) {
        context.keywordCategoryDataStore.edit { preferences ->
            val current = decode(preferences[Key(kind)])
            preferences[Key(kind)] = json.encodeToString(
                serializer,
                current.filterNot { it.code == code },
            )
            // 子类都删了还留着置顶记录会指向不存在的 code，一起清掉
            val pinned = decodePinned(preferences[PinnedKey(kind)])
            preferences[PinnedKey(kind)] = json.encodeToString(
                pinnedSerializer,
                CategoryPins.without(pinned, code),
            )
        }
    }

    private fun decode(raw: String?): List<CustomCategory> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching { json.decodeFromString(serializer, raw) }.getOrDefault(emptyList())
    }

    private fun decodePinned(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching { json.decodeFromString(pinnedSerializer, raw) }.getOrDefault(emptyList())
    }

    private fun Key(kind: KeywordKind) = stringPreferencesKey("categories_${kind.stored}")
    private fun PinnedKey(kind: KeywordKind) = stringPreferencesKey("pinned_${kind.stored}")
}
