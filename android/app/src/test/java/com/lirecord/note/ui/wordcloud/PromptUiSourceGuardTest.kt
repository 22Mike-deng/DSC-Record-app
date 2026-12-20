package com.lirecord.note.ui.wordcloud

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 提示词 Tab 的界面约定守卫（Compose 无法在纯 JVM 单测里渲染，只能锁源码事实）。
 *
 * 覆盖：一个「词云库」入口 + 页内双 Tab、顶栏随 Tab 切换、关键词 Tab 无回归、
 * 提示词悬浮球是单动作、160dp 固定代码块、选择态与普通态的点按分工、
 * 三处二次确认、独立备份菜单与文件名。
 */
class PromptUiSourceGuardTest {

    private val wordCloud = norm(source("src/main/java/com/lirecord/note/ui/wordcloud/WordCloudScreen.kt"))
    private val promptScreen = norm(source("src/main/java/com/lirecord/note/ui/wordcloud/PromptLibraryScreen.kt"))
    private val promptViewModel =
        source("src/main/java/com/lirecord/note/ui/wordcloud/PromptLibraryViewModel.kt")
    private val promptModel = source("src/main/java/com/lirecord/note/domain/model/Prompt.kt")

    // ---------------------------------------------------------------- 入口与双 Tab

    @Test
    fun `入口仍是一个词云库且页内分关键词与提示词两个 Tab`() {
        assertTrue(wordCloud.contains("""KEYWORDS(0, "关键词")"""))
        assertTrue(wordCloud.contains("""PROMPTS(1, "提示词")"""))
        assertEquals(
            "两个 Tab 各自画一条分段条（顶栏随 Tab 切换）",
            2,
            Regex("""labels = WordCloudTab\.labels""").findAll(wordCloud + " " + promptScreen).count(),
        )
        // 顶栏标题保持「词云库」不变，避免入口被拆成两个页面
        assertEquals(
            "两个 Tab 的顶栏标题都应是「词云库」",
            2,
            Regex("title = \"词云库\"").findAll(wordCloud + " " + promptScreen).count(),
        )
    }

    @Test
    fun `导航仍然只注册一个词云库路由`() {
        val navigation = source("src/main/java/com/lirecord/note/ui/navigation/Navigation.kt")

        assertTrue("找不到词云库路由", navigation.contains("composable(Routes.WORD_CLOUD)"))
        assertTrue("路由没有指向 WordCloudScreen", navigation.contains("WordCloudScreen(onBack = { navController.popBackStack() })"))
        assertEquals(
            "词云库路由被拆成了多个入口",
            1,
            Regex("""composable\(Routes\.WORD_CLOUD\)""").findAll(navigation).count(),
        )
    }

    @Test
    fun `选中的 Tab 用 rememberSaveable 保留`() {
        assertTrue(
            "切 Tab 的状态没有用 rememberSaveable，进程重建后会退回关键词 Tab",
            wordCloud.contains("var tab by rememberSaveable { mutableStateOf(WordCloudTab.KEYWORDS) }"),
        )
        assertTrue(
            "Tab 切换应当只在选中的不是当前 Tab 时才回调，避免无谓重组",
            norm(wordCloud).contains("if (index != selectedTab.index) onSelectTab(WordCloudTab.entries[index])"),
        )
    }

    @Test
    fun `两个 Tab 的副标题与操作按钮互不串台`() {
        assertTrue(
            "关键词 Tab 的副标题丢了",
            wordCloud.contains("搜索到 \${visibleKeywords.size} 个 · \${state.kind.label}"),
        )
        assertTrue(
            "提示词 Tab 的副标题丢了",
            promptScreen.contains("搜索到 \${visiblePrompts.size} 条 · \${state.kind.label}"),
        )
        assertTrue(wordCloud.contains("个关键词"))
        assertTrue(promptScreen.contains("条提示词"))

        // 关键词 Tab：AI 分析 + 更多菜单 + 三动作悬浮球（原样保留）
        assertTrue(wordCloud.contains("Icons.Filled.AutoAwesome"))
        assertTrue(wordCloud.contains("FloatingBallMenu("))
        listOf("\"添加关键词\"", "\"批量导入\"", "\"AI 分析\"").forEach { label ->
            assertTrue("关键词 Tab 的悬浮球动作 $label 丢了", wordCloud.contains(label))
        }
        assertTrue("关键词 Tab 的专属备份文件名变了", wordCloud.contains("\"DSC-Record-词云库.lirecord.json\""))

        // 提示词 Tab：只有一个「更多」菜单，没有 AI 分析，也没有多动作悬浮球
        assertFalse("提示词 Tab 混进了 AI 分析入口", promptScreen.contains("Icons.Filled.AutoAwesome"))
        assertFalse("提示词 Tab 复用了关键词的多动作悬浮球", promptScreen.contains("FloatingBallMenu("))
        assertFalse("提示词 Tab 不该出现关键词的备份文件名", promptScreen.contains("DSC-Record-词云库"))
        assertTrue("提示词 Tab 缺少「更多」入口", promptScreen.contains("contentDescription = \"更多\""))
    }

    // ---------------------------------------------------------------- 悬浮球与空态

    @Test
    fun `提示词 Tab 是单动作悬浮球`() {
        assertTrue("找不到新增按钮", promptScreen.contains("contentDescription = \"新增提示词\""))
        assertTrue("新增按钮尺寸应为 58dp 圆角", promptScreen.contains(".size(58.dp)"))
        assertTrue("新增按钮应只有添加图标", promptScreen.contains("imageVector = Icons.Filled.Add"))
    }

    @Test
    fun `两种空态各说各的`() {
        assertTrue(
            "搜索无结果的空态丢了",
            promptScreen.contains("没有匹配「\${state.query.trim()}」的提示词"),
        )
        assertTrue(
            "子类为空的空态丢了",
            promptScreen.contains("「\${state.categoryLabel}」还没有提示词"),
        )
        assertTrue("空态应提示可导入提示词库备份", promptScreen.contains("从右上角导入提示词库备份"))
    }

    // ---------------------------------------------------------------- 卡片

    @Test
    fun `代码块固定 160dp 等宽可滚可选中`() {
        assertTrue(promptScreen.contains("private val PromptBlockCardHeight = 160.dp"))
        assertTrue(promptScreen.contains(".height(PromptBlockCardHeight)"))
        assertTrue("代码块需要内部滚动", promptScreen.contains("verticalScroll(rememberScrollState())"))
        assertTrue("代码块需要可选中", promptScreen.contains("SelectionContainer"))
        assertTrue("代码块需要等宽字体", promptScreen.contains("FontFamily.Monospace"))
        assertTrue("代码块宽度应自适应", promptScreen.contains(".fillMaxWidth()"))
        assertTrue("卡片高度应自适应而不是固定", !promptScreen.contains(".height(160.dp)"))
    }

    @Test
    fun `非选择态点卡复制长按进选择选择态点卡勾选`() {
        assertTrue(
            "点卡片的分工变了：非选择态应复制，选择态应勾选",
            promptScreen.contains("onClick = { if (selectionMode) onToggleSelect() else onCopy() }"),
        )
        assertTrue(
            "长按的分工变了：长按应进入多选而不是直接删除",
            promptScreen.contains("onLongClick = { if (selectionMode) onToggleSelect() else onLongPress() }"),
        )
        assertTrue("复制提示词后应有 toast", promptScreen.contains("已复制提示词，去粘贴即可"))
        assertTrue("复制的内容必须包含正文", promptScreen.contains("clipboard.setText(AnnotatedString(prompt.prompt))"))
        assertTrue("卡片应有复制按钮", promptScreen.contains("contentDescription = \"复制提示词\""))
    }

    @Test
    fun `标题空时用提示词兜底并显示子类 pill`() {
        assertTrue("卡片标题应走 displayTitle 兜底", promptScreen.contains("text = prompt.displayTitle"))
        assertTrue("卡片缺少子类 pill", promptScreen.contains("PromptCategoryPill(categoryLabel)"))
        assertTrue(
            "卡片上的子类标签要按条目自身的大类解析（搜索时跨子类）",
            promptScreen.contains("categoryLabel = labelOf(prompt.kind, prompt.categoryCode)"),
        )
    }

    @Test
    fun `展开弹窗显示全文并可复制`() {
        assertTrue(promptScreen.contains("private fun PromptExpandDialog("))
        assertTrue("展开弹窗需要限高可滚", promptScreen.contains(".heightIn(max = 420.dp)"))
        assertTrue("展开弹窗里也要能选中文本", promptScreen.contains("SelectionContainer"))
        assertTrue("展开弹窗需要复制按钮", promptScreen.contains("text = \"复制提示词\""))
    }

    // ---------------------------------------------------------------- 多选

    @Test
    fun `多选条与关键词 Tab 共用并支持全选删除取消`() {
        assertTrue(promptScreen.contains("SelectionBar("))
        assertTrue(promptScreen.contains("selectedCount = selectedIds.size"))
        assertTrue(promptScreen.contains("onToggleAll = {"))
        assertTrue(promptScreen.contains("onDelete = { showDeleteSelected = true }"))
        assertTrue(promptScreen.contains("onCancel = { selectedIds = emptySet() }"))
        assertTrue(
            "换大类 / 换子类 / 改搜索词时必须清空选择，避免误删看不见的条目",
            promptScreen.contains("LaunchedEffect(state.kind, state.categoryCode, state.query) { selectedIds = emptySet() }"),
        )
    }

    // ---------------------------------------------------------------- 二次确认

    @Test
    fun `单删多选清空与删子类都有二次确认`() {
        assertTrue("单条删除缺确认", promptScreen.contains("title = \"删除这条提示词？\""))
        assertTrue(
            "多选删除缺确认",
            promptScreen.contains("title = \"删除选中的 \${selectedIds.size} 条提示词？\""),
        )
        assertTrue(
            "清空子类缺确认",
            promptScreen.contains(
                "title = \"清空「\${state.categoryLabel}」的 \${state.prompts.size} 条提示词？\"",
            ),
        )
        assertTrue("删子类缺确认", promptScreen.contains("title = \"删除子类「\$label」？\""))
        assertTrue(
            "清空子类确认后应同时退出选择态",
            promptScreen.contains("selectedIds = emptySet() viewModel.clearCategory()"),
        )
    }

    // ---------------------------------------------------------------- 编辑弹窗

    @Test
    fun `重复或失败时弹窗保持打开并就地报错`() {
        assertTrue("新增成功才关弹窗", promptScreen.contains("if (message == null) showNew = false"))
        assertTrue("编辑成功才关弹窗", promptScreen.contains("if (message == null) editing = null"))
        assertTrue("失败原因要写在弹窗里", promptScreen.contains("if (message != null) error = message"))
        assertTrue("标题可选", promptScreen.contains("label = \"标题（可选）\""))
        assertTrue("标题最长 60", promptScreen.contains("maxLength = PROMPT_TITLE_MAX"))
        assertTrue("提示词最长 20000", promptScreen.contains("maxLength = PROMPT_TEXT_MAX"))
        assertTrue("提示词输入区要多行", promptScreen.contains("singleLine = false"))
        assertTrue("重复提示文案由 ViewModel 给出", promptViewModel.contains("\"该子类下已存在相同提示词\""))
    }

    // ---------------------------------------------------------------- 独立备份

    @Test
    fun `提示词库备份的文件名与菜单项固定`() {
        assertTrue(
            "提示词库备份文件名不符约定",
            promptScreen.contains("\"DSC-Record-提示词库.lirecord.json\""),
        )
        assertTrue(promptScreen.contains("\"导入提示词库备份\""))
        assertTrue(promptScreen.contains("\"导出提示词库备份\""))
        assertTrue(promptScreen.contains("\"清空本子类\""))
    }

    @Test
    fun `取消选择文件时不弹提示`() {
        val guarded = Regex("""if \(uri != null\) viewModel\.(importFrom|exportTo)""")
        val calls = guarded.findAll(promptScreen).map { it.groupValues[1] }.toSet()

        assertEquals("导入与导出的 SAF 回调都要先判空", setOf("importFrom", "exportTo"), calls)
    }

    // ---------------------------------------------------------------- ViewModel

    @Test
    fun `搜索态跨当前大类所有子类过滤且全部态展示全部提示词`() {
        assertTrue(
            "搜索必须走 PromptFilter 客户端过滤",
            promptViewModel.contains("PromptFilter.filter(allPrompts, query)"),
        )
        assertTrue(
            "未搜索时：全部态看全量，具体子类只看当前子类",
            promptViewModel.contains("isAllSelected -> allPrompts") &&
                promptViewModel.contains("else -> prompts"),
        )
        assertTrue(
            "全部态判定为虚拟子类哨兵",
            promptViewModel.contains("val isAllSelected: Boolean get() = CategoryPins.isAll(categoryCode)"),
        )
        assertTrue("搜索态判定为 query 非空", promptViewModel.contains("val isSearching: Boolean get() = query.isNotBlank()"))
        assertTrue("同时要订阅整个大类的提示词", promptViewModel.contains("repository.observeKind(kind)"))
    }

    @Test
    fun `删除自定义子类前先看有没有关联提示词`() {
        assertTrue(promptViewModel.contains("repository.countCategory(state.kind, code)"))
        assertTrue(
            "有关联时必须拒绝并说清条数",
            promptViewModel.contains("条提示词，先清空再删除"),
        )
        assertTrue(promptViewModel.contains("\"子类名不能为空或已存在\""))
        assertTrue(
            "删完当前子类要按 defaultCode 规则回退（有置顶回第一个置顶，否则「全部」）",
            promptViewModel.contains("CategoryPins.defaultCode(remainingCodes, remainingPinned)"),
        )
        assertFalse(
            "不能再退回内置首个子类",
            promptViewModel.contains("PromptCatalog.categories(state.kind).first().code"),
        )
    }

    @Test
    fun `提示词 Tab 与关键词 Tab 的 ViewModel 完全独立`() {
        // KDoc 里写「与 WordCloudViewModel 完全独立」是解释，不算引用，所以先去掉注释
        val code = withoutComments(promptViewModel)

        assertFalse("提示词 ViewModel 引用了关键词的 ViewModel", code.contains("WordCloudViewModel"))
        assertFalse("提示词 ViewModel 引用了关键词仓库", code.contains("keywordRepository"))
        assertFalse("提示词 ViewModel 引用了关键词子类存储", code.contains("keywordCategoryStore"))
        assertTrue("提示词 ViewModel 应只用提示词仓库", code.contains("private val repository: PromptRepository"))
        assertTrue("提示词 ViewModel 应只用提示词子类存储", code.contains("private val categoryStore: PromptCategoryStore"))
    }

    // ---------------------------------------------------------------- 目录隔离

    @Test
    fun `提示词目录不复用关键词目录`() {
        assertFalse(
            "PromptCatalog 不该读取 KeywordCatalog 的目录",
            promptModel.contains("KeywordCatalog."),
        )
        assertTrue(promptModel.contains("object PromptCatalog"))
        assertTrue("提示词三个大类都要有独立目录", promptModel.contains("val image: List<PromptCategory>"))
    }

    // ---------------------------------------------------------------- 工具

    private fun norm(text: String): String = text.replace(Regex("""\s+"""), " ").trim()

    private fun withoutComments(text: String): String =
        text.replace(Regex("""/\*.*?\*/""", setOf(RegexOption.DOT_MATCHES_ALL)), "")
            .replace(Regex("""//.*"""), "")

    private fun source(relativePath: String): String {
        val candidates = listOf(File("."), File("app")).map { it.absoluteFile.normalize() }
        val appDir = candidates.first { File(it, relativePath).isFile }
        return File(appDir, relativePath).readText()
    }
}
