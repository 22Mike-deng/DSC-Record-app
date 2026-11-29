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

    /**
     * 解析出真正的补全接口地址，两种填写方式都支持：
     *
     * - 只填根路径（`https://api.deepseek.com/v1`、`https://open.bigmodel.cn/api/paas/v4`）
     *   → 自动补上 [COMPLETIONS_PATH]；
     * - 直接填完整端点（以 `/chat/completions` 结尾，如智谱官方文档里的地址）
     *   → 原样使用，不再重复拼接。
     *
     * 首尾空格与结尾斜杠会被忽略，所以 `.../v1/` 与 `.../chat/completions/` 同样有效。
     * 判断「是否已是完整端点」只看结尾是否是 [COMPLETIONS_PATH] 这个完整路径，
     * 而不是 `contains`，避免 `xxx/chat/completions-v2` 这类地址被误判成完整端点。
     */
    fun completionsUrl(): String {
        val normalized = baseUrl.trim().trimEnd('/')
        return if (normalized.endsWith(COMPLETIONS_PATH)) {
            normalized
        } else {
            normalized + COMPLETIONS_PATH
        }
    }

    companion object {
        const val DEFAULT_BASE_URL = "https://api.deepseek.com/v1"
        const val DEFAULT_MODEL = "deepseek-chat"

        /** OpenAI 兼容的补全路径，根路径写法的补全目标，也是完整端点写法的判定依据。 */
        const val COMPLETIONS_PATH = "/chat/completions"
    }
}

class ModelException(message: String) : Exception(message)
