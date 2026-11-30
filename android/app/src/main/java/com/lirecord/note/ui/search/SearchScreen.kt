package com.lirecord.note.ui.search

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.lirecord.note.data.local.datastore.HistoryEntry
import com.lirecord.note.domain.model.RecordType
import com.lirecord.note.ui.components.EmptyState
import com.lirecord.note.ui.components.LiTopBar
import com.lirecord.note.ui.components.RecordRow
import com.lirecord.note.ui.components.SearchField
import com.lirecord.note.ui.components.SectionHeading
import com.lirecord.note.ui.theme.LocalLiColors

/** 搜索框为空且没有历史时给的示例词。 */
private val SAMPLE_KEYWORDS = listOf("角色", "霓虹", "cinematic", "greenhouse")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
    onBack: () -> Unit,
    onOpenRecord: (Long) -> Unit,
    viewModel: SearchViewModel = viewModel(factory = SearchViewModel.Factory),
) {
    val colors = LocalLiColors.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
    ) {
        LiTopBar(title = "搜索记录", onBack = onBack)

        Column(modifier = Modifier.padding(horizontal = 20.dp)) {
            SearchField(
                value = state.query,
                onValueChange = viewModel::onQueryChange,
                placeholder = "搜索标题、链接或提示词",
                autoFocus = true,
                onClear = viewModel::clear,
                onSearch = viewModel::submit,
            )
            Spacer(Modifier.height(14.dp))
        }

        // 输入过程中把匹配到的历史词放在结果上方，点一下即按该词重新搜索。
        // 放在结果分支之外，这样「一条结果都没有」时也能用历史词纠正输入。
        if (state.hasKeyword && state.suggestions.isNotEmpty()) {
            Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                Text(
                    text = "历史搜索",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textFaint,
                )
                Spacer(Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    state.suggestions.forEach { entry ->
                        HistoryChip(
                            entry = entry,
                            onClick = viewModel::applySuggestion,
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
        }

        when {
            // 搜索框为空：展示最近搜索（没有历史时退回示例词）。
            !state.hasKeyword -> Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                if (state.hasHistory) {
                    SectionHeading(
                        title = "最近搜索",
                        actionLabel = "清空",
                        onAction = viewModel::clearHistory,
                    )
                    Spacer(Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        state.recentSearches.forEach { entry ->
                            HistoryChip(
                                entry = entry,
                                onClick = viewModel::applySuggestion,
                            )
                        }
                    }
                } else {
                    Text(
                        text = "试试搜索",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary,
                    )
                    Spacer(Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SAMPLE_KEYWORDS.forEach { word ->
                            SuggestionChip(
                                text = word,
                                onClick = { viewModel.applySuggestion(word) },
                            )
                        }
                    }
                }
                Spacer(Modifier.height(26.dp))
                InspirationCard()
            }

            state.results.isEmpty() -> Box(modifier = Modifier.fillMaxSize()) {
                EmptyState(
                    type = RecordType.IMAGE,
                    onAdd = viewModel::clear,
                    title = "没有找到相关记录",
                    description = "换一个关键词，或检查筛选条件。",
                    actionLabel = "清除搜索",
                )
            }

            else -> {
                Text(
                    text = "找到 ${state.results.size} 条相关记录",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                )
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(state.results, key = { it.record.id }) { details ->
                        RecordRow(
                            details = details,
                            onClick = { onOpenRecord(details.record.id) },
                        )
                    }
                }
            }
        }
    }
}

/** 历史词药丸：可点选即搜索，命中次数大于 1 时标在右侧。 */
@Composable
private fun HistoryChip(
    entry: HistoryEntry,
    onClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalLiColors.current
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(colors.surface)
            .border(1.dp, colors.line, RoundedCornerShape(10.dp))
            .clickable { onClick(entry.keyword) }
            .padding(horizontal = 11.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Filled.History,
            contentDescription = null,
            tint = colors.textFaint,
            modifier = Modifier.size(13.dp),
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = entry.keyword,
            style = MaterialTheme.typography.labelMedium,
            color = colors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 180.dp),
        )
        if (entry.hitCount > 1) {
            Spacer(Modifier.width(6.dp))
            Text(
                text = entry.hitCount.toString(),
                style = MaterialTheme.typography.labelSmall,
                color = colors.textFaint,
            )
        }
    }
}

/** 示例词药丸：只做引导，点选后同样会写入历史。 */
@Composable
private fun SuggestionChip(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalLiColors.current
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(colors.surface)
            .border(1.dp, colors.line, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Filled.Search,
            contentDescription = null,
            tint = colors.textFaint,
            modifier = Modifier.size(13.dp),
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = colors.textSecondary,
        )
    }
}

@Composable
private fun InspirationCard(modifier: Modifier = Modifier) {
    val colors = LocalLiColors.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(colors.surface)
            .border(1.dp, colors.line, RoundedCornerShape(18.dp))
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = Icons.Filled.Lightbulb,
            contentDescription = null,
            tint = colors.primary,
            modifier = Modifier.size(24.dp),
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = "灵感不该被忘记",
            style = MaterialTheme.typography.titleMedium,
            color = colors.textPrimary,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "输入提示词中的片段，也能找回当时的创作。",
            style = MaterialTheme.typography.bodySmall,
            color = colors.textSecondary,
            textAlign = TextAlign.Center,
        )
    }
}
