package com.lirecord.note.data.image

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import com.lirecord.note.domain.model.WatermarkAnchor
import com.lirecord.note.domain.model.WatermarkColor
import com.lirecord.note.domain.model.WatermarkConfig
import com.lirecord.note.domain.model.WatermarkLayout
import com.lirecord.note.domain.model.WatermarkLayouts
import kotlin.math.atan2
import kotlin.math.min

/**
 * 文字水印渲染。
 *
 * 全部尺寸按画布的短边换算，所以同一套参数在预览缩略图与原图上观感一致。
 * 返回**新的** Bitmap，不改动传入的原图。
 */
object WatermarkRenderer {

    fun render(source: Bitmap, config: WatermarkConfig): Bitmap {
        val width = source.width.toFloat()
        val height = source.height.toFloat()
        val output = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        canvas.drawBitmap(source, 0f, 0f, null)

        val text = config.text.trim()
        if (text.isEmpty() || width <= 0f || height <= 0f) return output

        val paint = buildPaint(config, min(width, height))
        val metrics = paint.fontMetrics
        val textWidth = paint.measureText(text)
        val textHeight = metrics.descent - metrics.ascent
        val padding = min(width, height) * 0.035f

        when (config.layout) {
            WatermarkLayout.TILE -> drawTile(canvas, paint, metrics, text, width, height, config)
            WatermarkLayout.DIAGONAL -> drawDiagonal(
                canvas, paint, metrics, text, width, height, textWidth, textHeight,
            )
            WatermarkLayout.CENTER -> drawAt(
                canvas, paint, metrics, text,
                WatermarkLayouts.anchorPoint(
                    WatermarkAnchor.CENTER, width, height, textWidth, textHeight, padding,
                ),
            )
            WatermarkLayout.CORNERS -> WatermarkLayouts.cornerPoints(
                width, height, textWidth, textHeight, padding,
            ).forEach { drawAt(canvas, paint, metrics, text, it) }
            WatermarkLayout.BOTTOM_BAND -> drawBand(
                canvas, paint, metrics, text, width, height, textWidth, textHeight, config,
            )
            WatermarkLayout.POSITION -> drawAt(
                canvas, paint, metrics, text,
                WatermarkLayouts.anchorPoint(
                    config.anchor, width, height, textWidth, textHeight, padding,
                ),
            )
        }
        return output
    }

    private fun buildPaint(config: WatermarkConfig, shortSide: Float): Paint {
        val size = shortSide * config.sizeRatio.coerceIn(WatermarkConfig.SIZE_RANGE)
        return Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = config.color.toArgb()
            alpha = (config.alpha.coerceIn(WatermarkConfig.ALPHA_RANGE) * 255).toInt()
            textSize = size
            textAlign = Paint.Align.LEFT
            typeface = if (config.bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            // 浅色字加暗阴影，压在亮背景上也看得清；黑字不加，否则会糊成一团
            if (config.color != WatermarkColor.BLACK) {
                setShadowLayer(size * 0.08f, 0f, size * 0.04f, Color.argb(110, 0, 0, 0))
            }
        }
    }

    /** 斜向铺满：先把画布绕中心旋转，再在放大到对角线长度的区域里铺网格。 */
    private fun drawTile(
        canvas: Canvas,
        paint: Paint,
        metrics: Paint.FontMetrics,
        text: String,
        width: Float,
        height: Float,
        config: WatermarkConfig,
    ) {
        val textWidth = paint.measureText(text)
        val textHeight = metrics.descent - metrics.ascent
        val gap = textHeight * config.gapRatio.coerceIn(WatermarkConfig.GAP_RANGE)
        val stepX = textWidth + gap
        val stepY = textHeight + gap * 0.55f
        val diagonal = WatermarkLayouts.rotatedDiagonal(width, height)
        val (columns, rows) = WatermarkLayouts.tileGrid(diagonal, diagonal, stepX, stepY)

        canvas.save()
        canvas.rotate(config.angleDeg, width / 2f, height / 2f)
        val startX = width / 2f - (columns - 1) * stepX / 2f
        val startY = height / 2f - (rows - 1) * stepY / 2f
        for (row in 0 until rows) {
            for (column in 0 until columns) {
                val x = startX + column * stepX
                val y = startY + row * stepY - metrics.ascent
                canvas.drawText(text, x, y, paint)
            }
        }
        canvas.restore()
    }

    /** 沿图片对角线方向排一行，角度跟随图片宽高比。 */
    private fun drawDiagonal(
        canvas: Canvas,
        paint: Paint,
        metrics: Paint.FontMetrics,
        text: String,
        width: Float,
        height: Float,
        textWidth: Float,
        textHeight: Float,
    ) {
        val angle = Math.toDegrees(atan2(height.toDouble(), width.toDouble())).toFloat()
        val step = textWidth + textHeight * 1.2f
        val count = ((width / step).toInt() + 1).coerceIn(1, 6)
        canvas.save()
        canvas.rotate(-angle, width / 2f, height / 2f)
        val startX = width / 2f - (count - 1) * step / 2f
        val baseline = height / 2f - (metrics.ascent + metrics.descent) / 2f
        for (index in 0 until count) {
            canvas.drawText(text, startX + index * step, baseline, paint)
        }
        canvas.restore()
    }

    private fun drawAt(
        canvas: Canvas,
        paint: Paint,
        metrics: Paint.FontMetrics,
        text: String,
        mark: WatermarkLayouts.Mark,
    ) {
        canvas.drawText(text, mark.x, mark.y - metrics.ascent, paint)
    }

    /** 底部条幅：半透明黑底 + 居中白字，适合放版权/作者。 */
    private fun drawBand(
        canvas: Canvas,
        paint: Paint,
        metrics: Paint.FontMetrics,
        text: String,
        width: Float,
        height: Float,
        textWidth: Float,
        textHeight: Float,
        config: WatermarkConfig,
    ) {
        val bandHeight = textHeight * 2f
        val bandPaint = Paint().apply {
            color = Color.BLACK
            alpha = (config.alpha.coerceIn(WatermarkConfig.ALPHA_RANGE) * 150).toInt()
        }
        canvas.drawRect(RectF(0f, height - bandHeight, width, height), bandPaint)

        // 条幅上统一用白字：深色底已经把对比度拉开了
        val textPaint = Paint(paint).apply {
            color = Color.WHITE
            alpha = 255
            clearShadowLayer()
        }
        val x = (width - textWidth) / 2f
        val baseline = height - bandHeight / 2f - (metrics.ascent + metrics.descent) / 2f
        canvas.drawText(text, x, baseline, textPaint)
    }

    private fun WatermarkColor.toArgb(): Int = when (this) {
        WatermarkColor.WHITE -> Color.WHITE
        WatermarkColor.BLACK -> Color.BLACK
        WatermarkColor.GOLD -> Color.rgb(0xE8, 0xC0, 0x5A)
        WatermarkColor.BLUE -> Color.rgb(0x5A, 0xA9, 0xF0)
    }
}
