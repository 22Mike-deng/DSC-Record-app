package com.lirecord.note.domain.model

/**
 * 标题优化模型配置。
 *
 * 采用 OpenAI 兼容的 `/chat/completions` 协议，只要服务商支持这个格式都能用，
 * 因此只需要 baseUrl + 模型名 + API Key 三项即可切换服务商。
 *
 * API Key 只保存在本机 DataStore，不进入备份文件，也不会上传到任何第三方。
 */
data class ModelConfig(
    val baseUrl: String = DEFAULT_BASE_URL,
    val modelName: String = DEFAULT_MODEL,
    val apiKey: String = "",
) {
    /** 三项齐全才算配置完成，否则「优化」按钮只提示去配置。 */
    val isReady: Boolean
        get() = apiKey.isNotBlank() && baseUrl.isNotBlank() && modelName.isNotBlank()

    /** 去掉末尾斜杠，避免拼出双斜杠的接口地址。 */
    fun completionsUrl(): String = baseUrl.trim().trimEnd('/') + "/chat/completions"

    companion object {
        const val DEFAULT_BASE_URL = "https://api.deepseek.com/v1"
        const val DEFAULT_MODEL = "deepseek-chat"
    }
}

class ModelException(message: String) : Exception(message)
