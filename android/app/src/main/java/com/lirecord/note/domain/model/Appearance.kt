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
 * 外观设置（DataStore 持久化）。
 *
 * - [customColor] 为 0xRRGGBB（无 alpha），为空表示用内置主题色；
 * - [backgroundUri] 为用户通过系统文档选择器选中的图片 / 视频 URI（已申请持久读权限），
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
