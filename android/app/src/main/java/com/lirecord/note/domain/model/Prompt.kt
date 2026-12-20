package com.lirecord.note.domain.model

import java.time.Instant

/** 提示词库的标题长度上限，与输入框计数保持一致。 */
const val PROMPT_TITLE_MAX = 60

/** 提示词整段保存的长度上限；超过 20000 字几乎不会是正常提示词。 */
const val PROMPT_TEXT_MAX = 20000

/** 没有任何可用标题时的展示兜底。 */
const val PROMPT_UNTITLED_FALLBACK = "未命名提示词"

/** 无标题时用提示词首行截断作显示的字符数上限。 */
const val PROMPT_DISPLAY_TITLE_MAX = 40

/**
 * 一条提示词：整段原样保存，不拆词、不截断。
 *
 * [title] 可以为空串（表示用户没有命名），展示时由 [displayTitle] 兜底；
 * 内部换行与缩进属于提示词本身，落库与展示都不压缩。
 */
data class Prompt(
    val id: Long,
    val kind: KeywordKind,
    val categoryCode: String,
    val title: String,
    val prompt: String,
    val createdAt: Instant,
    val updatedAt: Instant,
) {
    val isUntitled: Boolean get() = title.isBlank()

    /**
     * 列表与展开弹窗显示的标题：
     * 有标题用标题；无标题取提示词第一个非空行的前 [PROMPT_DISPLAY_TITLE_MAX] 字；
     * 提示词本身也是空白（理论上不会入库）时退到「未命名提示词」。
     */
    val displayTitle: String
        get() {
            val explicit = title.trim()
            if (explicit.isNotEmpty()) return explicit
            val firstLine = prompt.lineSequence()
                .map { it.trim() }
                .firstOrNull { it.isNotEmpty() }
                .orEmpty()
            return firstLine.take(PROMPT_DISPLAY_TITLE_MAX).ifEmpty { PROMPT_UNTITLED_FALLBACK }
        }
}

/** 新增 / 编辑弹窗提交的数据。 */
data class PromptInput(
    val title: String,
    val kind: KeywordKind,
    val categoryCode: String,
    val prompt: String,
)

/**
 * 字段级校验结果，[null] 表示该字段通过。
 * 结构与 [SkillValidationErrors] 一致，便于界面统一取 [firstMessage]。
 */
data class PromptValidationErrors(
    val title: String? = null,
    val category: String? = null,
    val prompt: String? = null,
) {
    val hasError: Boolean
        get() = title != null || category != null || prompt != null

    val firstMessage: String?
        get() = prompt ?: title ?: category

    companion object {
        val None = PromptValidationErrors()
    }
}

/**
 * 提示词字段校验。纯 JVM 实现，可在 `src/test` 直接做单元测试。
 *
 * 标题可选（空串合法）；一旦填写就不能超过 [PROMPT_TITLE_MAX]，
 * 避免截断造成「用户写的标题和保存的不一样」。
 */
object PromptValidator {

    fun validate(input: PromptInput): PromptValidationErrors {
        val title = input.title.trim()
        val category = input.categoryCode.trim()
        val prompt = input.prompt.trim()
        return PromptValidationErrors(
            title = when {
                title.length > PROMPT_TITLE_MAX -> "标题不能超过 $PROMPT_TITLE_MAX 个字符"
                else -> null
            },
            category = when {
                category.isEmpty() -> "请选择子类"
                else -> null
            },
            prompt = when {
                prompt.isEmpty() -> "请输入提示词"
                prompt.length > PROMPT_TEXT_MAX -> "提示词不能超过 $PROMPT_TEXT_MAX 个字符"
                else -> null
            },
        )
    }
}

/**
 * 提示词库的模糊搜索。
 *
 * 规则与 [KeywordFilter] / [SkillFilter] 一致，用户在两处得到相同手感：
 * - 忽略大小写（含非 ASCII），按「包含」匹配；
 * - 空格（含全角空格）分隔多个词时要求全部命中（AND）；
 * - 同时匹配标题与提示词正文；
 * - 空查询返回原列表，由界面决定是否展示搜索态。
 */
object PromptFilter {

    fun filter(prompts: List<Prompt>, query: String): List<Prompt> {
        val terms = terms(query)
        if (terms.isEmpty()) return prompts
        return prompts.filter { matches(it, terms) }
    }

    fun matches(prompt: Prompt, terms: List<String>): Boolean {
        if (terms.isEmpty()) return true
        val haystack = buildString {
            append(prompt.title.lowercase())
            append('\n')
            append(prompt.prompt.lowercase())
        }
        return terms.all { haystack.contains(it) }
    }

    /** 把查询串切成小写词项；全角空格也当分隔符。 */
    fun terms(query: String): List<String> = query
        .lowercase()
        .split(Regex("[\\s\u3000]+"))
        .filter { it.isNotEmpty() }
}

/** 提示词子类：编码落库，标签展示。 */
data class PromptCategory(val code: String, val label: String)

/**
 * 提示词库独立的内置子类目录。
 *
 * 刻意不复用 [KeywordCatalog]：关键词是按词拆分的短词库，提示词是整段模板，
 * 两者对「人像 / 运镜」这类归档维度的划分完全不同，共用会让任一侧的新增子类
 * 泄漏到另一侧，也会让老用户的关键词子类出现在提示词页里。
 */
object PromptCatalog {

    const val CATEGORY_NAME_MAX = 12
    const val CUSTOM_PREFIX = "CUSTOM_"
    const val OTHER_CODE = "OTHER"

    val image: List<PromptCategory> = listOf(
        PromptCategory("PORTRAIT", "人像"),
        PromptCategory("LANDSCAPE", "风景"),
        PromptCategory("ARCHITECTURE", "建筑"),
        PromptCategory("STILL_LIFE", "静物"),
        PromptCategory("ILLUSTRATION", "插画"),
        PromptCategory("ANIME", "动漫"),
        PromptCategory("CONCEPT", "概念设计"),
        PromptCategory("PHOTOGRAPHY", "摄影"),
        PromptCategory("PRODUCT", "产品"),
        PromptCategory("POSTER", "海报"),
        PromptCategory("OTHER", "其他"),
    )

    val video: List<PromptCategory> = listOf(
        PromptCategory("CAMERA", "运镜"),
        PromptCategory("STORYBOARD", "分镜"),
        PromptCategory("SHORT_FILM", "剧情短片"),
        PromptCategory("ANIMATION", "动画"),
        PromptCategory("COMMERCIAL", "广告"),
        PromptCategory("TRANSITION", "转场"),
        PromptCategory("EFFECT", "特效"),
        PromptCategory("OTHER", "其他"),
    )

    val combo: List<PromptCategory> = listOf(
        PromptCategory("WORKFLOW", "工作流"),
        PromptCategory("COMBO", "组合"),
        PromptCategory("OTHER", "其他"),
    )

    fun categories(kind: KeywordKind): List<PromptCategory> = when (kind) {
        KeywordKind.IMAGE -> image
        KeywordKind.VIDEO -> video
        KeywordKind.COMBO -> combo
    }

    /**
     * 内置子类 + 用户自定义子类：
     * 自定义排在「其他」之前（「其他」永远收尾），与内置编码冲突或彼此重复的不收；
     * 最后把置顶子类按置顶顺序提到最前。
     */
    fun merge(
        kind: KeywordKind,
        custom: List<PromptCategory>,
        pinned: List<String> = emptyList(),
    ): List<PromptCategory> {
        val builtin = categories(kind)
        val merged = if (custom.isEmpty()) {
            builtin
        } else {
            val other = builtin.filter { it.code == OTHER_CODE }
            val withoutOther = builtin.filterNot { it.code == OTHER_CODE }
            val builtinCodes = builtin.map { it.code }.toSet()
            val acceptedCustom = custom
                .filter { it.code !in builtinCodes }
                .distinctBy { it.code }
            withoutOther + acceptedCustom + other
        }
        return CategoryPins.order(merged, { it.code }, pinned)
    }

    fun labelOf(kind: KeywordKind, code: String): String = when {
        CategoryPins.isAll(code) -> CategoryPins.ALL_LABEL
        else -> categories(kind).firstOrNull { it.code == code }?.label ?: code
    }
}
