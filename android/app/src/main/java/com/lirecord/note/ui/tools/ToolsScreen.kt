package com.lirecord.note.ui.tools

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Compress
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.BrandingWatermark
import androidx.compose.material.icons.filled.Build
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lirecord.note.domain.model.AppearanceStyle
import com.lirecord.note.domain.model.ToolIcon
import com.lirecord.note.domain.model.ToolId
import com.lirecord.note.ui.components.LiTopBar
import com.lirecord.note.ui.components.PrimaryButton
import com.lirecord.note.ui.theme.LocalLiColors
import com.lirecord.note.ui.theme.LocalLiStyle
import com.lirecord.note.ui.theme.liCardBorder
import com.lirecord.note.ui.theme.liCardShape

/**
 * 工具页：1:1 卡片导航。长按卡片可换图标。
 */
@Composable
fun ToolsScreen(
    onOpenTool: (ToolId) -> Unit,
    viewModel: ToolsViewModel = androidx.lifecycle.viewmodel.compose.viewModel(
        factory = ToolsViewModel.Factory,
    ),
) {
    val colors = LocalLiColors.current
    val icons by viewModel.icons.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<ToolId?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 20.dp),
    ) {
        LiTopBar(
            title = "工具",
            subtitle = "长按卡片可以换图标",
        )
        Spacer(Modifier.height(4.dp))

        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            // 给右下角悬浮球留位，最后一行卡片不会被压住
            contentPadding = PaddingValues(bottom = 96.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            items(ToolId.entries, key = { it.name }) { tool ->
                ToolCard(
                    tool = tool,
                    icon = icons[tool] ?: tool.defaultIcon,
                    onClick = { onOpenTool(tool) },
                    onLongClick = { editing = tool },
                )
            }
        }
    }

    editing?.let { tool ->
        IconPickerDialog(
            tool = tool,
            current = icons[tool] ?: tool.defaultIcon,
            onPick = { icon ->
                viewModel.setIcon(tool, icon)
                editing = null
            },
            onReset = {
                viewModel.setIcon(tool, tool.defaultIcon)
                editing = null
            },
            onDismiss = { editing = null },
        )
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun ToolCard(
    tool: ToolId,
    icon: ToolIcon,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val colors = LocalLiColors.current
    // 默认样式保持 1.3.1 的 20dp 圆角；节日样式跟随样式圆角（冬至 18dp / 圣诞 14dp）
    val shape = liCardShape().let { base ->
        if (LocalLiStyle.current.style == AppearanceStyle.DEFAULT) RoundedCornerShape(20.dp) else base
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .clip(shape)
            .background(colors.surface)
            .liCardBorder(shape)
            .clickable(onClick = onClick)
            .padding(16.dp),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.primarySoft),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon.vector(),
                    contentDescription = null,
                    tint = colors.primary,
                    modifier = Modifier.size(24.dp),
                )
            }
            Spacer(Modifier.weight(1f))
            Text(
                text = tool.title,
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = tool.description,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textFaint,
            )
        }
        // 长按热区：整卡已可点击，这里用组合点击的替代方案——长按通过 additional 手势不方便，
        // 因此提供一个角落的「换图标」小入口，兼顾可发现性。
        Text(
            text = "换图标",
            style = MaterialTheme.typography.labelSmall,
            color = colors.textFaint,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onLongClick)
                .padding(horizontal = 6.dp, vertical = 3.dp),
        )
    }
}

@Composable
private fun IconPickerDialog(
    tool: ToolId,
    current: ToolIcon,
    onPick: (ToolIcon) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalLiColors.current
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .clip(RoundedCornerShape(20.dp))
                .background(colors.surface)
                .padding(18.dp),
        ) {
            Text("给「${tool.title}」换个图标", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
            Spacer(Modifier.height(14.dp))
            ToolIcon.entries.chunked(4).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { icon ->
                        Column(
                            modifier = Modifier
                                .width(60.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (icon == current) colors.primarySoft else colors.soft)
                                .clickable { onPick(icon) }
                                .padding(vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Icon(
                                imageVector = icon.vector(),
                                contentDescription = null,
                                tint = if (icon == current) colors.primary else colors.textSecondary,
                                modifier = Modifier.size(22.dp),
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = icon.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textFaint,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
            PrimaryButton(
                text = "恢复默认图标",
                onClick = onReset,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

internal fun ToolIcon.vector(): ImageVector = when (this) {
    ToolIcon.GRID -> Icons.Filled.GridView
    ToolIcon.COMPRESS -> Icons.Filled.Compress
    ToolIcon.IMAGE -> Icons.Filled.Image
    ToolIcon.CROP -> Icons.Filled.Crop
    ToolIcon.PALETTE -> Icons.Filled.Palette
    ToolIcon.BOLT -> Icons.Filled.Bolt
    ToolIcon.STAR -> Icons.Filled.Star
    ToolIcon.WATERMARK -> Icons.Filled.BrandingWatermark
    ToolIcon.LINK -> Icons.Filled.Explore
    ToolIcon.TOOL -> Icons.Filled.Build
}

/** 供工具内部复用的小标题。 */
@Composable
internal fun ToolSection(title: String, content: @Composable () -> Unit) {
    val colors = LocalLiColors.current
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = colors.textSecondary,
        )
        Spacer(Modifier.height(8.dp))
        content()
    }
}

@Composable
internal fun IconOrAutoFix(): ImageVector = Icons.Filled.AutoFixHigh
