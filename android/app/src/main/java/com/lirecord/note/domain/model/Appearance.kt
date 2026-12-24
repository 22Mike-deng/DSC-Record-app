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
) {
    val hasCustomBackground: Boolean
        get() = !backgroundUri.isNullOrBlank() && backgroundKind != null
}
