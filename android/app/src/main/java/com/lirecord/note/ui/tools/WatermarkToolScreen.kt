package com.lirecord.note.ui.tools

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lirecord.note.data.image.CompressFormatKind
import com.lirecord.note.data.image.CompressStats
import com.lirecord.note.data.image.ImageCompressor
import com.lirecord.note.data.image.ImageLoader
import com.lirecord.note.data.image.MediaStoreSaver
import com.lirecord.note.data.image.WatermarkRenderer
import com.lirecord.note.domain.model.WatermarkAnchor
import com.lirecord.note.domain.model.WatermarkColor
import com.lirecord.note.domain.model.WatermarkConfig
import com.lirecord.note.domain.model.WatermarkLayout
import com.lirecord.note.ui.components.LiTextField
import com.lirecord.note.ui.components.LiTopBar
import com.lirecord.note.ui.components.LocalMessenger
import com.lirecord.note.ui.components.PrimaryButton
import com.lirecord.note.ui.theme.LocalLiColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/** 预览用的长边上限：再大对观感没帮助，只会拖慢每次参数调整。 */
private const val PREVIEW_MAX_SIDE = 1080
private const val PREVIEW_DEBOUNCE_MS = 180L

/**
 * 图片加水印：选图 → 调参数 → 实时预览 → 保存。
 *
 * 预览在缩小的图上渲染（快），保存时用原分辨率重绘（清晰），
 * 两者用同一套参数与同一份渲染器，观感一致。
 */
@Composable
fun WatermarkToolScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val messenger = LocalMessenger.current
    val colors = LocalLiColors.current

    var source by remember { mutableStateOf<Bitmap?>(null) }
    var previewSource by remember { mutableStateOf<Bitmap?>(null) }
    var preview by remember { mutableStateOf<Bitmap?>(null) }

    var text by remember { mutableStateOf("DSC-Record") }
    var layout by remember { mutableStateOf(WatermarkLayout.TILE) }
    var anchor by remember { mutableStateOf(WatermarkAnchor.BOTTOM_RIGHT) }
    var color by remember { mutableStateOf(WatermarkColor.WHITE) }
    var sizeRatio by remember { mutableFloatStateOf(0.045f) }
    var alpha by remember { mutableFloatStateOf(0.4f) }
    var angle by remember { mutableFloatStateOf(-30f) }
    var gap by remember { mutableFloatStateOf(2.4f) }
    var bold by remember { mutableStateOf(true) }
    var format by remember { mutableStateOf(CompressFormatKind.JPEG) }
    var quality by remember { mutableFloatStateOf(92f) }
    var fileName by remember { mutableStateOf(defaultWatermarkName()) }
    var busy by remember { mutableStateOf(false) }
    var showOriginal by remember { mutableStateOf(false) }

    val config = WatermarkConfig(
        text = text,
        layout = layout,
        anchor = anchor,
        color = color,
        sizeRatio = sizeRatio,
        alpha = alpha,
        angleDeg = angle,
        gapRatio = gap,
        bold = bold,
    )

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val loaded = withContext(Dispatchers.IO) { ImageLoader.decode(context, uri) }
            if (loaded == null) {
                messenger.show("这张图片读不出来，换一张试试")
            } else {
                source = loaded
                previewSource = withContext(Dispatchers.Default) { scaleDown(loaded, PREVIEW_MAX_SIDE) }
                fileName = defaultWatermarkName()
            }
        }
    }
    val pickImage = {
        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    // 参数一变就重画预览；防抖避免拖滑块时每帧都跑一次渲染
    LaunchedEffect(previewSource, config) {
        val base = previewSource ?: return@LaunchedEffect
        delay(PREVIEW_DEBOUNCE_MS)
        preview = withContext(Dispatchers.Default) { WatermarkRenderer.render(base, config) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 20.dp),
    ) {
        LiTopBar(
            title = "图片加水印",
            subtitle = "文字水印，六种布局实时预览",
            onBack = onBack,
        )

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
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.soft),
                ) {
                    // 对比原图时不重新渲染，直接切到未加水印的缩略图
                    val rendered = if (showOriginal) previewSource else preview
                    if (rendered != null) {
                        val image = remember(rendered) { rendered.asImageBitmap() }
                        Image(
                            bitmap = image,
                            contentDescription = if (showOriginal) "原图" else "水印预览",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    } else {
                        Text(
                            text = "正在生成预览…",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textFaint,
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(vertical = 60.dp),
                        )
                    }
                }

                ToolSection("水印文字") {
                    LiTextField(
                        value = text,
                        onValueChange = { text = it },
                        placeholder = "要加在图上的文字",
                        maxLength = 40,
                        singleLine = true,
                    )
                }

                ToolSection("布局方式") {
                    Column {
                        ChipRow(
                            labels = WatermarkLayout.entries.map { it.label },
                            selectedIndex = WatermarkLayout.entries.indexOf(layout),
                            onSelect = { layout = WatermarkLayout.entries[it] },
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = layout.hint,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textFaint,
                        )
                    }
                }

                if (layout == WatermarkLayout.POSITION) {
                    ToolSection("位置") {
                        AnchorPicker(anchor = anchor, onChange = { anchor = it })
                    }
                }

                ToolSection("颜色") {
                    ChipRow(
                        labels = WatermarkColor.entries.map { it.label },
                        selectedIndex = WatermarkColor.entries.indexOf(color),
                        onSelect = { color = WatermarkColor.entries[it] },
                    )
                }

                ToolSection("字号 ${(sizeRatio * 100).toInt()}") {
                    Slider(
                        value = sizeRatio,
                        onValueChange = { sizeRatio = it },
                        valueRange = WatermarkConfig.SIZE_RANGE,
                    )
                }

                ToolSection("不透明度 ${(alpha * 100).toInt()}%") {
                    Slider(
                        value = alpha,
                        onValueChange = { alpha = it },
                        valueRange = WatermarkConfig.ALPHA_RANGE,
                    )
                }

                if (layout == WatermarkLayout.TILE) {
                    ToolSection("倾斜角度") {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(0f, -30f, -45f).forEach { candidate ->
                                AngleChip(
                                    label = if (candidate == 0f) "水平" else "${candidate.toInt()}°",
                                    selected = angle == candidate,
                                    onClick = { angle = candidate },
                                )
                            }
                        }
                    }
                    ToolSection("间距 ${"%.1f".format(gap)}×") {
                        Slider(
                            value = gap,
                            onValueChange = { gap = it },
                            valueRange = WatermarkConfig.GAP_RANGE,
                        )
                    }
                }

                ToolSection("样式") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AngleChip(
                            label = "加粗",
                            selected = bold,
                            onClick = { bold = !bold },
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PrimaryButton(
                        text = "换一张",
                        onClick = pickImage,
                        modifier = Modifier.weight(1f),
                    )
                    PrimaryButton(
                        text = if (showOriginal) "看水印效果" else "对比原图",
                        onClick = { showOriginal = !showOriginal },
                        modifier = Modifier.weight(1f),
                    )
                }

                ToolSection("保存格式") {
                    Column {
                        ChipRow(
                            labels = CompressFormatKind.entries.map { it.label },
                            selectedIndex = CompressFormatKind.entries.indexOf(format),
                            onSelect = { format = CompressFormatKind.entries[it] },
                        )
                        if (format.lossy) {
                            Spacer(Modifier.height(8.dp))
                            Slider(
                                value = quality,
                                onValueChange = { quality = it },
                                valueRange = 40f..100f,
                            )
                        }
                    }
                }

                ToolSection("保存文件名") {
                    LiTextField(
                        value = fileName,
                        onValueChange = { fileName = it },
                        placeholder = defaultWatermarkName(),
                        maxLength = 60,
                        helper = "扩展名会自动补成 .${format.extension}",
                    )
                }

                PrimaryButton(
                    text = "保存到相册",
                    onClick = {
                        val bitmap = source ?: return@PrimaryButton
                        busy = true
                        scope.launch {
                            try {
                                val result = withContext(Dispatchers.Default) {
                                    // 保存用原分辨率重绘，预览只是缩小版
                                    val rendered = WatermarkRenderer.render(bitmap, config)
                                    val bytes = ImageCompressor.compress(rendered, format, quality.toInt())
                                    bytes
                                }
                                val name = fileName.ifBlank { defaultWatermarkName() }
                                val saved = withContext(Dispatchers.IO) {
                                    MediaStoreSaver.saveBytes(context, result, name, format)
                                }
                                messenger.show(
                                    if (saved != null) {
                                        "已保存到相册（${CompressStats.formatSize(result.size.toLong())}）"
                                    } else {
                                        "保存失败，换个文件名重试"
                                    },
                                )
                            } finally {
                                busy = false
                            }
                        }
                    },
                    enabled = !busy,
                    loading = busy,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

/** 九宫格位置选择：三个小方块一行。 */
@Composable
private fun AnchorPicker(anchor: WatermarkAnchor, onChange: (WatermarkAnchor) -> Unit) {
    val colors = LocalLiColors.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        for (row in 0..2) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (column in 0..2) {
                    val candidate = WatermarkAnchor.entries.firstOrNull {
                        it.row == row && it.column == column
                    } ?: continue
                    val selected = candidate == anchor
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) colors.primary else colors.soft)
                            .clickable { onChange(candidate) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = candidate.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) colors.onPrimary else colors.textSecondary,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AngleChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val colors = LocalLiColors.current
    Text(
        text = label,
        style = MaterialTheme.typography.labelLarge,
        color = if (selected) colors.onPrimary else colors.textSecondary,
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(if (selected) colors.primary else colors.soft)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp),
    )
}

/** 等比缩到长边不超过 [maxSide]；已经够小就原样返回。 */
private fun scaleDown(source: Bitmap, maxSide: Int): Bitmap {
    val longest = maxOf(source.width, source.height)
    if (longest <= maxSide) return source
    val ratio = maxSide.toFloat() / longest
    val width = (source.width * ratio).toInt().coerceAtLeast(1)
    val height = (source.height * ratio).toInt().coerceAtLeast(1)
    return Bitmap.createScaledBitmap(source, width, height, true)
}

private fun defaultWatermarkName(): String =
    "DSC-Record-wm-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmm"))
