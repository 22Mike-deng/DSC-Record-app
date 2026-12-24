package com.lirecord.note.ui.theme

import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.lirecord.note.domain.model.AppearanceStyle

/**
 * 内置样式的「形状令牌」：卡片圆角/描边、按钮圆角/描边、首页渐变。
 *
 * 与 [LiColors] 分开，是因为配色随「模式 + RGB 自定义」变化，而形状只跟样式走；
 * 拆成两个 CompositionLocal 后，切换主题色不会连带重建形状判断。
 *
 * 默认样式的取值与历史版本逐项一致（16dp 圆角、1dp 线条色边框、无按钮描边、紫渐变）。
 */
@Immutable
data class LiStyle(
    val style: AppearanceStyle = AppearanceStyle.DEFAULT,
    /** 卡片圆角（dp）。 */
    val cardRadius: Int = 16,
    /** 卡片边框宽度（dp），0 表示无边框。 */
    val cardBorderWidth: Float = 1f,
    /** 卡片边框颜色，null 时回落到 colors.line。 */
    val cardBorderColor: Color? = null,
    /** 主按钮圆角（dp）。 */
    val primaryButtonRadius: Int = 16,
    /** 次按钮圆角（dp）。 */
    val secondaryButtonRadius: Int = 16,
    /** 按钮描边宽度（dp），0 表示无描边。 */
    val buttonBorderWidth: Float = 0f,
    /** 按钮描边颜色，null 时由按钮自己用主色/线条色兜底。 */
    val buttonBorderColor: Color? = null,
    /** 首页创作库卡片背景渐变（首色 → 尾色）。 */
    val heroGradient: List<Color> = listOf(Color(0xFF7B6BFF), Color(0xFF5B4DE0)),
)

/** 样式 → 形状令牌表；新增样式只需在这里补一条。 */
object LiStyles {

    private val Default = LiStyle()

    /** 冬至：圆润卡片 + 暖金描边，按钮略收紧的圆角。 */
    private val WinterSolstice = LiStyle(
        style = AppearanceStyle.WINTER_SOLSTICE,
        cardRadius = 18,
        cardBorderWidth = 1.5f,
        cardBorderColor = Color(0xFFD9A25F),
        primaryButtonRadius = 14,
        secondaryButtonRadius = 14,
        buttonBorderWidth = 1f,
        buttonBorderColor = Color(0xFFD9A25F),
        heroGradient = listOf(Color(0xFFD99A5B), Color(0xFF8A5A33)),
    )

    /** 圣诞节：胶囊按钮 + 金色描边，卡片更方正。 */
    private val Christmas = LiStyle(
        style = AppearanceStyle.CHRISTMAS,
        cardRadius = 14,
        cardBorderWidth = 1.5f,
        cardBorderColor = Color(0xFFD4A24C),
        primaryButtonRadius = 25,
        secondaryButtonRadius = 25,
        buttonBorderWidth = 1.5f,
        buttonBorderColor = Color(0xFFF0C36A),
        heroGradient = listOf(Color(0xFFC0453F), Color(0xFF1F5E44)),
    )

    fun of(style: AppearanceStyle): LiStyle = when (style) {
        AppearanceStyle.DEFAULT -> Default
        AppearanceStyle.WINTER_SOLSTICE -> WinterSolstice
        AppearanceStyle.CHRISTMAS -> Christmas
    }
}

val LocalLiStyle = staticCompositionLocalOf { LiStyles.of(AppearanceStyle.DEFAULT) }

/** 当前样式的卡片圆角形状；卡片与折叠模块统一走这个形状。 */
@Composable
fun liCardShape(): RoundedCornerShape = RoundedCornerShape(LocalLiStyle.current.cardRadius.dp)

/**
 * 按当前样式给卡片描边：默认 1dp 线条色，节日样式是更粗的暖金/金色描边。
 *
 * @param highlight 选中/强调态的颜色，非空时用 [highlightWidth] 覆盖样式边框（选中态优先）。
 */
@Composable
fun Modifier.liCardBorder(
    shape: Shape,
    highlight: Color? = null,
    highlightWidth: Dp = 1.5.dp,
): Modifier {
    val colors = LocalLiColors.current
    val style = LocalLiStyle.current
    val width = if (highlight != null) highlightWidth else style.cardBorderWidth.dp
    val color = highlight ?: style.cardBorderColor ?: colors.line
    return if (width <= 0.dp) this else border(width, color, shape)
}
