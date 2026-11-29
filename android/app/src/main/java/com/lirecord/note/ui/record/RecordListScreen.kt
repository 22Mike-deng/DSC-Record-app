package com.lirecord.note.ui.record

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.lirecord.note.domain.model.RecordType
import com.lirecord.note.ui.components.EmptyState
import com.lirecord.note.ui.components.FilterChip
import com.lirecord.note.ui.components.LiIconButton
import com.lirecord.note.ui.components.LiTopBar
import com.lirecord.note.ui.components.PickerItem
import com.lirecord.note.ui.components.PickerSheet
import com.lirecord.note.ui.components.RecordGridCard
import com.lirecord.note.ui.components.SearchEntry
import com.lirecord.note.ui.components.TypeSwitchRow
import com.lirecord.note.ui.components.VideoRow
import com.lirecord.note.ui.theme.LocalLiColors

private enum class FilterPicker { CATEGORY, ALBUM }

/**
 * 图片与视频合并后的作品页：顶部切换类型，图片用双列网格、视频用列表。
 */
@Composable
fun RecordListScreen(
    onOpenEditor: (RecordType) -> Unit,
    onOpenRecord: (Long) -> Unit,
    onOpenSearch: () -> Unit,
    viewModel: RecordListViewModel = viewModel(factory = RecordListViewModel.Factory),
) {
    val colors = LocalLiColors.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var picker by remember { mutableStateOf<FilterPicker?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            LiTopBar(
                title = "图片/视频",
                subtitle = "共 ${state.records.size} 条${state.type.displayName}记录",
                actions = {
                    LiIconButton(
                        onClick = { onOpenEditor(state.type) },
                        contentDescription = "新增记录",
                        filled = true,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = null,
                            tint = colors.onPrimary,
                        )
                    }
                },
            )

            Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                TypeSwitchRow(
                    selected = state.type,
                    onSelect = viewModel::selectType,
                    selectedLabelSuffix = "记录",
                )
                Spacer(Modifier.height(12.dp))
                SearchEntry(
                    placeholder = "搜索${state.type.displayName}记录",
                    onClick = onOpenSearch,
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        text = state.selectedCategoryName ?: "全部分类",
                        selected = state.categoryFilter != null,
                        onClick = { picker = FilterPicker.CATEGORY },
                    )
                    FilterChip(
                        text = state.selectedAlbumName ?: "全部专辑",
                        selected = state.albumFilter != null,
                        onClick = { picker = FilterPicker.ALBUM },
                    )
                    if (state.hasFilter) {
                        FilterChip(
                            text = "清除",
                            selected = false,
                            onClick = viewModel::clearFilters,
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
            }

            if (state.records.isEmpty() && state.loaded) {
                Box(modifier = Modifier.fillMaxSize()) {
                    if (state.hasFilter) {
                        EmptyState(
                            type = state.type,
                            onAdd = viewModel::clearFilters,
                            title = "没有符合条件的记录",
                            description = "换个分类或专辑，或者清除筛选条件。",
                            actionLabel = "清除筛选",
                        )
                    } else {
                        EmptyState(
                            type = state.type,
                            onAdd = { onOpenEditor(state.type) },
                        )
                    }
                }
            } else if (state.type == RecordType.IMAGE) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 100.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(state.records, key = { it.record.id }) { details ->
                        RecordGridCard(
                            details = details,
                            onClick = { onOpenRecord(details.record.id) },
                        )
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 100.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(state.records, key = { it.record.id }) { details ->
                        VideoRow(
                            details = details,
                            onClick = { onOpenRecord(details.record.id) },
                        )
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 20.dp, bottom = 20.dp),
        ) {
            FloatingAddButton(onClick = { onOpenEditor(state.type) })
        }
    }

    when (picker) {
        FilterPicker.CATEGORY -> PickerSheet(
            title = "筛选分类",
            items = buildList {
                add(PickerItem(id = null, label = "全部分类", selected = state.categoryFilter == null))
                state.categories.forEach { item ->
                    add(
                        PickerItem(
                            id = item.category.id,
                            label = item.category.name,
                            subtitle = "${item.recordCount} 条记录",
                            selected = state.categoryFilter == item.category.id,
                        ),
                    )
                }
            },
            onSelect = { item ->
                viewModel.setCategoryFilter(item.id)
                picker = null
            },
            onDismiss = { picker = null },
            emptyHint = "还没有分类，先在“分类”页创建一个。",
        )

        FilterPicker.ALBUM -> PickerSheet(
            title = "筛选专辑",
            items = buildList {
                add(PickerItem(id = null, label = "全部专辑", selected = state.albumFilter == null))
                state.albums.forEach { item ->
                    add(
                        PickerItem(
                            id = item.album.id,
                            label = item.album.name,
                            subtitle = "${item.recordCount} 条记录",
                            selected = state.albumFilter == item.album.id,
                        ),
                    )
                }
            },
            onSelect = { item ->
                viewModel.setAlbumFilter(item.id)
                picker = null
            },
            onDismiss = { picker = null },
            emptyHint = "还没有专辑，先在“专辑”页创建一个。",
        )

        null -> Unit
    }
}

@Composable
private fun FloatingAddButton(onClick: () -> Unit) {
    val colors = LocalLiColors.current
    Box(
        modifier = Modifier
            .size(58.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(colors.primary)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Filled.Add,
            contentDescription = "新增记录",
            tint = colors.onPrimary,
            modifier = Modifier.size(26.dp),
        )
    }
}
