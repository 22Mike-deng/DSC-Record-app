package com.lirecord.note.ui.tools

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.Icon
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.lirecord.note.data.image.CompressFormatKind
import com.lirecord.note.data.image.CompressStats
import com.lirecord.note.data.image.ImageCompressor
import com.lirecord.note.data.image.ImageLoader
import com.lirecord.note.data.image.MediaStoreSaver
import com.lirecord.note.ui.components.LiTextField
import com.lirecord.note.ui.components.LiTopBar
import com.lirecord.note.ui.components.PrimaryButton
import com.lirecord.note.ui.theme.LocalLiColors
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 质量条拖动时预估的防抖间隔，避免每滑动 1 像素都编码一次。 */
private const val ESTIMATE_DEBOUNCE_MS = 300L

/**
 * 预估还没来得及按当前参数算出来时的 pill 文案。
 *
 * 刻意放在这里而不是 [CompressStats]：`CompressStats` 的「未知 = —」是单元测试
 * 锁定过的行为契约，把「计算中…」塞进去会改变那层语义。
 */
private const val ESTIMATING = "计算中…"

/**
 * 一次预估的结果缓存。
 *
 * [bytes] 保留下来是为了点「压缩」时能直接复用（参数没变就不重复编码），
 * 只保留最近一次，避免同时持有多个大数组。
 */
private class CompressEstimate(val key: String, val bytes: ByteArray) {
    val size: Long get() = bytes.size.toLong()
}

/**
 * 一次压缩的产物：编码后的字节 + 解码出来的位图。
 *
 * [bytes] 必须留住：保存时直接写这份字节，落盘文件才和界面上的「压缩后 X KB」是同一份
 * 数据（走 `save(bitmap)` 会用 quality=100 重新编码，体积对不上）。
 */
private class CompressOutcome(val bytes: ByteArray, val bitmap: Bitmap?) {
    val size: Long get() = bytes.size.toLong()
}

/** 预估的缓存键：格式 + 质量，任一变化都需要重新预估。 */
private fun estimateKey(format: CompressFormatKind, quality: Int): String =
    "${format.name}#${if (format.lossy) quality else 100}"

/**
 * 图片压缩：可选格式与质量，压缩前先预估体积，压缩后显示前后大小，
 * 并用可拖动的分界线对比原图与压缩效果（支持全屏放大后继续拖动）。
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
    // 压缩产物的原始字节：保存时直接落盘，保证「存下来的文件」== 「屏幕上看到的压缩后大小」
    var compressedBytes by remember { mutableStateOf<ByteArray?>(null) }
    var fileName by remember { mutableStateOf(randomName()) }
    var busy by remember { mutableStateOf(false) }
    var showScanLine by remember { mutableStateOf(true) }
    // 分界线位置提到这里，普通预览与全屏预览共用同一个状态，进入全屏时位置不变
    var divider by remember { mutableFloatStateOf(0.5f) }
    var fullScreen by remember { mutableStateOf(false) }
    // 预估结果：只编码不出图，几十毫秒级
    var estimate by remember { mutableStateOf<CompressEstimate?>(null) }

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
                compressedBytes = null
                estimate = null
                fullScreen = false
                divider = 0.5f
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
            .statusBarsPadding()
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
                // 预估：随格式/质量自动更新，300ms 防抖 + Default 线程，不卡质量条。
                // 拖动过程中允许短暂显示旧值（上一次的预估），不做 loading 闪烁。
                LaunchedEffect(current, format, quality) {
                    // 参数一变，上一次的「实际压缩结果」立刻失效：界面退回「预计」态。
                    // 否则会出现「压缩后大小 / 保存的图」与当前参数不一致的错配。
                    // 注意：这里刻意不动 `estimate`——旧的预估仍作为「兜底数字」显示，
                    // 但显示处会校验 key，只有 key 匹配才当成当前参数的值。
                    compressed = null
                    compressedSize = 0
                    compressedBytes = null
                    fullScreen = false
                    val qualityInt = quality.toInt()
                    // subscribe 到 quality 的每一帧，等用户停下来再做
                    delay(ESTIMATE_DEBOUNCE_MS)
                    val key = estimateKey(format, qualityInt)
                    val result = withContext(Dispatchers.Default) {
                        runCatching {
                            CompressEstimate(key, ImageCompressor.compress(current, format, qualityInt))
                        }.getOrNull()
                    }
                    if (result != null) estimate = result
                }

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
                            // 记下这次点击对应的参数与图片，回调落地前用于校验
                            val requestFormat = format
                            val requestQuality = quality.toInt()
                            val requestKey = estimateKey(requestFormat, requestQuality)
                            val requestBitmap = current
                            val cached = estimate?.takeIf { it.key == requestKey }
                            scope.launch {
                                // try/finally：busy 有且只有一个复位点，异常 / 协程取消 /
                                // 守卫丢弃都能复位。守卫里若直接 return 且跳过复位，
                                // `enabled = !busy` 会把「压缩」和「保存到相册」一起永久置灰。
                                try {
                                    val outcome = withContext(Dispatchers.Default) {
                                        runCatching {
                                            // 参数没变就复用预估出的字节，省掉一次重复编码
                                            val bytes = cached?.bytes
                                                ?: ImageCompressor.compress(
                                                    requestBitmap,
                                                    requestFormat,
                                                    requestQuality,
                                                )
                                            // 字节与位图一起带出来：保存时要写同一份字节
                                            CompressOutcome(bytes, ImageCompressor.decode(bytes))
                                        }.getOrNull()
                                    }
                                    if (outcome == null) {
                                        // 编码/解码抛异常（最现实的是 OOM）：给明确提示，不静默失败
                                        messenger.show("压缩失败，换个小一点的图或换个格式试试")
                                        return@launch
                                    }
                                    // 压缩期间改了格式/质量或换了图：丢弃状态写入，避免
                                    // 「左边新原图 / 右边旧压缩图」错配。
                                    if (
                                        estimateKey(format, quality.toInt()) != requestKey ||
                                        source !== requestBitmap
                                    ) {
                                        return@launch
                                    }
                                    compressedSize = outcome.size
                                    compressed = outcome.bitmap
                                    compressedBytes = outcome.bytes
                                    // 只清理本次用掉的预估缓存，别清掉新参数刚算出来的那份
                                    if (estimate?.key == requestKey) estimate = null
                                    if (outcome.bitmap == null) {
                                        messenger.show("压缩结果读不出来，换个格式试试")
                                    }
                                } finally {
                                    busy = false
                                }
                            }
                        },
                        enabled = !busy,
                        loading = busy,
                        modifier = Modifier.weight(1f),
                    )
                    PrimaryButton(
                        text = "换一张",
                        onClick = pickImage,
                        modifier = Modifier.weight(1f),
                    )
                }

                ToolSection("大小对比") {
                    val showingActual = compressedSize > 0
                    // 预估必须「对得上当前参数」才当成数字显示，否则 q85 的预估会被
                    // 误读成 q60 的结果；对不上时 pill 走「计算中…」，也不闪「—」。
                    val currentEstimate = estimate?.takeIf {
                        it.key == estimateKey(format, quality.toInt())
                    }
                    val referenceBytes = if (showingActual) compressedSize else (currentEstimate?.size ?: 0L)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SizePill(label = "原始", value = ImageCompressor.formatSize(originalSize))
                        Spacer(Modifier.width(8.dp))
                        if (showingActual) {
                            SizePill(label = "压缩后", value = ImageCompressor.formatSize(compressedSize))
                        } else {
                            SizePill(
                                label = "预计",
                                value = currentEstimate?.let { CompressStats.formatEstimate(it.size) }
                                    ?: ESTIMATING,
                                // 「计算中…」用灰字，别让占位符看起来像已算出的数字
                                muted = currentEstimate == null,
                            )
                        }
                        // referenceBytes 为 0 时不显示百分比，避免「计算中… 省 78%」这种自相矛盾
                        if (referenceBytes > 0 && originalSize > 0) {
                            Spacer(Modifier.width(8.dp))
                            val percent = CompressStats.savedPercent(originalSize, referenceBytes)
                            Text(
                                text = CompressStats.savedLabel(originalSize, referenceBytes),
                                style = MaterialTheme.typography.bodySmall,
                                color = if (percent >= 0) colors.success else colors.danger,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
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
                            .background(colors.soft)
                            .clickable { fullScreen = true },
                    ) {
                        CompareCanvas(
                            original = current,
                            compressed = compressedBitmap,
                            divider = divider,
                            onDividerChange = { divider = it },
                            showLine = showScanLine,
                            modifier = Modifier.fillMaxSize(),
                        )
                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(8.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0x66000000))
                                .padding(horizontal = 7.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ZoomIn,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(13.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "点击放大",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                            )
                        }
                    }

                    if (fullScreen) {
                        CompressPreviewDialog(
                            original = current,
                            compressed = compressedBitmap,
                            divider = divider,
                            onDividerChange = { divider = it },
                            showLine = showScanLine,
                            onToggleLine = { showScanLine = !showScanLine },
                            onDismiss = { fullScreen = false },
                        )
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
                        // fail-fast：compressedBytes 与 compressed 是同批写、同批清，
                        // 有图就必然有字节。这里刻意不保留「拿 bitmap 重新编码」的回退——
                        // 那条路会把 quality=100 的二次编码悄悄带回来，让落盘文件大于
                        // 界面上的「压缩后 X KB」（正是 1.0.23 修掉的坑，且用户察觉不到）。
                        val bytes = compressedBytes
                        if (bytes == null) {
                            messenger.show("压缩结果已失效，请重新压缩")
                            return@PrimaryButton
                        }
                        busy = true
                        scope.launch {
                            try {
                                val name = fileName.ifBlank { randomName() }
                                // 写的就是「屏幕上那份图」的原始字节，不再 re-encode
                                val uri = withContext(Dispatchers.IO) {
                                    MediaStoreSaver.saveBytes(context, bytes, name, format)
                                }
                                messenger.show(if (uri != null) "已保存到相册" else "保存失败，请换个文件名重试")
                            } finally {
                                busy = false
                            }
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

/**
 * 原图 / 压缩后对比画布：左半原图、右半压缩后，中间一条白色分界线可拖动。
 *
 * 普通预览与全屏预览共用这一份绘制与拖拽逻辑，保证两处行为完全一致。
 * [showLine] 关闭时只画压缩后的图（同样用 [fitRect] 等比居中，不拉伸）。
 *
 * @param divider 分界线位置，0f..1f，由上层持有，切换全屏时不会跳变。
 * @param onDividerChange 拖动时回调新的分界线位置。
 */
@Composable
private fun CompareCanvas(
    original: Bitmap,
    compressed: Bitmap,
    divider: Float,
    onDividerChange: (Float) -> Unit,
    showLine: Boolean,
    modifier: Modifier = Modifier,
) {
    val originalImage = remember(original) { original.asImageBitmap() }
    val compressedImage = remember(compressed) { compressed.asImageBitmap() }

    Canvas(
        modifier = modifier.pointerInput(showLine) {
            if (!showLine) return@pointerInput
            // 只拦横向拖动：分界线只需要横向位移，竖向滑动留给外层页面滚动
            detectHorizontalDragGestures { change, _ ->
                if (size.width > 0) {
                    onDividerChange((change.position.x / size.width).coerceIn(0f, 1f))
                }
                // 消费事件，避免同一次拖动被外层的点击（放大）也接走
                change.consume()
            }
        },
    ) {
        if (size.width <= 0f || size.height <= 0f) return@Canvas
        val dst = fitRect(
            width = compressedImage.width.toFloat(),
            height = compressedImage.height.toFloat(),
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
        if (showLine) {
            clipRect(right = size.width * divider.coerceIn(0f, 1f)) {
                drawImage(
                    image = originalImage,
                    srcOffset = IntOffset.Zero,
                    srcSize = IntSize(originalImage.width, originalImage.height),
                    dstOffset = dstOffset,
                    dstSize = dstSize,
                )
            }
            val x = size.width * divider.coerceIn(0f, 1f)
            drawLine(
                color = Color.White,
                start = Offset(x, 0f),
                end = Offset(x, size.height),
                strokeWidth = 3f,
            )
        }
    }
}

/**
 * 压缩结果全屏预览：深色背景 + 撑满可用区域的 [CompareCanvas]。
 *
 * 分界线状态与普通预览共用同一个 [divider]，进入全屏位置不跳变、全屏内仍可拖动；
 * 顶部保留「对比线开/关」与关闭入口。
 */
@Composable
private fun CompressPreviewDialog(
    original: Bitmap,
    compressed: Bitmap,
    divider: Float,
    onDividerChange: (Float) -> Unit,
    showLine: Boolean,
    onToggleLine: () -> Unit,
    onDismiss: () -> Unit,
) {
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
                    .padding(horizontal = 14.dp, vertical = 12.dp)
                    // 内容整体吞掉点击，只有点空白处才关闭
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    ),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "原图 / 压缩后",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = if (showLine) "对比线：开" else "对比线：关",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (showLine) Color.White else Color(0xB3FFFFFF),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0x33FFFFFF))
                            .clickable(onClick = onToggleLine)
                            .padding(horizontal = 10.dp, vertical = 5.dp),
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

                CompareCanvas(
                    original = original,
                    compressed = compressed,
                    divider = divider,
                    onDividerChange = onDividerChange,
                    showLine = showLine,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(vertical = 10.dp),
                )

                Text(
                    text = "左侧原图 · 右侧压缩后，拖动分界线查看细节",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xB3FFFFFF),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

/**
 * 体积小卡片。
 *
 * @param muted 数值是否用弱化色（「计算中…」这类占位用灰字，避免被误读成确定结果）。
 */
@Composable
private fun SizePill(label: String, value: String, muted: Boolean = false) {
    val colors = LocalLiColors.current
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(colors.soft)
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = colors.textFaint)
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = if (muted) colors.textFaint else colors.textPrimary,
        )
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
