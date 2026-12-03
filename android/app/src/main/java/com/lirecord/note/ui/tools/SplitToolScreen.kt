package com.lirecord.note.ui.tools

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.lirecord.note.data.image.CompressFormatKind
import com.lirecord.note.data.image.ImageLoader
import com.lirecord.note.data.image.ImageSplitter
import com.lirecord.note.data.image.MediaStoreSaver
import com.lirecord.note.data.image.SplitMode
import com.lirecord.note.ui.components.LiTopBar
import com.lirecord.note.ui.components.PrimaryButton
import com.lirecord.note.ui.theme.LocalLiColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 预览网格的列数，固定 3 列与九宫格一致，便于用户对上位置。 */
private const val PREVIEW_COLUMNS = 3

/**
 * 图片分割：选图 → 选模式 → 生成 → 手动保存。
 *
 * 生成后不会自动落盘，用户先看效果再决定存不存。
 *
 * 预览区刻意不使用 LazyVerticalGrid：外层是 `verticalScroll` 的 Column，同方向嵌套
 * 滚动容器会出现高度测量异常（预览被截断、只显示一行、滚动打架）。这里用
 * `chunked(PREVIEW_COLUMNS)` + `Row` 自行排版，高度由内容决定，不再参与滚动。
 */
@Composable
fun SplitToolScreen(onBack: () -> Unit) {
    val colors = LocalLiColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val messenger = com.lirecord.note.ui.components.LocalMessenger.current

    var source by remember { mutableStateOf<Bitmap?>(null) }
    var mode by remember { mutableStateOf(SplitMode.GRID_3X3) }
    var freeCount by remember { mutableStateOf(3) }
    var parts by remember { mutableStateOf<List<Pair<String, Bitmap>>>(emptyList()) }
    var busy by remember { mutableStateOf(false) }
    // 全屏预览的下标，null 表示弹窗关闭
    var previewIndex by remember { mutableStateOf<Int?>(null) }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        android.util.Log.d("DscTools", "split picked: $uri")
        scope.launch {
            val bitmap = withContext(Dispatchers.IO) { ImageLoader.decode(context, uri) }
            android.util.Log.d("DscTools", "split decoded: ${bitmap?.width}x${bitmap?.height}")
            if (bitmap == null) {
                messenger.show("这张图片读不出来，换一张试试")
            } else {
                source = bitmap
                parts = emptyList()
                previewIndex = null
            }
        }
    }
    val pickImage = {
        picker.launch(
            androidx.activity.result.PickVisualMediaRequest(
                ActivityResultContracts.PickVisualMedia.ImageOnly,
            ),
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 20.dp),
    ) {
        LiTopBar(title = "图片分割", subtitle = "分割后不会自动保存，确认后再存相册", onBack = onBack)

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            val current = source
            if (current == null) {
                Spacer(Modifier.height(40.dp))
                PrimaryButton(
                    text = "选择图片",
                    onClick = pickImage,
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                Image(
                    bitmap = remember(current) { current.asImageBitmap() },
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.soft),
                )

                ToolSection("分割方式") {
                    ChipRow(
                        labels = SplitMode.entries.map { it.label },
                        selectedIndex = SplitMode.entries.indexOf(mode),
                        onSelect = { mode = SplitMode.entries[it] },
                    )
                }

                if (mode == SplitMode.FREE) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("行列数", style = MaterialTheme.typography.labelLarge, color = colors.textSecondary)
                        Spacer(Modifier.width(12.dp))
                        Stepper(
                            value = freeCount,
                            min = 2,
                            max = ImageSplitter.FREE_MAX,
                            onChange = { freeCount = it },
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "$freeCount × $freeCount",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textFaint,
                        )
                    }
                }

                PrimaryButton(
                    text = "生成分割",
                    onClick = {
                        busy = true
                        parts = runCatching {
                            val result = ImageSplitter.split(current, mode, freeCount)
                            result.parts.zip(result.names) { bitmap, name -> name to bitmap }
                        }.getOrElse {
                            messenger.show("分割失败：${it.message ?: "未知错误"}")
                            emptyList()
                        }
                        previewIndex = null
                        busy = false
                    },
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth(),
                )

                if (parts.isNotEmpty()) {
                    ToolSection("预览（共 ${parts.size} 张，点击可放大）") {
                        SplitPartGrid(
                            parts = parts,
                            onOpen = { index -> previewIndex = index },
                        )
                    }

                    PrimaryButton(
                        text = "保存 ${parts.size} 张到相册",
                        onClick = {
                            busy = true
                            scope.launch {
                                // 统一用 PNG：心形需要透明通道，其他模式也无损
                                val format = CompressFormatKind.PNG
                                var saved = 0
                                parts.forEach { (name, bitmap) ->
                                    val displayName = "DSC-Record-split-${System.currentTimeMillis()}-$name"
                                    val uri = MediaStoreSaver.save(context, bitmap, displayName, format)
                                    if (uri != null) saved++
                                }
                                busy = false
                                messenger.show(
                                    if (saved == parts.size) "已保存 $saved 张到相册" else "保存了 $saved / ${parts.size} 张",
                                )
                            }
                        },
                        enabled = !busy,
                        loading = busy,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(10.dp))
                    PrimaryButton(
                        text = "换一张图片",
                        onClick = pickImage,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    val openIndex = previewIndex
    if (openIndex != null && parts.isNotEmpty()) {
        SplitPreviewDialog(
            parts = parts,
            index = openIndex.coerceIn(0, parts.lastIndex),
            onIndexChange = { previewIndex = it },
            onDismiss = { previewIndex = null },
        )
    }
}

/**
 * 固定 3 列的分割结果网格。
 *
 * 用 `chunked` + `Row` 手工排版，不引入任何滚动容器，整块高度等于内容高度，
 * 9 宫格 3 行都完整可见（外层页面滚动即可看全）。
 */
@Composable
private fun SplitPartGrid(
    parts: List<Pair<String, Bitmap>>,
    onOpen: (Int) -> Unit,
) {
    val rows = remember(parts) { parts.chunked(PREVIEW_COLUMNS) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        rows.forEachIndexed { rowIndex, rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                rowItems.forEachIndexed { columnIndex, item ->
                    val globalIndex = rowIndex * PREVIEW_COLUMNS + columnIndex
                    SplitPartThumbnail(
                        name = item.first,
                        bitmap = item.second,
                        onClick = { onOpen(globalIndex) },
                        modifier = Modifier.weight(1f),
                    )
                }
                // 最后一行不足 3 个时补空位，保证每个格子等宽（不会把 2 张拉成 2 等分）
                repeat(PREVIEW_COLUMNS - rowItems.size) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

/** 单个分割块缩略图：正方形格子 + 圆角，右下角叠加名称标签。 */
@Composable
private fun SplitPartThumbnail(
    name: String,
    bitmap: Bitmap,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalLiColors.current
    // 缓存 ImageBitmap，避免每次重组都重新包装一遍
    val image = remember(name, bitmap) { bitmap.asImageBitmap() }
    // 正方形块裁切填满；非正方形块（如三列分割的 3:1 宽条）改用 Fit，
    // 否则左右被裁掉一半，根本看不出是哪一块。留白用底色兜住。
    val isSquare = bitmap.width == bitmap.height
    Box(
        modifier = modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(10.dp))
            .background(colors.soft)
            .clickable(onClick = onClick),
    ) {
        Image(
            bitmap = image,
            contentDescription = name,
            contentScale = if (isSquare) ContentScale.Crop else ContentScale.Fit,
            modifier = Modifier.fillMaxSize(),
        )
        Text(
            text = name,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
            maxLines = 1,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(4.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(Color(0x99000000))
                .padding(horizontal = 5.dp, vertical = 1.dp),
        )
    }
}

/**
 * 单块全屏预览：深色背景、图片等比完整显示，支持上一张/下一张循环切换。
 *
 * 点击图片以外的区域关闭；顶部显示名称与像素尺寸，右上角也可关闭。
 */
@Composable
private fun SplitPreviewDialog(
    parts: List<Pair<String, Bitmap>>,
    index: Int,
    onIndexChange: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val total = parts.size
    if (total == 0) return
    val safeIndex = index.coerceIn(0, total - 1)
    val (name, bitmap) = parts[safeIndex]
    val image = remember(name, bitmap) { bitmap.asImageBitmap() }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xF2000000))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                ),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "$name · ${bitmap.width}×${bitmap.height}",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "${safeIndex + 1} / $total",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xB3FFFFFF),
                    )
                    Spacer(Modifier.width(10.dp))
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color(0x33FFFFFF))
                            .clickable(onClick = onDismiss),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "关闭",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                // 图片区域吞掉点击，只有点到这里以外才关闭弹窗
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {},
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        bitmap = image,
                        contentDescription = name,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                if (total > 1) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp, bottom = 4.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        PreviewNavButton(
                            icon = Icons.Filled.ChevronLeft,
                            contentDescription = "上一张",
                            onClick = { onIndexChange((safeIndex - 1 + total) % total) },
                        )
                        Text(
                            text = "上一张 / 下一张（可循环）",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xB3FFFFFF),
                            modifier = Modifier.padding(horizontal = 18.dp),
                        )
                        PreviewNavButton(
                            icon = Icons.Filled.ChevronRight,
                            contentDescription = "下一张",
                            onClick = { onIndexChange((safeIndex + 1) % total) },
                        )
                    }
                }
            }
        }
    }
}

/** 全屏预览底部的翻页圆钮。 */
@Composable
private fun PreviewNavButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(Color(0x33FFFFFF))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = Color.White,
            modifier = Modifier.size(22.dp),
        )
    }
}

@Composable
internal fun ChipRow(
    labels: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
) {
    val colors = LocalLiColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        labels.forEachIndexed { index, label ->
            val selected = index == selectedIndex
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) colors.onPrimary else colors.textSecondary,
                fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(if (selected) colors.primary else colors.soft)
                    .clickable { onSelect(index) }
                    .padding(horizontal = 14.dp, vertical = 7.dp),
            )
        }
    }
}

@Composable
private fun Stepper(value: Int, min: Int, max: Int, onChange: (Int) -> Unit) {
    val colors = LocalLiColors.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(colors.soft)
                .clickable { if (value > min) onChange(value - 1) },
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.Remove, null, tint = colors.textSecondary, modifier = Modifier.size(16.dp))
        }
        Text(
            text = value.toString(),
            style = MaterialTheme.typography.titleMedium,
            color = colors.textPrimary,
            modifier = Modifier.padding(horizontal = 14.dp),
        )
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(colors.soft)
                .clickable { if (value < max) onChange(value + 1) },
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.Add, null, tint = colors.textSecondary, modifier = Modifier.size(16.dp))
        }
    }
}
