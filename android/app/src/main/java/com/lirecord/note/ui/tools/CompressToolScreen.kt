package com.lirecord.note.ui.tools

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.roundToInt
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.Image
import com.lirecord.note.data.image.CompressFormatKind
import com.lirecord.note.data.image.ImageCompressor
import com.lirecord.note.data.image.ImageLoader
import com.lirecord.note.data.image.MediaStoreSaver
import com.lirecord.note.ui.components.LiTextField
import com.lirecord.note.ui.components.LiTopBar
import com.lirecord.note.ui.components.PrimaryButton
import com.lirecord.note.ui.theme.LocalLiColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * 图片压缩：可选格式与质量，压缩后显示前后大小，并用扫描线对比。
 */
@Composable
fun CompressToolScreen(onBack: () -> Unit) {
    val colors = LocalLiColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val messenger = com.lirecord.note.ui.components.LocalMessenger.current

    var source by remember { mutableStateOf<Bitmap?>(null) }
    var originalSize by remember { mutableStateOf(0L) }
    var format by remember { mutableStateOf(CompressFormatKind.JPEG) }
    var quality by remember { mutableFloatStateOf(85f) }
    var compressed by remember { mutableStateOf<Bitmap?>(null) }
    var compressedSize by remember { mutableStateOf(0L) }
    var fileName by remember { mutableStateOf(randomName()) }
    var busy by remember { mutableStateOf(false) }
    var showScanLine by remember { mutableStateOf(true) }
    var divider by remember { mutableFloatStateOf(0.5f) }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        android.util.Log.d("DscTools", "compress picked: $uri")
        scope.launch {
            val loaded = withContext(Dispatchers.IO) {
                val bytes = runCatching {
                    context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                }.getOrNull()
                bytes?.size to ImageLoader.decode(context, uri)
            }
            android.util.Log.d("DscTools", "compress decoded: ${loaded.second?.width}x${loaded.second?.height}")
            val bitmap = loaded.second
            if (bitmap == null || loaded.first == null) {
                messenger.show("这张图片读不出来，换一张试试")
            } else {
                source = bitmap
                originalSize = loaded.first!!.toLong()
                compressed = null
                compressedSize = 0
                fileName = randomName()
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
            .padding(horizontal = 20.dp),
    ) {
        LiTopBar(title = "图片压缩", subtitle = "压缩后先看效果，确认再保存", onBack = onBack)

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
                ToolSection("格式") {
                    ChipRow(
                        labels = CompressFormatKind.entries.map { it.label },
                        selectedIndex = CompressFormatKind.entries.indexOf(format),
                        onSelect = { format = CompressFormatKind.entries[it] },
                    )
                }

                if (format.lossy) {
                    ToolSection("质量 ${quality.toInt()}") {
                        Slider(
                            value = quality,
                            onValueChange = { quality = it },
                            valueRange = 10f..100f,
                        )
                    }
                } else {
                    Text(
                        text = "PNG 为无损格式，不涉及质量参数",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textFaint,
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PrimaryButton(
                        text = "压缩",
                        onClick = {
                            busy = true
                            val bytes = ImageCompressor.compress(current, format, quality.toInt())
                            compressedSize = bytes.size.toLong()
                            compressed = ImageCompressor.decode(bytes)
                            busy = false
                        },
                        enabled = !busy,
                        modifier = Modifier.weight(1f),
                    )
                    PrimaryButton(
                        text = "换一张",
                        onClick = pickImage,
                        modifier = Modifier.weight(1f),
                    )
                }

                ToolSection("大小对比") {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SizePill(label = "原始", value = ImageCompressor.formatSize(originalSize))
                        Spacer(Modifier.width(8.dp))
                        SizePill(
                            label = "压缩后",
                            value = if (compressedSize > 0) {
                                ImageCompressor.formatSize(compressedSize)
                            } else {
                                "—"
                            },
                        )
                        Spacer(Modifier.width(8.dp))
                        if (compressedSize > 0 && originalSize > 0) {
                            val ratio = (1f - compressedSize.toFloat() / originalSize) * 100f
                            Text(
                                text = if (ratio >= 0) "省 ${ratio.toInt()}%" else "增大 ${(-ratio).toInt()}%",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (ratio >= 0) colors.success else colors.danger,
                            )
                        }
                    }
                }

                val compressedBitmap = compressed
                if (compressedBitmap != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = if (showScanLine) "关闭对比线" else "打开对比线",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.primary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(colors.primarySoft)
                                .clickable { showScanLine = !showScanLine }
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "左右滑动分界线对比",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textFaint,
                        )
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(260.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(colors.soft),
                    ) {
                        if (showScanLine) {
                            val originalImage = current.asImageBitmap()
                            val compressedImage = compressedBitmap.asImageBitmap()
                            Canvas(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .pointerInput(Unit) {
                                        detectDragGestures { change, _ ->
                                            divider = (change.position.x / size.width).coerceIn(0f, 1f)
                                        }
                                    },
                            ) {
                                val dst = fitRect(
                                    width = originalImage.width.toFloat(),
                                    height = originalImage.height.toFloat(),
                                    boxWidth = size.width,
                                    boxHeight = size.height,
                                )
                                val dstOffset = IntOffset(dst.left.roundToInt(), dst.top.roundToInt())
                                val dstSize = IntSize(dst.width.roundToInt(), dst.height.roundToInt())
                                drawImage(
                                    image = compressedImage,
                                    srcOffset = IntOffset.Zero,
                                    srcSize = IntSize(compressedImage.width, compressedImage.height),
                                    dstOffset = dstOffset,
                                    dstSize = dstSize,
                                )
                                clipRect(right = size.width * divider) {
                                    drawImage(
                                        image = originalImage,
                                        srcOffset = IntOffset.Zero,
                                        srcSize = IntSize(originalImage.width, originalImage.height),
                                        dstOffset = dstOffset,
                                        dstSize = dstSize,
                                    )
                                }
                                val x = size.width * divider
                                drawLine(
                                    color = Color.White,
                                    start = Offset(x, 0f),
                                    end = Offset(x, size.height),
                                    strokeWidth = 3f,
                                )
                            }
                        } else {
                            Image(
                                bitmap = compressedBitmap.asImageBitmap(),
                                contentDescription = null,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                }

                ToolSection("保存文件名") {
                    LiTextField(
                        value = fileName,
                        onValueChange = { fileName = it },
                        placeholder = "DSC-Record-20261201-2315",
                        maxLength = 60,
                        helper = "扩展名会自动补成 .${format.extension}",
                    )
                }

                PrimaryButton(
                    text = "保存到相册",
                    onClick = {
                        val bitmap = compressed ?: return@PrimaryButton
                        busy = true
                        scope.launch {
                            val name = fileName.ifBlank { randomName() }
                            val uri = MediaStoreSaver.save(context, bitmap, name, format)
                            busy = false
                            messenger.show(if (uri != null) "已保存到相册" else "保存失败，请换个文件名重试")
                        }
                    },
                    enabled = compressed != null && !busy,
                    loading = busy,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun SizePill(label: String, value: String) {
    val colors = LocalLiColors.current
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(colors.soft)
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = colors.textFaint)
        Text(value, style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
    }
}

private fun randomName(): String {
    val now = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmm"))
    val suffix = (1000..9999).random()
    return "DSC-Record-$now-$suffix"
}

/** 等比缩放后居中，避免拉伸。 */
private fun fitRect(width: Float, height: Float, boxWidth: Float, boxHeight: Float): Rect {
    if (width <= 0f || height <= 0f) return Rect(0f, 0f, boxWidth, boxHeight)
    val scale = minOf(boxWidth / width, boxHeight / height)
    val drawWidth = width * scale
    val drawHeight = height * scale
    val left = (boxWidth - drawWidth) / 2f
    val top = (boxHeight - drawHeight) / 2f
    return Rect(left, top, left + drawWidth, top + drawHeight)
}
