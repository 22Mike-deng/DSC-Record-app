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
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.lirecord.note.domain.model.CategoryPins
import com.lirecord.note.domain.model.KeywordKind
import com.lirecord.note.domain.model.PROMPT_TEXT_MAX
import com.lirecord.note.domain.model.PROMPT_TITLE_MAX
import com.lirecord.note.domain.model.Prompt
import com.lirecord.note.domain.model.PromptCatalog
import com.lirecord.note.domain.model.PromptInput
import com.lirecord.note.domain.model.PromptValidator
import com.lirecord.note.ui.components.ActionSheet
import com.lirecord.note.ui.components.ConfirmDialog
import com.lirecord.note.ui.components.LiIconButton
import com.lirecord.note.ui.components.LiTextField
import com.lirecord.note.ui.components.LiTopBar
import com.lirecord.note.ui.components.LocalMessenger
import com.lirecord.note.ui.components.NameInputDialog
import com.lirecord.note.ui.components.PlaceholderState
import com.lirecord.note.ui.components.PrimaryButton
import com.lirecord.note.ui.components.SearchField
import com.lirecord.note.ui.components.SecondaryButton
import com.lirecord.note.ui.components.SegmentedTabRow
import com.lirecord.note.ui.components.SheetAction
import com.lirecord.note.ui.components.relativeTimeLabel
import com.lirecord.note.ui.theme.LocalLiColors
import com.lirecord.note.ui.theme.liCardBorder
import com.lirecord.note.ui.theme.liCardShape

/** 提示词库备份文件名固定不带时间戳：同一份快照反复导出应覆盖同名文件。 */
private const val PROMPT_BACKUP_FILE_NAME = "DSC-Record-提示词库.lirecord.json"

/** 提示词卡片里代码块固定高度；卡片其余部分随内容自适应。 */
private val PromptBlockCardHeight = 160.dp

/**
 * 提示词 Tab：整段提示词库。
 *
 * 结构与关键词 Tab 对齐（顶栏 + 总 Tab + 大类 + 子类 chips + 搜索 + 列表），
 * 但数据完全独立：子类来自 [PromptCatalog] 与提示词专属 DataStore，
 * 备份是独立的「提示词库备份」；列表卡片为单列自适应高度卡片，点击复制提示词、长按进入多选。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun PromptLibraryScreen(
    onBack: () -> Unit,
    selectedTab: WordCloudTab,
    onSelectTab: (WordCloudTab) -> Unit,
    viewModel: PromptLibraryViewModel = viewModel(factory = PromptLibraryViewModel.Factory),
) {
    val colors = LocalLiColors.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val clipboard = LocalClipboardManager.current
    val messenger = LocalMessenger.current

    var showNew by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Prompt?>(null) }
    var expandedId by remember { mutableStateOf<Long?>(null) }
    var menuOpen by remember { mutableStateOf(false) }
    var showAddCategory by remember { mutableStateOf(false) }
    var removeCategoryCode by remember { mutableStateOf<String?>(null) }
    // 长按子类 chip 弹出的操作表：置顶 / 取消置顶，自定义子类额外提供删除
    var categoryMenuCode by remember { mutableStateOf<String?>(null) }
    var showClear by remember { mutableStateOf(false) }
    // 多选删除：长按进入选择，再点选其他项，最后统一确认删除
    var selectedIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var showDeleteSelected by remember { mutableStateOf(false) }

    val visiblePrompts = state.visiblePrompts
    val selectionMode = selectedIds.isNotEmpty()
    // 「全部」显示整个大类的条数，具体子类显示该子类条数
    val shownCount = if (state.isAllSelected) state.allPrompts.size else state.prompts.size
    // 展开弹窗跟着列表数据走：编辑/删除后内容即时更新，条目被删则自动关闭
    val expandedPrompt = expandedId?.let { id ->
        state.allPrompts.firstOrNull { it.id == id } ?: state.prompts.firstOrNull { it.id == id }
    }

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { messenger.show(it) }
    }
    // 换大类 / 换子类 / 改搜索词时清空选择，避免误删看不见的提示词
    LaunchedEffect(state.kind, state.categoryCode, state.query) {
        selectedIds = emptySet()
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri -> if (uri != null) viewModel.exportTo(uri) }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri -> if (uri != null) viewModel.importFrom(uri) }

    fun copyPrompt(prompt: Prompt) {
        clipboard.setText(AnnotatedString(prompt.prompt))
        messenger.show("已复制提示词，去粘贴即可")
    }

    fun labelOf(kind: KeywordKind, code: String): String =
        if (kind == state.kind) {
            state.categories.firstOrNull { it.code == code }?.label
                ?: PromptCatalog.labelOf(kind, code)
        } else {
            PromptCatalog.labelOf(kind, code)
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
                    "搜索到 ${visiblePrompts.size} 条 · ${state.kind.label}"
                } else {
                    "${state.kind.label} · ${state.categoryLabel} · $shownCount 条提示词"
                },
                onBack = onBack,
                actions = {
                    // 提示词 Tab 只有一个「更多」菜单：专属备份与清空本子类
                    Box {
                        LiIconButton(onClick = { menuOpen = true }, contentDescription = "更多") {
                            Icon(
                                Icons.Filled.MoreVert,
                                contentDescription = null,
                                tint = colors.textSecondary,
                            )
                        }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            DropdownMenuItem(
                                text = { Text("导入提示词库备份") },
                                leadingIcon = { Icon(Icons.Filled.FileDownload, null) },
                                onClick = {
                                    menuOpen = false
                                    importLauncher.launch(arrayOf("application/json"))
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("导出提示词库备份") },
                                leadingIcon = { Icon(Icons.Filled.FileUpload, null) },
                                onClick = {
                                    menuOpen = false
                                    exportLauncher.launch(PROMPT_BACKUP_FILE_NAME)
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
                // 「全部」固定排第一：查看当前大类下全部子类的提示词，不参与长按/置顶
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
                placeholder = "搜索标题 / 提示词，支持模糊匹配",
                onClear = { viewModel.setQuery("") },
            )

            if (selectionMode) {
                Spacer(Modifier.height(10.dp))
                SelectionBar(
                    selectedCount = selectedIds.size,
                    allSelected = visiblePrompts.isNotEmpty() &&
                        visiblePrompts.all { it.id in selectedIds },
                    onToggleAll = {
                        val allIds = visiblePrompts.map { it.id }.toSet()
                        selectedIds = if (allIds.isNotEmpty() && allIds.all { it in selectedIds }) {
                            emptySet()
                        } else {
                            allIds
                        }
                    },
                    onDelete = { showDeleteSelected = true },
                    onCancel = { selectedIds = emptySet() },
                )
            }

            Spacer(Modifier.height(14.dp))
            when {
                state.isSearching && visiblePrompts.isEmpty() -> PlaceholderState(
                    icon = Icons.Filled.Search,
                    title = "没有匹配「${state.query.trim()}」的提示词",
                    description = "搜索会跨当前大类的所有子类，换个词再试。",
                )

                !state.isSearching && visiblePrompts.isEmpty() && state.loaded -> PlaceholderState(
                    icon = Icons.Filled.Cloud,
                    title = "「${state.categoryLabel}」还没有提示词",
                    description = if (state.isAllSelected) {
                        "先选择一个子类，再点右下角 + 新增，或从右上角导入提示词库备份"
                    } else {
                        "点右下角 + 新增，或从右上角导入提示词库备份"
                    },
                )

                else -> LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = PaddingValues(top = 4.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(visiblePrompts, key = { it.id }) { prompt ->
                        PromptCard(
                            prompt = prompt,
                            categoryLabel = labelOf(prompt.kind, prompt.categoryCode),
                            selectionMode = selectionMode,
                            selected = prompt.id in selectedIds,
                            onCopy = { copyPrompt(prompt) },
                            onToggleSelect = {
                                selectedIds = if (prompt.id in selectedIds) {
                                    selectedIds - prompt.id
                                } else {
                                    selectedIds + prompt.id
                                }
                            },
                            onLongPress = { selectedIds = selectedIds + prompt.id },
                            onExpand = { expandedId = prompt.id },
                            onEdit = { editing = prompt },
                            // 单条删除也可能发生在选择态（卡片右上更多菜单始终可用），顺手把它移出已选集合
                            onDelete = {
                                selectedIds = selectedIds - prompt.id
                                viewModel.delete(prompt.id)
                            },
                        )
                    }
                }
            }
        }

        // 58dp 圆角新增按钮：提示词 Tab 只用单动作按钮，不复用关键词那套带 AI 分析的悬浮球
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 20.dp, bottom = 18.dp)
                .size(58.dp)
                .shadow(elevation = 10.dp, shape = RoundedCornerShape(20.dp))
                .clip(RoundedCornerShape(20.dp))
                .background(colors.primary)
                .clickable {
                    if (state.isAllSelected) {
                        messenger.show("「全部」下不能新增提示词，请先选择一个子类")
                    } else {
                        showNew = true
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = "新增提示词",
                tint = colors.onPrimary,
                modifier = Modifier.size(26.dp),
            )
        }
    }

    if (showNew) {
        PromptEditDialog(
            kind = state.kind,
            categoryCode = state.categoryCode,
            categoryLabel = state.categoryLabel,
            prompt = null,
            onDismiss = { showNew = false },
            onSave = { input, onResult ->
                viewModel.save(null, input) { message ->
                    // 只有写入成功才关弹窗；重复/失败把原因留在弹窗里
                    if (message == null) showNew = false
                    onResult(message)
                }
            },
        )
    }

    editing?.let { target ->
        PromptEditDialog(
            kind = target.kind,
            categoryCode = target.categoryCode,
            categoryLabel = labelOf(target.kind, target.categoryCode),
            prompt = target,
            onDismiss = { editing = null },
            onSave = { input, onResult ->
                viewModel.save(target.id, input) { message ->
                    if (message == null) editing = null
                    onResult(message)
                }
            },
        )
    }

    expandedPrompt?.let { prompt ->
        PromptExpandDialog(
            prompt = prompt,
            categoryLabel = labelOf(prompt.kind, prompt.categoryCode),
            onDismiss = { expandedId = null },
            onCopy = { copyPrompt(prompt) },
        )
    }

    if (showDeleteSelected) {
        ConfirmDialog(
            title = "删除选中的 ${selectedIds.size} 条提示词？",
            message = "删除后无法恢复，其他子类不受影响。",
            confirmLabel = "删除",
            destructive = true,
            onConfirm = {
                showDeleteSelected = false
                viewModel.deleteSelected(selectedIds)
                selectedIds = emptySet()
            },
            onDismiss = { showDeleteSelected = false },
        )
    }

    if (showClear) {
        ConfirmDialog(
            title = "清空「${state.categoryLabel}」的 ${state.prompts.size} 条提示词？",
            message = "清空后无法恢复，其他子类不受影响。",
            confirmLabel = "清空",
            destructive = true,
            onConfirm = {
                showClear = false
                // 整子类清空后原有选中项已不存在，一并收起选择态
                selectedIds = emptySet()
                viewModel.clearCategory()
            },
            onDismiss = { showClear = false },
        )
    }

    if (showAddCategory) {
        NameInputDialog(
            title = "新增「${state.kind.label}」提示词子类",
            initialValue = "",
            maxLength = PromptCatalog.CATEGORY_NAME_MAX,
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
            message = "子类里如果还有提示词会删除失败，先清空再删。",
            confirmLabel = "删除",
            destructive = true,
            onConfirm = {
                removeCategoryCode = null
                viewModel.removeCategory(code)
            },
            onDismiss = { removeCategoryCode = null },
        )
    }
}

/**
 * 提示词卡片：自适应高度，只有提示词代码块固定 160dp。
 *
 * 非选择态：点击卡片（或右上复制图标）= 复制提示词；长按 = 进入多选并选中本条。
 * 选择态：点击卡片 = 切换选中。更多菜单里是编辑 / 展开全文 / 删除。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PromptCard(
    prompt: Prompt,
    categoryLabel: String,
    selectionMode: Boolean,
    selected: Boolean,
    onCopy: () -> Unit,
    onToggleSelect: () -> Unit,
    onLongPress: () -> Unit,
    onExpand: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val colors = LocalLiColors.current
    val cardShape = liCardShape()
    var showActions by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    // 多选选中态用主色高亮描边（保持 1.3.1 的 1dp 观感）；非选中态跟随内置样式的圆角与边框
    val cardBorder = if (selected) {
        Modifier.liCardBorder(cardShape, highlight = colors.primary, highlightWidth = 1.dp)
    } else {
        Modifier.liCardBorder(cardShape)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(colors.surface)
            .then(cardBorder)
            .combinedClickable(
                // 选择态下点击是勾选，避免一边选一边复制
                onClick = { if (selectionMode) onToggleSelect() else onCopy() },
                // 长按只进入多选，不直接删除
                onLongClick = { if (selectionMode) onToggleSelect() else onLongPress() },
            )
            .padding(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (selectionMode) {
                Icon(
                    imageVector = if (selected) {
                        Icons.Filled.CheckCircle
                    } else {
                        Icons.Filled.RadioButtonUnchecked
                    },
                    contentDescription = if (selected) "已选中" else "未选中",
                    tint = if (selected) colors.primary else colors.textFaint,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(6.dp))
            }
            Text(
                text = prompt.displayTitle,
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(6.dp))
            PromptCategoryPill(categoryLabel)
            Spacer(Modifier.width(2.dp))
            PromptCardIconButton(
                icon = Icons.Filled.ContentCopy,
                contentDescription = "复制提示词",
                tint = colors.primary,
                onClick = onCopy,
            )
            PromptCardIconButton(
                icon = Icons.Filled.MoreVert,
                contentDescription = "更多操作",
                tint = colors.textSecondary,
                onClick = { showActions = true },
            )
        }

        Spacer(Modifier.height(8.dp))
        PromptBlock(prompt.prompt)
        Spacer(Modifier.height(8.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "更新于 ${prompt.updatedAt.relativeTimeLabel()}",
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

    if (showActions) {
        ActionSheet(
            title = prompt.displayTitle,
            onDismiss = { showActions = false },
            actions = listOf(
                SheetAction(label = "编辑", icon = Icons.Filled.Edit, onClick = onEdit),
                SheetAction(label = "展开全文", icon = Icons.Filled.OpenInFull, onClick = onExpand),
                SheetAction(
                    label = "删除",
                    icon = Icons.Filled.DeleteOutline,
                    destructive = true,
                    onClick = { confirmDelete = true },
                ),
            ),
        )
    }

    if (confirmDelete) {
        ConfirmDialog(
            title = "删除这条提示词？",
            message = "删除后无法恢复。",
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

/** 提示词代码块：固定 160dp 高、等宽字体、自动换行，内部可滚动且支持长按选择。 */
@Composable
private fun PromptBlock(prompt: String) {
    val colors = LocalLiColors.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(PromptBlockCardHeight)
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
private fun PromptCategoryPill(label: String) {
    val colors = LocalLiColors.current
    Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = colors.textSecondary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            // 子类名最长 12 字，窄屏上要给标题留空间，所以 pill 自己限宽
            .widthIn(max = 72.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(colors.soft)
            .padding(horizontal = 7.dp, vertical = 3.dp),
    )
}

/** 卡片内的小图标按钮，尺寸比 [LiIconButton] 更紧凑。 */
@Composable
private fun PromptCardIconButton(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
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

/**
 * 新增 / 编辑提示词弹窗。
 *
 * 只读上下文行标出归属的大类与子类；字段级错误就地展示，
 * 与已有条目重复由数据层判定并回传文案，弹窗保持打开让用户改完直接再存。
 */
@Composable
private fun PromptEditDialog(
    kind: KeywordKind,
    categoryCode: String,
    categoryLabel: String,
    prompt: Prompt?,
    onDismiss: () -> Unit,
    /** 第二个参数回传写入结果：null 表示已写入（上层关弹窗），非 null 为错误文案。 */
    onSave: (PromptInput, onResult: (String?) -> Unit) -> Unit,
) {
    val colors = LocalLiColors.current
    var title by remember { mutableStateOf(prompt?.title.orEmpty()) }
    var text by remember { mutableStateOf(prompt?.prompt.orEmpty()) }
    var error by remember { mutableStateOf<String?>(null) }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .clip(RoundedCornerShape(20.dp))
                .background(colors.surface)
                .padding(18.dp),
        ) {
            Text(
                text = if (prompt == null) "新增提示词" else "编辑提示词",
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "${kind.label} · $categoryLabel",
                style = MaterialTheme.typography.labelSmall,
                color = colors.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(colors.primarySoft)
                    .padding(horizontal = 9.dp, vertical = 4.dp),
            )
            Spacer(Modifier.height(14.dp))

            LiTextField(
                value = title,
                onValueChange = { title = it },
                placeholder = "例：雨夜赛博朋克街景",
                label = "标题（可选）",
                maxLength = PROMPT_TITLE_MAX,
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
                    value = text,
                    onValueChange = { text = it },
                    placeholder = "粘贴完整提示词…",
                    label = "提示词",
                    singleLine = false,
                    minLines = 6,
                    maxLength = PROMPT_TEXT_MAX,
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
                        val input = PromptInput(
                            title = title,
                            kind = kind,
                            categoryCode = categoryCode,
                            prompt = text,
                        )
                        val errors = PromptValidator.validate(input)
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
private fun PromptExpandDialog(
    prompt: Prompt,
    categoryLabel: String,
    onDismiss: () -> Unit,
    onCopy: () -> Unit,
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
                text = prompt.displayTitle,
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary,
            )
            Spacer(Modifier.height(6.dp))
            PromptCategoryPill(categoryLabel)
            Spacer(Modifier.height(12.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                SelectionContainer {
                    Text(
                        text = prompt.prompt,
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
                    onClick = onCopy,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}
