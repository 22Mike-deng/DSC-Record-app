package com.lirecord.note.ui.album

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Delete
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Lock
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
import com.lirecord.note.domain.repository.AlbumWithCount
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
import com.lirecord.note.ui.theme.AccentTone
import com.lirecord.note.ui.theme.LocalLiColors
import com.lirecord.note.ui.theme.toneOf

@Composable
fun AlbumScreen(
    onOpenCollection: (Long) -> Unit,
    viewModel: AlbumViewModel = viewModel(factory = AlbumViewModel.Factory),
) {
    val colors = LocalLiColors.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val messenger = LocalMessenger.current

    var sheetTarget by remember { mutableStateOf<AlbumWithCount?>(null) }
    var renameTarget by remember { mutableStateOf<AlbumWithCount?>(null) }
    var pendingExportId by remember { mutableStateOf<Long?>(null) }
    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        val id = pendingExportId
        if (uri != null && id != null) viewModel.exportTo(uri, id)
        pendingExportId = null
    }
    var deleteTarget by remember { mutableStateOf<AlbumWithCount?>(null) }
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
            title = "专辑",
            subtitle = "把同主题灵感收在一起",
            actions = {
                LiIconButton(
                    onClick = { createOpen = true },
                    contentDescription = "新建专辑",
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
                    icon = Icons.Filled.Album,
                    title = "${state.albums.size} 张专辑",
                    description = "一条记录最多加入一张专辑",
                    tone = AccentTone.Blue,
                )
            }
            item {
                Spacer(Modifier.height(10.dp))
                SectionHeading(title = "全部专辑", actionLabel = "记录数", onAction = {})
                Spacer(Modifier.height(2.dp))
            }
            items(state.albums, key = { it.album.id }) { item ->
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
                    onClick = { onOpenCollection(item.album.id) },
                    onMore = { sheetTarget = item },
                )
            }
            item {
                Spacer(Modifier.height(4.dp))
                AddRow(text = "新建专辑", onClick = { createOpen = true })
                Spacer(Modifier.height(10.dp))
                InlineNote(
                    icon = Icons.Filled.Lock,
                    text = "删除专辑不会删除记录，记录会移至“未加入专辑”。",
                )
            }
        }
    }

    sheetTarget?.let { target ->
        ActionSheet(
            title = "专辑操作",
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
                        pendingExportId = target.album.id
                        exportLauncher.launch(
                            BackupFileName.suggest(
                                scope = BackupScope.Album(target.album.id),
                                label = target.album.name,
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
            title = "新建专辑",
            initialValue = "",
            maxLength = 60,
            confirmLabel = "保存",
            helper = "专辑用于把同主题作品放在一起",
            onConfirm = { name ->
                viewModel.create(name)
                createOpen = false
            },
            onDismiss = { createOpen = false },
        )
    }

    renameTarget?.let { target ->
        NameInputDialog(
            title = "重命名专辑",
            initialValue = target.album.name,
            maxLength = 60,
            confirmLabel = "保存",
            helper = "专辑用于把同主题作品放在一起",
            onConfirm = { name ->
                viewModel.rename(target.album.id, name)
                renameTarget = null
            },
            onDismiss = { renameTarget = null },
        )
    }

    deleteTarget?.let { target ->
        ConfirmDialog(
            title = "删除这个专辑？",
            message = "专辑中的记录会保留，并移至“未加入专辑”。",
            confirmLabel = "确认删除",
            destructive = true,
            onConfirm = {
                viewModel.delete(target.album.id)
                deleteTarget = null
            },
            onDismiss = { deleteTarget = null },
        )
    }
}
