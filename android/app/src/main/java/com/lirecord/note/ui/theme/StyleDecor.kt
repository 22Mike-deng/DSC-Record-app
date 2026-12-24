package com.lirecord.note.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.lirecord.note.domain.model.AppearanceStyle
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * 节日样式的背景装饰层：在内容之上画低透明度的雪花 / 暖光圆斑。
 *
 * 只负责「节日氛围」：
 * - 不加任何 pointerInput，不消费手势，页面照常滑动点击；
 * - 全部用相对 [DrawScope.size] 的固定比例坐标（确定性），不会每帧抖动；
 * - 透明度压在 0.08~0.20，叠在文字下方仍然清晰可读。
 *
 * 默认样式直接返回，不额外绘制（保持零开销）。
 */
@Composable
fun ThemeStyleDecor(style: AppearanceStyle, modifier: Modifier = Modifier) {
    if (style == AppearanceStyle.DEFAULT) return
    Canvas(modifier = modifier.fillMaxSize()) {
        when (style) {
            AppearanceStyle.CHRISTMAS -> drawChristmasDecor()
            AppearanceStyle.WINTER_SOLSTICE -> drawWinterGlowDecor()
            AppearanceStyle.DEFAULT -> Unit
        }
    }
}

/** 圣诞：边缘少量雪点 + 几片线条雪花（白色 / 金色）。 */
private fun DrawScope.drawChristmasDecor() {
    val minor = size.minDimension

    // 雪点：横向比例、纵向比例、半径（相对 minDimension），刻意避开中间的阅读区
    val snowDots = listOf(
        Triple(0.06f, 0.045f, 0.009f),
        Triple(0.22f, 0.085f, 0.006f),
        Triple(0.93f, 0.060f, 0.011f),
        Triple(0.78f, 0.035f, 0.006f),
        Triple(0.04f, 0.30f, 0.007f),
        Triple(0.96f, 0.42f, 0.008f),
        Triple(0.09f, 0.66f, 0.006f),
        Triple(0.91f, 0.74f, 0.010f),
        Triple(0.18f, 0.93f, 0.009f),
        Triple(0.85f, 0.96f, 0.007f),
        Triple(0.52f, 0.025f, 0.005f),
        Triple(0.44f, 0.975f, 0.006f),
    )
    snowDots.forEachIndexed { index, (fx, fy, fr) ->
        // 金色雪点做点缀，其余为白色
        val color = if (index % 4 == 0) Color(0xFFF0C36A) else Color.White
        drawCircle(
            color = color.copy(alpha = if (index % 4 == 0) 0.16f else 0.20f),
            radius = minor * fr,
            center = Offset(size.width * fx, size.height * fy),
        )
    }

    // 雪花：中心 + 三根交叉线（六角星形），只在四角附近，避开主要内容
    val snowflakes = listOf(
        Triple(0.13f, 0.17f, 0.030f),
        Triple(0.88f, 0.22f, 0.024f),
        Triple(0.10f, 0.78f, 0.022f),
        Triple(0.90f, 0.86f, 0.028f),
    )
    snowflakes.forEachIndexed { index, (fx, fy, fr) ->
        val color = if (index % 2 == 0) Color.White else Color(0xFFF0C36A)
        drawSnowflake(
            center = Offset(size.width * fx, size.height * fy),
            radius = minor * fr,
            color = color.copy(alpha = if (index % 2 == 0) 0.18f else 0.14f),
            strokeWidth = minor * 0.004f,
        )
    }
}

/** 三根过圆心的直线即六瓣雪花；线宽随屏宽缩放，避免大屏上细到看不见。 */
private fun DrawScope.drawSnowflake(
    center: Offset,
    radius: Float,
    color: Color,
    strokeWidth: Float,
) {
    for (arm in 0 until 3) {
        val angle = arm * PI / 3.0
        val dx = (cos(angle) * radius).toFloat()
        val dy = (sin(angle) * radius).toFloat()
        drawLine(
            color = color,
            start = Offset(center.x - dx, center.y - dy),
            end = Offset(center.x + dx, center.y + dy),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round,
        )
    }
}

/** 冬至：四角与边缘的暖橙 / 暖金柔光圆斑，像长夜里的灯笼与灯火。 */
private fun DrawScope.drawWinterGlowDecor() {
    val minor = size.minDimension

    // 横向比例、纵向比例、半径（相对 minDimension）、颜色、透明度
    data class Glow(val fx: Float, val fy: Float, val fr: Float, val color: Color, val alpha: Float)

    val glows = listOf(
        Glow(0.02f, 0.02f, 0.34f, Color(0xFFD99A5B), 0.16f),
        Glow(0.98f, 0.10f, 0.26f, Color(0xFFD9A25F), 0.12f),
        Glow(0.04f, 0.92f, 0.30f, Color(0xFFE0A45F), 0.13f),
        Glow(0.96f, 0.94f, 0.32f, Color(0xFFD99A5B), 0.14f),
        Glow(0.50f, 0.01f, 0.18f, Color(0xFFE0A45F), 0.08f),
        Glow(0.50f, 0.99f, 0.18f, Color(0xFFD99A5B), 0.08f),
    )
    glows.forEach { glow ->
        val center = Offset(size.width * glow.fx, size.height * glow.fy)
        val radius = minor * glow.fr
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(glow.color.copy(alpha = glow.alpha), Color.Transparent),
                center = center,
                radius = radius,
            ),
            radius = radius,
            center = center,
        )
    }
}
