package com.lirecord.note.data.model

import com.lirecord.note.domain.model.ModelConfig
import com.lirecord.note.domain.model.ModelException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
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

/**
 * 内置的「总结标题」提示词。用户不需要自己写，也不暴露在界面上。
 *
 * 目标只有一个：把冗长的提示词压成一个人能看懂、能当标题用的短语。
 */
internal object TitlePrompt {

    val SYSTEM = """
        你是中文标题编辑，负责给 AIGC 生成的图片或视频拟一个标题。
        规则：
        1. 用 10~20 个汉字概括画面主体、风格或氛围，最多不超过 24 字；
        2. 只提炼内容，不要复述参数、宽高、模型名，也不要出现"图片""视频""提示词"等词；
        3. 不要写引号、书名号、序号、结尾句号，也不要做任何解释；
        4. 如果用户提出了额外要求，以额外要求为准；
        5. 直接输出标题本身。
    """.trimIndent()

    fun user(prompt: String, instruction: String?): String = buildString {
        append("提示词：")
        append(prompt.trim())
        if (!instruction.isNullOrBlank()) {
            append("\n额外要求：")
            append(instruction.trim())
        }
        append("\n请给出标题。")
    }
}

/** 从 OpenAI 兼容响应里取出标题文本，独立出来方便单测。 */
internal object TitleResponseParser {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    fun parse(body: String): String {
        val root = runCatching { json.parseToJsonElement(body).jsonObject }
            .getOrElse { throw ModelException("模型返回的内容无法解析") }

        root["error"]?.jsonObject?.get("message")?.jsonPrimitive?.contentOrNull?.let { message ->
            throw ModelException("模型返回错误：$message")
        }

        val content = root["choices"]?.jsonArray?.firstOrNull()
            ?.jsonObject?.get("message")?.jsonObject?.get("content")?.jsonPrimitive?.contentOrNull
            ?: throw ModelException("模型没有返回标题内容")

        return sanitize(content)
    }

    /** 模型偶尔会带引号、书名号或多余换行，这里统一清掉。 */
    fun sanitize(raw: String): String {
        val firstLine = raw.lineSequence()
            .map { it.trim() }
            .firstOrNull { it.isNotEmpty() }
            .orEmpty()

        val cleaned = firstLine
            .trim('"', '\'', '“', '”', '‘', '’', '《', '》', '「', '」', '。', '.', '：', ':')
            .replace(Regex("^\\d+[.、)]\\s*"), "")
            .trim()

        if (cleaned.isEmpty()) throw ModelException("模型返回了空标题")
        return cleaned.take(60)
    }
}

/**
 * 调用用户配置的模型，把提示词总结成标题。
 *
 * 只在用户点「优化」时触发，不做任何后台请求；未配置 API Key 时不会发起网络调用。
 */
class TitleGenerator(
    private val client: OkHttpClient,
) {

    suspend fun suggest(
        config: ModelConfig,
        prompt: String,
        instruction: String? = null,
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            if (!config.isReady) throw ModelException("尚未配置模型，请先到设置里填写 API Key")
            if (prompt.isBlank()) throw ModelException("提示词为空，无法总结标题")

            val payload = buildJsonObject {
                put("model", config.modelName)
                put("temperature", 0.7)
                put("max_tokens", 64)
                put("stream", false)
                put(
                    "messages",
                    buildJsonArray {
                        add(
                            buildJsonObject {
                                put("role", "system")
                                put("content", TitlePrompt.SYSTEM)
                            },
                        )
                        add(
                            buildJsonObject {
                                put("role", "user")
                                put("content", TitlePrompt.user(prompt, instruction))
                            },
                        )
                    },
                )
            }.toString()

            val request = Request.Builder()
                .url(config.completionsUrl())
                .addHeader("Authorization", "Bearer ${config.apiKey}")
                .addHeader("Content-Type", "application/json")
                .post(payload.toRequestBody(JSON_MEDIA_TYPE))
                .build()

            val body = client.newCall(request).execute().use { response ->
                val text = response.body?.string().orEmpty()
                when {
                    response.isSuccessful -> text
                    response.code == 401 || response.code == 403 ->
                        throw ModelException("API Key 无效或没有该模型的权限（HTTP ${response.code}）")
                    response.code == 404 ->
                        throw ModelException("接口地址不对，请检查 Base URL（HTTP 404）")
                    response.code == 429 ->
                        throw ModelException("请求太频繁或额度不足，请稍后再试（HTTP 429）")
                    else -> throw ModelException("模型服务返回 HTTP ${response.code}")
                }
            }

            TitleResponseParser.parse(body)
        }
    }

    private companion object {
        val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
