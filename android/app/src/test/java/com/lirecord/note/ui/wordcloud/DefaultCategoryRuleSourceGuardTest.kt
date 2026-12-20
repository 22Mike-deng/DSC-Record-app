package com.lirecord.note.ui.wordcloud

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 「进入词云库默认子类」规则的源码守卫（1.2.4）。
 *
 * 两套 ViewModel（关键词 / 提示词）的规则一致：
 * - UiState 初值就是「全部」；
 * - 进入页面只在首个数据流发射时套用一次默认（有置顶取第一个仍有效的置顶，否则「全部」），
 *   之后置顶 / 子类列表刷新不得再改动当前选中的子类；
 * - 切换大类、删除当前选中子类都走同一个 [CategoryPins.defaultCode]；
 * - 置顶 / 取消置顶只影响排序与图钉，不挪动选中项。
 */
class DefaultCategoryRuleSourceGuardTest {

    private val wordCloudRaw =
        source("src/main/java/com/lirecord/note/ui/wordcloud/WordCloudViewModel.kt")
    private val promptRaw =
        source("src/main/java/com/lirecord/note/ui/wordcloud/PromptLibraryViewModel.kt")

    private val viewModels: List<Pair<String, String>> =
        listOf("关键词 ViewModel" to wordCloudRaw, "提示词 ViewModel" to promptRaw)

    // ---------------------------------------------------------------- 初值

    @Test
    fun `两个 UiState 的 categoryCode 初值都是全部`() {
        viewModels.forEach { (name, raw) ->
            assertTrue(
                "$name 的 UiState 初值必须是虚拟子类「全部」",
                raw.contains("val categoryCode: String = CategoryPins.ALL_CODE"),
            )
        }
    }

    // ---------------------------------------------------------------- 只应用一次

    @Test
    fun `默认子类由 initialSelectionApplied 保证只应用一次`() {
        viewModels.forEach { (name, raw) ->
            assertTrue(
                "$name 缺少 initialSelectionApplied 标记，数据流每次刷新都会重设选中项",
                raw.contains("private var initialSelectionApplied = false"),
            )
            assertEquals(
                "$name 应当只有一处把 initialSelectionApplied 置真",
                1,
                Regex("""initialSelectionApplied = true""").findAll(raw).count(),
            )
        }
    }

    @Test
    fun `数据流收集块里只有首次分支能写 categoryCode`() {
        viewModels.forEach { (name, raw) ->
            val collectBlock = blockAt(raw, raw.indexOf(".collect { (custom, pinned) ->"))
            val guardAt = collectBlock.indexOf("if (!initialSelectionApplied) {")
            assertTrue("$name 的合并订阅里找不到首次默认分支", guardAt >= 0)

            // 整个收集块只能有一处 `categoryCode =` 赋值，否则后续刷新会挪走用户选的子类
            assertEquals(
                "$name 的合并订阅里出现了多处 categoryCode 赋值，后续刷新可能覆盖用户选择",
                1,
                Regex("""categoryCode\s*=""").findAll(collectBlock).count(),
            )
            val firstBranch = blockAt(collectBlock, guardAt)
            assertTrue("$name 的首次默认分支没有写 categoryCode", firstBranch.contains("categoryCode = target"))
            assertTrue(
                "$name 首次默认应走 CategoryPins.defaultCode(当前大类全部 code, 置顶)",
                firstBranch.contains("CategoryPins.defaultCode(categories.map { it.code }, pinnedForKind)"),
            )
            assertTrue(
                "$name 首次默认分支必须刷新图钉列表",
                firstBranch.contains("pinnedCodes = pinnedForKind"),
            )

            val elseAt = collectBlock.indexOf("} else {")
            assertTrue("$name 缺少后续刷新的 else 分支", elseAt > guardAt)
            val elseBranch = blockAt(collectBlock, elseAt)
            assertFalse(
                "$name 的后续刷新分支写了 categoryCode，会把用户已经选好的子类拉走",
                elseBranch.contains("categoryCode"),
            )
            assertTrue(
                "$name 的后续刷新分支仍要刷新 categories / pinnedCodes",
                elseBranch.replace(Regex("""\s+"""), " ").contains("it.copy(categories = categories, pinnedCodes = pinnedForKind)"),
            )
        }
    }

    @Test
    fun `按默认规则切到某子类时清空旧列表并重新订阅`() {
        viewModels.forEach { (name, raw) ->
            val collectBlock = blockAt(raw, raw.indexOf(".collect { (custom, pinned) ->"))
            val firstBranch = blockAt(collectBlock, collectBlock.indexOf("if (!initialSelectionApplied) {"))
            val normalized = firstBranch.replace(Regex("""\s+"""), " ")
            assertTrue("$name 切换默认子类后未清空旧列表", normalized.contains("= if (switched) emptyList() else it."))
            assertTrue("$name 切换默认子类后未重置 loaded", normalized.contains("loaded = if (switched) false else it.loaded"))
            assertTrue("$name 切换默认子类后未重新订阅", normalized.contains("if (switched) rebind()"))
        }
    }

    // ---------------------------------------------------------------- 切换大类 / 删除回退

    @Test
    fun `切换大类按同一默认规则`() {
        viewModels.forEach { (name, raw) ->
            val selectKind = blockAt(raw, raw.indexOf("fun selectKind(kind: KeywordKind)"))
            assertTrue(
                "$name 的 selectKind 没走 defaultCode",
                selectKind.contains("categoryCode = CategoryPins.defaultCode(categories.map { c -> c.code }, pinned)"),
            )
            assertFalse(
                "$name 的 selectKind 又退回第一个子类",
                selectKind.contains("categories.first().code"),
            )
        }
    }

    @Test
    fun `删除当前选中子类按默认规则回退且非选中分支提前返回`() {
        viewModels.forEach { (name, raw) ->
            val removeCategory = blockAt(raw, raw.indexOf("fun removeCategory(code: String)"))
            assertTrue(
                "$name 删除当前子类时没按 defaultCode 回退",
                removeCategory.contains("categoryCode = CategoryPins.defaultCode(remainingCodes, remainingPinned)"),
            )
            assertTrue(
                "$name 回退用的剩余子类未剔除被删的 code",
                removeCategory.contains("it.categories.map { category -> category.code }.filterNot { other -> other == code }"),
            )
            assertTrue(
                "$name 回退用的置顶列表未剔除被删的 code",
                removeCategory.contains("it.pinnedCodes.filterNot { pinnedCode -> pinnedCode == code }"),
            )
            assertFalse(
                "$name 又退回内置首个子类",
                Regex("""first\(\)\.code""").containsMatchIn(removeCategory),
            )

            val branchAt = removeCategory.indexOf("if (!wasSelected) {")
            assertTrue("$name 找不到非选中分支", branchAt >= 0)
            assertTrue(
                "$name 非选中分支必须提前返回",
                blockAt(removeCategory, branchAt).contains("return@launch"),
            )
            assertTrue(
                "$name 非选中分支必须排在回退逻辑之前",
                branchAt < removeCategory.indexOf("categoryCode = CategoryPins.defaultCode("),
            )
            assertTrue("$name 回退后必须重新订阅", removeCategory.contains("rebind()"))
        }
    }

    // ---------------------------------------------------------------- 置顶操作

    @Test
    fun `置顶与取消置顶不改动当前选中项`() {
        viewModels.forEach { (name, raw) ->
            val toggle = blockAt(raw, raw.indexOf("fun toggleCategoryPinned(code: String)"))
            assertTrue("$name 置顶仍走置顶存储", toggle.contains("categoryStore.togglePinned(state.kind, code)"))
            assertFalse(
                "$name 的置顶操作写了 categoryCode，会把当前选中项挪走",
                toggle.contains("categoryCode"),
            )
            assertFalse("$name 的置顶操作不应清空列表", toggle.contains("emptyList()"))
            assertFalse("$name 的置顶操作不应重新订阅", toggle.contains("rebind()"))
        }
    }

    // ---------------------------------------------------------------- 工具

    private fun source(relativePath: String): String {
        val candidates = listOf(File("."), File("app")).map { it.absoluteFile.normalize() }
        val appDir = candidates.first { File(it, relativePath).isFile }
        return File(appDir, relativePath).readText()
    }

    /** 从 [signatureIndex] 之后第一个 `{` 起做花括号配对，返回包含外层花括号的整块。 */
    private fun blockAt(text: String, signatureIndex: Int): String {
        assertTrue("找不到要截取的代码位置：$signatureIndex", signatureIndex >= 0)
        val open = text.indexOf('{', signatureIndex)
        assertTrue("代码位置之后缺少花括号体：$signatureIndex", open >= 0)
        var depth = 0
        for (index in open until text.length) {
            when (text[index]) {
                '{' -> depth++
                '}' -> {
                    depth--
                    if (depth == 0) return text.substring(open, index + 1)
                }
            }
        }
        throw AssertionError("花括号没有闭合")
    }
}
