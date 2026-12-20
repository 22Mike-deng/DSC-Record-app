package com.lirecord.note.ui.components

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 底部抽屉 [SheetDialog] / [ActionSheet] 的布局守卫（1.2.4）。
 *
 * 共享抽屉在 Compose 里渲染，纯 JVM 单测跑不到，因此按项目既有约定锁源码事实：
 * - 面板固定占屏幕 50% 高度（`.fillMaxHeight(0.5f)`），小屏 / 大字体下不再被底部裁掉；
 * - 标题单行省略并让出宽度给关闭按钮（`maxLines = 1` + `TextOverflow.Ellipsis` + `weight(1f)`）；
 * - 标题以下的内容区 `weight(1f)` 占满剩余空间并可上下滚动，最后一项不被截断；
 * - `ActionSheet` 仍复用 `SheetDialog`，且点击先 `onDismiss()` 再执行 `action.onClick()`。
 */
class SheetDialogSourceGuardTest {

    private val dialogsRaw = source("src/main/java/com/lirecord/note/ui/components/Dialogs.kt")
    private val sheetRaw: String by lazy { blockAt(dialogsRaw, dialogsRaw.indexOf("fun SheetDialog(")) }
    private val sheet = norm(sheetRaw)
    /** 去掉全部空白后的源码，用于跨行链式调用的断言。 */
    private val sheetCompact = sheetRaw.replace(Regex("""\s+"""), "")
    private val actionSheetRaw: String by lazy { blockAt(dialogsRaw, dialogsRaw.indexOf("fun ActionSheet(")) }
    private val actionSheet = norm(actionSheetRaw)

    // ---------------------------------------------------------------- 面板高度

    @Test
    fun `抽屉面板固定占屏幕一半高度`() {
        assertTrue(
            "面板缺少固定半屏高度，长内容仍会把面板顶出屏幕或只剩一小截",
            sheet.contains(".fillMaxHeight(0.5f)"),
        )
        assertTrue(
            "面板底部对齐不能丢，否则半屏面板会跑到屏幕中间",
            sheet.contains(".align(Alignment.BottomCenter)"),
        )
        assertTrue(sheet.contains(".fillMaxWidth()"))
        assertTrue("键盘避让不应被移除", sheet.contains(".imePadding()"))
        assertFalse("面板不应再靠内容撑高（固定半屏）", sheet.contains("heightIn("))
    }

    @Test
    fun `抽屉内部列占满面板并保留导航条与内边距`() {
        assertTrue(
            "内部 Column 不占满面板，weight(1f) 的内容区就没有可分配高度",
            sheetCompact.contains(".fillMaxSize().navigationBarsPadding().padding(horizontal=20.dp,vertical=16.dp)"),
        )
    }

    // ---------------------------------------------------------------- 标题

    @Test
    fun `标题单行省略不挤掉关闭按钮`() {
        assertTrue("标题未限制单行，长标题会把关闭按钮挤走", sheet.contains("maxLines = 1"))
        assertTrue("标题超出时应省略号截断", sheet.contains("overflow = TextOverflow.Ellipsis"))
        assertTrue(
            "标题必须 weight(1f) 让出关闭按钮的位置",
            sheet.contains("modifier = Modifier.weight(1f)"),
        )
        assertTrue("关闭按钮应仍在标题行内", sheet.contains("LiIconButton(onClick = onDismiss, contentDescription = \"关闭\")"))
        assertTrue("标题行应两端排布", sheet.contains("horizontalArrangement = Arrangement.SpaceBetween"))
    }

    // ---------------------------------------------------------------- 可滚内容区

    @Test
    fun `内容区占满剩余高度并可上下滚动`() {
        assertTrue(
            "内容区未占满剩余高度，面板留白且滚动失效",
            sheetCompact.contains(".weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())"),
        )
        assertTrue(
            "内容区仍是 content() 槽位，ActionSheet 与各页面子弹项不用改",
            sheet.contains("content()"),
        )
        assertTrue(
            "最后一个操作项后面应留 8dp 间距，贴着底部不会被圆角切掉",
            Regex("""content\(\) Spacer\(Modifier\.height\(8\.dp\)\)""").containsMatchIn(sheet),
        )
    }

    @Test
    fun `只有内容区滚动而标题行固定`() {
        // 标题行在滚动区之前：滚动区里只应出现一次 verticalScroll
        assertEquals(
            "抽屉内应只有内容区一处滚动",
            1,
            Regex("""verticalScroll\(rememberScrollState\(\)\)""").findAll(sheet).count(),
        )
        assertTrue(
            "滚动区必须排在标题行之后，标题不随内容滚走",
            sheet.indexOf("LiIconButton(onClick = onDismiss") < sheet.indexOf("verticalScroll(rememberScrollState())"),
        )
    }

    // ---------------------------------------------------------------- ActionSheet

    @Test
    fun `ActionSheet 仍复用 SheetDialog 且只有它一个调用方`() {
        assertTrue(
            "ActionSheet 必须继续走 SheetDialog，否则各页面抽屉高度不一致",
            actionSheet.contains("SheetDialog(title = title, onDismiss = onDismiss)"),
        )
        val mainDir = File(appDir(), "src/main/java")
        val callers = mainDir.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .filter { it.readText().contains("SheetDialog(") }
            .map { it.name }
            .toSet()
        assertEquals("SheetDialog 应只由 ActionSheet 复用（弹窗实现集中在 Dialogs.kt）", setOf("Dialogs.kt"), callers)
    }

    @Test
    fun `点击操作项仍先关闭再执行动作`() {
        val clickBlock = blockAt(actionSheetRaw, actionSheetRaw.indexOf(".clickable {"))
        val dismissAt = clickBlock.indexOf("onDismiss()")
        val actionAt = clickBlock.indexOf("action.onClick()")
        assertTrue("点击操作项不再调用 onDismiss", dismissAt >= 0)
        assertTrue("点击操作项不再执行 action.onClick()", actionAt >= 0)
        assertTrue("必须先关闭抽屉再执行动作", dismissAt < actionAt)
        assertTrue("操作项仍要可点击", actionSheet.contains("actions.forEach { action ->"))
    }

    // ---------------------------------------------------------------- 工具

    private fun appDir(): File {
        val candidates = listOf(File("."), File("app")).map { it.absoluteFile.normalize() }
        return candidates.first { File(it, "src/main/java").isDirectory }
    }

    private fun source(relativePath: String): String = File(appDir(), relativePath).readText()

    private fun norm(text: String): String = text.replace(Regex("""\s+"""), " ").trim()

    /** 从 [signatureIndex] 之后第一个 `{` 起做花括号配对，返回包含外层花括号的整块。 */
    private fun blockAt(text: String, signatureIndex: Int): String {
        assertTrue("找不到要截取的函数：$signatureIndex", signatureIndex >= 0)
        val open = text.indexOf('{', signatureIndex)
        assertTrue("函数缺少花括号体", open >= 0)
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
