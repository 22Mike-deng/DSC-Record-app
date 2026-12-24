package com.lirecord.note.ui.skills

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lirecord.note.domain.model.Skill
import com.lirecord.note.ui.components.ActionSheet
import com.lirecord.note.ui.components.ConfirmDialog
import com.lirecord.note.ui.components.SheetAction
import com.lirecord.note.ui.components.relativeTimeLabel
import com.lirecord.note.ui.theme.LocalLiColors
import com.lirecord.note.ui.theme.liCardBorder
import com.lirecord.note.ui.theme.liCardShape

private val HeaderHeight = 34.dp
private val PromptBlockHeight = 160.dp
private val FooterHeight = 22.dp
private val CardPadding = 12.dp
private val CardGapLarge = 10.dp
private val CardGapSmall = 8.dp

/**
 * 卡片总高度由内部固定件算出：标题行 + 提示词块 + 底部行 + 间距 + 上下内边距。
 *
 * 正反两面共用这一高度，翻转时卡片不会因为来源地址长短而跳动；
 * 提示词块高度固定 160dp，长提示词在块内滚动而不是把卡片撑高。
 */
private val CardHeight = HeaderHeight + CardGapLarge + PromptBlockHeight +
    CardGapSmall + FooterHeight + CardPadding * 2

/**
 * Skills 列表卡片。
 *
 * 只有左上角的翻转按钮会翻面（180° Y 轴动画），避免误触；
 * 复制 / 更多操作始终在正面右上角，翻到背面也能点翻转图标翻回来。
 */
@Composable
fun SkillCard(
    skill: Skill,
    onCopyPrompt: () -> Unit,
    onCopySource: () -> Unit,
    onOpenSource: () -> Unit,
    onExpand: () -> Unit,
    onEdit: () -> Unit,
    onTogglePin: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalLiColors.current
    val density = LocalDensity.current.density
    // 卡片圆角与描边跟内置样式走（默认 16dp + 1dp 线条色，节日样式是暖金/金色描边）
    val cardShape = liCardShape()
    var flipped by rememberSaveable(skill.id) { mutableStateOf(false) }
    var showActions by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    // 320ms：够看清翻面方向，又不至于让连续操作等太久
    val rotation by animateFloatAsState(
        targetValue = if (flipped) 180f else 0f,
        animationSpec = tween(durationMillis = 320),
        label = "skill-flip",
    )
    val showingFront = rotation < 90f

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(CardHeight)
            .graphicsLayer {
                rotationY = rotation
                // 12 * density 是经验值：太近会透视变形，太远看不出翻面
                cameraDistance = 12f * density
            }
            .clip(cardShape)
            .background(colors.surface)
            .liCardBorder(cardShape)
            .padding(CardPadding),
    ) {
        if (showingFront) {
            FrontFace(
                skill = skill,
                onFlip = { flipped = true },
                onCopyPrompt = onCopyPrompt,
                onExpand = onExpand,
                onMore = { showActions = true },
            )
        } else {
            // 背面先整体镜像 180°，文字才不会左右颠倒
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { rotationY = 180f },
            ) {
                BackFace(
                    skill = skill,
                    onFlip = { flipped = false },
                    onCopySource = onCopySource,
                    onOpenSource = onOpenSource,
                    onToggleFavorite = onToggleFavorite,
                )
            }
        }
    }

    if (showActions) {
        ActionSheet(
            title = skill.name,
            onDismiss = { showActions = false },
            actions = buildList {
                add(SheetAction(label = "编辑", icon = Icons.Filled.Edit, onClick = onEdit))
                add(
                    SheetAction(
                        label = "展开全文",
                        icon = Icons.Filled.OpenInFull,
                        onClick = onExpand,
                    ),
                )
                add(
                    SheetAction(
                        label = if (skill.isPinned) "取消置顶" else "置顶",
                        icon = Icons.Filled.PushPin,
                        onClick = onTogglePin,
                    ),
                )
                add(
                    SheetAction(
                        label = if (skill.favorite) "取消收藏" else "收藏",
                        icon = if (skill.favorite) Icons.Filled.Star else Icons.Filled.StarBorder,
                        onClick = onToggleFavorite,
                    ),
                )
                // 来源为空时直接隐藏，避免出现点了没反应的菜单项
                if (skill.hasSource) {
                    add(
                        SheetAction(
                            label = "复制来源",
                            icon = Icons.Filled.ContentCopy,
                            onClick = onCopySource,
                        ),
                    )
                }
                add(
                    SheetAction(
                        label = "删除",
                        icon = Icons.Filled.DeleteOutline,
                        destructive = true,
                        onClick = { confirmDelete = true },
                    ),
                )
            },
        )
    }

    if (confirmDelete) {
        ConfirmDialog(
            title = "删除这个 Skill？",
            message = "「${skill.name}」的提示词与来源会被一并删除，删除后不可恢复。",
            confirmLabel = "删除",
            destructive = true,
            onConfirm = {
                confirmDelete = false
                onDelete()
            },
            onDismiss = { confirmDelete = false },
        )
    }
}

@Composable
private fun FrontFace(
    skill: Skill,
    onFlip: () -> Unit,
    onCopyPrompt: () -> Unit,
    onExpand: () -> Unit,
    onMore: () -> Unit,
) {
    val colors = LocalLiColors.current
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(HeaderHeight),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CardIconButton(
                icon = Icons.Filled.SwapHoriz,
                contentDescription = "查看来源",
                tint = colors.textSecondary,
                onClick = onFlip,
            )
            Spacer(Modifier.width(6.dp))
            if (skill.isPinned) {
                Icon(
                    imageVector = Icons.Filled.PushPin,
                    contentDescription = "已置顶",
                    tint = colors.primary,
                    modifier = Modifier.size(12.dp),
                )
                Spacer(Modifier.width(3.dp))
            }
            if (skill.favorite) {
                Icon(
                    imageVector = Icons.Filled.Star,
                    contentDescription = "已收藏",
                    tint = colors.primary,
                    modifier = Modifier.size(12.dp),
                )
                Spacer(Modifier.width(3.dp))
            }
            Text(
                text = skill.name,
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(6.dp))
            CategoryPill(skill.category)
            Spacer(Modifier.width(2.dp))
            CardIconButton(
                icon = Icons.Filled.ContentCopy,
                contentDescription = "复制提示词",
                tint = colors.primary,
                onClick = onCopyPrompt,
            )
            CardIconButton(
                icon = Icons.Filled.MoreVert,
                contentDescription = "更多操作",
                tint = colors.textSecondary,
                onClick = onMore,
            )
        }

        Spacer(Modifier.height(CardGapLarge))
        PromptBlock(prompt = skill.prompt)
        Spacer(Modifier.height(CardGapSmall))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(FooterHeight),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "更新于 ${skill.updatedAt.relativeTimeLabel()}",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textFaint,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = "展开",
                style = MaterialTheme.typography.labelSmall,
                color = colors.primary,
                fontWeight = FontWeight.Medium,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onExpand)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            )
        }
    }
}

/** 提示词代码块：固定 160dp 高、等宽字体、自动换行，内部可滚动且支持长按选择。 */
@Composable
private fun PromptBlock(prompt: String) {
    val colors = LocalLiColors.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(PromptBlockHeight)
            .clip(RoundedCornerShape(12.dp))
            .background(colors.soft)
            .padding(horizontal = 11.dp, vertical = 10.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
        ) {
            SelectionContainer {
                Text(
                    text = prompt,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                    ),
                    color = colors.textPrimary,
                )
            }
        }
    }
}

@Composable
private fun BackFace(
    skill: Skill,
    onFlip: () -> Unit,
    onCopySource: () -> Unit,
    onOpenSource: () -> Unit,
    onToggleFavorite: () -> Unit,
) {
    val colors = LocalLiColors.current
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(HeaderHeight),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "来源",
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            CardIconButton(
                icon = Icons.Filled.SwapHoriz,
                contentDescription = "返回正面",
                tint = colors.textSecondary,
                onClick = onFlip,
            )
        }

        if (skill.hasSource) {
            // 来源可能很长（git 地址、带参数的链接），自己滚动，不挤压底部按钮
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
            ) {
                SelectionContainer {
                    Text(
                        text = skill.sourceUrl.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                    )
                }
            }
        } else {
            Text(
                text = "未填写来源",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textFaint,
                modifier = Modifier.weight(1f),
            )
        }

        Text(
            text = "添加于 ${skill.createdAt.relativeTimeLabel()} · " +
                "更新于 ${skill.updatedAt.relativeTimeLabel()}",
            style = MaterialTheme.typography.bodySmall,
            color = colors.textFaint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            // git@ / ssh:// 这类来源系统浏览器打不开，只提供复制
            if (skill.webSourceUrl != null) {
                BackAction(label = "打开来源", enabled = true, onClick = onOpenSource)
            }
            BackAction(label = "复制来源", enabled = skill.hasSource, onClick = onCopySource)
            BackAction(
                label = if (skill.favorite) "取消收藏" else "收藏",
                enabled = true,
                onClick = onToggleFavorite,
            )
        }
    }
}

@Composable
private fun CategoryPill(category: String) {
    val colors = LocalLiColors.current
    Text(
        text = category,
        style = MaterialTheme.typography.labelSmall,
        color = colors.textSecondary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            // 类别最长 12 字，窄屏上会给名称留不出空间，所以 chip 自己也限宽
            .widthIn(max = 72.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(colors.soft)
            .padding(horizontal = 7.dp, vertical = 3.dp),
    )
}

/** 卡片内的小图标按钮，尺寸比 [com.lirecord.note.ui.components.LiIconButton] 更紧凑。 */
@Composable
private fun CardIconButton(
    icon: ImageVector,
    contentDescription: String,
    tint: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(17.dp),
        )
    }
}

@Composable
private fun BackAction(label: String, enabled: Boolean, onClick: () -> Unit) {
    val colors = LocalLiColors.current
    Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = if (enabled) colors.primary else colors.textFaint,
        maxLines = 1,
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(colors.soft)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 6.dp),
    )
}
