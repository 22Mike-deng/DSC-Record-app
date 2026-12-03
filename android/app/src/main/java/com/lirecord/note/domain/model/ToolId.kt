package com.lirecord.note.domain.model

/** 工具清单。图标可在工具页长按自定义，这里给默认值。 */
enum class ToolId(val route: String, val title: String, val description: String, val defaultIcon: ToolIcon) {
    SPLIT(
        route = "tool-split",
        title = "图片分割",
        description = "九宫格、三列、心形与自由分割",
        defaultIcon = ToolIcon.GRID,
    ),
    COMPRESS(
        route = "tool-compress",
        title = "图片压缩",
        description = "多格式压缩，前后对比看效果",
        defaultIcon = ToolIcon.COMPRESS,
    ),
    WATERMARK(
        route = "tool-watermark",
        title = "图片加水印",
        description = "文字水印，六种布局实时预览",
        defaultIcon = ToolIcon.WATERMARK,
    ),
    BROWSER(
        route = "tool-browser",
        title = "浏览器",
        description = "输入网址即可浏览网页",
        defaultIcon = ToolIcon.WEB,
    ),
    ;

    companion object {
        fun fromRoute(route: String): ToolId? = entries.firstOrNull { it.route == route }
    }
}

/** 可选图标（存的是枚举名，避免存资源 id）。 */
enum class ToolIcon(val label: String) {
    GRID("宫格"),
    COMPRESS("压缩"),
    IMAGE("图片"),
    CROP("裁剪"),
    PALETTE("调色"),
    BOLT("闪电"),
    STAR("星标"),
    WATERMARK("水印"),
    WEB("浏览"),
    TOOL("工具"),
    ;

    companion object {
        fun fromStored(value: String?): ToolIcon? = entries.firstOrNull { it.name == value }
    }
}
