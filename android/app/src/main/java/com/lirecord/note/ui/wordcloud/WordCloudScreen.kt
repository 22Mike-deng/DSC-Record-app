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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Search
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.lirecord.note.data.keyword.AnalysisJob
import com.lirecord.note.data.keyword.AnalysisJobStatus
import com.lirecord.note.data.keyword.AnalyzedGroup
import com.lirecord.note.data.keyword.KeywordImportParser
import com.lirecord.note.domain.model.CategoryPins
import com.lirecord.note.domain.model.Keyword
import com.lirecord.note.domain.model.KeywordKind
import com.lirecord.note.ui.components.ActionSheet
import com.lirecord.note.ui.components.BallAction
import com.lirecord.note.ui.components.BallScrim
import com.lirecord.note.ui.components.ConfirmDialog
import com.lirecord.note.ui.components.FloatingBallMenu
import com.lirecord.note.ui.components.LiIconButton
import com.lirecord.note.ui.components.LiTextField
import com.lirecord.note.ui.components.LiTopBar
import com.lirecord.note.ui.components.NameInputDialog
import com.lirecord.note.ui.components.PlaceholderState
import com.lirecord.note.ui.components.PrimaryButton
import com.lirecord.note.ui.components.SearchField
import com.lirecord.note.ui.components.SegmentedTabRow
import com.lirecord.note.ui.components.SheetAction
import com.lirecord.note.ui.theme.LocalLiColors
import kotlinx.coroutines.launch
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext

/** 词云库顶部两个 Tab：关键词（原有词云库）/ 提示词（整段提示词库）。 */
enum class WordCloudTab(val index: Int, val label: String) {
    KEYWORDS(0, "关键词"),
    PROMPTS(1, "提示词"),
    ;

    companion object {
        val labels: List<String> = entries.map { it.label }
    }
}

/**
 * 词云库一级页面：顶部分「关键词 / 提示词」两个 Tab。
 *
 * 两个 Tab 各自拥有独立的 ViewModel 与界面状态（搜索词、选中大类 / 子类、多选都不串）：
 * 进入哪个 Tab 就由它自己画顶栏（副标题与 actions 随 Tab 变化）与分段条，
 * VM 挂在同一个导航条目上，切 Tab 只是换渲染哪一份，不会重建或重置状态。
 */
@Composable
fun WordCloudScreen(onBack: () -> Unit) {
    var tab by rememberSaveable { mutableStateOf(WordCloudTab.KEYWORDS) }
    when (tab) {
        WordCloudTab.KEYWORDS -> KeywordLibraryScreen(
            onBack = onBack,
            selectedTab = tab,
            onSelectTab = { tab = it },
        )

        WordCloudTab.PROMPTS -> PromptLibraryScreen(
            onBack = onBack,
            selectedTab = tab,
            onSelectTab = { tab = it },
        )
    }
}

/**
 * 关键词 Tab：按「图片 / 视频 / 组合」三类、各子类归档关键词。
 *
 * 点击复制；长按进入多选，确认后批量删除；顶部搜索跨子类模糊匹配。
 * 添加、批量导入与 AI 分析收在右下角悬浮球里，不用滚到列表底部。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun KeywordLibraryScreen(
    onBack: () -> Unit,
    selectedTab: WordCloudTab,
    onSelectTab: (WordCloudTab) -> Unit,
    viewModel: WordCloudViewModel = viewModel(factory = WordCloudViewModel.Factory),
) {
    val colors = LocalLiColors.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val jobs by viewModel.jobs.collectAsStateWithLifecycle()
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val messenger = com.lirecord.note.ui.components.LocalMessenger.current
    val scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main)

    var showAdd by remember { mutableStateOf(false) }
    var showBulk by remember { mutableStateOf(false) }
    var showAi by remember { mutableStateOf(false) }
    var showClear by remember { mutableStateOf(false) }
    // 存 id 而不是对象：详情打开期间进度、状态还能跟着更新
    var detailJobId by remember { mutableStateOf<String?>(null) }
    val detailJob = detailJobId?.let { id -> jobs.firstOrNull { it.id == id } }
    var showAddCategory by remember { mutableStateOf(false) }
    var removeCategoryCode by remember { mutableStateOf<String?>(null) }
    // 长按子类 chip 弹出的操作表：置顶 / 取消置顶，自定义子类额外提供删除
    var categoryMenuCode by remember { mutableStateOf<String?>(null) }
    var menuOpen by remember { mutableStateOf(false) }
    // 多选删除：长按进入选择，再点选其他项，最后统一确认删除
    var selectedIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var showDeleteSelected by remember { mutableStateOf(false) }
    var ballExpanded by remember { mutableStateOf(false) }

    val visibleKeywords = state.visibleKeywords
    val selectionMode = selectedIds.isNotEmpty()
    // 「全部」显示整个大类的条数，具体子类显示该子类条数
    val shownCount = if (state.isAllSelected) state.allKeywords.size else state.keywords.size

    // 换大类 / 换子类 / 改搜索词时清空选择，避免误删看不见的词
    LaunchedEffect(state.kind, state.categoryCode, state.query) {
        selectedIds = emptySet()
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri -> if (uri != null) viewModel.exportTo(uri) }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri -> if (uri != null) viewModel.importFrom(uri) }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { messenger.show(it) }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp),
        ) {
            LiTopBar(
                title = "词云库",
                subtitle = if (state.isSearching) {
                    "搜索到 ${visibleKeywords.size} 个 · ${state.kind.label}"
                } else {
                    "${state.kind.label} · ${state.categoryLabel} · $shownCount 个关键词"
                },
                onBack = onBack,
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
                                onClick = {
                                    menuOpen = false
                                    if (state.isAllSelected) {
                                        messenger.show("「全部」下不能清空，请先选择一个子类")
                                    } else {
                                        showClear = true
                                    }
                                },
                            )
                        }
                    }
                },
            )

            Spacer(Modifier.height(10.dp))
            SegmentedTabRow(
                labels = WordCloudTab.labels,
                selectedIndex = selectedTab.index,
                onSelect = { index ->
                    if (index != selectedTab.index) onSelectTab(WordCloudTab.entries[index])
                },
            )

            Spacer(Modifier.height(12.dp))
            SegmentedTabRow(
                labels = KeywordKind.entries.map { it.label },
                selectedIndex = KeywordKind.entries.indexOf(state.kind),
                onSelect = { viewModel.selectKind(KeywordKind.entries[it]) },
            )

            Spacer(Modifier.height(12.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                // 「全部」固定排第一：查看当前大类下全部子类的关键词，不参与长按/置顶
                item(key = CategoryPins.ALL_CODE) {
                    val selected = state.isAllSelected
                    Text(
                        text = CategoryPins.ALL_LABEL,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (selected) colors.onPrimary else colors.textSecondary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(if (selected) colors.primary else colors.soft)
                            .clickable { viewModel.selectCategory(CategoryPins.ALL_CODE) }
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                    )
                }
                items(state.categories, key = { it.code }) { category ->
                    val selected = category.code == state.categoryCode
                    val pinned = category.code in state.pinnedCodes
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(if (selected) colors.primary else colors.soft)
                            .combinedClickable(
                                onClick = { viewModel.selectCategory(category.code) },
                                // 长按子类：置顶 / 取消置顶；自定义子类还可以删除
                                onLongClick = { categoryMenuCode = category.code },
                            )
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (pinned) {
                            Icon(
                                imageVector = Icons.Filled.PushPin,
                                contentDescription = "已置顶",
                                tint = if (selected) colors.onPrimary else colors.primary,
                                modifier = Modifier.size(13.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                        }
                        Text(
                            text = category.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) colors.onPrimary else colors.textSecondary,
                        )
                    }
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

            Spacer(Modifier.height(10.dp))
            SearchField(
                value = state.query,
                onValueChange = viewModel::setQuery,
                placeholder = "搜索关键词，支持模糊匹配",
                onClear = { viewModel.setQuery("") },
            )

            if (selectionMode) {
                Spacer(Modifier.height(10.dp))
                SelectionBar(
                    selectedCount = selectedIds.size,
                    allSelected = visibleKeywords.isNotEmpty() && selectedIds.size == visibleKeywords.size,
                    onToggleAll = {
                        selectedIds = if (selectedIds.size == visibleKeywords.size) {
                            emptySet()
                        } else {
                            visibleKeywords.map { it.id }.toSet()
                        }
                    },
                    onDelete = { showDeleteSelected = true },
                    onCancel = { selectedIds = emptySet() },
                )
            }

            if (jobs.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                AnalysisJobPanel(
                    jobs = jobs,
                    onOpen = { detailJobId = it },
                    onCancel = viewModel::cancelJob,
                    onRemove = viewModel::removeJob,
                    onImport = viewModel::importJob,
                    onClearFinished = viewModel::clearFinishedJobs,
                )
            }

            Spacer(Modifier.height(14.dp))

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
            ) {
                when {
                    state.isSearching && visibleKeywords.isEmpty() -> PlaceholderState(
                        icon = Icons.Filled.Search,
                        title = "没有匹配「${state.query.trim()}」的关键词",
                        description = "搜索会同时匹配当前大类下所有子类，换个词再试。",
                    )

                    !state.isSearching && visibleKeywords.isEmpty() && state.loaded -> PlaceholderState(
                        icon = Icons.Filled.Cloud,
                        title = "「${state.categoryLabel}」还没有关键词",
                        description = if (state.isAllSelected) {
                            "先选择一个子类，再用右下角悬浮球里的「添加关键词」录入，或用批量导入一次贴一批"
                        } else {
                            "点右下角悬浮球里的「添加关键词」逐个录入，或用批量导入一次贴一批"
                        },
                    )

                    else -> KeywordFlow(
                        keywords = visibleKeywords,
                        selectedIds = selectedIds,
                        selectionMode = selectionMode,
                        onCopy = { keyword ->
                            clipboard.setText(AnnotatedString(keyword.text))
                            viewModel.copyHint(keyword.text)
                        },
                        onToggleSelect = { keyword ->
                            selectedIds = if (keyword.id in selectedIds) {
                                selectedIds - keyword.id
                            } else {
                                selectedIds + keyword.id
                            }
                        },
                        onLongPress = { keyword -> selectedIds = selectedIds + keyword.id },
                    )
                }

                // 给悬浮球留出空间，最后一行也能完整看到
                Spacer(Modifier.height(96.dp))
            }
        }

        BallScrim(visible = ballExpanded) { ballExpanded = false }
        FloatingBallMenu(
            actions = listOf(
                BallAction(label = "添加关键词", icon = Icons.Filled.Add) {
                    if (state.isAllSelected) {
                        messenger.show("「全部」下不能添加关键词，请先选择一个子类")
                    } else {
                        showAdd = true
                    }
                },
                BallAction(label = "批量导入", icon = Icons.Filled.FileUpload) {
                    if (state.isAllSelected) {
                        messenger.show("「全部」下不能批量导入，请先选择一个子类")
                    } else {
                        showBulk = true
                    }
                },
                BallAction(label = "AI 分析", icon = Icons.Filled.AutoAwesome) { showAi = true },
            ),
            expanded = ballExpanded,
            onExpandedChange = { ballExpanded = it },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 20.dp, bottom = 18.dp),
        )
    }

    if (showAdd) {
        NameInputDialog(
            title = "添加到「${state.categoryLabel}」",
            initialValue = "",
            maxLength = 40,
            confirmLabel = "添加",
            helper = "点击复制，长按可多选删除",
            onConfirm = { text ->
                showAdd = false
                viewModel.addKeyword(text)
            },
            onDismiss = { showAdd = false },
        )
    }

    if (showDeleteSelected) {
        ConfirmDialog(
            title = "删除选中的 ${selectedIds.size} 个关键词？",
            message = "删除后无法恢复，其他子类与关键词不受影响。",
            confirmLabel = "删除",
            destructive = true,
            onConfirm = {
                showDeleteSelected = false
                viewModel.deleteKeywords(selectedIds)
                selectedIds = emptySet()
            },
            onDismiss = { showDeleteSelected = false },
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

    detailJob?.let { job ->
        JobDetailDialog(
            job = job,
            onResubmit = {
                viewModel.resubmit(job.id)
                detailJobId = null
            },
            onImport = {
                viewModel.importJob(job.id)
                detailJobId = null
            },
            onRemove = {
                viewModel.removeJob(job.id)
                detailJobId = null
            },
            onDismiss = { detailJobId = null },
        )
    }

    if (showAi) {
        NewAnalysisDialog(
            aiKinds = state.aiKinds,
            onToggleKind = viewModel::toggleAiKind,
            onSubmit = { prompt ->
                showAi = false
                viewModel.submitAnalysis(prompt)
            },
            onDismiss = { showAi = false },
        )
    }

    if (showAddCategory) {
        NameInputDialog(
            title = "新增「${state.kind.label}」子类",
            initialValue = "",
            maxLength = 12,
            confirmLabel = "新增",
            helper = "子类会排在「其他」之前，长按可置顶或删除",
            onConfirm = { name ->
                showAddCategory = false
                viewModel.addCategory(name)
            },
            onDismiss = { showAddCategory = false },
        )
    }

    categoryMenuCode?.let { code ->
        val label = state.categories.firstOrNull { it.code == code }?.label ?: return@let
        val pinned = code in state.pinnedCodes
        ActionSheet(
            title = "子类「$label」",
            onDismiss = { categoryMenuCode = null },
            actions = buildList {
                add(
                    SheetAction(
                        label = if (pinned) "取消置顶子类" else "置顶子类",
                        icon = Icons.Filled.PushPin,
                        onClick = { viewModel.toggleCategoryPinned(code) },
                    ),
                )
                if (state.isCustom(code)) {
                    add(
                        SheetAction(
                            label = "删除子类",
                            icon = Icons.Filled.Delete,
                            destructive = true,
                            onClick = { removeCategoryCode = code },
                        ),
                    )
                }
            },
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
    selectedIds: Set<Long>,
    selectionMode: Boolean,
    onCopy: (Keyword) -> Unit,
    onToggleSelect: (Keyword) -> Unit,
    onLongPress: (Keyword) -> Unit,
) {
    val colors = LocalLiColors.current
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        keywords.forEach { keyword ->
            val selected = keyword.id in selectedIds
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (selected) colors.primary else colors.soft)
                    .combinedClickable(
                        // 选择态下点击是勾选，避免一边选一边复制
                        onClick = {
                            if (selectionMode) onToggleSelect(keyword) else onCopy(keyword)
                        },
                        onLongClick = {
                            if (selectionMode) onToggleSelect(keyword) else onLongPress(keyword)
                        },
                    )
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (selectionMode) {
                    Icon(
                        imageVector = if (selected) {
                            Icons.Filled.CheckCircle
                        } else {
                            Icons.Filled.RadioButtonUnchecked
                        },
                        contentDescription = null,
                        tint = if (selected) colors.onPrimary else colors.textFaint,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                }
                Text(
                    text = keyword.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (selected) colors.onPrimary else colors.textPrimary,
                )
                if (!selectionMode) {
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
}

/**
 * 多选操作条：已选数量 + 全选 / 删除 / 取消。
 * 关键词 Tab 与提示词 Tab 共用同一条，两个 Tab 的选择交互保持一致。
 */
@Composable
internal fun SelectionBar(
    selectedCount: Int,
    allSelected: Boolean,
    onToggleAll: () -> Unit,
    onDelete: () -> Unit,
    onCancel: () -> Unit,
) {
    val colors = LocalLiColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.primarySoft)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "已选 $selectedCount 个",
            style = MaterialTheme.typography.labelLarge,
            color = colors.primary,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = if (allSelected) "取消全选" else "全选",
            style = MaterialTheme.typography.labelLarge,
            color = colors.textSecondary,
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onToggleAll)
                .padding(horizontal = 8.dp, vertical = 4.dp),
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = "删除",
            style = MaterialTheme.typography.labelLarge,
            color = colors.danger,
            fontWeight = FontWeight.Medium,
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onDelete)
                .padding(horizontal = 8.dp, vertical = 4.dp),
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = "取消",
            style = MaterialTheme.typography.labelLarge,
            color = colors.textFaint,
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onCancel)
                .padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}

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
/** 新建分析：只负责投递任务，提交后立刻关闭，不在这里等结果。 */
@Composable
private fun NewAnalysisDialog(
    aiKinds: Set<KeywordKind>,
    onToggleKind: (KeywordKind) -> Unit,
    onSubmit: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalLiColors.current
    var prompt by remember { mutableStateOf("") }

    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .clip(RoundedCornerShape(20.dp))
                .background(colors.surface)
                .padding(18.dp),
        ) {
            Text("新建分析任务", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
            Spacer(Modifier.height(6.dp))
            Text(
                text = "提交后转到后台运行，你可以继续投递下一条",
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
            // 输入区自己滚动并限制高度：提示词再长也不会把按钮顶出屏幕
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 220.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                LiTextField(
                    value = prompt,
                    onValueChange = { prompt = it },
                    placeholder = "粘贴一段提示词…",
                    singleLine = false,
                    minLines = 5,
                    maxLength = 20000,
                    helper = "长提示词会自动分段并发分析，无需手动拆分",
                )
            }
            Spacer(Modifier.height(12.dp))

            PrimaryButton(
                text = "提交任务",
                onClick = { onSubmit(prompt) },
                enabled = prompt.isNotBlank(),
                modifier = Modifier.fillMaxWidth(),
            )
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

/** 任务栏：进行中的任务显示进度与耗时，已完成的可直接导入。 */
@Composable
private fun AnalysisJobPanel(
    jobs: List<AnalysisJob>,
    onOpen: (String) -> Unit,
    onCancel: (String) -> Unit,
    onRemove: (String) -> Unit,
    onImport: (String) -> Unit,
    onClearFinished: () -> Unit,
) {
    val colors = LocalLiColors.current
    val running = jobs.count { it.isRunning }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.soft)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = if (running > 0) "分析任务 · $running 个进行中" else "分析任务",
                style = MaterialTheme.typography.labelLarge,
                color = colors.textSecondary,
                modifier = Modifier.weight(1f),
            )
            if (jobs.any { !it.isRunning }) {
                Text(
                    text = "清除已完成",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onClearFinished)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }
        Spacer(Modifier.height(8.dp))

        jobs.forEach { job ->
            JobRow(
                job = job,
                onOpen = { onOpen(job.id) },
                onCancel = onCancel,
                onRemove = onRemove,
                onImport = onImport,
            )
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun JobRow(
    job: AnalysisJob,
    onOpen: () -> Unit,
    onCancel: (String) -> Unit,
    onRemove: (String) -> Unit,
    onImport: (String) -> Unit,
) {
    val colors = LocalLiColors.current
    val elapsed = rememberElapsedMs(job)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(colors.surface)
            // 整行可点：打开详情看提示词原文与结果
            .clickable(onClick = onOpen)
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = AnalysisJob.labelOf(job.kinds),
                style = MaterialTheme.typography.labelSmall,
                color = colors.primary,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(colors.primarySoft)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = job.promptPreview.ifBlank { "（空提示词）" },
                style = MaterialTheme.typography.bodySmall,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = formatElapsed(elapsed),
                style = MaterialTheme.typography.bodySmall,
                color = colors.textFaint,
            )
        }

        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = statusLine(job),
                style = MaterialTheme.typography.bodySmall,
                color = when (job.status) {
                    AnalysisJobStatus.FAILED -> colors.danger
                    AnalysisJobStatus.SUCCESS -> colors.success
                    else -> colors.textSecondary
                },
                modifier = Modifier.weight(1f),
            )
            when {
                job.isRunning -> JobAction(text = "取消") { onCancel(job.id) }
                job.status == AnalysisJobStatus.SUCCESS -> {
                    JobAction(text = "导入") { onImport(job.id) }
                    Spacer(Modifier.width(6.dp))
                    JobAction(text = "删除") { onRemove(job.id) }
                }
                else -> JobAction(text = "删除") { onRemove(job.id) }
            }
        }
    }
}

private fun statusLine(job: AnalysisJob): String = when (job.status) {
    AnalysisJobStatus.QUEUED -> "排队中…"
    AnalysisJobStatus.RUNNING ->
        if (job.totalChunks > 1) {
            "已完成 ${job.completedChunks}/${job.totalChunks} 段"
        } else {
            "分析中…"
        }
    AnalysisJobStatus.SUCCESS -> "完成 · ${job.groups.size} 个子类 · ${job.totalKeywords} 个关键词"
    AnalysisJobStatus.FAILED -> job.error ?: "失败"
    AnalysisJobStatus.CANCELLED -> "已取消"
}

@Composable
private fun JobAction(text: String, onClick: () -> Unit) {
    val colors = LocalLiColors.current
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = colors.primary,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(colors.primarySoft)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 3.dp),
    )
}

/** 进行中的任务每秒刷新耗时，结束后停在总耗时。 */
@Composable
private fun rememberElapsedMs(job: AnalysisJob): Long {
    var now by remember(job.id) { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(job.id, job.status) {
        while (job.isRunning) {
            now = System.currentTimeMillis()
            kotlinx.coroutines.delay(1000)
        }
        now = System.currentTimeMillis()
    }
    return job.elapsed(now)
}

private fun formatElapsed(ms: Long): String {
    val totalSeconds = (ms / 1000).coerceAtLeast(0)
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return "%02d:%02d".format(minutes, seconds)
}

/** 任务详情：看提示词原文、结果，并可就地重试或导入。 */
@Composable
private fun JobDetailDialog(
    job: AnalysisJob,
    onResubmit: () -> Unit,
    onImport: () -> Unit,
    onRemove: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalLiColors.current
    val clipboard = LocalClipboardManager.current
    val elapsed = rememberElapsedMs(job)

    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .clip(RoundedCornerShape(20.dp))
                .background(colors.surface)
                .padding(18.dp)
                .heightIn(max = 640.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "任务详情",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = formatElapsed(elapsed),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textFaint,
                )
            }

            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = AnalysisJob.labelOf(job.kinds),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(colors.primarySoft)
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = statusLine(job),
                    style = MaterialTheme.typography.bodySmall,
                    color = when (job.status) {
                        AnalysisJobStatus.FAILED -> colors.danger
                        AnalysisJobStatus.SUCCESS -> colors.success
                        else -> colors.textSecondary
                    },
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(Modifier.height(4.dp))
            Text(
                text = job.startedAt?.let { "开始于 ${formatDateTime(it)}" }
                    ?: "创建于 ${formatDateTime(job.createdAt)}",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textFaint,
            )

            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "提示词（${job.prompt.length} 字）",
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.textSecondary,
                    modifier = Modifier.weight(1f),
                )
                JobAction(text = "复制") {
                    clipboard.setText(AnnotatedString(job.prompt))
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = job.prompt.ifBlank { "（空提示词）" },
                style = MaterialTheme.typography.bodySmall,
                color = colors.textPrimary,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.soft)
                    .padding(10.dp),
            )

            if (job.groups.isNotEmpty()) {
                Spacer(Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "结果 · ${job.totalKeywords} 个关键词",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.textSecondary,
                        modifier = Modifier.weight(1f),
                    )
                    JobAction(text = "复制全部") {
                        val text = job.groups.joinToString("\n\n") { group ->
                            "【${group.kind.label} / ${group.categoryLabel}】\n" +
                                KeywordImportParser.toBulkText(group.items)
                        }
                        clipboard.setText(AnnotatedString(text))
                    }
                }
                Spacer(Modifier.height(6.dp))
                job.groups.forEach { group ->
                    Text(
                        text = "${group.kind.label} · ${group.categoryLabel}（${group.items.size}）",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.primary,
                    )
                    Text(
                        text = group.items.joinToString("、"),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                }
            }

            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PrimaryButton(
                    text = "再分析一次",
                    onClick = onResubmit,
                    modifier = Modifier.weight(1f),
                )
                if (job.status == AnalysisJobStatus.SUCCESS) {
                    PrimaryButton(
                        text = "导入",
                        onClick = onImport,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "删除任务",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.danger,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onRemove)
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                )
                Text(
                    text = "关闭",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textFaint,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onDismiss)
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                )
            }
        }
    }
}

private fun formatDateTime(millis: Long): String =
    java.text.SimpleDateFormat("MM-dd HH:mm", java.util.Locale.CHINA).format(java.util.Date(millis))
