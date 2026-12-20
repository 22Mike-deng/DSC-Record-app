package com.lirecord.note.data.local.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.lirecord.note.domain.model.CategoryPins
import com.lirecord.note.domain.model.KeywordKind
import com.lirecord.note.domain.model.PromptCatalog
import com.lirecord.note.domain.model.PromptCategory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

/**
 * 提示词库自定义子类的独立 DataStore 文件。
 *
 * 刻意与关键词库的 `lirecord_keyword_categories` 分开：
 * 两套子类目录的划分维度不同，共用文件会让关键词页新增的子类出现在提示词页。
 */
private val Context.promptCategoryDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "lirecord_prompt_categories",
)

/** 提示词自定义子类（内置目录仍在代码里的 [PromptCatalog]）。 */
@Serializable
data class CustomPromptCategory(val code: String, val label: String)

/**
 * 提示词库子类：内置的固定（[PromptCatalog]），用户可以自己加。
 *
 * 自定义子类 code 以 `CUSTOM_` 开头，避免与内置编码冲突；
 * 名称为空或同大类重名时拒绝新增（返回 null）。
 */
class PromptCategoryStore(private val context: Context) {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val serializer = ListSerializer(CustomPromptCategory.serializer())
    private val pinnedSerializer = ListSerializer(String.serializer())

    /** 提示词子类的置顶列表（最新置顶在前）；与关键词库的置顶互不影响。 */
    fun observePinned(): Flow<Map<KeywordKind, List<String>>> =
        context.promptCategoryDataStore.data.map { preferences ->
            KeywordKind.entries.associateWith { kind -> decodePinned(preferences[PinnedKey(kind)]) }
        }

    /**
     * 置顶 / 取消置顶子类，返回操作后是否置顶。
     *
     * 内置子类（PromptCatalog）与自定义子类都可置顶；只记录 code，删除自定义子类时一并清理。
     */
    suspend fun togglePinned(kind: KeywordKind, code: String): Boolean {
        var pinnedNow = false
        context.promptCategoryDataStore.edit { preferences ->
            val current = decodePinned(preferences[PinnedKey(kind)])
            val next = CategoryPins.toggle(current, code)
            pinnedNow = code in next
            preferences[PinnedKey(kind)] = json.encodeToString(pinnedSerializer, next)
        }
        return pinnedNow
    }

    fun observe(): Flow<Map<KeywordKind, List<PromptCategory>>> =
        context.promptCategoryDataStore.data.map { preferences ->
            KeywordKind.entries.associateWith { kind ->
                decode(preferences[Key(kind)]).map { PromptCategory(it.code, it.label) }
            }
        }

    suspend fun add(kind: KeywordKind, label: String): PromptCategory? {
        val name = label.trim().take(PromptCatalog.CATEGORY_NAME_MAX)
        if (name.isEmpty()) return null
        // 同大类重名（含内置与自定义）一律拒绝，避免出现两个同名 chip
        if (PromptCatalog.categories(kind).any { it.label == name }) return null
        var created: PromptCategory? = null
        context.promptCategoryDataStore.edit { preferences ->
            val current = decode(preferences[Key(kind)])
            if (current.any { it.label == name }) return@edit
            // 不能拿名称 hashCode 当编码：「Aa」与「BB」这类碰撞会让两个子类共用一个 code，
            // merge 时静默少一个、删除时一次删掉两个；随机码只要求本机内不与已有 code 重复即可
            var code = newCode()
            while (current.any { it.code == code }) code = newCode()
            val next = current + CustomPromptCategory(code, name)
            created = PromptCategory(code, name)
            preferences[Key(kind)] = json.encodeToString(serializer, next)
        }
        return created
    }

    suspend fun remove(kind: KeywordKind, code: String) {
        if (!code.startsWith(PromptCatalog.CUSTOM_PREFIX)) return
        context.promptCategoryDataStore.edit { preferences ->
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

    /** 生成新的自定义子类 code：固定前缀 + 8 位随机十六进制，避免名称哈希碰撞。 */
    private fun newCode(): String =
        PromptCatalog.CUSTOM_PREFIX +
            java.util.UUID.randomUUID().toString().replace("-", "").take(8)

    private fun decode(raw: String?): List<CustomPromptCategory> {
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
