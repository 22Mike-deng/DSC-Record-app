package com.lirecord.note.domain.model

/** 水印布局方式。 */
enum class WatermarkLayout(val label: String, val hint: String) {
    TILE("平铺", "斜向铺满整张图"),
    DIAGONAL("对角", "沿对角线排一行"),
    CENTER("居中", "中间一个大字"),
    CORNERS("四角", "四个角各一个"),
    BOTTOM_BAND("底栏", "底部半透明条幅"),
    POSITION("单点", "九宫格里选一个位置"),
    ;
}

/** 九宫格锚点，POSITION 布局用。 */
enum class WatermarkAnchor(val label: String) {
    TOP_LEFT("左上"),
    TOP_CENTER("上"),
    TOP_RIGHT("右上"),
    CENTER_LEFT("左"),
    CENTER("中"),
    CENTER_RIGHT("右"),
    BOTTOM_LEFT("左下"),
    BOTTOM_CENTER("下"),
    BOTTOM_RIGHT("右下"),
    ;

    val column: Int get() = ordinal % 3
    val row: Int get() = ordinal / 3
}

/** 水印颜色，渲染时映射为具体色值（纯领域层不依赖 android.graphics）。 */
enum class WatermarkColor(val label: String) {
    WHITE("白"),
    BLACK("黑"),
    GOLD("金"),
    BLUE("蓝"),
    ;
}

/**
 * 一次水印渲染的完整参数。
 *
 * 尺寸都用**相对比例**表达（相对画布短边），这样同一套参数在缩略预览和原图上观感一致。
 */
data class WatermarkConfig(
    val text: String = "DSC-Record",
    val layout: WatermarkLayout = WatermarkLayout.TILE,
    val anchor: WatermarkAnchor = WatermarkAnchor.BOTTOM_RIGHT,
    val color: WatermarkColor = WatermarkColor.WHITE,
    /** 字号相对短边的比例。 */
    val sizeRatio: Float = 0.045f,
    /** 不透明度 0~1。 */
    val alpha: Float = 0.4f,
    /** 平铺角度（度）。负值向右上倾斜。 */
    val angleDeg: Float = -30f,
    /** 平铺间距，单位为字高的倍数。 */
    val gapRatio: Float = 2.4f,
    val bold: Boolean = true,
) {
    companion object {
        val SIZE_RANGE = 0.02f..0.12f
        val ALPHA_RANGE = 0.05f..1f
        val GAP_RANGE = 1.2f..6f
    }
}

/**
 * 水印落点计算。抽成纯函数，避免为「位置算得对不对」去跑真机。
 *
 * 所有坐标是文字**左上角**，调用方直接 `drawText(x, y + ascent, ...)` 之类自行换算。
 */
object WatermarkLayouts {

    data class Mark(val x: Float, val y: Float)

    /**
     * 平铺需要多少行多少列才能盖住给定区域（含旋转后的包围盒）。
     *
     * @param stepX 单列的横向步长（字宽 + 间距）
     * @param stepY 单行的纵向步长（字高 + 间距）
     */
    fun tileGrid(areaWidth: Float, areaHeight: Float, stepX: Float, stepY: Float): Pair<Int, Int> {
        if (areaWidth <= 0f || areaHeight <= 0f || stepX <= 0f || stepY <= 0f) return 0 to 0
        val columns = ((areaWidth / stepX).toInt() + 2).coerceAtLeast(1)
        val rows = ((areaHeight / stepY).toInt() + 2).coerceAtLeast(1)
        return columns to rows
    }

    /** 九宫格锚点下，文字块的左上角坐标。 */
    fun anchorPoint(
        anchor: WatermarkAnchor,
        canvasWidth: Float,
        canvasHeight: Float,
        blockWidth: Float,
        blockHeight: Float,
        padding: Float,
    ): Mark {
        val x = when (anchor.column) {
            0 -> padding
            1 -> (canvasWidth - blockWidth) / 2f
            else -> canvasWidth - blockWidth - padding
        }
        val y = when (anchor.row) {
            0 -> padding
            1 -> (canvasHeight - blockHeight) / 2f
            else -> canvasHeight - blockHeight - padding
        }
        return Mark(x, y)
    }

    /** 四个角的内边距位置。 */
    fun cornerPoints(
        canvasWidth: Float,
        canvasHeight: Float,
        blockWidth: Float,
        blockHeight: Float,
        padding: Float,
    ): List<Mark> = listOf(
        WatermarkAnchor.TOP_LEFT,
        WatermarkAnchor.TOP_RIGHT,
        WatermarkAnchor.BOTTOM_LEFT,
        WatermarkAnchor.BOTTOM_RIGHT,
    ).map { anchorPoint(it, canvasWidth, canvasHeight, blockWidth, blockHeight, padding) }

    /** 旋转后的包围盒边长，用于平铺时保证四角不漏。 */
    fun rotatedDiagonal(width: Float, height: Float): Float =
        kotlin.math.hypot(width.toDouble(), height.toDouble()).toFloat()
}
