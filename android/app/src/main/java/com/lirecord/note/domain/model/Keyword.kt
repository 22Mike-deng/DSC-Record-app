package com.lirecord.note.domain.model

/** 词云库的三个总类。 */
enum class KeywordKind(val label: String, val stored: String) {
    IMAGE("图片", "IMAGE"),
    VIDEO("视频", "VIDEO"),
    COMBO("组合", "COMBO"),
    ;

    companion object {
        fun fromStored(value: String): KeywordKind =
            entries.firstOrNull { it.stored == value } ?: IMAGE
    }
}

/** 子类：编码用于落库，标签用于展示。 */
data class KeywordCategory(val code: String, val label: String)

/** 一条关键词。 */
data class Keyword(
    val id: Long,
    val kind: KeywordKind,
    val categoryCode: String,
    val text: String,
)

/**
 * 内置子类目录。子类先固定，后续要加时在这里补一条即可（老数据不受影响）。
 */
object KeywordCatalog {

    val image: List<KeywordCategory> = listOf(
        KeywordCategory("STYLE", "风格"),
        KeywordCategory("TEXTURE", "质感"),
        KeywordCategory("LIGHT", "光影"),
        KeywordCategory("CAMERA", "摄像机参数"),
        KeywordCategory("IDENTITY", "人物身份"),
        KeywordCategory("FACE", "脸型"),
        KeywordCategory("EYES", "眼型"),
        KeywordCategory("BROWS", "眉毛"),
        KeywordCategory("NOSE", "鼻子"),
        KeywordCategory("MOUTH", "嘴巴"),
        KeywordCategory("FEATURES", "其他五官"),
        KeywordCategory("BODY", "身材"),
        KeywordCategory("OUTFIT", "服装"),
        KeywordCategory("OTHER", "其他"),
    )

    val video: List<KeywordCategory> = listOf(
        KeywordCategory("STYLE_BASE", "基础风格"),
        KeywordCategory("STYLE_ADV", "进阶风格"),
        KeywordCategory("TEXTURE", "质感"),
        KeywordCategory("CAMERA_MOVE", "运镜方式"),
        KeywordCategory("ACTION", "动作"),
        KeywordCategory("EFFECT", "特效"),
        KeywordCategory("RHYTHM", "节奏"),
        KeywordCategory("OTHER", "其他"),
    )

    val combo: List<KeywordCategory> = listOf(
        KeywordCategory("COMBO", "组合"),
        KeywordCategory("OTHER", "其他"),
    )

    /** 内置子类 + 用户自定义子类（自定义排在「其他」之前），最后把置顶子类按置顶顺序提到最前。 */
    fun merge(
        kind: KeywordKind,
        custom: List<KeywordCategory>,
        pinned: List<String> = emptyList(),
    ): List<KeywordCategory> {
        val builtin = categories(kind)
        val merged = if (custom.isEmpty()) {
            builtin
        } else {
            val withoutOther = builtin.filterNot { it.code == "OTHER" }
            val other = builtin.filter { it.code == "OTHER" }
            withoutOther + custom.filter { c -> builtin.none { it.code == c.code } } + other
        }
        return CategoryPins.order(merged, { it.code }, pinned)
    }

    fun categories(kind: KeywordKind): List<KeywordCategory> = when (kind) {
        KeywordKind.IMAGE -> image
        KeywordKind.VIDEO -> video
        KeywordKind.COMBO -> combo
    }

    fun labelOf(kind: KeywordKind, code: String): String = when {
        CategoryPins.isAll(code) -> CategoryPins.ALL_LABEL
        else -> categories(kind).firstOrNull { it.code == code }?.label ?: code
    }

    /** AI 分析返回的是中文标签，这里映射回编码；无法识别时归到「其他」。 */
    fun codeOfLabel(kind: KeywordKind, label: String): String {
        val trimmed = label.trim()
        val list = categories(kind)
        return list.firstOrNull { it.label == trimmed }?.code
            ?: list.firstOrNull { it.code.equals(trimmed, ignoreCase = true) }?.code
            ?: "OTHER"
    }

    /** 单条关键词长度上限，导入与手动添加共用。 */
    const val TEXT_MAX = 40
}
