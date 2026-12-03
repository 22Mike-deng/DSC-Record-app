package com.lirecord.note.domain.validation

import com.lirecord.note.domain.model.ImageRef
import com.lirecord.note.domain.model.MAX_IMAGES
import com.lirecord.note.domain.model.RecordInput
import com.lirecord.note.domain.model.RecordType

/**
 * 字段级校验结果，[null] 表示该字段通过。
 * 错误文案统一为中文（FR-EDIT-01）。
 */
data class RecordValidationErrors(
    val title: String? = null,
    val contentUrl: String? = null,
    val prompt: String? = null,
    val category: String? = null,
) {
    val hasError: Boolean
        get() = title != null || contentUrl != null || prompt != null || category != null

    /** 用于提示条展示的第一条错误。 */
    val firstMessage: String?
        get() = title ?: contentUrl ?: prompt ?: category

    companion object {
        val None = RecordValidationErrors()
    }
}

/**
 * 记录校验规则（《01-需求规格说明书》6.4 校验规则）。
 *
 * 该对象为纯 JVM 实现，便于在 `src/test` 中直接做单元测试，
 * 不依赖 Android 框架。
 */
object RecordValidator {

    const val TITLE_MAX = 120
    const val URL_MAX = 2048
    const val PROMPT_MAX = 20000

    private val httpUrl = Regex("^https?://.+", RegexOption.IGNORE_CASE)

    fun validate(input: RecordInput): RecordValidationErrors {
        val title = input.title.trim()
        val url = input.contentUrl.trim()
        val prompt = input.prompt.trim()

        val extraImages = if (input.type == RecordType.IMAGE) {
            input.imageUrls.map { it.trim() }.filter { it.isNotEmpty() }
        } else {
            emptyList()
        }
        val imagesError = when {
            extraImages.size + 1 > MAX_IMAGES -> "最多只能添加 $MAX_IMAGES 张图片"
            extraImages.any { it.length > URL_MAX } -> "图片链接不能超过 $URL_MAX 个字符"
            extraImages.any { !isValidImageRef(it) } -> "请为每张图片填写有效链接，或重新从相册选择"
            extraImages.any { it == url } -> "图片链接不能与首图重复"
            else -> null
        }

        return RecordValidationErrors(
            title = when {
                title.isEmpty() -> "请输入标题"
                title.length > TITLE_MAX -> "标题不能超过 $TITLE_MAX 个字符"
                else -> null
            },
            contentUrl = when {
                url.isEmpty() -> "请输入链接或从相册选择图片"
                url.length > URL_MAX -> "链接不能超过 $URL_MAX 个字符"
                !isValidImageRef(url) -> "请输入有效链接，或从相册选择图片"
                imagesError != null -> imagesError
                else -> null
            },
            prompt = when {
                prompt.isEmpty() -> "请输入生成提示词"
                prompt.length > PROMPT_MAX -> "提示词不能超过 $PROMPT_MAX 个字符"
                else -> null
            },
            category = if (input.categoryId == null) "请选择分类" else null,
        )
    }

    /**
     * 只允许 http/https，且必须存在有效主机名（《02-技术方案》7.1）。
     * 不要求链接当前可访问，避免过期链接无法保存。
     */
    /** 图片来源可以是网络链接，也可以是本地图片（`local://`）。 */
    fun isValidImageRef(raw: String): Boolean =
        ImageRef.isLocal(raw) || isValidHttpUrl(raw)

    fun isValidHttpUrl(raw: String): Boolean {
        if (!httpUrl.containsMatchIn(raw)) return false
        return try {
            val uri = java.net.URI(raw)
            val host = uri.host
            !host.isNullOrBlank() && !host.startsWith(".") && !host.endsWith(".") && host.contains('.')
        } catch (error: Exception) {
            false
        }
    }
}

/**
 * 分类 / 专辑名称校验。分类上限 40，专辑上限 60（FR-CAT-02 / FR-ALB-02）。
 */
object NameValidator {

    const val CATEGORY_MAX = 40
    const val ALBUM_MAX = 60

    fun validateCategoryName(raw: String): String? {
        val name = raw.trim()
        return when {
            name.isEmpty() -> "请输入分类名称"
            name.length > CATEGORY_MAX -> "分类名称不能超过 $CATEGORY_MAX 个字符"
            else -> null
        }
    }

    fun validateAlbumName(raw: String): String? {
        val name = raw.trim()
        return when {
            name.isEmpty() -> "请输入专辑名称"
            name.length > ALBUM_MAX -> "专辑名称不能超过 $ALBUM_MAX 个字符"
            else -> null
        }
    }
}
