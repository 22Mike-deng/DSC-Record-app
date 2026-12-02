package com.lirecord.note.ui.wordcloud

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.lirecord.note.data.keyword.AnalyzedGroup
import com.lirecord.note.data.keyword.KeywordImportParser
import com.lirecord.note.domain.model.Keyword
import com.lirecord.note.domain.model.KeywordKind
import com.lirecord.note.ui.components.AddRow
import com.lirecord.note.ui.components.ConfirmDialog
import com.lirecord.note.ui.components.LiIconButton
import com.lirecord.note.ui.components.LiTextField
import com.lirecord.note.ui.components.LiTopBar
import com.lirecord.note.ui.components.NameInputDialog
import com.lirecord.note.ui.components.PlaceholderState
import com.lirecord.note.ui.components.PrimaryButton
import com.lirecord.note.ui.components.SegmentedTabRow
import com.lirecord.note.ui.theme.LocalLiColors
import kotlinx.coroutines.launch
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext

/**
 * 词云库：按「图片 / 视频 / 组合」三类、各子类归档关键词，点击即复制。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun WordCloudScreen(
    viewModel: WordCloudViewModel = viewModel(factory = WordCloudViewModel.Factory),
) {
    val colors = LocalLiColors.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val messenger = com.lirecord.note.ui.components.LocalMessenger.current
    val scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main)

    var showAdd by remember { mutableStateOf(false) }
    var showBulk by remember { mutableStateOf(false) }
    var showAi by remember { mutableStateOf(false) }
    var showClear by remember { mutableStateOf(false) }
    var showAddCategory by remember { mutableStateOf(false) }
    var removeCategoryCode by remember { mutableStateOf<String?>(null) }
    var menuOpen by remember { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri -> if (uri != null) viewModel.exportTo(uri) }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri -> if (uri != null) viewModel.importFrom(uri) }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { messenger.show(it) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
    ) {
        LiTopBar(
            title = "词云库",
            subtitle = "${state.kind.label} · ${state.categoryLabel} · ${state.keywords.size} 个关键词",
            actions = {
                LiIconButton(onClick = { showAi = true }, contentDescription = "AI 分析") {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = colors.primary)
                }
                Box {
                    LiIconButton(onClick = { menuOpen = true }, contentDescription = "更多") {
                        Icon(Icons.Filled.MoreVert, contentDescription = null, tint = colors.textSecondary)
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text("批量导入") },
                            leadingIcon = { Icon(Icons.Filled.FileUpload, null) },
                            onClick = { menuOpen = false; showBulk = true },
                        )
                        DropdownMenuItem(
                            text = { Text("导入备份") },
                            leadingIcon = { Icon(Icons.Filled.FileDownload, null) },
                            onClick = { menuOpen = false; importLauncher.launch(arrayOf("application/json")) },
                        )
                        DropdownMenuItem(
                            text = { Text("导出备份") },
                            leadingIcon = { Icon(Icons.Filled.FileUpload, null) },
                            onClick = {
                                menuOpen = false
                                exportLauncher.launch("DSC-Record-词云库.lirecord.json")
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("清空本子类", color = colors.danger) },
                            leadingIcon = { Icon(Icons.Filled.Delete, null, tint = colors.danger) },
                            onClick = { menuOpen = false; showClear = true },
                        )
                    }
                }
            },
        )

        Spacer(Modifier.height(10.dp))
        SegmentedTabRow(
            labels = KeywordKind.entries.map { it.label },
            selectedIndex = KeywordKind.entries.indexOf(state.kind),
            onSelect = { viewModel.selectKind(KeywordKind.entries[it]) },
        )

        Spacer(Modifier.height(12.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(state.categories, key = { it.code }) { category ->
                val selected = category.code == state.categoryCode
                Text(
                    text = category.label,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (selected) colors.onPrimary else colors.textSecondary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(if (selected) colors.primary else colors.soft)
                        .combinedClickable(
                            onClick = { viewModel.selectCategory(category.code) },
                            onLongClick = {
                                if (state.isCustom(category.code)) removeCategoryCode = category.code
                            },
                        )
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                )
            }
            item {
                Text(
                    text = "+ 子类",
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(colors.primarySoft)
                        .clickable { showAddCategory = true }
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
        ) {
            if (state.keywords.isEmpty() && state.loaded) {
                PlaceholderState(
                    icon = Icons.Filled.Cloud,
                    title = "「${state.categoryLabel}」还没有关键词",
                    description = "点下面的「添加关键词」逐个录入，或用批量导入一次贴一批",
                )
            } else {
                KeywordFlow(
                    keywords = state.keywords,
                    onCopy = { keyword ->
                        clipboard.setText(AnnotatedString(keyword.text))
                        viewModel.copyHint(keyword.text)
                    },
                    onDelete = { viewModel.deleteKeyword(it.id) },
                )
            }

            Spacer(Modifier.height(14.dp))
            AddRow(text = "添加关键词", onClick = { showAdd = true })
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ActionTile(
                    label = "批量导入",
                    icon = Icons.Filled.FileUpload,
                    modifier = Modifier.weight(1f),
                    onClick = { showBulk = true },
                )
                ActionTile(
                    label = "AI 分析",
                    icon = Icons.Filled.AutoAwesome,
                    modifier = Modifier.weight(1f),
                    onClick = { showAi = true },
                )
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (showAdd) {
        NameInputDialog(
            title = "添加到「${state.categoryLabel}」",
            initialValue = "",
            maxLength = 40,
            confirmLabel = "添加",
            helper = "点击关键词即可复制，长按可删除",
            onConfirm = { text ->
                showAdd = false
                viewModel.addKeyword(text)
            },
            onDismiss = { showAdd = false },
        )
    }

    if (showBulk) {
        BulkImportDialog(
            targetLabel = "${state.kind.label} · ${state.categoryLabel}",
            onConfirm = { text ->
                showBulk = false
                viewModel.importBulk(text)
            },
            onDismiss = { showBulk = false },
        )
    }

    if (showAi) {
        AiAnalysisDialog(
            state = state.analysis,
            aiKinds = state.aiKinds,
            onToggleKind = viewModel::toggleAiKind,
            onAnalyze = viewModel::analyze,
            onApply = viewModel::applyAnalysis,
            onDismiss = { showAi = false; viewModel.dismissAnalysis() },
        )
    }

    if (showAddCategory) {
        NameInputDialog(
            title = "新增「${state.kind.label}」子类",
            initialValue = "",
            maxLength = 12,
            confirmLabel = "新增",
            helper = "子类会排在「其他」之前，长按可删除",
            onConfirm = { name ->
                showAddCategory = false
                viewModel.addCategory(name)
            },
            onDismiss = { showAddCategory = false },
        )
    }

    removeCategoryCode?.let { code ->
        val label = state.categories.firstOrNull { it.code == code }?.label.orEmpty()
        ConfirmDialog(
            title = "删除子类「$label」？",
            message = "子类里如果还有关键词会删除失败，先清空再删。",
            confirmLabel = "删除",
            destructive = true,
            onConfirm = {
                removeCategoryCode = null
                viewModel.removeCategory(code)
            },
            onDismiss = { removeCategoryCode = null },
        )
    }

    if (showClear) {
        ConfirmDialog(
            title = "清空「${state.categoryLabel}」？",
            message = "只会删除当前子类下的关键词，其他子类不受影响，此操作不可恢复。",
            confirmLabel = "清空",
            destructive = true,
            onConfirm = { showClear = false; viewModel.clearCategory() },
            onDismiss = { showClear = false },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
private fun KeywordFlow(
    keywords: List<Keyword>,
    onCopy: (Keyword) -> Unit,
    onDelete: (Keyword) -> Unit,
) {
    val colors = LocalLiColors.current
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        keywords.forEach { keyword ->
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.soft)
                    .combinedClickable(
                        onClick = { onCopy(keyword) },
                        onLongClick = { onDelete(keyword) },
                    )
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = keyword.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textPrimary,
                )
                Spacer(Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.Filled.ContentCopy,
                    contentDescription = null,
                    tint = colors.textFaint,
                    modifier = Modifier.size(13.dp),
                )
            }
        }
    }
}

@Composable
private fun ActionTile(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val colors = LocalLiColors.current
    Row(
        modifier = modifier
            .height(46.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(colors.primarySoft)
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(icon, contentDescription = null, tint = colors.primary, modifier = Modifier.size(17.dp))
        Spacer(Modifier.width(7.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = colors.primary,
            fontWeight = FontWeight.Medium,
        )
    }
}

/** 批量导入：多行文本，实时显示识别数量。 */
@Composable
private fun BulkImportDialog(
    targetLabel: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalLiColors.current
    var text by remember { mutableStateOf("") }
    val parsed = remember(text) { KeywordImportParser.parse(text) }

    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .clip(RoundedCornerShape(20.dp))
                .background(colors.surface)
                .padding(18.dp),
        ) {
            Text("批量导入到「$targetLabel」", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
            Spacer(Modifier.height(6.dp))
            Text(
                text = "支持换行、逗号、顿号、分号分隔，自动去掉编号与重复项",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textFaint,
            )
            Spacer(Modifier.height(12.dp))
            LiTextField(
                value = text,
                onValueChange = { text = it },
                placeholder = "赛博朋克\n赛博朋克夜景、霓虹灯牌；雨夜街道",
                singleLine = false,
                minLines = 6,
                maxLength = 6000,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "识别到 ${parsed.size} 个关键词（重复项会自动跳过）",
                style = MaterialTheme.typography.bodySmall,
                color = if (parsed.isEmpty()) colors.textFaint else colors.success,
            )
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PrimaryButton(
                    text = "取消",
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                )
                PrimaryButton(
                    text = "导入",
                    onClick = { onConfirm(text) },
                    enabled = parsed.isNotEmpty(),
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

/** AI 分析：粘贴提示词 → 输出分组关键词 → 复制或直接导入。 */
@Composable
private fun AiAnalysisDialog(
    state: AnalysisState,
    aiKinds: Set<KeywordKind>,
    onToggleKind: (KeywordKind) -> Unit,
    onAnalyze: (String) -> Unit,
    onApply: (List<AnalyzedGroup>) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalLiColors.current
    val clipboard = LocalClipboardManager.current
    var prompt by remember { mutableStateOf("") }

    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .clip(RoundedCornerShape(20.dp))
                .background(colors.surface)
                .padding(18.dp)
                .heightIn(max = 640.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            Text("AI 分析提示词", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
            Spacer(Modifier.height(6.dp))
            Text(
                text = "先勾选允许归类的大类；选多个时由模型自己判断每个词属于哪类",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textFaint,
            )
            Spacer(Modifier.height(10.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                KeywordKind.entries.forEach { kind ->
                    val selected = kind in aiKinds
                    Text(
                        text = kind.label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (selected) colors.onPrimary else colors.textSecondary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(if (selected) colors.primary else colors.soft)
                            .clickable { onToggleKind(kind) }
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            LiTextField(
                value = prompt,
                onValueChange = { prompt = it },
                placeholder = "粘贴一段提示词…",
                singleLine = false,
                minLines = 5,
                maxLength = 6000,
                helper = "提示词越长分析越慢，建议控制在 2000 字以内",
            )
            Spacer(Modifier.height(12.dp))

            when (state) {
                AnalysisState.Idle, is AnalysisState.Running -> Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    if (state is AnalysisState.Running) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = colors.primary,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (state.total > 1) {
                                "正在分析（已完成 ${state.step}/${state.total} 段，并发进行）…"
                            } else {
                                "正在分析…"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                        )
                    }
                }

                is AnalysisState.Failed -> Text(
                    text = state.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.danger,
                )

                is AnalysisState.Ready -> Column {
                    state.groups.forEach { group ->
                        Text(
                            text = "${group.kind.label} · ${group.categoryLabel}（${group.items.size}）",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.primary,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = group.items.joinToString("、"),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                        )
                        Spacer(Modifier.height(10.dp))
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PrimaryButton(
                    text = if (state is AnalysisState.Ready) "重新分析" else "开始分析",
                    onClick = { onAnalyze(prompt) },
                    modifier = Modifier.weight(1f),
                )
                if (state is AnalysisState.Ready) {
                    PrimaryButton(
                        text = "导入",
                        onClick = { onApply(state.groups) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            if (state is AnalysisState.Ready) {
                Spacer(Modifier.height(10.dp))
                ActionTile(
                    label = "复制为批量导入格式",
                    icon = Icons.Filled.ContentCopy,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        val text = state.groups.joinToString("\n\n") { group ->
                            "【${group.kind.label} / ${group.categoryLabel}】\n" +
                                KeywordImportParser.toBulkText(group.items)
                        }
                        clipboard.setText(AnnotatedString(text))
                    },
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = "取消",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textFaint,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onDismiss)
                    .padding(vertical = 8.dp),
            )
        }
    }
}
