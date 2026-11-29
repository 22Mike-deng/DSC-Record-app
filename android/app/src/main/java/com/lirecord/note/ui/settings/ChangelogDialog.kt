package com.lirecord.note.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.lirecord.note.domain.model.AppRelease
import com.lirecord.note.ui.theme.LocalLiColors

/**
 * 更新记录弹窗：按版本倒序展示，当前版本高亮置顶。
 */
@Composable
fun ChangelogDialog(
    entries: List<AppRelease>,
    currentVersion: String,
    onDismiss: () -> Unit,
) {
    val colors = LocalLiColors.current

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0x9910121C))
                .clickable(onClick = onDismiss),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .padding(horizontal = 20.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(colors.surface)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    )
                    .padding(18.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "更新记录",
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.textPrimary,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "当前版本 $currentVersion",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textFaint,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onDismiss),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "关闭",
                            tint = colors.textSecondary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 460.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    itemsIndexed(entries, key = { _, item -> item.version }) { index, release ->
                        ReleaseCard(
                            release = release,
                            isCurrent = release.version == currentVersion,
                            emphasize = index == 0,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReleaseCard(
    release: AppRelease,
    isCurrent: Boolean,
    emphasize: Boolean,
) {
    val colors = LocalLiColors.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (isCurrent) colors.primarySoft else colors.soft)
            .then(
                if (isCurrent) {
                    Modifier.border(1.dp, colors.primary.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                } else {
                    Modifier
                },
            )
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "v${release.version}",
                style = MaterialTheme.typography.titleMedium,
                color = if (isCurrent) colors.primary else colors.textPrimary,
                fontWeight = if (isCurrent || emphasize) FontWeight.Bold else FontWeight.Medium,
            )
            Spacer(Modifier.width(8.dp))
            if (isCurrent) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(colors.primary)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = "当前版本",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onPrimary,
                    )
                }
            }
            Spacer(Modifier.weight(1f))
            Text(
                text = release.date,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textFaint,
            )
        }

        Spacer(Modifier.height(6.dp))

        release.highlights.forEach { line ->
            Row {
                Text(
                    text = "·",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (isCurrent) colors.primary else colors.textFaint,
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = line,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (isCurrent) colors.textPrimary else colors.textSecondary,
                )
            }
            Spacer(Modifier.height(2.dp))
        }
    }
}
