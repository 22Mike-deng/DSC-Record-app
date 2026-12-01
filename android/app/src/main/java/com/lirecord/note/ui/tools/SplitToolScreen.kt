package com.lirecord.note.ui.tools

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.lirecord.note.data.image.CompressFormatKind
import com.lirecord.note.data.image.ImageLoader
import com.lirecord.note.data.image.ImageSplitter
import com.lirecord.note.data.image.MediaStoreSaver
import com.lirecord.note.data.image.SplitMode
import com.lirecord.note.ui.components.LiTopBar
import com.lirecord.note.ui.components.PrimaryButton
import com.lirecord.note.ui.theme.LocalLiColors

/**
 * 图片分割：选图 → 选模式 → 生成 → 手动保存。
 *
 * 生成后不会自动落盘，用户先看效果再决定存不存。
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
                    bitmap = current.asImageBitmap(),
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
                        busy = false
                    },
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth(),
                )

                if (parts.isNotEmpty()) {
                    ToolSection("预览（共 ${parts.size} 张）") {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(3),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(240.dp),
                        ) {
                            itemsIndexed(parts) { _, item ->
                                Image(
                                    bitmap = item.second.asImageBitmap(),
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(1f)
                                        .clip(RoundedCornerShape(10.dp)),
                                )
                            }
                        }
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

