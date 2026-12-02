package com.lirecord.note.data.keyword

import com.lirecord.note.domain.model.KeywordCatalog
import com.lirecord.note.domain.model.KeywordCategory
import com.lirecord.note.domain.model.KeywordKind
import com.lirecord.note.domain.model.ModelConfig
import com.lirecord.note.domain.model.ModelException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.withPermit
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

    /**
     * @param onProgress 分段进度回调：(当前段, 总段数)，用于界面提示。
     */
    suspend fun analyze(
        config: ModelConfig,
        prompt: String,
        kinds: List<KeywordKind>,
        customCategories: Map<KeywordKind, List<KeywordCategory>> = emptyMap(),
        onProgress: (Int, Int) -> Unit = { _, _ -> },
    ): Result<List<AnalyzedGroup>> = withContext(Dispatchers.IO) {
        runCatching {
            if (!config.isReady) throw ModelException("尚未配置模型，请先到设置里填写 API Key")
            if (prompt.isBlank()) throw ModelException("请先粘贴要分析的提示词")
            if (kinds.isEmpty()) throw ModelException("请至少选择一个大类")

            // 长提示词分段处理：一次塞几千字容易既慢又被截断。
            // 并发跑（上限 3 路），否则 4 段串行要等好几分钟。
            val chunks = PromptChunker.split(prompt)
            val merged = LinkedHashMap<Pair<KeywordKind, String>, MutableList<String>>()
            val finished = java.util.concurrent.atomic.AtomicInteger(0)
            onProgress(0, chunks.size)

            val gate = kotlinx.coroutines.sync.Semaphore(3)
            val chunkResults: List<List<AnalyzedGroup>> = coroutineScope {
                chunks.map { chunk ->
                    async<List<AnalyzedGroup>>(Dispatchers.IO) {
                        gate.withPermit {
                            val result = analyzeChunkSafely(config, chunk, kinds, customCategories)
                            onProgress(finished.incrementAndGet(), chunks.size)
                            result
                        }
                    }
                }.awaitAll()
            }

            chunkResults.flatten().forEach { group ->
                val key = group.kind to group.categoryCode
                val bucket = merged.getOrPut(key) { mutableListOf() }
                group.items.forEach { item ->
                    if (bucket.none { it.equals(item, ignoreCase = true) }) bucket.add(item)
                }
            }

            merged.map { (key, items) ->
                AnalyzedGroup(
                    kind = key.first,
                    categoryCode = key.second,
                    categoryLabel = KeywordCatalog.labelOf(key.first, key.second),
                    items = items,
                )
            }.also { if (it.isEmpty()) throw ModelException("没有识别出关键词，换个提示词再试") }
        }
    }

    /**
     * 单段请求，失败且原因是"思考占满预算"时，把这段对半再拆重试（最多两层）。
     * 推理模型对长文本的思考量不稳定，靠拆小来换成功率。
     */
    private fun analyzeChunkSafely(
        config: ModelConfig,
        chunk: String,
        kinds: List<KeywordKind>,
        customCategories: Map<KeywordKind, List<KeywordCategory>>,
        depth: Int = 0,
    ): List<AnalyzedGroup> = try {
        analyzeChunk(config, chunk, kinds, customCategories)
    } catch (error: ModelException) {
        val retryable = error.message.orEmpty().let {
            it.contains("输出预算") || it.contains("拆小重试")
        }
        if (retryable && depth < 3 && chunk.length > 300) {
            val middle = chunk.length / 2
            analyzeChunkSafely(config, chunk.substring(0, middle), kinds, customCategories, depth + 1) +
                analyzeChunkSafely(config, chunk.substring(middle), kinds, customCategories, depth + 1)
        } else {
            throw error
        }
    }

    /** 单段请求。 */
    private fun analyzeChunk(
        config: ModelConfig,
        chunk: String,
        kinds: List<KeywordKind>,
        customCategories: Map<KeywordKind, List<KeywordCategory>>,
    ): List<AnalyzedGroup> {
        runCatching {
            val request = Request.Builder()
                .url(config.completionsUrl())
                .addHeader("Authorization", "Bearer ${config.apiKey}")
                .addHeader("Content-Type", "application/json")
                .post(buildPayload(config, chunk, kinds, customCategories).toRequestBody(JSON_MEDIA_TYPE))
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

            return parseGroups(body, kinds)
        }.getOrElse { error ->
            throw when (error) {
                is ModelException -> error
                // OkHttp 超时抛的是 InterruptedIOException，message 只有 "timeout"，用户看不懂
                is java.io.InterruptedIOException ->
                    ModelException("单段响应超时（${chunk.length} 字），正在拆小重试")
                is java.io.IOException ->
                    ModelException("网络请求中断，正在重试：${error.message ?: "未知原因"}")
                else -> ModelException(error.message ?: "分析失败")
            }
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
        put("max_tokens", 6000)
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
            2. 同一个关键词只出现一次，不要跨子类重复；每个子类最多给 10 个最有代表性的；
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

        val choice = root["choices"]?.jsonArray?.firstOrNull()?.jsonObject
        val message = choice?.get("message")?.jsonObject
        val finishReason = choice?.get("finish_reason")?.jsonPrimitive?.contentOrNull

        val content = message?.get("content")?.jsonPrimitive?.contentOrNull
        if (!content.isNullOrBlank()) {
            return parseGroupsFromContent(content, kinds)
        }

        // 正文为空：推理模型常把输出预算烧在 reasoning 上。
        // reasoning 里偶尔会留下草稿 JSON，能解析就用，否则明确报错——绝不把思考过程当答案。
        val reasoning = message?.get("reasoning_content")?.jsonPrimitive?.contentOrNull
        if (!reasoning.isNullOrBlank() && reasoning.contains('{')) {
            runCatching { return parseGroupsFromContent(reasoning, kinds) }
        }

        throw ModelException(
            if (finishReason == "length") {
                "模型的思考过程用光了输出预算（finish_reason=length）。已自动拆小再试仍失败，" +
                    "建议换非推理模型，或把提示词再缩短一些"
            } else {
                "模型没有返回正文（finish_reason=${finishReason ?: "未知"}），请重试"
            },
        )
    }

    /** 兼容两种返回：嵌套 `{大类:{子类:[...]}}` 与平铺 `{子类:[...]}`。 */
    internal fun parseGroupsFromContent(content: String, kinds: List<KeywordKind>): List<AnalyzedGroup> {
        // 模型可能：直接给 JSON / 包在 ```json 里 / 前后带解释文字。
        // 统一做法：从每个候选文本里截取第一个 { 到最后一个 }，逐个尝试解析。
        val candidates = linkedSetOf<String>()
        content.extractJsonObject()?.let { candidates.add(it) }
        FENCE.findAll(content).forEach { match ->
            match.groupValues[1].extractJsonObject()?.let { candidates.add(it) }
        }

        candidates.forEach { candidate ->
            val obj = runCatching { json.parseToJsonElement(candidate).jsonObject }
                // 常见修复：末尾多余逗号
                .recoverCatching {
                    json.parseToJsonElement(candidate.replace(TRAILING_COMMA, "$1")).jsonObject
                }
                .getOrNull()
                ?: return@forEach

            val groups = buildGroups(obj, kinds)
            if (groups.isNotEmpty()) return groups
        }

        val snippet = content.replace("\n", " ").take(80)
        throw ModelException(
            "模型没有按 JSON 格式返回（前 80 字：$snippet），可以直接再点一次重新分析",
        )
    }

    /** 截取第一个 `{` 到最后一个 `}`；找不到或顺序不对返回 null。 */
    private fun String.extractJsonObject(): String? {
        val start = indexOf('{')
        val end = lastIndexOf('}')
        if (start < 0 || end <= start) return null
        return substring(start, end + 1)
    }

    private fun buildGroups(
        obj: JsonObject,
        kinds: List<KeywordKind>,
    ): List<AnalyzedGroup> {
        val groups = mutableListOf<AnalyzedGroup>()
        obj.forEach { (key, value) ->
            val kindByLabel = kinds.firstOrNull { it.label == key.trim() }
                ?: allKindsFirstOrNull(key)

            if (kindByLabel != null && value is JsonObject && kindByLabel in kinds) {
                value.forEach { (categoryLabel, array) ->
                    addGroup(groups, kindByLabel, categoryLabel, array)
                }
            } else if (value is JsonArray) {
                // 平铺格式：{子类:[...]}，归到第一个大类
                addGroup(groups, kinds.first(), key, value)
            }
        }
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
        val FENCE = Regex("```(?:json)?\\s*([\\s\\S]*?)```")
        val TRAILING_COMMA = Regex(",\\s*([}\\]])")
    }
}
