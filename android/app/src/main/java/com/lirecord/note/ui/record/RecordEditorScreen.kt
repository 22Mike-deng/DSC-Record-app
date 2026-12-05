package com.lirecord.note.ui.record

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.BackHandler
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.lirecord.note.data.link.LinkUrl
import com.lirecord.note.data.image.LocalImageStore
import com.lirecord.note.domain.model.ImageSource
import com.lirecord.note.domain.model.MAX_IMAGES
import com.lirecord.note.domain.model.RecordType
import com.lirecord.note.ui.components.AddRow
import com.lirecord.note.ui.components.ConfirmDialog
import com.lirecord.note.ui.components.LiIconButton
import com.lirecord.note.ui.components.LiTextField
import com.lirecord.note.ui.components.LiTopBar
import com.lirecord.note.ui.components.LocalMessenger
import com.lirecord.note.ui.components.NameInputDialog
import com.lirecord.note.ui.components.PickerItem
import com.lirecord.note.ui.components.PickerSheet
import com.lirecord.note.ui.components.PrimaryButton
import com.lirecord.note.ui.theme.AccentTone
import com.lirecord.note.ui.theme.LocalLiColors
import com.lirecord.note.ui.theme.toneMain
import com.lirecord.note.ui.theme.toneOf
import com.lirecord.note.ui.theme.toneSoft

@Composable
fun RecordEditorScreen(
    recordId: Long?,
    type: RecordType,
    onBack: () -> Unit,
    onSaved: (Long) -> Unit,
    onOpenModelSettings: () -> Unit,
    viewModel: RecordEditorViewModel = viewModel(
        factory = RecordEditorViewModel.factory(recordId, type),
    ),
) {
    val colors = LocalLiColors.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val previewState by viewModel.preview.collectAsStateWithLifecycle()
    val previewExtraIndex by viewModel.previewExtraIndex.collectAsStateWithLifecycle()
    val titleSuggestion by viewModel.titleSuggestion.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val messenger = LocalMessenger.current
    val scope = rememberCoroutineScope()

    // 相册选图：pickTarget = null 表示首图，否则是「其他图片」的下标
    var pickTarget by remember { mutableStateOf<Int?>(null) }
    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val target = pickTarget
        scope.launch {
            val saved = withContext(Dispatchers.IO) { LocalImageStore.save(context, uri) }
            if (saved == null) {
                messenger.show("这张图片读不出来，换一张试试")
            } else {
                viewModel.setLocalImage(target, saved)
            }
            pickTarget = null
        }
    }
    val pickLocalImage: (Int?) -> Unit = { index ->
        pickTarget = index
        imagePicker.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
        )
    }
    val clipboard = LocalClipboardManager.current

    var showDiscard by remember { mutableStateOf(false) }
    var showCategoryPicker by remember { mutableStateOf(false) }
    var showAlbumPicker by remember { mutableStateOf(false) }
    var showNewCategory by remember { mutableStateOf(false) }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is EditorEvent.Saved -> onSaved(event.recordId)
                is EditorEvent.Message -> messenger.show(event.text)
                EditorEvent.MissingRecord -> {
                    messenger.show("记录不存在或已被删除")
                    onBack()
                }
            }
        }
    }

    val attemptBack: () -> Unit = {
        if (state.dirty) showDiscard = true else onBack()
    }

    BackHandler(onBack = attemptBack)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .imePadding(),
    ) {
        LiTopBar(
            title = if (state.isEditing) "编辑记录" else "新增记录",
            onBack = attemptBack,
            actions = {
                Text(
                    text = "保存",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (state.submitting) colors.textFaint else colors.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(enabled = !state.submitting) { viewModel.save() }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                )
            },
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
        ) {
            TypeSwitch(
                type = state.type,
                enabled = !state.isEditing,
                onSelect = viewModel::onTypeChange,
            )
            Spacer(Modifier.height(20.dp))

            LiTextField(
                value = state.title,
                onValueChange = viewModel::onTitleChange,
                placeholder = "给这次创作起个名字",
                label = "标题 *",
                maxLength = 120,
                error = state.errors.title,
                trailing = {
                    // 用提示词让模型总结标题；未配置模型时弹窗里会引导去设置。
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { viewModel.suggestTitle() }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "优化",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.primary,
                        )
                    }
                },
            )
            Spacer(Modifier.height(16.dp))

            if (state.type == RecordType.IMAGE) {
                ImageSourceSwitch(
                    current = state.imageSource,
                    onChange = { next ->
                        // 换来源时把本地文件一起清掉，避免私有目录留垃圾
                        if (state.imageSource == ImageSource.LOCAL) {
                            LocalImageStore.deleteAll(
                                context,
                                listOf(state.contentUrl) + state.imageUrls,
                            )
                        }
                        viewModel.onSourceChange(next)
                    },
                )
                Spacer(Modifier.height(12.dp))
            }

            val localMode = state.type == RecordType.IMAGE &&
                state.imageSource == ImageSource.LOCAL

            if (localMode) {
                LocalCoverPicker(
                    url = state.contentUrl,
                    onPick = { pickLocalImage(null) },
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "图片会复制到应用内；备份只带提示词，不含图片文件",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textFaint,
                )
            } else {
                LiTextField(
                    value = state.contentUrl,
                    onValueChange = viewModel::onUrlChange,
                    placeholder = "https://...",
                    label = if (state.type == RecordType.IMAGE) "图片链接 *" else "作品链接 *",
                    maxLength = 2048,
                    error = state.errors.contentUrl,
                    helper = "仅保存链接；可直接粘贴分享口令，会自动识别其中的链接并预览",
                    leadingIcon = Icons.Filled.Link,
                )
                if (state.contentUrl.isNotBlank()) {
                    Spacer(Modifier.height(10.dp))
                    LinkPreviewBar(
                        type = state.type,
                        url = state.contentUrl,
                        onClick = { viewModel.requestPreview() },
                    )
                }
            }

            if (state.type == RecordType.IMAGE) {
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "其他图片（可选）",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textPrimary,
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = "${state.imageUrls.size + 1} / $MAX_IMAGES",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textFaint,
                    )
                }
                Spacer(Modifier.height(8.dp))
                state.imageUrls.forEachIndexed { index, url ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (localMode) {
                            LocalImageThumb(
                                url = url,
                                onClick = { pickLocalImage(index) },
                            )
                        } else {
                            ExtraImageThumbnail(
                                url = url,
                                onClick = { viewModel.requestPreview(extraIndex = index) },
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Box(modifier = Modifier.weight(1f)) {
                            if (localMode) {
                                Text(
                                    text = if (url.isBlank()) "点左侧从相册选一张" else "相册图片 ${index + 2}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (url.isBlank()) colors.textFaint else colors.textSecondary,
                                )
                            } else {
                                LiTextField(
                                    value = url,
                                    onValueChange = { viewModel.onImageUrlChange(index, it) },
                                    placeholder = "第 ${index + 2} 张图片链接",
                                    maxLength = 2048,
                                )
                            }
                        }
                        LiIconButton(
                            onClick = {
                                if (localMode) LocalImageStore.delete(context, url)
                                viewModel.removeImageSlot(index)
                            },
                            contentDescription = "移除第 ${index + 2} 张图片",
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = null,
                                tint = colors.textFaint,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
                if (state.imageUrls.size < MAX_IMAGES - 1) {
                    AddRow(
                        text = "添加一张图片",
                        onClick = {
                            if (localMode) {
                                pickLocalImage(state.imageUrls.size)
                            } else {
                                viewModel.addImageSlot()
                            }
                        },
                    )
                }
            }
            Spacer(Modifier.height(16.dp))

            LiTextField(
                value = state.prompt,
                onValueChange = viewModel::onPromptChange,
                placeholder = "粘贴完整提示词，保留换行和参数…",
                label = "生成提示词 *",
                maxLength = 20000,
                error = state.errors.prompt,
                singleLine = false,
                minLines = 6,
            )
            Spacer(Modifier.height(16.dp))

            SelectRow(
                label = "分类 *",
                value = state.selectedCategoryName,
                placeholder = "选择分类",
                icon = Icons.Filled.Folder,
                tone = state.categoryId?.let { toneOf(it) } ?: AccentTone.Violet,
                emptyTone = true,
                error = state.errors.category,
                onClick = { showCategoryPicker = true },
            )
            Spacer(Modifier.height(16.dp))

            SelectRow(
                label = "专辑（可选）",
                value = state.selectedAlbumName,
                placeholder = "未加入专辑",
                icon = Icons.Filled.Album,
                tone = state.albumId?.let { toneOf(it) } ?: AccentTone.Blue,
                emptyTone = true,
                error = null,
                onClick = { showAlbumPicker = true },
            )
            Spacer(Modifier.height(18.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.primarySoft.copy(alpha = if (colors.isDark) 0.5f else 1f))
                    .padding(14.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.Lightbulb,
                    contentDescription = null,
                    tint = colors.primary,
                    modifier = Modifier.size(17.dp),
                )
                Spacer(Modifier.width(9.dp))
                Text(
                    text = "链接可能随时间失效，建议同时保留完整提示词。",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                )
            }
            Spacer(Modifier.height(20.dp))
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.background)
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
        ) {
            PrimaryButton(
                text = if (state.isEditing) "保存修改" else "保存记录",
                onClick = viewModel::save,
                modifier = Modifier.fillMaxWidth(),
                loading = state.submitting,
                icon = if (state.submitting) null else Icons.Filled.Check,
            )
        }
    }

    if (showCategoryPicker) {
        PickerSheet(
            title = "选择分类",
            items = state.categories.map { item ->
                PickerItem(
                    id = item.category.id,
                    label = item.category.name,
                    subtitle = "${item.recordCount} 条记录",
                    selected = state.categoryId == item.category.id,
                )
            },
            onSelect = { item ->
                item.id?.let(viewModel::onCategorySelected)
                showCategoryPicker = false
            },
            onDismiss = { showCategoryPicker = false },
            emptyHint = "还没有分类。先在这里创建一个，再去记录作品。",
        )
        if (state.categories.isEmpty()) {
            // 分类为空时直接进入创建流程，避免编辑中断
            LaunchedEffect(Unit) {
                showCategoryPicker = false
                showNewCategory = true
            }
        }
    }

    if (showNewCategory) {
        NameInputDialog(
            title = "新建分类",
            initialValue = "",
            maxLength = 40,
            confirmLabel = "创建",
            helper = "分类用于组织图片和视频记录",
            onConfirm = { name ->
                viewModel.createCategory(name)
                showNewCategory = false
            },
            onDismiss = { showNewCategory = false },
        )
    }

    if (showAlbumPicker) {
        PickerSheet(
            title = "选择专辑",
            items = buildList {
                add(
                    PickerItem(
                        id = null,
                        label = "未加入专辑",
                        selected = state.albumId == null,
                    ),
                )
                state.albums.forEach { item ->
                    add(
                        PickerItem(
                            id = item.album.id,
                            label = item.album.name,
                            subtitle = "${item.recordCount} 条记录",
                            selected = state.albumId == item.album.id,
                        ),
                    )
                }
            },
            onSelect = { item ->
                viewModel.onAlbumSelected(item.id)
                showAlbumPicker = false
            },
            onDismiss = { showAlbumPicker = false },
            emptyHint = "还没有专辑，可先保存记录，之后在“专辑”页创建。",
        )
    }

    if (previewState !is PreviewState.Hidden) {
        LinkPreviewDialog(
            state = previewState,
            onDismiss = viewModel::dismissPreview,
            onCopyLink = { link ->
                clipboard.setText(AnnotatedString(link))
                messenger.show("直链已复制到剪贴板")
            },
            onApplyResolved = viewModel::applyResolvedUrl,
            onOpenBrowser = {
                try {
                    context.startActivity(
                        Intent(
                            Intent.ACTION_VIEW,
                            Uri.parse(
                                previewExtraIndex?.let { state.imageUrls.getOrNull(it) }
                                    ?: state.contentUrl.trim(),
                            ),
                        ),
                    )
                } catch (error: ActivityNotFoundException) {
                    messenger.show("没有可以打开该链接的应用")
                }
            },
        )
    }

    if (titleSuggestion !is TitleSuggestionState.Hidden) {
        TitleSuggestionDialog(
            state = titleSuggestion,
            onApply = viewModel::applySuggestedTitle,
            onRetry = { instruction -> viewModel.suggestTitle(instruction) },
            onDismiss = viewModel::dismissTitleSuggestion,
            onOpenModelSettings = {
                viewModel.dismissTitleSuggestion()
                onOpenModelSettings()
            },
        )
    }

    if (showDiscard) {
        ConfirmDialog(
            title = "放弃未保存的修改？",
            message = "当前输入将被丢弃，不会保存为记录。",
            confirmLabel = "放弃修改",
            destructive = true,
            onConfirm = {
                showDiscard = false
                viewModel.discard()
                onBack()
            },
            onDismiss = { showDiscard = false },
        )
    }
}

/**
 * 附加图片的缩略图：48dp 圆角方块，位于输入框左侧。
 *
 * URL 为空或不是 http(s) 链接时只显示底色块 + 图标，不留白；
 * 加载失败时 Coil 不绘制任何内容（不传 error painter），底色块自然成为占位。
 */
@Composable
private fun ExtraImageThumbnail(url: String, onClick: () -> Unit) {
    val colors = LocalLiColors.current
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(colors.soft)
            .border(1.dp, colors.line, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Filled.Image,
            contentDescription = null,
            tint = colors.textFaint,
            modifier = Modifier.size(16.dp),
        )
        if (LinkUrl.isHttp(url)) {
            AsyncImage(
                model = url.trim(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .matchParentSize()
                    .clip(RoundedCornerShape(10.dp)),
            )
        }
    }
}

@Composable
private fun TypeSwitch(
    type: RecordType,
    enabled: Boolean,
    onSelect: (RecordType) -> Unit,
) {
    val colors = LocalLiColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.soft)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        listOf(
            RecordType.IMAGE to Icons.Filled.Image,
            RecordType.VIDEO to Icons.Filled.Videocam,
        ).forEach { (option, icon) ->
            val selected = type == option
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(42.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(if (selected) colors.surface else Color.Transparent)
                    .clickable(enabled = enabled) { onSelect(option) },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = when {
                        selected -> colors.primary
                        enabled -> colors.textSecondary
                        else -> colors.textFaint
                    },
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(7.dp))
                Text(
                    text = "${option.displayName}记录",
                    style = MaterialTheme.typography.labelMedium,
                    color = when {
                        selected -> colors.textPrimary
                        enabled -> colors.textSecondary
                        else -> colors.textFaint
                    },
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                )
            }
        }
    }
}

@Composable
private fun SelectRow(
    label: String,
    value: String?,
    placeholder: String,
    icon: ImageVector,
    tone: AccentTone,
    emptyTone: Boolean,
    error: String?,
    onClick: () -> Unit,
) {
    val colors = LocalLiColors.current
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = colors.textPrimary,
            fontWeight = FontWeight.Medium,
        )
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(colors.surface)
                .border(
                    1.dp,
                    if (error != null) colors.danger else colors.line,
                    RoundedCornerShape(14.dp),
                )
                .clickable(onClick = onClick)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        if (value == null && emptyTone) colors.soft else toneSoft(tone),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (value == null && emptyTone) colors.textFaint else toneMain(tone),
                    modifier = Modifier.size(17.dp),
                )
            }
            Spacer(Modifier.width(11.dp))
            Text(
                text = value ?: placeholder,
                style = MaterialTheme.typography.bodyLarge,
                color = if (value == null) colors.textFaint else colors.textPrimary,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = colors.textFaint,
                modifier = Modifier.size(17.dp),
            )
        }
        if (error != null) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = error,
                style = MaterialTheme.typography.bodySmall,
                color = colors.danger,
            )
        }
    }
}

/** 图片来源切换：链接 / 相册。 */
@Composable
private fun ImageSourceSwitch(current: ImageSource, onChange: (ImageSource) -> Unit) {
    val colors = LocalLiColors.current
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ImageSource.entries.forEach { source ->
            val selected = source == current
            Text(
                text = source.label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) colors.onPrimary else colors.textSecondary,
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(if (selected) colors.primary else colors.soft)
                    .clickable { onChange(source) }
                    .padding(horizontal = 16.dp, vertical = 7.dp),
            )
        }
    }
}

/** 相册模式下的首图选择：未选时是一块可点的虚线区。 */
@Composable
private fun LocalCoverPicker(url: String, onPick: () -> Unit) {
    val colors = LocalLiColors.current
    val context = LocalContext.current
    val model = remember(url) { LocalImageStore.model(context, url) }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .clip(RoundedCornerShape(16.dp))
            .background(colors.soft)
            .border(1.dp, colors.line, RoundedCornerShape(16.dp))
            .clickable(onClick = onPick),
        contentAlignment = Alignment.Center,
    ) {
        if (model != null) {
            AsyncImage(
                model = model,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
            )
            Text(
                text = "点击更换",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(8.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0x99000000))
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            )
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = null,
                    tint = colors.primary,
                    modifier = Modifier.size(26.dp),
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "从相册选择图片",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                )
            }
        }
    }
}

/** 其他图片里的小缩略图，点一下重新选。 */
@Composable
private fun LocalImageThumb(url: String, onClick: () -> Unit) {
    val colors = LocalLiColors.current
    val context = LocalContext.current
    val model = remember(url) { LocalImageStore.model(context, url) }
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(colors.soft)
            .border(1.dp, colors.line, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (model != null) {
            AsyncImage(
                model = model,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
            )
        } else {
            Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = null,
                tint = colors.textFaint,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}
