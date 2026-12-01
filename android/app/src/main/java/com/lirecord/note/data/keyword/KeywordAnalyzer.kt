package com.lirecord.note.data.keyword

import com.lirecord.note.domain.model.KeywordCatalog
import com.lirecord.note.domain.model.KeywordKind
import com.lirecord.note.domain.model.ModelConfig
import com.lirecord.note.domain.model.ModelException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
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

/** AI 分析结果：一个子类 + 该子类下的关键词。 */
data class AnalyzedGroup(
    val categoryCode: String,
    val categoryLabel: String,
    val items: List<String>,
)

/**
 * 用已配置的模型把一段提示词拆成结构化关键词。
 *
 * 只在用户点击「AI 分析」时调用；未配置模型时直接失败，不发请求。
 */
class KeywordAnalyzer(private val client: OkHttpClient) {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    suspend fun analyze(
        config: ModelConfig,
        prompt: String,
        kind: KeywordKind,
    ): Result<List<AnalyzedGroup>> = withContext(Dispatchers.IO) {
        runCatching {
            if (!config.isReady) throw ModelException("尚未配置模型，请先到设置里填写 API Key")
            if (prompt.isBlank()) throw ModelException("请先粘贴要分析的提示词")

            val request = Request.Builder()
                .url(config.completionsUrl())
                .addHeader("Authorization", "Bearer ${config.apiKey}")
                .addHeader("Content-Type", "application/json")
                .post(buildPayload(config, prompt, kind).toRequestBody(JSON_MEDIA_TYPE))
                .build()

            val body = client.newCall(request).execute().use { response ->
                val text = response.body?.string().orEmpty()
                when {
                    response.isSuccessful -> text
                    response.code == 401 || response.code == 403 ->
                        throw ModelException("API Key 无效或没有该模型的权限（HTTP ${response.code}）")
                    response.code == 404 ->
                        throw ModelException("接口地址不对，请检查 Base URL（HTTP 404）")
                    else -> throw ModelException("模型服务返回 HTTP ${response.code}")
                }
            }

            parseGroups(body, kind)
        }
    }

    private fun buildPayload(config: ModelConfig, prompt: String, kind: KeywordKind): String =
        buildJsonObject {
            put("model", config.modelName)
            put("temperature", 0.3)
            put("max_tokens", 900)
            put("stream", false)
            put(
                "messages",
                buildJsonArray {
                    add(
                        buildJsonObject {
                            put("role", "system")
                            put("content", systemPrompt(kind))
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

    private fun systemPrompt(kind: KeywordKind): String {
        val labels = KeywordCatalog.categories(kind).joinToString("、") { it.label }
        return """
            你是 AIGC 提示词分析助手。把用户给的提示词拆成关键词，并按子类归档。
            只能使用这些子类：$labels。
            要求：
            1. 每个关键词 2~12 个字，保留专业术语（如 85mm、浅景深、丁达尔效应）；
            2. 同一个关键词只出现一次；
            3. 没有内容的子类不要出现在结果里；
            4. 只输出 JSON 对象，键是子类名，值是关键词字符串数组，不要加代码块或解释。
            示例：{"风格":["赛博朋克","暗黑系"],"光影":["霓虹侧光"]}
        """.trimIndent()
    }

    internal fun parseGroups(body: String, kind: KeywordKind): List<AnalyzedGroup> {
        val root = runCatching { json.parseToJsonElement(body).jsonObject }
            .getOrElse { throw ModelException("模型返回的内容无法解析") }

        root["error"]?.jsonObject?.get("message")?.jsonPrimitive?.contentOrNull?.let { message ->
            throw ModelException("模型返回错误：$message")
        }

        val content = root["choices"]?.jsonArray?.firstOrNull()
            ?.jsonObject?.get("message")?.jsonObject?.get("content")?.jsonPrimitive?.contentOrNull
            ?: throw ModelException("模型没有返回分析结果")

        return parseGroupsFromContent(content, kind)
    }

    /** 模型偶尔会包一层 ```json，这里剥掉后再解析。 */
    internal fun parseGroupsFromContent(content: String, kind: KeywordKind): List<AnalyzedGroup> {
        val cleaned = content
            .substringAfter("```json", content)
            .substringAfter("```", content)
            .substringBeforeLast("```")
            .trim()
        val start = cleaned.indexOf('{')
        val end = cleaned.lastIndexOf('}')
        if (start < 0 || end <= start) throw ModelException("模型返回的不是 JSON 结果")
        val sliced = cleaned.substring(start, end + 1)

        val obj = runCatching { json.parseToJsonElement(sliced).jsonObject }
            .getOrElse { throw ModelException("模型返回的 JSON 无法解析") }

        val groups = mutableListOf<AnalyzedGroup>()
        obj.forEach { (key, value) ->
            val label = key.trim()
            val items = runCatching {
                value.jsonArray.mapNotNull { it.jsonPrimitive.contentOrNull }
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
            }.getOrDefault(emptyList())
            if (items.isNotEmpty()) {
                val code = KeywordCatalog.codeOfLabel(kind, label)
                groups.add(
                    AnalyzedGroup(
                        categoryCode = code,
                        categoryLabel = KeywordCatalog.labelOf(kind, code),
                        items = items.distinct(),
                    ),
                )
            }
        }
        if (groups.isEmpty()) throw ModelException("没有识别出关键词，换个提示词再试")
        return groups
    }

    private companion object {
        val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
