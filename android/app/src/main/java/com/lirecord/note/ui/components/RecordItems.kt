package com.lirecord.note.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImagePainter
import coil.compose.rememberAsyncImagePainter
import com.lirecord.note.R
import com.lirecord.note.domain.model.RecordDetails
import com.lirecord.note.data.image.LocalImageStore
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
 * 图片记录的网格卡片：封面 + 标题 + 分类 + 更新时间。长按进入置顶操作。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun RecordGridCard(
    details: RecordDetails,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
) {
    val colors = LocalLiColors.current
    val tone = toneOf(details.category.id)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.surface)
            .border(1.dp, colors.line, RoundedCornerShape(16.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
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
            if (details.record.isPinned) {
                PinBadge(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(7.dp),
                )
            }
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
 * 视频记录行：不内嵌播放器，仅展示入口（FR-VID-03 / FR-VID-04）。长按进入置顶操作。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun VideoRow(
    details: RecordDetails,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
) {
    val colors = LocalLiColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.surface)
            .border(1.dp, colors.line, RoundedCornerShape(16.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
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
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (details.record.isPinned) {
                    Icon(
                        imageVector = Icons.Filled.PushPin,
                        contentDescription = "已置顶",
                        tint = colors.primary,
                        modifier = Modifier.size(13.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                }
                Text(
                    text = details.record.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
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
 * 宽高比如实反映作品本身：
 * - 图片记录用 Coil painter 的 intrinsicSize 换算真实比例，加载完成前/失败时回退 3:4；
 * - 视频记录只存链接、拿不到元数据，统一按 3:4 竖版展示生成式封面与播放标识。
 *
 * 比例固定钳制在 [MIN_COVER_RATIO]..[MAX_COVER_RATIO]，超长图不会把卡片撑爆；
 * 同一记录的比例是稳定的，不会随机跳动。
 */
/**
 * 已解析过的封面比例缓存（按图片地址）。
 *
 * 只影响展示：命中后首帧就是正确比例，不会先按 3:4 渲染再跳变。
 */
internal object CoverRatioCache {
    private val ratios = java.util.concurrent.ConcurrentHashMap<String, Float>()

    fun get(url: String): Float? = ratios[url]

    fun put(url: String, ratio: Float) {
        if (ratio.isFinite() && ratio > 0f) ratios[url] = ratio
    }
}

@Composable
fun RecordMosaicCard(
    details: RecordDetails,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val record = details.record
    val imageCount = record.allImageUrls.size
    val coverUrl = record.allImageUrls.firstOrNull().orEmpty()
    val hasImage = record.type == RecordType.IMAGE && coverUrl.isNotBlank()

    // 只请求一次图片：painter 既用于取比例，也直接用于绘制，避免和 RecordCover 重复下载。
    val context = LocalContext.current
    val coverModel = remember(coverUrl) { LocalImageStore.model(context, coverUrl) }
    val painter = if (hasImage) {
        rememberAsyncImagePainter(model = coverModel)
    } else {
        null
    }
    // 读一下 state 订阅加载状态：加载成功后会触发重组，比例才能从 3:4 变成真实值。
    val painterState = painter?.state
    val measuredRatio = if (painter != null && painterState is AsyncImagePainter.State.Success) {
        coverAspectRatio(painter.intrinsicSize)
    } else {
        null
    }
    LaunchedEffect(measuredRatio) {
        if (measuredRatio != null) CoverRatioCache.put(coverUrl, measuredRatio)
    }
    // 命中缓存就直接用真实比例，避免滚动回来时又从 3:4 吸附一次。
    val cachedRatio = if (hasImage) CoverRatioCache.get(coverUrl) else null
    val ratio = measuredRatio ?: cachedRatio ?: DEFAULT_COVER_RATIO

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(ratio)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
    ) {
        if (painter != null) {
            GenerativeCover(
                seed = record.id.toInt(),
                modifier = Modifier.matchParentSize(),
            )
            Image(
                painter = painter,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
            )
        } else {
            // 视频（或没有图片链接的图片记录）走统一的封面组件，带播放标识。
            RecordCover(
                seed = record.id.toInt(),
                type = record.type,
                imageUrl = null,
                modifier = Modifier.matchParentSize(),
                cornerRadius = 16.dp,
            )
        }

        TypeBadge(
            type = record.type,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(8.dp),
        )

        if (record.type == RecordType.IMAGE && imageCount > 1) {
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

/** 图片加载完成前的兜底比例：3:4 竖版。 */
private const val DEFAULT_COVER_RATIO = 3f / 4f

/** 比例下限，防止竖长图把卡片拉到没有内容。 */
private const val MIN_COVER_RATIO = 0.5f

/** 比例上限，防止全景图把卡片压成一条线。 */
private const val MAX_COVER_RATIO = 1.8f

/**
 * 由 painter 的固有尺寸换算宽高比。
 *
 * 尺寸未知（Size.Unspecified 的 NaN）、为 0 或非有限值时回退 [DEFAULT_COVER_RATIO]。
 */
private fun coverAspectRatio(size: Size): Float {
    val width = size.width
    val height = size.height
    if (!width.isFinite() || !height.isFinite() || width <= 0f || height <= 0f) {
        return DEFAULT_COVER_RATIO
    }
    return (width / height).coerceIn(MIN_COVER_RATIO, MAX_COVER_RATIO)
}
