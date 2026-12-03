package com.lirecord.note.ui.record

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import coil.compose.rememberAsyncImagePainter
import coil.compose.AsyncImage
import com.lirecord.note.data.backup.BackupFileName
import com.lirecord.note.data.image.LocalImageStore
import com.lirecord.note.data.backup.BackupScope
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.lirecord.note.domain.model.ImageRef
import com.lirecord.note.domain.model.RecordDetails
import com.lirecord.note.ui.components.ActionSheet
import com.lirecord.note.ui.components.ConfirmDialog
import com.lirecord.note.ui.components.LocalMessenger
import com.lirecord.note.ui.components.PrimaryButton
import com.lirecord.note.ui.components.RecordCover
import com.lirecord.note.ui.components.SecondaryButton
import com.lirecord.note.ui.components.SheetAction
import com.lirecord.note.ui.components.TypeBadge
import com.lirecord.note.ui.components.fullTimeLabel
import com.lirecord.note.ui.theme.LocalLiColors
import com.lirecord.note.ui.theme.toneMain
import com.lirecord.note.ui.theme.toneOf
import com.lirecord.note.ui.theme.toneSoft

@Composable
fun RecordDetailScreen(
    recordId: Long,
    onBack: () -> Unit,
    onEdit: (Long) -> Unit,
    viewModel: RecordDetailViewModel = viewModel(factory = RecordDetailViewModel.factory(recordId)),
) {
    val colors = LocalLiColors.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val previewState by viewModel.preview.collectAsStateWithLifecycle()
    val messenger = LocalMessenger.current
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current

    var showActions by remember { mutableStateOf(false) }
    var showDelete by remember { mutableStateOf(false) }
    var showOpenLink by remember { mutableStateOf(false) }
    var playing by remember { mutableStateOf(false) }

    // 视频记录进入详情页就开始解析，先把封面铺上，用户点播放时不用等。
    LaunchedEffect(state.details?.record?.id, state.details?.record?.contentUrl) {
        val record = state.details?.record ?: return@LaunchedEffect
        if (record.type == com.lirecord.note.domain.model.RecordType.VIDEO) {
            viewModel.requestPreview(record.contentUrl)
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) viewModel.exportTo(uri)
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                DetailEvent.Deleted -> {
                    messenger.show("记录已删除")
                    onBack()
                }

                is DetailEvent.Message -> messenger.show(event.text)
            }
        }
    }

    val details = state.details
    if (details == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = if (state.loaded) "记录不存在或已被删除" else "加载中…",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
            )
        }
        return
    }

    val record = details.record

    val openLink: () -> Unit = {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(record.contentUrl)))
        } catch (error: ActivityNotFoundException) {
            messenger.show("没有可以打开该链接的应用")
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
        ) {
            // 图片记录：高度跟随当前图片的真实比例（200~520dp 之间），Fit 显示不裁剪。
            val isImageRecord = record.type == com.lirecord.note.domain.model.RecordType.IMAGE
            val imageUrls = record.allImageUrls
            val pagerState = rememberPagerState(pageCount = { if (isImageRecord) imageUrls.size else 1 })
            var imageRatios by remember(imageUrls) { mutableStateOf(emptyMap<Int, Float>()) }
            val currentRatio = imageRatios[pagerState.currentPage] ?: 1.4f
            val screenWidth = LocalConfiguration.current.screenWidthDp.dp
            val coverHeight = if (isImageRecord) {
                (screenWidth / currentRatio).coerceIn(200.dp, 520.dp)
            } else {
                300.dp
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(coverHeight)
                    .background(Color(0xFF0E1120)),
            ) {
                if (isImageRecord) {
                    if (imageUrls.size > 1) {
                        HorizontalPager(
                            state = pagerState,
                            modifier = Modifier.fillMaxSize(),
                        ) { page ->
                            val painter = rememberAsyncImagePainter(LocalImageStore.model(context, imageUrls[page]))
                            val painterState = painter.state
                            LaunchedEffect(painterState) {
                                if (painterState is coil.compose.AsyncImagePainter.State.Success) {
                                    val size = painter.intrinsicSize
                                    if (size.width.isFinite() && size.height.isFinite() && size.width > 0f && size.height > 0f) {
                                        imageRatios = imageRatios + (page to size.width / size.height)
                                    }
                                }
                            }
                            Image(
                                painter = painter,
                                contentDescription = "第 ${page + 1} 张图片",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(12.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xC7181B2A))
                                .padding(horizontal = 9.dp, vertical = 4.dp),
                        ) {
                            Text(
                                text = "${pagerState.currentPage + 1} / ${imageUrls.size}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                            )
                        }
                    } else {
                        val painter = rememberAsyncImagePainter(LocalImageStore.model(context, imageUrls.firstOrNull()))
                        val painterState = painter.state
                        LaunchedEffect(painterState) {
                            if (painterState is coil.compose.AsyncImagePainter.State.Success) {
                                val size = painter.intrinsicSize
                                if (size.width.isFinite() && size.height.isFinite() && size.width > 0f && size.height > 0f) {
                                    imageRatios = imageRatios + (0 to size.width / size.height)
                                }
                            }
                        }
                        Image(
                            painter = painter,
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                } else {
                    RecordCover(
                        seed = record.id.toInt(),
                        type = record.type,
                        imageUrl = null,
                        modifier = Modifier.fillMaxSize(),
                        cornerRadius = 0.dp,
                    )
                }

                // 视频：先显示解析到的封面，点播放按钮就地播放，不弹窗。
                if (record.type == com.lirecord.note.domain.model.RecordType.VIDEO) {
                    val videoPreview = (previewState as? PreviewState.Ready)?.preview
                    val poster = videoPreview?.coverUrl
                    val playUrl = videoPreview?.playUrl

                    if (poster != null && !playing) {
                        AsyncImage(
                            model = poster,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }

                    when {
                        playing && playUrl != null -> VideoPlayer(
                            url = playUrl,
                            posterUrl = poster,
                            modifier = Modifier.fillMaxSize(),
                            autoStart = true,
                        )

                        playUrl != null -> Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clickable { playing = true },
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(58.dp)
                                    .clip(RoundedCornerShape(29.dp))
                                    .background(Color(0xCC000000)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PlayCircle,
                                    contentDescription = "播放",
                                    tint = Color.White,
                                    modifier = Modifier.size(32.dp),
                                )
                            }
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(110.dp)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color(0x80000000)),
                            ),
                        ),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    GlassIconButton(onClick = onBack, contentDescription = "返回") {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    GlassIconButton(
                        onClick = { showActions = true },
                        contentDescription = "更多操作",
                    ) {
                        Icon(
                            imageVector = Icons.Filled.MoreVert,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                TypeBadge(
                    type = record.type,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 20.dp, bottom = 16.dp),
                )
            }

            Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                Spacer(Modifier.height(16.dp))
                Text(
                    text = record.title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.textPrimary,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "更新于 ${record.updatedAt.fullTimeLabel()}",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textFaint,
                )

                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TagPill(
                        icon = Icons.Filled.Folder,
                        label = details.category.name,
                        tone = toneOf(details.category.id),
                    )
                    TagPill(
                        icon = Icons.Filled.Album,
                        label = details.album?.name ?: "未加入专辑",
                        tone = details.album?.let { toneOf(it.id) },
                    )
                }

                Spacer(Modifier.height(22.dp))
                val localImage = ImageRef.isLocal(record.contentUrl)
                if (localImage) {
                    // 本地图片没有可复制的链接，这里说明它的存在方式即可
                    SectionHeader(title = "图片来源") {}
                    Spacer(Modifier.height(10.dp))
                    LocalImageNote(
                        placeholder = ImageRef.isPlaceholder(record.contentUrl),
                        count = record.allImageUrls.size,
                    )
                } else {
                    SectionHeader(title = "作品链接") {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { showOpenLink = true }
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                contentDescription = null,
                                tint = colors.primary,
                                modifier = Modifier.size(14.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "打开",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.primary,
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    LinkCard(
                        url = record.contentUrl,
                        typeLabel = "${record.type.displayName}作品链接",
                        onClick = { showOpenLink = true },
                    )

                    // 多图记录：首图之外的其他链接也要列出来，否则只会看到一条链接。
                    if (record.allImageUrls.size > 1) {
                        Spacer(Modifier.height(8.dp))
                        record.allImageUrls.drop(1).forEachIndexed { index, extraUrl ->
                            val position = index + 2
                            ExtraLinkRow(
                                label = "第 $position 张",
                                url = extraUrl,
                                onCopy = {
                                    clipboard.setText(AnnotatedString(extraUrl))
                                    messenger.show("第 $position 张的直链已复制")
                                },
                            )
                            Spacer(Modifier.height(6.dp))
                        }
                    }
                }

                Spacer(Modifier.height(22.dp))
                SectionHeader(title = "生成提示词") {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                clipboard.setText(AnnotatedString(record.prompt))
                                messenger.show("提示词已复制到剪贴板")
                            }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ContentCopy,
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "复制",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.primary,
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.surface)
                        .border(1.dp, colors.line, RoundedCornerShape(16.dp))
                        .padding(14.dp),
                ) {
                    Text(
                        text = record.prompt,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textPrimary,
                    )
                }

                Spacer(Modifier.height(22.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "创建于 ${record.createdAt.fullTimeLabel()}",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textFaint,
                    )
                    Text(
                        text = "记录 ID · ${record.id}",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textFaint,
                    )
                }
                Spacer(Modifier.height(120.dp))
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(colors.background)
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SecondaryButton(
                    text = "编辑",
                    onClick = { onEdit(record.id) },
                    modifier = Modifier.weight(1f),
                    icon = Icons.Filled.Edit,
                )
                PrimaryButton(
                    text = "打开原链接",
                    onClick = { showOpenLink = true },
                    modifier = Modifier.weight(1.4f),
                    icon = Icons.AutoMirrored.Filled.OpenInNew,
                )
            }
        }
    }

    if (showActions) {
        ActionSheet(
            title = "记录操作",
            onDismiss = { showActions = false },
            actions = listOf(
                SheetAction(
                    label = "编辑",
                    icon = Icons.Filled.Edit,
                    onClick = { onEdit(record.id) },
                ),
                SheetAction(
                    label = if (record.isPinned) "取消置顶" else "置顶这条记录",
                    icon = Icons.Filled.PushPin,
                    onClick = {
                        showActions = false
                        viewModel.togglePin()
                    },
                ),
                SheetAction(
                    label = "导出备份",
                    icon = Icons.Filled.FileDownload,
                    onClick = {
                        showActions = false
                        exportLauncher.launch(
                            BackupFileName.suggest(
                                scope = BackupScope.SingleRecord(record.id),
                                label = record.title,
                            ),
                        )
                    },
                ),
                SheetAction(
                    label = "删除",
                    icon = Icons.Filled.Delete,
                    destructive = true,
                    onClick = { showDelete = true },
                ),
            ),
        )
    }

    if (showDelete) {
        ConfirmDialog(
            title = "删除这条记录？",
            message = "记录删除后无法恢复，分类和专辑不会受到影响。",
            confirmLabel = "确认删除",
            destructive = true,
            onConfirm = {
                showDelete = false
                viewModel.delete()
            },
            onDismiss = { showDelete = false },
        )
    }

    if (showOpenLink) {
        ConfirmDialog(
            title = "即将离开应用",
            message = "将在浏览器或其他应用中打开该链接。应用不会附带任何记录内容。",
            confirmLabel = "继续打开",
            onConfirm = {
                showOpenLink = false
                openLink()
            },
            onDismiss = { showOpenLink = false },
        )
    }

    // 预览改为页内播放/展示，不再弹窗；解析失败时只提示一句原因。
    LaunchedEffect(previewState) {
        val failed = previewState as? PreviewState.Failed ?: return@LaunchedEffect
        messenger.show(failed.message)
    }
}

@Composable
private fun GlassIconButton(
    onClick: () -> Unit,
    contentDescription: String,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(Color(0x4D000000))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

@Composable
private fun SectionHeader(title: String, action: @Composable () -> Unit) {
    val colors = LocalLiColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = colors.textPrimary,
        )
        action()
    }
}

@Composable
private fun TagPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tone: com.lirecord.note.ui.theme.AccentTone?,
) {
    val colors = LocalLiColors.current
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(9.dp))
            .background(if (tone == null) colors.soft else toneSoft(tone))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (tone == null) colors.textFaint else toneMain(tone),
            modifier = Modifier.size(13.dp),
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (tone == null) colors.textFaint else colors.textSecondary,
        )
    }
}

@Composable
private fun LinkCard(
    url: String,
    typeLabel: String,
    onClick: () -> Unit,
) {
    val colors = LocalLiColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.surface)
            .border(1.dp, colors.line, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(colors.primarySoft),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.Link,
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.size(18.dp),
            )
        }
        Spacer(Modifier.width(11.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = url.removePrefix("https://").removePrefix("http://"),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textPrimary,
                maxLines = 2,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = typeLabel,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textFaint,
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = colors.textFaint,
            modifier = Modifier.size(17.dp),
        )
    }
}

/** 多图记录里"首图之外"的链接行：只做展示与复制，点击不跳转。 */
@Composable
private fun ExtraLinkRow(
    label: String,
    url: String,
    onCopy: () -> Unit,
) {
    val colors = LocalLiColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.soft)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = colors.textSecondary,
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = url,
            style = MaterialTheme.typography.bodySmall,
            color = colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(8.dp))
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onCopy)
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Filled.ContentCopy,
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.size(14.dp),
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = "复制",
                style = MaterialTheme.typography.labelSmall,
                color = colors.primary,
            )
        }
    }
}

/** 本地图片说明：没有可复制的链接，只交代它存在哪、备份带不带。 */
@Composable
private fun LocalImageNote(placeholder: Boolean, count: Int) {
    val colors = LocalLiColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.soft)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Filled.PhotoLibrary,
            contentDescription = null,
            tint = colors.textFaint,
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = if (placeholder) {
                "这 $count 张图是本地图片，备份里只保留了位置，图片文件没有随备份导入"
            } else {
                "本地图片 $count 张，仅保存在本机；备份只带提示词，不含图片文件"
            },
            style = MaterialTheme.typography.bodySmall,
            color = colors.textSecondary,
        )
    }
}
