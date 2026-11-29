package com.lirecord.note.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.lirecord.note.domain.model.RecordType
import com.lirecord.note.ui.components.BrandMark
import com.lirecord.note.ui.components.EmptyState
import com.lirecord.note.ui.components.LiIconButton
import com.lirecord.note.ui.components.RecordGridCard
import com.lirecord.note.ui.components.SearchEntry
import com.lirecord.note.ui.components.SectionHeading
import com.lirecord.note.ui.theme.LocalLiColors

@Composable
fun HomeScreen(
    onOpenSettings: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenRecords: (RecordType?) -> Unit,
    onOpenEditor: (RecordType) -> Unit,
    onOpenRecord: (Long) -> Unit,
    viewModel: HomeViewModel = viewModel(factory = HomeViewModel.Factory),
) {
    val colors = LocalLiColors.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState()),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 12.dp, top = 14.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BrandMark()
            Spacer(Modifier.width(11.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "LiRecord Note",
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.textPrimary,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "让每一次灵感，都有迹可循",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                )
            }
            LiIconButton(onClick = onOpenSettings, contentDescription = "设置") {
                Icon(
                    imageVector = Icons.Filled.Settings,
                    contentDescription = null,
                    tint = colors.textSecondary,
                )
            }
        }

        Column(modifier = Modifier.padding(horizontal = 20.dp)) {
            Spacer(Modifier.height(4.dp))
            SearchEntry(
                placeholder = "搜索标题、链接或提示词",
                onClick = onOpenSearch,
            )
            Spacer(Modifier.height(16.dp))
            LibraryCard(
                total = state.counts.total,
                images = state.counts.images,
                videos = state.counts.videos,
                onRecordImage = { onOpenEditor(RecordType.IMAGE) },
                onRecordVideo = { onOpenEditor(RecordType.VIDEO) },
            )
            Spacer(Modifier.height(22.dp))
            SectionHeading(
                title = "最近记录",
                actionLabel = "查看全部",
                // 当前分段是“全部”时沿用作品页上次的类型，避免强行跳回图片
                onAction = { onOpenRecords(state.activeType) },
            )
            Spacer(Modifier.height(12.dp))
            SegmentedTypeRow(
                selected = state.activeType,
                onSelect = viewModel::selectType,
            )
            Spacer(Modifier.height(14.dp))

            if (state.recent.isEmpty() && state.loaded) {
                EmptyState(
                    type = if (state.activeType == RecordType.VIDEO) RecordType.VIDEO else RecordType.IMAGE,
                    onAdd = {
                        onOpenEditor(
                            if (state.activeType == RecordType.VIDEO) RecordType.VIDEO else RecordType.IMAGE,
                        )
                    },
                )
            } else {
                state.recent.chunked(2).forEach { rowItems ->
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        rowItems.forEach { details ->
                            RecordGridCard(
                                details = details,
                                onClick = { onOpenRecord(details.record.id) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (rowItems.size == 1) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                }
            }

            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Filled.Lock,
                    contentDescription = null,
                    tint = colors.success,
                    modifier = Modifier.size(13.dp),
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = "数据仅保存在此设备，不会上传",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textFaint,
                )
            }
            Spacer(Modifier.height(26.dp))
        }
    }
}

@Composable
private fun LibraryCard(
    total: Int,
    images: Int,
    videos: Int,
    onRecordImage: () -> Unit,
    onRecordVideo: () -> Unit,
) {
    val colors = LocalLiColors.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFF7B6BFF), Color(0xFF5B4DE0)),
                ),
            ),
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            drawCircle(
                color = Color.White.copy(alpha = 0.10f),
                radius = size.minDimension * 0.55f,
                center = Offset(size.width * 0.95f, size.height * 0.05f),
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.07f),
                radius = size.minDimension * 0.38f,
                center = Offset(size.width * 0.12f, size.height * 1.05f),
            )
        }

        Column(modifier = Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "MY CREATION LIBRARY",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.65f),
                        letterSpacing = 1.4.sp,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "我的创作库",
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White,
                    )
                }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color.White.copy(alpha = 0.18f))
                        .padding(horizontal = 9.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(11.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "本地存储",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                    )
                }
            }

            Spacer(Modifier.height(18.dp))
            Row {
                LibraryStat(value = total.toString(), label = "全部记录", modifier = Modifier.weight(1f))
                LibraryStat(value = images.toString(), label = "图片", modifier = Modifier.weight(1f))
                LibraryStat(value = videos.toString(), label = "视频", modifier = Modifier.weight(1f))
            }

            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QuickAction(
                    label = "记录图片",
                    icon = Icons.Filled.Image,
                    onClick = onRecordImage,
                    modifier = Modifier.weight(1f),
                )
                QuickAction(
                    label = "记录视频",
                    icon = Icons.Filled.Videocam,
                    onClick = onRecordVideo,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun LibraryStat(value: String, label: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineSmall,
            color = Color.White,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = Color.White.copy(alpha = 0.72f),
        )
    }
}

@Composable
private fun QuickAction(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .height(44.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(Color.White.copy(alpha = 0.17f))
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(17.dp),
        )
        Spacer(Modifier.width(7.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = Color.White,
        )
    }
}

@Composable
private fun SegmentedTypeRow(
    selected: RecordType?,
    onSelect: (RecordType?) -> Unit,
) {
    val colors = LocalLiColors.current
    val options = listOf<Pair<String, RecordType?>>(
        "全部" to null,
        "图片" to RecordType.IMAGE,
        "视频" to RecordType.VIDEO,
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.soft)
            .padding(3.dp),
    ) {
        options.forEach { (label, type) ->
            val isSelected = selected == type
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(34.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(if (isSelected) colors.surface else Color.Transparent)
                    .clickable { onSelect(type) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isSelected) colors.textPrimary else colors.textSecondary,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                )
            }
        }
    }
}
