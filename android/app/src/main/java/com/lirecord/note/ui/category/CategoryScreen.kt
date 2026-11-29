package com.lirecord.note.ui.category

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.lirecord.note.data.backup.BackupFileName
import com.lirecord.note.data.backup.BackupScope
import com.lirecord.note.domain.repository.CategoryWithCount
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
import com.lirecord.note.ui.components.SheetAction
import com.lirecord.note.ui.components.SummaryStrip
import com.lirecord.note.ui.theme.LocalLiColors
import com.lirecord.note.ui.theme.toneOf

@Composable
fun CategoryScreen(
    onOpenCollection: (Long) -> Unit,
    viewModel: CategoryViewModel = viewModel(factory = CategoryViewModel.Factory),
) {
    val colors = LocalLiColors.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val messenger = LocalMessenger.current

    var sheetTarget by remember { mutableStateOf<CategoryWithCount?>(null) }
    var renameTarget by remember { mutableStateOf<CategoryWithCount?>(null) }
    var pendingExportId by remember { mutableStateOf<Long?>(null) }
    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        val id = pendingExportId
        if (uri != null && id != null) viewModel.exportTo(uri, id)
        pendingExportId = null
    }
    var deleteTarget by remember { mutableStateOf<CategoryWithCount?>(null) }
    var createOpen by remember { mutableStateOf(false) }

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { messenger.show(it) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
    ) {
        LiTopBar(
            title = "分类",
            subtitle = "让作品各归其位",
            actions = {
                LiIconButton(
                    onClick = { createOpen = true },
                    contentDescription = "新建分类",
                    filled = true,
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, tint = colors.onPrimary)
                }
            },
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                SummaryStrip(
                    icon = Icons.Filled.Folder,
                    title = "${state.categories.size} 个分类",
                    description = "图片与视频共用分类，统一整理",
                )
            }
            item {
                Spacer(Modifier.height(10.dp))
                SectionHeading(title = "全部分类", actionLabel = "记录数", onAction = {})
                Spacer(Modifier.height(2.dp))
            }
            items(state.categories, key = { it.category.id }) { item ->
                ManagementRow(
                    icon = Icons.Filled.Folder,
                    tone = toneOf(item.category.id),
                    title = item.category.name,
                    subtitle = "图片与视频",
                    count = item.recordCount,
                    onClick = { onOpenCollection(item.category.id) },
                    onMore = { sheetTarget = item },
                )
            }
            item {
                Spacer(Modifier.height(4.dp))
                AddRow(text = "新建分类", onClick = { createOpen = true })
                Spacer(Modifier.height(10.dp))
                InlineNote(
                    icon = Icons.Filled.Info,
                    text = "删除分类前，需要先移动该分类下的记录。",
                )
            }
        }
    }

    sheetTarget?.let { target ->
        ActionSheet(
            title = "分类操作",
            onDismiss = { sheetTarget = null },
            actions = listOf(
                SheetAction(
                    label = "重命名",
                    icon = Icons.Filled.Edit,
                    onClick = { renameTarget = target },
                ),
                SheetAction(
                    label = "导出备份",
                    icon = Icons.Filled.FileDownload,
                    onClick = {
                        pendingExportId = target.category.id
                        exportLauncher.launch(
                            BackupFileName.suggest(
                                scope = BackupScope.Category(target.category.id),
                                label = target.category.name,
                            ),
                        )
                        sheetTarget = null
                    },
                ),
                SheetAction(
                    label = "删除",
                    icon = Icons.Filled.Delete,
                    destructive = true,
                    onClick = { deleteTarget = target },
                ),
            ),
        )
    }

    if (createOpen) {
        NameInputDialog(
            title = "新建分类",
            initialValue = "",
            maxLength = 40,
            confirmLabel = "保存",
            helper = "分类用于组织图片和视频记录",
            onConfirm = { name ->
                viewModel.create(name)
                createOpen = false
            },
            onDismiss = { createOpen = false },
        )
    }

    renameTarget?.let { target ->
        NameInputDialog(
            title = "重命名分类",
            initialValue = target.category.name,
            maxLength = 40,
            confirmLabel = "保存",
            helper = "分类用于组织图片和视频记录",
            onConfirm = { name ->
                viewModel.rename(target.category.id, name)
                renameTarget = null
            },
            onDismiss = { renameTarget = null },
        )
    }

    deleteTarget?.let { target ->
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
                if (!hasRecords) viewModel.delete(target.category.id)
                deleteTarget = null
            },
            onDismiss = { deleteTarget = null },
        )
    }
}
