package com.lirecord.note.ui.record

import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.lirecord.note.ui.components.LiTextField
import com.lirecord.note.ui.components.PrimaryButton
import com.lirecord.note.ui.components.SecondaryButton
import com.lirecord.note.ui.theme.LocalLiColors

/**
 * 标题优化弹窗：展示模型给出的标题，用户决定采用还是继续生成。
 *
 * 「继续」时可以补一句要求，让下一次生成更贴合想要的方向。
 */
@Composable
fun TitleSuggestionDialog(
    state: TitleSuggestionState,
    onApply: (String) -> Unit,
    onRetry: (String) -> Unit,
    onDismiss: () -> Unit,
    onOpenModelSettings: () -> Unit,
) {
    val colors = LocalLiColors.current
    var instruction by remember { mutableStateOf("") }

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
                    .padding(18.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        tint = colors.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "生成的标题",
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.textPrimary,
                        modifier = Modifier.weight(1f),
                    )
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

                when (state) {
                    TitleSuggestionState.Hidden -> Unit

                    TitleSuggestionState.Loading -> Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 110.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = colors.primary,
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "正在阅读提示词…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary,
                        )
                    }

                    is TitleSuggestionState.Failed -> Column {
                        Text(
                            text = state.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.danger,
                        )
                        Spacer(Modifier.height(14.dp))
                        if (state.message.contains("配置")) {
                            PrimaryButton(
                                text = "去配置模型",
                                onClick = onOpenModelSettings,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        } else {
                            PrimaryButton(
                                text = "重新生成",
                                onClick = { onRetry(instruction) },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }

                    is TitleSuggestionState.Ready -> Column {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(colors.primarySoft)
                                .padding(horizontal = 16.dp, vertical = 16.dp),
                        ) {
                            Text(
                                text = state.title,
                                style = MaterialTheme.typography.titleLarge,
                                color = colors.textPrimary,
                            )
                        }

                        Spacer(Modifier.height(14.dp))
                        LiTextField(
                            value = instruction,
                            onValueChange = { instruction = it },
                            placeholder = "可选：补充要求，例如「更文艺一点」「突出光影」",
                            label = "继续之前想补充什么",
                            maxLength = 60,
                        )

                        Spacer(Modifier.height(14.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            SecondaryButton(
                                text = "继续生成",
                                onClick = { onRetry(instruction) },
                                modifier = Modifier.weight(1f),
                            )
                            PrimaryButton(
                                text = "采用",
                                onClick = { onApply(state.title) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }
    }
}
