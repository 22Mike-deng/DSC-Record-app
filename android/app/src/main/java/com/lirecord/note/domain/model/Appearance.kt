package com.lirecord.note.domain.model

/**
 * 外观基础模式。
 *
 * 默认仍是「跟随系统」（兼容旧行为）；用户可在设置 → 外观里明确指定白天 / 夜间 / 护眼。
 */
enum class AppearanceMode(val label: String, val description: String) {
    SYSTEM("跟随系统", "随系统深色或浅色自动切换"),
    LIGHT("白天模式", "明亮清爽的浅色界面"),
    DARK("夜间模式", "低亮度深色界面，适合弱光环境"),
    EYE_CARE("护眼模式", "暖纸色底、低刺激的阅读配色"),
    ;

    companion object {
        fun fromStored(value: String?): AppearanceMode =
            entries.firstOrNull { it.name == value } ?: SYSTEM
    }
}

/**
 * 内置外观样式（节日主题）：只换形状令牌与节日配色，不改变业务数据。
 *
 * - [DEFAULT]：与历史版本完全一致的圆角与配色；
 * - [WINTER_SOLSTICE] / [CHRISTMAS]：在图形令牌表（ui/theme/LiStyle.kt）与
 *   节日配色（ui/theme/AppearanceColors.kt）里各自定义圆角、描边、主色。
 */
enum class AppearanceStyle(val label: String, val description: String) {
    DEFAULT("默认", "简洁圆角与清爽配色，日常样式"),
    WINTER_SOLSTICE("冬至", "暖金与米白，长夜暖光；圆润卡片与暖金描边"),
    CHRISTMAS("圣诞节", "松绿与圣诞红，金色描边；胶囊按钮与节日装饰"),
    ;

    companion object {
        fun fromStored(value: String?): AppearanceStyle =
            entries.firstOrNull { it.name == value } ?: DEFAULT
    }
}

/** 自定义背景的媒体类型。 */
enum class BackgroundKind(val label: String) {
    IMAGE("图片"),
    VIDEO("视频"),
    ;

    companion object {
        fun fromStored(value: String?): BackgroundKind? =
            entries.firstOrNull { it.name == value }
    }
}

/**
 * 系统内置背景（5 张随包图片，001~005）。
 *
 * 设计要点：不新增 DataStore 字段，复用 [AppearanceSettings.backgroundUri] 与
 * [AppearanceSettings.backgroundKind]，只用一个不可与系统 content:// URI 冲突的
 * 自定义 scheme 前缀（[URI_PREFIX]）标记「这是系统背景」，于是透明度、模糊度、
 * 遮罩、移除背景、旧数据迁移全部原样复用；渲染层识别到该前缀就改用包内 drawable
 * 而不是去访问 content URI（因此不需要任何存储权限）。
 */
object SystemBackgrounds {
    const val URI_PREFIX = "sysbg://"

    /** 可用编码，顺序即 UI 展示顺序（001 → 005）。 */
    val codes: List<String> = listOf("001", "002", "003", "004", "005")

    fun uriFor(code: String): String = URI_PREFIX + code

    fun isSystemUri(uri: String?): Boolean = uri != null && uri.startsWith(URI_PREFIX)

    /** 仅当前缀正确且编码在白名单内才返回编码，避免伪造/损坏的 URI 被当成系统背景。 */
    fun codeOf(uri: String?): String? =
        if (isSystemUri(uri)) uri!!.removePrefix(URI_PREFIX).takeIf { it in codes } else null
}

/**
 * 外观设置（DataStore 持久化）。
 *
 * - [customColor] 为 0xRRGGBB（无 alpha），为空表示用内置主题色；
 * - [backgroundUri] 为用户通过系统文档选择器选中的图片 / 视频 URI（已申请持久读权限），
 *   或系统背景的 `sysbg://001` ~ `sysbg://005`（见 [SystemBackgrounds]），
 *   为空表示使用纯色背景。
 */
data class AppearanceSettings(
    val mode: AppearanceMode = AppearanceMode.SYSTEM,
    val customColor: Int? = null,
    val backgroundUri: String? = null,
    val backgroundKind: BackgroundKind? = null,
    /** 背景不透明度：0 完全透明（只剩主题底色与遮罩），100 原样显示。 */
    val backgroundOpacity: Int = 100,
    /** 背景模糊半径（dp）：0 清晰，越大越模糊；图片与视频都生效（视频需 Android 12+）。 */
    val backgroundBlur: Int = 0,
    /** 内置样式（节日主题）：默认 / 冬至 / 圣诞节。 */
    val style: AppearanceStyle = AppearanceStyle.DEFAULT,
) {
    val hasCustomBackground: Boolean
        get() = !backgroundUri.isNullOrBlank() && backgroundKind != null

    /**
     * 当前背景若是系统内置背景，返回编码（001~005），否则返回 null。
     * 只在 [hasCustomBackground] 为真且类型是图片（[BackgroundKind.IMAGE]）时成立：
     * 视频背景下即使 URI 带 sysbg 前缀也不当作系统背景，避免渲染分支误用包内静态图。
     */
    val systemBackgroundCode: String?
        get() = if (hasCustomBackground && backgroundKind == BackgroundKind.IMAGE) {
            SystemBackgrounds.codeOf(backgroundUri)
        } else {
            null
        }

    /** 是否正在使用系统内置背景（渲染层据此走包内 drawable，不访问 content URI）。 */
    val isSystemBackground: Boolean
        get() = systemBackgroundCode != null

    fun normalized(): AppearanceSettings = copy(
        backgroundOpacity = backgroundOpacity.coerceIn(OPACITY_MIN, OPACITY_MAX),
        backgroundBlur = backgroundBlur.coerceIn(BLUR_MIN, BLUR_MAX),
    )

    companion object {
        const val OPACITY_MIN = 0
        const val OPACITY_MAX = 100
        const val BLUR_MIN = 0
        const val BLUR_MAX = 24
    }
}
