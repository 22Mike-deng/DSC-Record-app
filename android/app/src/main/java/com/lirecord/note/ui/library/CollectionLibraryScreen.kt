package com.lirecord.note.ui.library

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.lirecord.note.data.backup.BackupFileName
import com.lirecord.note.data.backup.BackupScope
import com.lirecord.note.domain.repository.AlbumWithCount
import com.lirecord.note.domain.repository.CategoryWithCount
import com.lirecord.note.ui.album.AlbumViewModel
import com.lirecord.note.ui.category.CategoryViewModel
import com.lirecord.note.ui.components.ActionSheet
import com.lirecord.note.ui.components.AddRow
import com.lirecord.note.ui.components.ConfirmDialog
import com.lirecord.note.ui.components.InlineNote
import com.lirecord.note.ui.components.LiIconButton
import com.lirecord.note.ui.components.LiTopBar
import com.lirecord.note.ui.components.LocalMessenger
import com.lirecord.note.ui.components.ManagementRow
import com.lirecord.note.ui.components.NameInputDialog
import com.lirecord.note.ui.components.SectionHeading
import com.lirecord.note.ui.components.SegmentedTabRow
import com.lirecord.note.ui.components.SheetAction
import com.lirecord.note.ui.components.SummaryStrip
import com.lirecord.note.ui.theme.AccentTone
import com.lirecord.note.ui.theme.LocalLiColors
import com.lirecord.note.ui.theme.toneOf

/** 分类专辑页顶部的分段。 */
enum class LibrarySection(val label: String, val isCategory: Boolean) {
    CATEGORY("分类", true),
    ALBUM("专辑", false),
    ;

    companion object {
        val LABELS: List<String> = entries.map { it.label }

        fun fromIndex(index: Int): LibrarySection =
            entries.getOrElse(index) { CATEGORY }
    }
}

/** 待导出的目标：分类与专辑走同一个系统选择文件入口。 */
private data class ExportRequest(
    val isCategory: Boolean,
    val id: Long,
)

/**
 * 分类与专辑合并页。
 *
 * 两套列表逻辑各自保留（各自的 ViewModel、增删改、导出与删除规则），
 * 只把入口合到一个页面，用分段控件切换，切换不会互相影响。
 */
@Composable
fun CollectionLibraryScreen(
    onBack: () -> Unit,
    onOpenCategory: (Long) -> Unit,
    onOpenAlbum: (Long) -> Unit,
    categoryViewModel: CategoryViewModel = viewModel(factory = CategoryViewModel.Factory),
    albumViewModel: AlbumViewModel = viewModel(factory = AlbumViewModel.Factory),
) {
    val colors = LocalLiColors.current
    val categoryState by categoryViewModel.uiState.collectAsStateWithLifecycle()
    val albumState by albumViewModel.uiState.collectAsStateWithLifecycle()
    val messenger = LocalMessenger.current

    var sectionIndex by rememberSaveable { mutableStateOf(0) }
    val section = LibrarySection.fromIndex(sectionIndex)

    // 新建时锁定分区：弹窗打开后切分段也不会改到另一个分区。
    var createTarget by remember { mutableStateOf<LibrarySection?>(null) }
    var categorySheet by remember { mutableStateOf<CategoryWithCount?>(null) }
    var categoryRename by remember { mutableStateOf<CategoryWithCount?>(null) }
    var categoryDelete by remember { mutableStateOf<CategoryWithCount?>(null) }
    var albumSheet by remember { mutableStateOf<AlbumWithCount?>(null) }
    var albumRename by remember { mutableStateOf<AlbumWithCount?>(null) }
    var albumDelete by remember { mutableStateOf<AlbumWithCount?>(null) }
    var exportRequest by remember { mutableStateOf<ExportRequest?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        val request = exportRequest
        if (uri != null && request != null) {
            if (request.isCategory) {
                categoryViewModel.exportTo(uri, request.id)
            } else {
                albumViewModel.exportTo(uri, request.id)
            }
        }
        exportRequest = null
    }

    LaunchedEffect(categoryViewModel) {
        categoryViewModel.messages.collect { messenger.show(it) }
    }
    LaunchedEffect(albumViewModel) {
        albumViewModel.messages.collect { messenger.show(it) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        LiTopBar(
            title = "分类专辑",
            subtitle = "分类归位，专辑收灵感",
            onBack = onBack,
            actions = {
                LiIconButton(
                    onClick = { createTarget = section },
                    contentDescription = if (section.isCategory) "新建分类" else "新建专辑",
                    filled = true,
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, tint = colors.onPrimary)
                }
            },
        )

        Column(modifier = Modifier.padding(horizontal = 20.dp)) {
            SegmentedTabRow(
                labels = LibrarySection.LABELS,
                selectedIndex = section.ordinal,
                onSelect = { index -> sectionIndex = index },
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            when (section) {
                LibrarySection.CATEGORY -> {
                    item {
                        SummaryStrip(
                            icon = Icons.Filled.Folder,
                            title = "${categoryState.categories.size} 个分类",
                            description = "图片与视频共用分类，统一整理",
                        )
                    }
                    item {
                        Spacer(Modifier.height(10.dp))
                        SectionHeading(title = "全部分类", actionLabel = "记录数", onAction = {})
                        Spacer(Modifier.height(2.dp))
                    }
                    items(categoryState.categories, key = { "category-${it.category.id}" }) { item ->
                        ManagementRow(
                            icon = Icons.Filled.Folder,
                            tone = toneOf(item.category.id),
                            title = item.category.name,
                            subtitle = "图片与视频",
                            count = item.recordCount,
                            onClick = { onOpenCategory(item.category.id) },
                            onMore = { categorySheet = item },
                        )
                    }
                    item {
                        Spacer(Modifier.height(4.dp))
                        AddRow(
                            text = "新建分类",
                            onClick = { createTarget = LibrarySection.CATEGORY },
                        )
                        Spacer(Modifier.height(10.dp))
                        InlineNote(
                            icon = Icons.Filled.Info,
                            text = "删除分类前，需要先移动该分类下的记录。",
                        )
                    }
                }

                LibrarySection.ALBUM -> {
                    item {
                        SummaryStrip(
                            icon = Icons.Filled.Album,
                            title = "${albumState.albums.size} 张专辑",
                            description = "一条记录最多加入一张专辑",
                            tone = AccentTone.Blue,
                        )
                    }
                    item {
                        Spacer(Modifier.height(10.dp))
                        SectionHeading(title = "全部专辑", actionLabel = "记录数", onAction = {})
                        Spacer(Modifier.height(2.dp))
                    }
                    items(albumState.albums, key = { "album-${it.album.id}" }) { item ->
                        ManagementRow(
                            icon = Icons.Filled.Album,
                            tone = toneOf(item.album.id),
                            title = item.album.name,
                            subtitle = if (item.recordCount > 0) {
                                "${item.recordCount} 条创作记录"
                            } else {
                                "还没有记录"
                            },
                            count = item.recordCount,
                            onClick = { onOpenAlbum(item.album.id) },
                            onMore = { albumSheet = item },
                        )
                    }
                    item {
                        Spacer(Modifier.height(4.dp))
                        AddRow(
                            text = "新建专辑",
                            onClick = { createTarget = LibrarySection.ALBUM },
                        )
                        Spacer(Modifier.height(10.dp))
                        InlineNote(
                            icon = Icons.Filled.Lock,
                            text = "删除专辑不会删除记录，记录会移至「未加入专辑」。",
                        )
                    }
                }
            }
        }
    }

    categorySheet?.let { target ->
        ActionSheet(
            title = "分类操作",
            onDismiss = { categorySheet = null },
            actions = listOf(
                SheetAction(
                    label = "重命名",
                    icon = Icons.Filled.Edit,
                    onClick = { categoryRename = target },
                ),
                SheetAction(
                    label = "导出备份",
                    icon = Icons.Filled.FileDownload,
                    onClick = {
                        exportRequest = ExportRequest(isCategory = true, id = target.category.id)
                        exportLauncher.launch(
                            BackupFileName.suggest(
                                scope = BackupScope.Category(target.category.id),
                                label = target.category.name,
                            ),
                        )
                        categorySheet = null
                    },
                ),
                SheetAction(
                    label = "删除",
                    icon = Icons.Filled.Delete,
                    destructive = true,
                    onClick = { categoryDelete = target },
                ),
            ),
        )
    }

    albumSheet?.let { target ->
        ActionSheet(
            title = "专辑操作",
            onDismiss = { albumSheet = null },
            actions = listOf(
                SheetAction(
                    label = "重命名",
                    icon = Icons.Filled.Edit,
                    onClick = { albumRename = target },
                ),
                SheetAction(
                    label = "导出备份",
                    icon = Icons.Filled.FileDownload,
                    onClick = {
                        exportRequest = ExportRequest(isCategory = false, id = target.album.id)
                        exportLauncher.launch(
                            BackupFileName.suggest(
                                scope = BackupScope.Album(target.album.id),
                                label = target.album.name,
                            ),
                        )
                        albumSheet = null
                    },
                ),
                SheetAction(
                    label = "删除",
                    icon = Icons.Filled.Delete,
                    destructive = true,
                    onClick = { albumDelete = target },
                ),
            ),
        )
    }

    createTarget?.let { target ->
        val isCategory = target.isCategory
        NameInputDialog(
            title = if (isCategory) "新建分类" else "新建专辑",
            initialValue = "",
            maxLength = if (isCategory) 40 else 60,
            confirmLabel = "保存",
            helper = if (isCategory) {
                "分类用于组织图片和视频记录"
            } else {
                "专辑用于把同主题作品放在一起"
            },
            onConfirm = { name ->
                if (isCategory) categoryViewModel.create(name) else albumViewModel.create(name)
                createTarget = null
            },
            onDismiss = { createTarget = null },
        )
    }

    categoryRename?.let { target ->
        NameInputDialog(
            title = "重命名分类",
            initialValue = target.category.name,
            maxLength = 40,
            confirmLabel = "保存",
            helper = "分类用于组织图片和视频记录",
            onConfirm = { name ->
                categoryViewModel.rename(target.category.id, name)
                categoryRename = null
            },
            onDismiss = { categoryRename = null },
        )
    }

    albumRename?.let { target ->
        NameInputDialog(
            title = "重命名专辑",
            initialValue = target.album.name,
            maxLength = 60,
            confirmLabel = "保存",
            helper = "专辑用于把同主题作品放在一起",
            onConfirm = { name ->
                albumViewModel.rename(target.album.id, name)
                albumRename = null
            },
            onDismiss = { albumRename = null },
        )
    }

    categoryDelete?.let { target ->
        val hasRecords = target.recordCount > 0
        ConfirmDialog(
            title = if (hasRecords) "暂时无法删除分类" else "删除这个分类？",
            message = if (hasRecords) {
                "该分类下还有 ${target.recordCount} 条记录，请先把记录移动到其他分类。"
            } else {
                "分类为空，可以安全删除。删除后无法恢复。"
            },
            confirmLabel = if (hasRecords) "知道了" else "确认删除",
            destructive = !hasRecords,
            onConfirm = {
                if (!hasRecords) categoryViewModel.delete(target.category.id)
                categoryDelete = null
            },
            onDismiss = { categoryDelete = null },
        )
    }

    albumDelete?.let { target ->
        ConfirmDialog(
            title = "删除这个专辑？",
            message = "专辑中的记录会保留，并移至「未加入专辑」。",
            confirmLabel = "确认删除",
            destructive = true,
            onConfirm = {
                albumViewModel.delete(target.album.id)
                albumDelete = null
            },
            onDismiss = { albumDelete = null },
        )
    }
}
