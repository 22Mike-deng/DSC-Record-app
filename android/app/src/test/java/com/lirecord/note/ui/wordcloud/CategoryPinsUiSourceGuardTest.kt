package com.lirecord.note.ui.wordcloud

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 词云库「全部」子类与「置顶子类」的源码守卫。
 *
 * 这些交互依赖 Compose / DataStore，纯 JVM 单测无法直接驱动，
 * 所以沿用项目已有守卫思路，把两侧 Tab 的关键分支与文案钉死，防止后续改动悄悄丢功能。
 */
class CategoryPinsUiSourceGuardTest {

    private val wordCloudVm = norm(source("src/main/java/com/lirecord/note/ui/wordcloud/WordCloudViewModel.kt"))
    private val promptVm = norm(source("src/main/java/com/lirecord/note/ui/wordcloud/PromptLibraryViewModel.kt"))
    private val wordCloudScreen = norm(source("src/main/java/com/lirecord/note/ui/wordcloud/WordCloudScreen.kt"))
    private val promptScreen = norm(source("src/main/java/com/lirecord/note/ui/wordcloud/PromptLibraryScreen.kt"))
    private val keywordStore = norm(source("src/main/java/com/lirecord/note/data/local/datastore/KeywordCategoryStore.kt"))
    private val promptStore = norm(source("src/main/java/com/lirecord/note/data/local/datastore/PromptCategoryStore.kt"))
    private val keywordCatalog = norm(source("src/main/java/com/lirecord/note/domain/model/Keyword.kt"))
    private val promptCatalog = norm(source("src/main/java/com/lirecord/note/domain/model/Prompt.kt"))

    // ---------------------------------------------------------------- ViewModel

    @Test
    fun `关键词 ViewModel 支持全部态并以全量列表展示`() {
        assertTrue(wordCloudVm.contains("val isAllSelected: Boolean get() = CategoryPins.isAll(categoryCode)"))
        assertTrue("全部态要展示整个大类的关键词", wordCloudVm.contains("isAllSelected -> allKeywords"))
        assertTrue("全部态不查具体子类", wordCloudVm.contains("observeJob = if (CategoryPins.isAll(code))"))
        assertTrue("切到全部时要重新订阅全量流", wordCloudVm.contains("loaded = current.loaded || current.isAllSelected"))
    }

    @Test
    fun `关键词全部态下禁止添加批量导入与清空并给出提示`() {
        assertTrue(wordCloudVm.contains("「全部」下不能添加关键词，请先选择一个子类"))
        assertTrue(wordCloudVm.contains("「全部」下不能批量导入，请先选择一个子类"))
        assertTrue(wordCloudVm.contains("「全部」下不能清空，请先选择一个子类"))
    }

    @Test
    fun `关键词子类置顶走独立存储并提示结果`() {
        assertTrue(wordCloudVm.contains("categoryStore.togglePinned(state.kind, code)"))
        assertTrue(wordCloudVm.contains("已置顶子类「\$label」"))
        assertTrue(wordCloudVm.contains("已取消置顶子类「\$label」"))
        assertTrue(wordCloudVm.contains("CategoryPins.isAll(code)) return"))
    }

    @Test
    fun `关键词删除非当前选中子类不重置位置`() {
        assertTrue(wordCloudVm.contains("val wasSelected = state.categoryCode == code"))
        assertTrue(wordCloudVm.contains("if (!wasSelected) {"))
    }

    @Test
    fun `提示词 ViewModel 支持全部态与置顶`() {
        assertTrue(promptVm.contains("val isAllSelected: Boolean get() = CategoryPins.isAll(categoryCode)"))
        assertTrue(promptVm.contains("isAllSelected -> allPrompts"))
        assertTrue(promptVm.contains("observeJob = if (CategoryPins.isAll(code))"))
        assertTrue(promptVm.contains("categoryStore.togglePinned(state.kind, code)"))
        assertTrue(promptVm.contains("已置顶子类「\$label」"))
        assertTrue(promptVm.contains("已取消置顶子类「\$label」"))
        assertTrue(promptVm.contains("categoryStore.observePinned()"))
    }

    @Test
    fun `提示词全部态下禁止新增与清空并给出提示`() {
        assertTrue(promptVm.contains("onResult(\"「全部」下不能新增提示词，请先选择一个子类\")"))
        assertTrue(promptVm.contains("「全部」下不能清空，请先选择一个子类"))
    }

    // ---------------------------------------------------------------- 文档目录

    @Test
    fun `两套目录合并时都接入置顶排序`() {
        assertTrue(keywordCatalog.contains("pinned: List<String> = emptyList()"))
        assertTrue(keywordCatalog.contains("CategoryPins.order(merged, { it.code }, pinned)"))
        assertTrue(promptCatalog.contains("pinned: List<String> = emptyList()"))
        assertTrue(promptCatalog.contains("CategoryPins.order(merged, { it.code }, pinned)"))
        assertTrue(keywordCatalog.contains("CategoryPins.isAll(code) -> CategoryPins.ALL_LABEL"))
    }

    @Test
    fun `两套子类存储都持久化置顶并随删除清理`() {
        listOf(keywordStore to "关键词", promptStore to "提示词").forEach { (store, name) ->
            assertTrue("$name 存储缺少置顶订阅", store.contains("fun observePinned()"))
            assertTrue("$name 存储缺少置顶切换", store.contains("suspend fun togglePinned(kind: KeywordKind, code: String): Boolean"))
            assertTrue("$name 置顶用独立 key", store.contains("stringPreferencesKey(\"pinned_\${kind.stored}\")"))
            assertTrue("$name 删除子类时要清掉置顶记录", store.contains("CategoryPins.without(pinned, code)"))
        }
        assertTrue("删除自定义子类仍只接受 CUSTOM_ 前缀", promptStore.contains("if (!code.startsWith(PromptCatalog.CUSTOM_PREFIX)) return"))
    }

    // ---------------------------------------------------------------- 界面

    @Test
    fun `关键词子类栏有全部与置顶图钉且长按弹操作表`() {
        assertTrue(wordCloudScreen.contains("item(key = CategoryPins.ALL_CODE)"))
        assertTrue(wordCloudScreen.contains("CategoryPins.ALL_LABEL"))
        assertTrue(wordCloudScreen.contains("if (pinned) {"))
        assertTrue(wordCloudScreen.contains("Icons.Filled.PushPin"))
        assertTrue(wordCloudScreen.contains("onLongClick = { categoryMenuCode = category.code }"))
        assertTrue(wordCloudScreen.contains("\"置顶子类\""))
        assertTrue(wordCloudScreen.contains("\"取消置顶子类\""))
        assertTrue(wordCloudScreen.contains("\"删除子类\""))
        assertTrue(wordCloudScreen.contains("viewModel.toggleCategoryPinned(code)"))
    }

    @Test
    fun `关键词界面在全部态拦截添加与清空入口`() {
        assertTrue(wordCloudScreen.contains("「全部」下不能添加关键词，请先选择一个子类"))
        assertTrue(wordCloudScreen.contains("「全部」下不能批量导入，请先选择一个子类"))
        assertTrue(wordCloudScreen.contains("「全部」下不能清空，请先选择一个子类"))
        assertTrue("全部态条数取整个大类", wordCloudScreen.contains("if (state.isAllSelected) state.allKeywords.size else state.keywords.size"))
    }

    @Test
    fun `提示词子类栏有全部与置顶图钉且长按弹操作表`() {
        assertTrue(promptScreen.contains("item(key = CategoryPins.ALL_CODE)"))
        assertTrue(promptScreen.contains("CategoryPins.ALL_LABEL"))
        assertTrue(promptScreen.contains("if (pinned) {"))
        assertTrue(promptScreen.contains("Icons.Filled.PushPin"))
        assertTrue(promptScreen.contains("onLongClick = { categoryMenuCode = category.code }"))
        assertTrue(promptScreen.contains("\"置顶子类\""))
        assertTrue(promptScreen.contains("\"取消置顶子类\""))
        assertTrue(promptScreen.contains("\"删除子类\""))
        assertTrue(promptScreen.contains("viewModel.toggleCategoryPinned(code)"))
    }

    @Test
    fun `提示词界面在全部态拦截新增与清空入口`() {
        assertTrue(promptScreen.contains("「全部」下不能新增提示词，请先选择一个子类"))
        assertTrue(promptScreen.contains("「全部」下不能清空，请先选择一个子类"))
        assertTrue(promptScreen.contains("if (state.isAllSelected) state.allPrompts.size else state.prompts.size"))
    }

    // ---------------------------------------------------------------- 工具

    private fun norm(text: String): String = text.replace(Regex("""\s+"""), " ").trim()

    private fun source(relativePath: String): String {
        val candidates = listOf(File("."), File("app")).map { it.absoluteFile.normalize() }
        val appDir = candidates.first { File(it, relativePath).isFile }
        return File(appDir, relativePath).readText()
    }
}
