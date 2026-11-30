package com.lirecord.note.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lirecord.note.R
import com.lirecord.note.domain.model.RecordDetails
import com.lirecord.note.domain.model.RecordType
import com.lirecord.note.ui.theme.LocalLiColors
import com.lirecord.note.ui.theme.toneMain
import com.lirecord.note.ui.theme.toneOf

@Composable
fun BrandMark(size: Dp = 42.dp) {
    // 注意：不能引用 @mipmap/ic_launcher —— 在 API 26+ 它会解析为自适应图标 XML，
    // painterResource 无法栅格化 AdaptiveIconDrawable，会在首页渲染时抛异常。
    Image(
        painter = painterResource(id = R.drawable.brand_mark),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.28f)),
    )
}

/**
 * 图片记录的网格卡片：封面 + 标题 + 分类 + 更新时间。
 */
@Composable
fun RecordGridCard(
    details: RecordDetails,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalLiColors.current
    val tone = toneOf(details.category.id)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.surface)
            .border(1.dp, colors.line, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(8.dp),
    ) {
        Box {
            RecordCover(
                seed = details.record.id.toInt(),
                type = details.record.type,
                imageUrl = details.record.contentUrl,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.42f),
                cornerRadius = 12.dp,
            )
            TypeBadge(
                type = details.record.type,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(7.dp),
            )
        }
        Spacer(Modifier.height(9.dp))
        Text(
            text = details.record.title,
            style = MaterialTheme.typography.titleMedium,
            color = colors.textPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 2.dp),
        )
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.padding(horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(toneMain(tone)),
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = details.category.name,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            Text(
                text = " · ${details.record.updatedAt.relativeTimeLabel()}",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textFaint,
                maxLines = 1,
            )
        }
    }
}

/**
 * 视频记录行：不内嵌播放器，仅展示入口（FR-VID-03 / FR-VID-04）。
 */
@Composable
fun VideoRow(
    details: RecordDetails,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalLiColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.surface)
            .border(1.dp, colors.line, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RecordCover(
            seed = details.record.id.toInt(),
            type = details.record.type,
            imageUrl = null,
            modifier = Modifier
                .width(96.dp)
                .height(68.dp),
            cornerRadius = 12.dp,
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = details.record.title,
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = buildString {
                    append(details.category.name)
                    append(" · ")
                    append(details.album?.name ?: "未加入专辑")
                },
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = details.record.updatedAt.relativeTimeLabel(),
                style = MaterialTheme.typography.bodySmall,
                color = colors.textFaint,
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = colors.textFaint,
            modifier = Modifier.size(18.dp),
        )
    }
}

/**
 * 分类 / 专辑记录列表使用的通用行，封面固定显示为类型占位。
 */
@Composable
fun RecordRow(
    details: RecordDetails,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalLiColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.surface)
            .border(1.dp, colors.line, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RecordCover(
            seed = details.record.id.toInt(),
            type = details.record.type,
            imageUrl = if (details.record.type == RecordType.IMAGE) details.record.contentUrl else null,
            modifier = Modifier
                .width(72.dp)
                .height(56.dp),
            cornerRadius = 10.dp,
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = details.record.title,
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "${details.category.name} · ${details.record.updatedAt.relativeTimeLabel()}",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = colors.textFaint,
            modifier = Modifier.size(18.dp),
        )
    }
}

/**
 * 首页瀑布流卡片：只显示封面（多图时取首张），不显示标题与分类。
 *
 * 高度按记录 ID 派生固定的宽高比，同一记录每次渲染高度一致，滚动时不会跳动。
 */
@Composable
fun RecordMosaicCard(
    details: RecordDetails,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ratios = listOf(0.78f, 1f, 1.3f, 0.92f)
    val ratio = ratios[(details.record.id % ratios.size).toInt()]
    val imageCount = details.record.allImageUrls.size

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
    ) {
        RecordCover(
            seed = details.record.id.toInt(),
            type = details.record.type,
            imageUrl = details.record.allImageUrls.firstOrNull(),
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(ratio),
            cornerRadius = 16.dp,
        )

        TypeBadge(
            type = details.record.type,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(8.dp),
        )

        if (details.record.type == RecordType.IMAGE && imageCount > 1) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xC7181B2A))
                    .padding(horizontal = 7.dp, vertical = 3.dp),
            ) {
                Text(
                    text = "$imageCount 图",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                )
            }
        }
    }
}
