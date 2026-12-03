package com.lirecord.note.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.remember
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.lirecord.note.data.image.LocalImageStore
import com.lirecord.note.domain.model.RecordType
import kotlin.random.Random

/**
 * 封面区域。
 *
 * 图片记录优先加载用户提供的链接（FR-IMG-03）；加载中、失败或非图片时，
 * 底层的内嵌矢量插画即为占位图（FR-IMG-04）。视频记录始终显示类型占位与播放标识（FR-VID-03）。
 */
@Composable
fun RecordCover(
    seed: Int,
    type: RecordType,
    imageUrl: String?,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 16.dp,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius))
            .background(Color(0xFF151C39)),
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            paintGenerativeCover(seed)
        }

        val context = LocalContext.current
        // 本地图存的是 local:// 文件名，要换成 File 才能加载
        val imageModel = remember(imageUrl) { LocalImageStore.model(context, imageUrl) }
        if (type == RecordType.IMAGE && imageModel != null) {
            AsyncImage(
                model = imageModel,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
            )
        }

        if (type == RecordType.VIDEO) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(46.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0x9E111827)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = "视频",
                    tint = Color.White,
                )
            }
        }
    }
}

/**
 * 只画由种子决定的生成式封面，不含任何网络图片。
 *
 * 首页瀑布流卡片在真实图片之上叠这一层作为占位，加载中或加载失败时也不会留白。
 */
@Composable
fun GenerativeCover(seed: Int, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.background(Color(0xFF151C39)),
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            paintGenerativeCover(seed)
        }
    }
}

@Composable
fun TypeBadge(type: RecordType, modifier: Modifier = Modifier) {
    val isImage = type == RecordType.IMAGE
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xC7181B2A))
            .padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
        Text(
            text = if (isImage) "图片" else "视频",
            color = Color.White,
            style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
        )
    }
}

/** 置顶标记：盖在封面右上角的小徽标。 */
@Composable
fun PinBadge(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xCC5B3DF5))
            .padding(horizontal = 7.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Filled.PushPin,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(11.dp),
        )
        Spacer(Modifier.width(3.dp))
        Text(
            text = "置顶",
            color = Color.White,
            style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
        )
    }
}

private data class CoverPalette(
    val background: Color,
    val accents: List<Color>,
)

private val coverPalettes = listOf(
    CoverPalette(
        background = Color(0xFF151C39),
        accents = listOf(Color(0xFFB7A7FF), Color(0xFFEF6FB2), Color(0xFF67D5EF)),
    ),
    CoverPalette(
        background = Color(0xFFF2D8C8),
        accents = listOf(Color(0xFF7FB7C7), Color(0xFF4D8FA9), Color(0xFFFFF2D9)),
    ),
    CoverPalette(
        background = Color(0xFFC7D4C2),
        accents = listOf(Color(0xFF7D9B77), Color(0xFF456C4E), Color(0xFFDCE9DF)),
    ),
    CoverPalette(
        background = Color(0xFFEFE7DA),
        accents = listOf(Color(0xFFC9BBA8), Color(0xFF9D8E7B), Color(0xFFFAF6EF)),
    ),
    CoverPalette(
        background = Color(0xFF332B2A),
        accents = listOf(Color(0xFFC99B5B), Color(0xFFE3BE7C), Color(0xFF78906F)),
    ),
)

/**
 * 由记录种子决定的抽象封面，保证同一记录视觉稳定且不依赖网络素材。
 */
private fun DrawScope.paintGenerativeCover(seed: Int) {
    val palette = coverPalettes[seed.mod(coverPalettes.size)]
    drawRect(color = palette.background)

    val random = Random(seed)

    repeat(3) { index ->
        val center = Offset(
            x = size.width * (0.12f + 0.76f * random.nextFloat()),
            y = size.height * (0.12f + 0.76f * random.nextFloat()),
        )
        val radius = size.minDimension * (0.12f + 0.20f * random.nextFloat())
        drawCircle(
            color = palette.accents[index % palette.accents.size].copy(alpha = 0.30f),
            radius = radius,
            center = center,
        )
    }

    val bandY = size.height * (0.62f + 0.16f * random.nextFloat())
    drawLine(
        color = palette.accents[0].copy(alpha = 0.75f),
        start = Offset(0f, bandY),
        end = Offset(size.width, bandY - size.height * 0.14f),
        strokeWidth = size.minDimension * 0.035f,
    )

    repeat(2) { index ->
        val y = size.height * (0.24f + 0.18f * index)
        drawLine(
            color = palette.accents[2 % palette.accents.size].copy(alpha = 0.55f),
            start = Offset(size.width * 0.12f, y),
            end = Offset(size.width * 0.12f + size.width * 0.34f, y),
            strokeWidth = size.minDimension * 0.016f,
        )
    }
}
