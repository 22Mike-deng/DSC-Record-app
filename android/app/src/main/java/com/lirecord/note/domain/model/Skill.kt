package com.lirecord.note.domain.model

import java.time.Instant

/**
 * 一条收录的 Skill：名称 + 自由类别 + 安装提示词 + 可选来源。
 *
 * 提示词里的内部换行属于内容本身，只在写入前去掉首尾空白，不压缩中间格式，
 * 这样用户复制出去的提示词和豆包收到的完全一致。
 */
data class Skill(
    val id: Long,
    val name: String,
    val category: String,
    val prompt: String,
    val sourceUrl: String? = null,
    val favorite: Boolean = false,
    /** 置顶时间；null 表示未置顶。列表按「置顶 → 收藏 → 更新时间」排序。 */
    val pinnedAt: Instant? = null,
    val createdAt: Instant,
    val updatedAt: Instant,
) {
    val isPinned: Boolean get() = pinnedAt != null

    val hasSource: Boolean get() = !sourceUrl.isNullOrBlank()

    /**
     * 只有 http/https 来源能用系统浏览器打开。
     * `git@github.com:…`、`ssh://…` 这类地址交给系统浏览器只会打开失败页，因此仅支持复制。
     */
    val webSourceUrl: String?
        get() = sourceUrl?.trim()?.takeIf { SkillValidator.isWebSource(it) }
}

/** 类别 chip 展示的条数；只统计库里真实存在的类别，不预设任何固定类别。 */
data class SkillCategoryCount(
    val category: String,
    val count: Int,
)

/** 新增 / 编辑弹窗提交的数据。 */
data class SkillInput(
    val name: String,
    val category: String,
    val prompt: String,
    val sourceUrl: String? = null,
)

object SkillCatalog {
    const val NAME_MAX = 40
    const val CATEGORY_MAX = 12
    const val PROMPT_MAX = 8000
    const val SOURCE_MAX = 2048
}

/**
 * 字段级校验结果，[null] 表示该字段通过。
 * 与 [RecordValidationErrors] 保持同样的结构，便于界面统一取 [firstMessage]。
 */
data class SkillValidationErrors(
    val name: String? = null,
    val category: String? = null,
    val prompt: String? = null,
    val source: String? = null,
) {
    val hasError: Boolean
        get() = name != null || category != null || prompt != null || source != null

    val firstMessage: String?
        get() = name ?: prompt ?: category ?: source

    companion object {
        val None = SkillValidationErrors()
    }
}

/**
 * Skill 字段校验。纯 JVM 实现，可在 `src/test` 直接做单元测试。
 *
 * 来源接受任意文本（http(s)、`git@host:path`、`ssh://…`），不做 http 强校验，
 * 因为很多 Skill 来源本身就是 git 仓库地址。
 */
object SkillValidator {

    private val webSource = Regex("^https?://.+", RegexOption.IGNORE_CASE)

    fun validate(input: SkillInput): SkillValidationErrors {
        val name = input.name.trim()
        val category = input.category.trim()
        val prompt = input.prompt.trim()
        val source = input.sourceUrl?.trim().orEmpty()

        return SkillValidationErrors(
            name = when {
                name.isEmpty() -> "请输入名称"
                name.length > SkillCatalog.NAME_MAX -> "名称不能超过 ${SkillCatalog.NAME_MAX} 个字符"
                else -> null
            },
            prompt = when {
                prompt.isEmpty() -> "请输入提示词"
                prompt.length > SkillCatalog.PROMPT_MAX ->
                    "提示词不能超过 ${SkillCatalog.PROMPT_MAX} 个字符"
                else -> null
            },
            category = when {
                category.isEmpty() -> "请输入类别"
                category.length > SkillCatalog.CATEGORY_MAX ->
                    "类别不能超过 ${SkillCatalog.CATEGORY_MAX} 个字符"
                else -> null
            },
            source = when {
                source.length > SkillCatalog.SOURCE_MAX ->
                    "来源不能超过 ${SkillCatalog.SOURCE_MAX} 个字符"
                else -> null
            },
        )
    }

    /** 来源是否可以用系统浏览器打开（只认 http/https）。 */
    fun isWebSource(raw: String): Boolean = webSource.containsMatchIn(raw.trim())
}

/**
 * Skills 列表的模糊搜索（类别过滤在数据库侧完成，这里只负责关键词）。
 *
 * 规则与 [KeywordFilter] 一致，便于用户在两处得到相同手感：
 * - 忽略大小写，按「包含」匹配；
 * - 空格（含全角空格）分隔多个词时要求**全部命中**（AND）；
 * - 空查询返回原列表，由界面决定是否展示搜索态。
 */
object SkillFilter {

    fun filter(skills: List<Skill>, query: String): List<Skill> {
        val terms = terms(query)
        if (terms.isEmpty()) return skills
        return skills.filter { matches(it, terms) }
    }

    fun matches(skill: Skill, terms: List<String>): Boolean {
        if (terms.isEmpty()) return true
        val haystack = buildString {
            append(skill.name.lowercase())
            append('\n')
            append(skill.prompt.lowercase())
            skill.sourceUrl?.let {
                append('\n')
                append(it.lowercase())
            }
        }
        return terms.all { haystack.contains(it) }
    }

    /** 把查询串切成小写词项；全角空格也当分隔符。 */
    fun terms(query: String): List<String> = query
        .lowercase()
        .split(Regex("[\\s\u3000]+"))
        .filter { it.isNotEmpty() }
}
