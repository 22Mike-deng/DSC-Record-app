package com.lirecord.note.ui.skills

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.MoreVert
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.lirecord.note.domain.model.Skill
import com.lirecord.note.ui.components.LiIconButton
import com.lirecord.note.ui.components.LiTopBar
import com.lirecord.note.ui.components.LocalMessenger
import com.lirecord.note.ui.components.PlaceholderState
import com.lirecord.note.ui.components.SearchField
import com.lirecord.note.ui.theme.LocalLiColors

/** 编辑弹窗的目标：skill 为 null 表示新增。 */
private data class EditingTarget(val skill: Skill?)

/** 导出文件名固定不带时间戳：Skills 备份是长期快照，反复导出应覆盖同一份而不是攒一堆副本。 */
private const val SKILLS_BACKUP_FILE_NAME = "DSC-Record-Skills.lirecord.json"

/**
 * Skills 一级页面：类别 chip + 搜索 + 单列卡片列表。
 *
 * 页内没有全局悬浮球（那是首页/作品页专属），新增入口是右下角独立的加号按钮，
 * 因此列表底部统一留 96dp，最后一卡片不会被按钮压住。
 */
@Composable
fun SkillsScreen(
    viewModel: SkillsViewModel = viewModel(factory = SkillsViewModel.Factory),
) {
    val colors = LocalLiColors.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val messenger = LocalMessenger.current
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current

    var editing by remember { mutableStateOf<EditingTarget?>(null) }
    var expandedId by remember { mutableStateOf<Long?>(null) }
    var menuOpen by remember { mutableStateOf(false) }
    // 展开弹窗跟着列表数据走：收藏/置顶后内容即时更新，条目被删则自动关闭
    val expandedSkill = expandedId?.let { id -> state.skills.firstOrNull { it.id == id } }

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { messenger.show(it) }
    }
    // Application 已在启动时补种；这里再补一次是幂等的兜底，避免冷启动竞争
    LaunchedEffect(Unit) { viewModel.seedSampleIfNeeded() }

    // 只在用户确认路径（uri 非 null）后才真正读写，取消选择不留任何提示
    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri -> if (uri != null) viewModel.exportTo(uri) }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri -> if (uri != null) viewModel.importFrom(uri) }

    fun copyPrompt(skill: Skill) {
        clipboard.setText(AnnotatedString(skill.prompt))
        messenger.show("已复制，去豆包粘贴即可")
    }

    fun copySource(skill: Skill) {
        val source = skill.sourceUrl?.takeIf { it.isNotBlank() } ?: return
        clipboard.setText(AnnotatedString(source))
        messenger.show("来源已复制")
    }

    fun openSource(skill: Skill) {
        val url = skill.webSourceUrl
        if (url == null) {
            // git@github.com:… / ssh://… 交给系统浏览器只会失败，直接提示复制
            messenger.show("这个来源不是网页链接，复制后手动打开")
            return
        }
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (error: ActivityNotFoundException) {
            messenger.show("没有可以打开该链接的应用")
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            LiTopBar(
                title = "Skills",
                subtitle = "共 ${state.totalCount} 条 · 复制提示词，粘贴给豆包即可安装",
                actions = {
                    // 「更多」里只放 Skills 专属备份：设置页那份是全量备份，混在一起会让用户分不清导出了什么
                    Box {
                        LiIconButton(onClick = { menuOpen = true }, contentDescription = "更多") {
                            Icon(
                                imageVector = Icons.Filled.MoreVert,
                                contentDescription = null,
                                tint = colors.textSecondary,
                            )
                        }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            DropdownMenuItem(
                                text = { Text("导入 Skills 备份") },
                                leadingIcon = { Icon(Icons.Filled.FileUpload, null) },
                                onClick = {
                                    menuOpen = false
                                    importLauncher.launch(arrayOf("application/json"))
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("导出 Skills 备份") },
                                leadingIcon = { Icon(Icons.Filled.FileDownload, null) },
                                onClick = {
                                    menuOpen = false
                                    exportLauncher.launch(SKILLS_BACKUP_FILE_NAME)
                                },
                            )
                        }
                    }
                },
            )

            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item(key = "all") {
                    CategoryChip(
                        label = "全部",
                        selected = state.selectedCategory == null,
                        onClick = { viewModel.selectCategory(null) },
                    )
                }
                items(state.categories, key = { it.category }) { item ->
                    CategoryChip(
                        label = item.category,
                        selected = state.selectedCategory == item.category,
                        onClick = { viewModel.selectCategory(item.category) },
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
            SearchField(
                value = state.query,
                onValueChange = viewModel::setQuery,
                placeholder = "搜索名称 / 提示词 / 来源",
                onClear = viewModel::clearQuery,
                modifier = Modifier.padding(horizontal = 20.dp),
            )
            Spacer(Modifier.height(10.dp))

            if (state.loaded && state.skills.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize()) {
                    SkillsEmptyState(
                        totalCount = state.totalCount,
                        query = state.query,
                        category = state.selectedCategory,
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(state.skills, key = { it.id }) { skill ->
                        SkillCard(
                            skill = skill,
                            onCopyPrompt = { copyPrompt(skill) },
                            onCopySource = { copySource(skill) },
                            onOpenSource = { openSource(skill) },
                            onExpand = { expandedId = skill.id },
                            onEdit = { editing = EditingTarget(skill) },
                            onTogglePin = { viewModel.togglePin(skill) },
                            onToggleFavorite = { viewModel.toggleFavorite(skill) },
                            onDelete = { viewModel.delete(skill.id) },
                        )
                    }
                }
            }
        }

        // 58dp 圆角悬浮按钮：比常规 FAB 更方一点，和页面圆角语言一致。
        // 不再额外加 navigationBarsPadding：底部 Tab 的高度已经算进 Scaffold 的 innerPadding，
        // 再叠一次会让按钮比首页悬浮球高出一条导航栏。
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 20.dp, bottom = 18.dp)
                .size(58.dp)
                .shadow(elevation = 10.dp, shape = RoundedCornerShape(20.dp))
                .clip(RoundedCornerShape(20.dp))
                .background(colors.primary)
                .clickable { editing = EditingTarget(null) },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = "新增 Skill",
                tint = colors.onPrimary,
                modifier = Modifier.size(26.dp),
            )
        }
    }

    editing?.let { target ->
        SkillEditDialog(
            skill = target.skill,
            onDismiss = { editing = null },
            onSave = { input, onResult ->
                viewModel.save(target.skill?.id, input) { message ->
                    // 只有写入成功才关弹窗；重复/失败把原因留在弹窗里
                    if (message == null) editing = null
                    onResult(message)
                }
            },
        )
    }

    expandedSkill?.let { skill ->
        SkillPromptDialog(
            skill = skill,
            onDismiss = { expandedId = null },
            onCopyPrompt = { copyPrompt(skill) },
        )
    }
}

/**
 * 三种空态：搜不到、全库为空、某个类别下为空。
 *
 * 文案分开写是为了让用户知道「该清搜索」还是「该新增」，而不是笼统的「没有数据」。
 */
@Composable
private fun SkillsEmptyState(totalCount: Int, query: String, category: String?) {
    when {
        query.isNotBlank() -> PlaceholderState(
            icon = Icons.Filled.AutoAwesome,
            title = "没有匹配「${query.trim()}」的 Skill",
            description = "换个关键词，或清空搜索看看全部记录。",
        )

        totalCount == 0 -> PlaceholderState(
            icon = Icons.Filled.Extension,
            title = "还没有收录 Skill",
            description = "点右下角 + 新增，粘贴安装提示词即可；也可以先添加来源地址。",
        )

        else -> PlaceholderState(
            icon = Icons.Filled.Extension,
            title = "「${category.orEmpty()}」下还没有 Skill",
            description = "换个类别，或点右下角 + 新增。",
        )
    }
}

/** 类别 chip：选中用主色实心，未选中用软底色，与页面其他胶囊标签同一语言。 */
@Composable
private fun CategoryChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val colors = LocalLiColors.current
    Text(
        text = label,
        style = MaterialTheme.typography.labelLarge,
        color = if (selected) colors.onPrimary else colors.textSecondary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(if (selected) colors.primary else colors.soft)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp),
    )
}
