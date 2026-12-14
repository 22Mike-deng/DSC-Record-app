package com.lirecord.note.ui.skills

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.lirecord.note.domain.model.Skill
import com.lirecord.note.domain.model.SkillCatalog
import com.lirecord.note.domain.model.SkillInput
import com.lirecord.note.domain.model.SkillValidator
import com.lirecord.note.ui.components.LiTextField
import com.lirecord.note.ui.components.PrimaryButton
import com.lirecord.note.ui.components.SecondaryButton
import com.lirecord.note.ui.theme.LocalLiColors

/**
 * 新增 / 编辑 Skill 弹窗。
 *
 * 字段级错误就地展示；与已有条目完全重复由数据层判定，通过 [onResult] 回传文案，
 * 弹窗保持打开，用户改完可以直接再存，不用重新输入。
 */
@Composable
fun SkillEditDialog(
    skill: Skill?,
    onDismiss: () -> Unit,
    /** 第二个参数回传写入结果：null 表示已写入（由上层关闭弹窗），非 null 为错误文案。 */
    onSave: (SkillInput, onResult: (String?) -> Unit) -> Unit,
) {
    val colors = LocalLiColors.current
    var name by remember { mutableStateOf(skill?.name.orEmpty()) }
    var category by remember { mutableStateOf(skill?.category.orEmpty()) }
    var prompt by remember { mutableStateOf(skill?.prompt.orEmpty()) }
    var source by remember { mutableStateOf(skill?.sourceUrl.orEmpty()) }
    var error by remember { mutableStateOf<String?>(null) }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .clip(RoundedCornerShape(20.dp))
                .background(colors.surface)
                .padding(18.dp),
        ) {
            Text(
                text = if (skill == null) "新增 Skill" else "编辑 Skill",
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "提示词会原样保存，复制后粘贴给豆包即可安装",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textFaint,
            )
            Spacer(Modifier.height(14.dp))

            // 字段区整体限高并滚动：矮屏机型 + 键盘弹起时，「保存」按钮不会被顶出屏幕
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                LiTextField(
                    value = name,
                    onValueChange = { name = it },
                    placeholder = "例：漫剧老李 Skill",
                    label = "名称",
                    maxLength = SkillCatalog.NAME_MAX,
                )
                Spacer(Modifier.height(12.dp))

                LiTextField(
                    value = category,
                    onValueChange = { category = it },
                    placeholder = "例：视频 / 绘图 / 写作",
                    label = "类别",
                    maxLength = SkillCatalog.CATEGORY_MAX,
                    helper = "自由输入，类别 chip 会按已使用的类别自动生成",
                )
                Spacer(Modifier.height(12.dp))

                // 输入区自己滚动并限高：提示词再长也不会把「保存」按钮顶出屏幕
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 220.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    LiTextField(
                        value = prompt,
                        onValueChange = { prompt = it },
                        placeholder = "粘贴安装提示词…",
                        label = "提示词",
                        singleLine = false,
                        minLines = 6,
                        maxLength = SkillCatalog.PROMPT_MAX,
                    )
                }
                Spacer(Modifier.height(12.dp))

                LiTextField(
                    value = source,
                    onValueChange = { source = it },
                    placeholder = "https://github.com/… 或 git@github.com:…",
                    label = "来源（可选）",
                    maxLength = SkillCatalog.SOURCE_MAX,
                    helper = "支持网页链接或 git 地址，只有 http(s) 才能一键打开",
                )
            }

            if (error != null) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = error.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.danger,
                )
            }

            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SecondaryButton(
                    text = "取消",
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                )
                PrimaryButton(
                    text = "保存",
                    onClick = {
                        val input = SkillInput(
                            name = name,
                            category = category,
                            prompt = prompt,
                            sourceUrl = source.ifBlank { null },
                        )
                        val errors = SkillValidator.validate(input)
                        if (errors.hasError) {
                            error = errors.firstMessage
                        } else {
                            error = null
                            onSave(input) { message ->
                                // null 表示成功：上层会把弹窗关掉，这里不用再做什么
                                if (message != null) error = message
                            }
                        }
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

/** 展开全文：不限高的可滚动等宽文本，方便核对长提示词后再复制。 */
@Composable
fun SkillPromptDialog(
    skill: Skill,
    onDismiss: () -> Unit,
    onCopyPrompt: () -> Unit,
) {
    val colors = LocalLiColors.current
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .clip(RoundedCornerShape(20.dp))
                .background(colors.surface)
                .padding(18.dp),
        ) {
            Text(
                text = skill.name,
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = skill.category,
                style = MaterialTheme.typography.labelSmall,
                color = colors.textSecondary,
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(colors.soft)
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            )
            Spacer(Modifier.height(12.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                SelectionContainer {
                    Text(
                        text = skill.prompt,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = FontFamily.Monospace,
                            fontSize = 13.sp,
                            lineHeight = 20.sp,
                        ),
                        color = colors.textPrimary,
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SecondaryButton(
                    text = "关闭",
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                )
                PrimaryButton(
                    text = "复制提示词",
                    onClick = onCopyPrompt,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}
