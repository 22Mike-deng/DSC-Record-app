package com.lirecord.note.data.keyword

import com.lirecord.note.domain.model.KeywordCatalog
import com.lirecord.note.domain.model.KeywordCategory
import com.lirecord.note.domain.model.KeywordKind
import com.lirecord.note.domain.model.ModelConfig
import com.lirecord.note.domain.model.ModelException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/** AI 分析结果：大类 + 子类 + 关键词。 */
data class AnalyzedGroup(
    val kind: KeywordKind,
    val categoryCode: String,
    val categoryLabel: String,
    val items: List<String>,
)

/**
 * 用已配置的模型把一段提示词拆成结构化关键词。
 *
 * @param kinds 允许归类的大类。传多个时（如三类全选）模型会自己判断每个词属于哪类。
 * @param customCategories 用户自定义的子类，一并告诉模型，避免它归到「其他」。
 */
class KeywordAnalyzer(private val client: OkHttpClient) {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    suspend fun analyze(
        config: ModelConfig,
        prompt: String,
        kinds: List<KeywordKind>,
        customCategories: Map<KeywordKind, List<KeywordCategory>> = emptyMap(),
    ): Result<List<AnalyzedGroup>> = withContext(Dispatchers.IO) {
        runCatching {
            if (!config.isReady) throw ModelException("尚未配置模型，请先到设置里填写 API Key")
            if (prompt.isBlank()) throw ModelException("请先粘贴要分析的提示词")
            if (kinds.isEmpty()) throw ModelException("请至少选择一个大类")

            val request = Request.Builder()
                .url(config.completionsUrl())
                .addHeader("Authorization", "Bearer ${config.apiKey}")
                .addHeader("Content-Type", "application/json")
                .post(buildPayload(config, prompt, kinds, customCategories).toRequestBody(JSON_MEDIA_TYPE))
                .build()

            val body = client.newCall(request).execute().use { response ->
                val text = response.body?.string().orEmpty()
                when {
                    response.isSuccessful -> text
                    response.code == 401 || response.code == 403 ->
                        throw ModelException("API Key 无效或没有该模型的权限（HTTP ${response.code}）")
                    response.code == 404 ->
                        throw ModelException("接口地址不对，请检查 Base URL（HTTP 404）")
                    response.code == 408 || response.code == 504 ->
                        throw ModelException("模型响应超时，试着缩短提示词或稍后再试")
                    else -> throw ModelException("模型服务返回 HTTP ${response.code}")
                }
            }

            parseGroups(body, kinds)
        }
    }

    private fun buildPayload(
        config: ModelConfig,
        prompt: String,
        kinds: List<KeywordKind>,
        customCategories: Map<KeywordKind, List<KeywordCategory>>,
    ): String = buildJsonObject {
        put("model", config.modelName)
        put("temperature", 0.2)
        // 关键词通常比标题长，给足输出预算
        put("max_tokens", 1600)
        put("stream", false)
        put(
            "messages",
            buildJsonArray {
                add(
                    buildJsonObject {
                        put("role", "system")
                        put("content", systemPrompt(kinds, customCategories))
                    },
                )
                add(
                    buildJsonObject {
                        put("role", "user")
                        put("content", prompt.trim())
                    },
                )
            },
        )
    }.toString()

    private fun systemPrompt(
        kinds: List<KeywordKind>,
        customCategories: Map<KeywordKind, List<KeywordCategory>>,
    ): String {
        val catalog = kinds.joinToString("\n") { kind ->
            val labels = KeywordCatalog.merge(kind, customCategories[kind].orEmpty())
                .joinToString("、") { it.label }
            "- ${kind.label}：$labels"
        }
        val kindLabels = kinds.joinToString("、") { it.label }
        return """
            你是 AIGC 提示词分析助手。把用户给的提示词拆成关键词，并按下面的分类归档：
            $catalog

            要求：
            1. 每个关键词 2~12 个字，保留专业术语（如 85mm、浅景深、丁达尔效应）；
            2. 同一个关键词只出现一次，不要跨子类重复；
            3. 只使用上面列出的子类名，没有内容的子类不要输出；
            4. 输出 JSON，第一层是大类（只能是 $kindLabels），第二层是子类，值是关键词数组；
            5. 只输出 JSON，不要代码块、不要解释。
            示例：{"${kinds.first().label}":{"风格":["赛博朋克"],"光影":["霓虹侧光"]}}
        """.trimIndent()
    }

    internal fun parseGroups(body: String, kinds: List<KeywordKind>): List<AnalyzedGroup> {
        val root = runCatching { json.parseToJsonElement(body).jsonObject }
            .getOrElse { throw ModelException("模型返回的内容无法解析") }

        root["error"]?.jsonObject?.get("message")?.jsonPrimitive?.contentOrNull?.let { message ->
            throw ModelException("模型返回错误：$message")
        }

        val content = root["choices"]?.jsonArray?.firstOrNull()
            ?.jsonObject?.get("message")?.jsonObject?.get("content")?.jsonPrimitive?.contentOrNull
            ?: throw ModelException("模型没有返回分析结果")

        return parseGroupsFromContent(content, kinds)
    }

    /** 兼容两种返回：嵌套 `{大类:{子类:[...]}}` 与平铺 `{子类:[...]}`。 */
    internal fun parseGroupsFromContent(content: String, kinds: List<KeywordKind>): List<AnalyzedGroup> {
        val cleaned = content
            .substringAfter("```json", content)
            .substringAfter("```", content)
            .substringBeforeLast("```")
            .trim()
        val start = cleaned.indexOf('{')
        val end = cleaned.lastIndexOf('}')
        if (start < 0 || end <= start) throw ModelException("模型返回的不是 JSON 结果")

        val obj = runCatching {
            json.parseToJsonElement(cleaned.substring(start, end + 1)).jsonObject
        }.getOrElse { throw ModelException("模型返回的 JSON 无法解析") }

        val groups = mutableListOf<AnalyzedGroup>()
        obj.forEach { (key, value) ->
            val kindByLabel = kinds.firstOrNull { it.label == key.trim() }
                ?: allKindsFirstOrNull(key)

            if (kindByLabel != null && value is JsonObject && kindByLabel in kinds) {
                value.forEach { (categoryLabel, array) ->
                    addGroup(groups, kindByLabel, categoryLabel, array)
                }
            } else if (value is JsonArray) {
                addGroup(groups, kinds.first(), key, value)
            }
        }

        if (groups.isEmpty()) throw ModelException("没有识别出关键词，换个提示词再试")
        return groups
    }

    private fun allKindsFirstOrNull(label: String): KeywordKind? =
        KeywordKind.entries.firstOrNull { it.label == label.trim() }

    private fun addGroup(
        groups: MutableList<AnalyzedGroup>,
        kind: KeywordKind,
        categoryLabel: String,
        value: kotlinx.serialization.json.JsonElement,
    ) {
        val items = runCatching {
            (value as JsonArray).mapNotNull { it.jsonPrimitive.contentOrNull }
                .map { it.trim() }
                .filter { it.isNotEmpty() }
        }.getOrDefault(emptyList())
        if (items.isEmpty()) return

        val code = KeywordCatalog.codeOfLabel(kind, categoryLabel)
        groups.add(
            AnalyzedGroup(
                kind = kind,
                categoryCode = code,
                categoryLabel = KeywordCatalog.labelOf(kind, code),
                items = items.distinct(),
            ),
        )
    }

    private companion object {
        val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
