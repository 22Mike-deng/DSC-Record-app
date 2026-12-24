package com.lirecord.note.ui.collection

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Folder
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.lirecord.note.ui.components.EmptyState
import com.lirecord.note.ui.components.LiTopBar
import com.lirecord.note.ui.components.RecordRow
import com.lirecord.note.domain.model.AppearanceStyle
import com.lirecord.note.domain.model.RecordType
import com.lirecord.note.ui.theme.LocalLiColors
import com.lirecord.note.ui.theme.LocalLiStyle

@Composable
fun CollectionScreen(
    kind: CollectionKind,
    collectionId: Long,
    onBack: () -> Unit,
    onOpenRecord: (Long) -> Unit,
    onAddRecord: (RecordType) -> Unit,
    viewModel: CollectionViewModel = viewModel(
        factory = CollectionViewModel.factory(kind, collectionId),
    ),
) {
    val colors = LocalLiColors.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
    ) {
        LiTopBar(
            title = state.name.ifBlank { if (kind.isCategory) "分类" else "专辑" },
            subtitle = "${state.records.size} 条创作记录",
            onBack = onBack,
        )

        if (state.records.isEmpty() && state.loaded) {
            EmptyState(
                type = RecordType.IMAGE,
                onAdd = { onAddRecord(RecordType.IMAGE) },
                title = "这里还没有记录",
                description = "新增一条作品，把它放进这个${if (kind.isCategory) "分类" else "专辑"}。",
                actionLabel = "新增记录",
                modifier = Modifier.padding(horizontal = 20.dp),
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item {
                    CollectionHero(
                        name = state.name,
                        isCategory = kind.isCategory,
                        imageCount = state.imageCount,
                        videoCount = state.videoCount,
                    )
                }
                items(state.records, key = { it.record.id }) { details ->
                    RecordRow(
                        details = details,
                        onClick = { onOpenRecord(details.record.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun CollectionHero(
    name: String,
    isCategory: Boolean,
    imageCount: Int,
    videoCount: Int,
) {
    val colors = LocalLiColors.current
    val style = LocalLiStyle.current
    // 默认样式沿用 1.3.1 的紫色渐变（深色更暗）；节日样式换用该样式的 hero 渐变（冬至暖金 / 圣诞红绿）
    val gradient = if (style.style == AppearanceStyle.DEFAULT) {
        if (colors.isDark) {
            listOf(Color(0xFF3A3163), Color(0xFF241F3D))
        } else {
            listOf(Color(0xFF7B6BFF), Color(0xFF5B4DE0))
        }
    } else {
        style.heroGradient
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Brush.linearGradient(gradient)),
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            drawCircle(
                color = Color.White.copy(alpha = 0.10f),
                radius = size.minDimension * 0.7f,
                center = Offset(size.width * 0.92f, size.height * 0.1f),
            )
        }
        Row(
            modifier = Modifier.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(15.dp))
                    .background(Color.White.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (isCategory) Icons.Filled.Folder else Icons.Filled.Album,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(26.dp),
                )
            }
            Spacer(Modifier.width(13.dp))
            Column {
                Text(
                    text = if (isCategory) "分类" else "专辑",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.7f),
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = name,
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = "$imageCount 张图片 · $videoCount 段视频",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.78f),
                )
            }
        }
    }
}
