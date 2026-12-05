package com.lirecord.note.ui.record

import android.net.Uri
import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.lirecord.note.data.link.LinkUrl
import com.lirecord.note.domain.model.PreviewKind
import com.lirecord.note.domain.model.RecordType
import com.lirecord.note.ui.components.InlineWebPreview
import com.lirecord.note.ui.components.PrimaryButton
import com.lirecord.note.ui.components.SecondaryButton
import com.lirecord.note.ui.theme.LocalLiColors

/**
 * 默认收起的预览入口：不占用编辑区空间，点开才解析。
 */
@Composable
fun LinkPreviewBar(
    type: RecordType,
    url: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalLiColors.current
    val host = LinkUrl.host(url).orEmpty()
    val needsResolve = host.endsWith("doubao.com")

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.surface)
            .border(1.dp, colors.line, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(colors.primarySoft),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (type == RecordType.VIDEO) Icons.Filled.PlayCircle else Icons.Filled.Image,
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.size(18.dp),
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "链接预览",
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = when {
                    needsResolve -> "豆包视频链接，展开后自动解析直链"
                    host.isNotBlank() -> "来自 $host"
                    else -> "展开查看预览"
                },
                style = MaterialTheme.typography.bodySmall,
                color = colors.textFaint,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            text = "展开",
            style = MaterialTheme.typography.labelMedium,
            color = colors.primary,
        )
        Icon(
            imageVector = Icons.Filled.KeyboardArrowDown,
            contentDescription = null,
            tint = colors.primary,
            modifier = Modifier.size(16.dp),
        )
    }
}

/**
 * 预览弹窗：图片直接显示，视频解析后内嵌播放，无法解析时退化为浏览器打开。
 *
 * @param onApplyResolved 用解析出的直链替换输入框内容，仅 [showApplyAction] 为 true 时生效。
 * @param showApplyAction 是否展示「用直链替换」按钮；编辑页需要，详情页只读故传 false。
 */
@Composable
fun LinkPreviewDialog(
    state: PreviewState,
    onDismiss: () -> Unit,
    onCopyLink: (String) -> Unit,
    onApplyResolved: (String) -> Unit = {},
    onOpenBrowser: () -> Unit,
    showApplyAction: Boolean = true,
) {
    val colors = LocalLiColors.current
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0x9910121C))
                .clickable(onClick = onDismiss),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .padding(horizontal = 20.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(colors.surface)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    )
                    .padding(18.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "链接预览",
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.textPrimary,
                        modifier = Modifier.weight(1f),
                    )
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onDismiss),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "关闭",
                            tint = colors.textSecondary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))

                when (state) {
                    PreviewState.Hidden -> Unit

                    PreviewState.Loading -> Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 120.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = colors.primary,
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "正在解析链接…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary,
                        )
                    }

                    is PreviewState.Failed -> Column {
                        Text(
                            text = state.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.danger,
                        )
                        Spacer(Modifier.height(14.dp))
                        SecondaryButton(
                            text = "在浏览器打开",
                            onClick = onOpenBrowser,
                            modifier = Modifier.fillMaxWidth(),
                            icon = Icons.Filled.Language,
                        )
                    }

                    is PreviewState.Ready -> {
                        val preview = state.preview
                        val ratio = when {
                            (preview.width ?: 0) > 0 && (preview.height ?: 0) > 0 ->
                                preview.width!!.toFloat() / preview.height!!.toFloat()
                            else -> 16f / 9f
                        }

                        when {
                            preview.kind == PreviewKind.IMAGE && preview.hasPlayableMedia -> {
                                AsyncImage(
                                    model = preview.playUrl,
                                    contentDescription = "图片预览",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = 380.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(colors.soft),
                                )
                            }

                            preview.kind == PreviewKind.VIDEO && preview.hasPlayableMedia -> {
                                VideoPlayer(
                                    url = preview.playUrl.orEmpty(),
                                    posterUrl = preview.coverUrl,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(ratio.coerceIn(0.6f, 2.2f))
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(Color.Black),
                                )
                            }

                            // 解析不出媒体直链时内嵌原页面：抖音这类站点只有页面里才能看
                            preview.pageUrl != null -> InlineWebPreview(
                                url = preview.pageUrl,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(300.dp),
                            )

                            else -> Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(colors.soft)
                                    .padding(16.dp),
                            ) {
                                Text(
                                    text = preview.title ?: "该链接没有可直接预览的媒体",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.textSecondary,
                                )
                            }
                        }

                        preview.title?.takeIf { it.isNotBlank() }?.let { title ->
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.textPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        val meta = buildList {
                            preview.platform?.let { add(it) }
                            preview.definition?.let { add(it) }
                            if ((preview.width ?: 0) > 0 && (preview.height ?: 0) > 0) {
                                add("${preview.width}×${preview.height}")
                            }
                        }
                        if (meta.isNotEmpty()) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = meta.joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textFaint,
                            )
                        }

                        preview.note?.let { note ->
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = note,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(colors.soft)
                                    .padding(10.dp),
                            )
                        }

                        if (preview.hasPlayableMedia) {
                            Spacer(Modifier.height(14.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                SecondaryButton(
                                    text = "复制直链",
                                    onClick = { onCopyLink(preview.playUrl.orEmpty()) },
                                    modifier = Modifier.weight(1f),
                                )
                                // 详情页只读，「用直链替换」属于编辑动作，按需隐藏。
                                if (showApplyAction) {
                                    PrimaryButton(
                                        text = "用直链替换",
                                        onClick = { onApplyResolved(preview.playUrl.orEmpty()) },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "在浏览器打开原链接",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textSecondary,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(onClick = onOpenBrowser)
                                .padding(vertical = 8.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun VideoPlayer(
    url: String,
    posterUrl: String?,
    modifier: Modifier = Modifier,
    autoStart: Boolean = false,
) {
    var playing by remember { mutableStateOf(autoStart) }

    Box(modifier = modifier) {
        if (playing) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { context ->
                    VideoView(context).apply {
                        setVideoURI(Uri.parse(url))
                        setOnPreparedListener { mediaPlayer ->
                            mediaPlayer.isLooping = true
                            start()
                        }
                        val controller = MediaController(context)
                        controller.setAnchorView(this)
                        setMediaController(controller)
                    }
                },
                onRelease = { view -> view.stopPlayback() },
            )
        } else {
            posterUrl?.let { poster ->
                AsyncImage(
                    model = poster,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x33000000))
                    .clickable { playing = true },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(28.dp))
                        .background(Color(0xCC000000)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.PlayCircle,
                        contentDescription = "播放",
                        tint = Color.White,
                        modifier = Modifier.size(30.dp),
                    )
                }
            }
        }
    }
}
