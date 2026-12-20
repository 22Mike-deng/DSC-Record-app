package com.lirecord.note.ui.wordcloud

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 自定义提示词子类「新增 / 删除」两条路径的行为守卫（1.2.2 第 2 轮 P3 修复）。
 *
 * 这两处逻辑都在 `ViewModel` 与 `DataStore` 里，纯 JVM 单测跑不到（需要 `Context` / `DataStore`），
 * 因此按 [PromptUiSourceGuardTest] 的方式锁源码事实：
 * - 删除**非当前选中**的自定义子类时，不得改动 `categoryCode`、不得清空提示词列表、不得 `rebind`；
 * - 删除**当前选中**的自定义子类时，按默认规则回退（有置顶回第一个仍有效的置顶，否则「全部」）并重新订阅；
 * - 两条路径都先做「子类下还有提示词就拒绝」的检查，且都发「已删除子类」提示；
 * - 自定义子类 code 不再取名称 `hashCode()`（碰撞会让两个子类共用一个 code），改用 UUID 短码，
 *   同大类内撞码时重试。
 */
class PromptSubcategorySourceGuardTest {

    private val viewModelSource =
        source("src/main/java/com/lirecord/note/ui/wordcloud/PromptLibraryViewModel.kt")
    private val storeSource =
        source("src/main/java/com/lirecord/note/data/local/datastore/PromptCategoryStore.kt")
    private val storeCode = withoutComments(storeSource)

    /** `removeCategory` 整个函数的源码块（按花括号配对截取，函数内的字符串里没有花括号）。 */
    private val removeCategoryBlock: String by lazy {
        blockAfter(viewModelSource, "fun removeCategory(code: String)")
    }

    // ---------------------------------------------------------------- 删除子类：分支

    @Test
    fun `删除前先记录被删的是不是当前选中子类`() {
        val wasSelectedAt = removeCategoryBlock.indexOf("val wasSelected = state.categoryCode == code")
        val launchAt = removeCategoryBlock.indexOf("viewModelScope.launch")

        assertTrue(
            "找不到 wasSelected 判定：删非当前选中的子类时无法区分路径",
            wasSelectedAt >= 0,
        )
        assertTrue(
            "wasSelected 必须在协程内重新读状态之前就定下来，否则用户中途切子类会判错",
            launchAt > wasSelectedAt,
        )
    }

    @Test
    fun `两条路径都保留有关联提示词就拒绝的逻辑`() {
        val countAt = removeCategoryBlock.indexOf("repository.countCategory(state.kind, code)")
        val removeAt = removeCategoryBlock.indexOf("categoryStore.remove(state.kind, code)")

        assertTrue("删子类前不再统计关联提示词", countAt >= 0)
        assertTrue("找不到真正删除子类的位置", removeAt >= 0)
        assertTrue("必须先把关联提示词数查清楚再决定删不删", countAt < removeAt)
        assertTrue(
            "有关联时的拒绝文案变了",
            removeCategoryBlock.contains("条提示词，先清空再删除"),
        )
        assertTrue(
            "有关联时必须提前 return，不能继续删子类",
            removeCategoryBlock.substringAfter("if (count > 0)").substringBefore("}").contains("return@launch"),
        )
    }

    @Test
    fun `非当前选中的子类被删时不重置选中项也不重新订阅`() {
        val branchAt = removeCategoryBlock.indexOf("if (!wasSelected)")
        assertTrue("找不到非选中路径的提前返回分支", branchAt >= 0)

        val branch = blockAfter(removeCategoryBlock, "if (!wasSelected)")
        assertTrue("非选中路径必须提前 return，不能落到下面的重置逻辑", branch.contains("return@launch"))
        assertFalse(
            "非选中路径改了 categoryCode，会把用户正在看的子类拉走",
            branch.contains("categoryCode"),
        )
        assertFalse("非选中路径清空了提示词列表", branch.contains("prompts ="))
        assertFalse("非选中路径多余的 rebind，当前子类未变不该重新订阅", branch.contains("rebind"))

        assertTrue(
            "重置逻辑（categoryCode / rebind）必须排在非选中分支之后",
            branchAt < removeCategoryBlock.indexOf("categoryCode = CategoryPins.defaultCode("),
        )
        assertTrue(
            "rebind 必须排在非选中分支之后",
            branchAt < removeCategoryBlock.indexOf("rebind()"),
        )
    }

    @Test
    fun `当前选中的子类被删时按默认规则回退并重新订阅`() {
        // 1.2.4 起不再退回「内置首个子类」，改为有置顶回第一个仍有效的置顶子类，否则「全部」
        assertEquals(
            "选中子类被删后应按 defaultCode 回退（唯一一处）",
            1,
            Regex("""categoryCode = CategoryPins\.defaultCode\(remainingCodes, remainingPinned\)""")
                .findAll(removeCategoryBlock).count(),
        )
        assertTrue(
            "回退用的剩余子类必须剔除被删掉的 code",
            removeCategoryBlock.contains("it.categories.map { category -> category.code }.filterNot { other -> other == code }"),
        )
        assertTrue(
            "回退用的置顶列表必须剔除被删掉的 code",
            removeCategoryBlock.contains("it.pinnedCodes.filterNot { pinnedCode -> pinnedCode == code }"),
        )
        assertFalse(
            "又出现退回内置首项的旧逻辑",
            removeCategoryBlock.contains("PromptCatalog.categories(state.kind).first()"),
        )
        assertTrue("重置时应先清空旧子类的列表", removeCategoryBlock.contains("prompts = emptyList()"))
        assertTrue("回退后要等新子类的数据流", removeCategoryBlock.contains("loaded = false"))
        assertTrue("改完 categoryCode 必须重新订阅该子类的提示词", removeCategoryBlock.contains("rebind()"))
    }

    @Test
    fun `两条路径都发出已删除子类提示`() {
        val toastAt = removeCategoryBlock.indexOf("\"已删除子类\"")
        val branchAt = removeCategoryBlock.indexOf("if (!wasSelected)")

        assertTrue("删除成功后没有提示", toastAt >= 0)
        assertTrue("「已删除子类」必须在分支判断之前发出，两条路径都要有提示", toastAt < branchAt)
    }

    // ---------------------------------------------------------------- 自定义子类 code

    @Test
    fun `自定义子类 code 不再取自名称 hashCode`() {
        assertFalse(
            "PromptCategoryStore 里又出现了 hashCode()：名称碰撞会让两个子类共用一个 code",
            storeCode.contains("hashCode()"),
        )
        assertFalse(
            "注释之外不应再提到按名称算编码的实现",
            storeCode.contains("name.hashCode"),
        )
    }

    @Test
    fun `code 由固定前缀加 8 位 UUID 短码组成`() {
        // newCode 是表达式体（没有花括号），按「到下一个函数声明之前」截取
        val newCodeBlock = storeSource
            .substringAfter("private fun newCode()")
            .substringBefore("private fun decode")

        assertTrue("code 必须以 CUSTOM_ 前缀开头", newCodeBlock.contains("PromptCatalog.CUSTOM_PREFIX"))
        assertTrue("code 应来自 UUID 随机串", newCodeBlock.contains("UUID.randomUUID()"))
        assertTrue("UUID 需要去掉连字符", newCodeBlock.contains("replace(\"-\", \"\")"))
        assertTrue("短码固定取 8 位，避免 chip 之间互相拖累", newCodeBlock.contains("take(8)"))
        assertTrue("newCode 返回 String", storeSource.contains("private fun newCode(): String"))
    }

    @Test
    fun `同一大类内撞码时重试直到唯一`() {
        val addBlock = blockAfter(storeSource, "suspend fun add(kind: KeywordKind, label: String)")

        assertTrue("找不到撞码重试循环", addBlock.contains("while (current.any { it.code == code })"))
        assertTrue("重试必须重新生成 code", addBlock.contains("code = newCode()"))
        assertTrue("首次也要用 newCode 生成", addBlock.contains("var code = newCode()"))
        assertTrue(
            "撞码重试必须在读取已有列表之后（current 来自 DataStore 最新值）",
            addBlock.indexOf("val current = decode(") < addBlock.indexOf("while (current.any"),
        )
    }

    @Test
    fun `子类重名与空名拒绝逻辑保持不变`() {
        val addBlock = blockAfter(storeSource, "suspend fun add(kind: KeywordKind, label: String)")

        assertTrue("空名没有拒绝", addBlock.contains("if (name.isEmpty()) return null"))
        assertTrue(
            "内置子类重名没有拒绝",
            Regex("""PromptCatalog\.categories\(kind\)\.any \{ it\.label == name \}""").containsMatchIn(addBlock),
        )
        assertTrue(
            "自定义子类重名没有拒绝",
            addBlock.contains("if (current.any { it.label == name }) return@edit"),
        )
        assertTrue("名称仍需裁剪到上限", addBlock.contains("label.trim().take(PromptCatalog.CATEGORY_NAME_MAX)"))
        assertTrue("只有成功新建才回传结果", addBlock.contains("created = PromptCategory(code, name)"))
    }

    @Test
    fun `删除自定义子类只接受 CUSTOM_ 前缀`() {
        val removeBlock = blockAfter(storeSource, "suspend fun remove(kind: KeywordKind, code: String)")

        assertTrue(
            "remove 没有前缀守卫，内置子类可能被删掉",
            removeBlock.contains("if (!code.startsWith(PromptCatalog.CUSTOM_PREFIX)) return"),
        )
        assertTrue("删除应按 code 精确移除", removeBlock.contains("current.filterNot { it.code == code }"))
    }

    // ---------------------------------------------------------------- 工具

    private fun withoutComments(text: String): String =
        text.replace(Regex("""/\*.*?\*/""", setOf(RegexOption.DOT_MATCHES_ALL)), "")
            .replace(Regex("""//.*"""), "")

    /** 从 [signature] 之后第一个 `{` 起做花括号配对，返回包含外层花括号的整块。 */
    private fun blockAfter(text: String, signature: String): String {
        val start = text.indexOf(signature)
        assertTrue("找不到：$signature", start >= 0)
        val open = text.indexOf('{', start)
        assertTrue("$signature 后没有函数体", open >= 0)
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
        throw AssertionError("$signature 的花括号没有闭合")
    }

    private fun source(relativePath: String): String {
        val candidates = listOf(File("."), File("app")).map { it.absoluteFile.normalize() }
        val appDir = candidates.first { File(it, relativePath).isFile }
        return File(appDir, relativePath).readText()
    }
}
