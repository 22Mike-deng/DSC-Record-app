package com.lirecord.note.ui.theme

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 内置样式（节日主题）的系统级接线守卫：形状令牌下发、按钮/卡片/首页渐变接入、
 * 装饰层不拦触控、DataStore 键独立（Compose 无法在纯 JVM 渲染，锁源码事实）。
 */
class StyleWiringSourceGuardTest {

    private val theme = code("src/main/java/com/lirecord/note/ui/theme/Theme.kt")
    private val liStyle = code("src/main/java/com/lirecord/note/ui/theme/LiStyle.kt")
    private val styleDecor = code("src/main/java/com/lirecord/note/ui/theme/StyleDecor.kt")
    private val common = code("src/main/java/com/lirecord/note/ui/components/Common.kt")
    private val recordItems = code("src/main/java/com/lirecord/note/ui/components/RecordItems.kt")
    private val management = code("src/main/java/com/lirecord/note/ui/components/Management.kt")
    private val skillCard = code("src/main/java/com/lirecord/note/ui/skills/SkillCard.kt")
    private val promptLibrary = code("src/main/java/com/lirecord/note/ui/wordcloud/PromptLibraryScreen.kt")
    private val tools = code("src/main/java/com/lirecord/note/ui/tools/ToolsScreen.kt")
    private val settings = code("src/main/java/com/lirecord/note/ui/settings/SettingsScreen.kt")
    private val home = code("src/main/java/com/lirecord/note/ui/home/HomeScreen.kt")
    private val collection = code("src/main/java/com/lirecord/note/ui/collection/CollectionScreen.kt")
    private val store = code("src/main/java/com/lirecord/note/data/local/datastore/AppearanceStore.kt")

    @Test
    fun `主题同时下发配色与样式令牌`() {
        assertTrue(theme.contains("style: LiStyle = LocalLiStyle.current"))
        assertTrue(theme.contains("LocalLiColors provides colors"))
        assertTrue("配色与形状一起 provide，切样式时全页同步", theme.contains("LocalLiStyle provides style"))
    }

    @Test
    fun `样式令牌表可空安全回落默认并统一卡片形状`() {
        assertTrue(liStyle.contains("val LocalLiStyle = staticCompositionLocalOf { LiStyles.of(AppearanceStyle.DEFAULT) }"))
        assertTrue(liStyle.contains("fun of(style: AppearanceStyle): LiStyle = when (style) {"))
        assertTrue(liStyle.contains("AppearanceStyle.DEFAULT -> Default"))
        assertTrue(liStyle.contains("AppearanceStyle.WINTER_SOLSTICE -> WinterSolstice"))
        assertTrue(liStyle.contains("AppearanceStyle.CHRISTMAS -> Christmas"))
        assertTrue(
            "卡片圆角统一走令牌",
            liStyle.contains("fun liCardShape(): RoundedCornerShape = RoundedCornerShape(LocalLiStyle.current.cardRadius.dp)"),
        )
        assertTrue("描边读取样式令牌", liStyle.contains("val style = LocalLiStyle.current"))
        assertTrue("高亮态优先于样式描边", liStyle.contains("val width = if (highlight != null) highlightWidth else style.cardBorderWidth.dp"))
        assertTrue("样式没给描边色时回落线条色", liStyle.contains("val color = highlight ?: style.cardBorderColor ?: colors.line"))
        assertTrue("宽度为 0 时不画边框", liStyle.contains("return if (width <= 0.dp) this else border(width, color, shape)"))
    }

    @Test
    fun `主次按钮的圆角与描边跟随内置样式`() {
        val primary = between(common, "fun PrimaryButton(", "fun SecondaryButton(")
        assertTrue("主按钮要读样式令牌", primary.contains("val style = LocalLiStyle.current"))
        assertTrue("主按钮圆角取样式主按钮圆角", primary.contains("shape = RoundedCornerShape(style.primaryButtonRadius.dp)"))
        assertTrue("只有节日样式才加按钮描边", primary.contains("border = style.buttonBorderWidth.takeIf { it > 0f }?.let { width ->"))
        assertTrue(
            "主按钮描边色取样式，缺失时用主色前景兜底",
            primary.contains("BorderStroke(width.dp, style.buttonBorderColor ?: colors.onPrimary.copy(alpha = 0.6f))"),
        )

        val secondary = between(common, "fun SecondaryButton(", "fun SectionHeading(")
        assertTrue("次按钮要读样式令牌", secondary.contains("val style = LocalLiStyle.current"))
        assertTrue("次按钮圆角取样式次按钮圆角", secondary.contains("shape = RoundedCornerShape(style.secondaryButtonRadius.dp)"))
        assertTrue("次按钮描边缺失时回落线条色", secondary.contains("BorderStroke(width.dp, style.buttonBorderColor ?: colors.line)"))
    }

    @Test
    fun `列表卡片与详情卡片都接上样式圆角与描边`() {
        assertTrue("图片/视频/文字三类记录卡片都要走样式圆角", count(recordItems, "val shape = liCardShape()") >= 3)
        assertTrue("三类记录卡片都要走样式描边", count(recordItems, ".liCardBorder(shape)") >= 3)
        assertTrue("管理页（分类专辑等）卡片走样式", count(management, ".liCardBorder(shape)") >= 2)
        assertTrue("Skills 卡片走样式", skillCard.contains("val cardShape = liCardShape()") && skillCard.contains(".liCardBorder(cardShape)"))
        assertTrue(
            "提示词卡片走样式",
            promptLibrary.contains("val cardShape = liCardShape()") && promptLibrary.contains("Modifier.liCardBorder(cardShape)"),
        )
        assertTrue(
            "提示词多选选中态走 liCardBorder 的 highlight 通道且保持 1dp（1.3.1 观感）",
            promptLibrary.contains("Modifier.liCardBorder(cardShape, highlight = colors.primary, highlightWidth = 1.dp)"),
        )
        assertFalse("提示词卡片不再自写 border(...)", promptLibrary.contains("Modifier.border("))
        assertTrue("工具卡片走样式", tools.contains("val shape = liCardShape()") && tools.contains(".liCardBorder(shape)"))
        assertTrue(
            "工具卡片默认样式保持 1.3.1 的 20dp 圆角，节日样式才跟随 liCardShape（冬至 18 / 圣诞 14）",
            tools.contains("if (LocalLiStyle.current.style == AppearanceStyle.DEFAULT) RoundedCornerShape(20.dp) else base"),
        )
        assertTrue("设置页卡片走样式", count(settings, ".liCardBorder(") >= 2)
        assertTrue("设置页卡片圆角", settings.contains("val privacyShape = liCardShape()") && settings.contains("val shape = liCardShape()"))
    }

    @Test
    fun `首页与分类专辑头部渐变跟随内置样式且默认保持紫色`() {
        // 首页创作库：默认紫 → 节日 heroGradient，不再写死
        assertTrue(home.contains("val style = LocalLiStyle.current"))
        assertTrue(home.contains("Brush.linearGradient(style.heroGradient)"))
        assertFalse("首页渐变不再写死默认紫色", home.contains("Color(0xFF7B6BFF)"))

        // 分类专辑 / 词云库头部：默认保留 1.3.1 的紫 / 深紫，节日样式改用 heroGradient
        assertTrue(collection.contains("val style = LocalLiStyle.current"))
        assertTrue(
            "默认样式仍用原来的紫 / 深紫渐变",
            collection.contains("if (style.style == AppearanceStyle.DEFAULT) {") &&
                collection.contains("listOf(Color(0xFF3A3163), Color(0xFF241F3D))") &&
                collection.contains("listOf(Color(0xFF7B6BFF), Color(0xFF5B4DE0))"),
        )
        assertTrue("节日样式用该样式的 hero 渐变（冬至暖金 / 圣诞红绿）", collection.contains("style.heroGradient"))
        assertTrue("渐变交给 Brush.linearGradient", collection.contains("Brush.linearGradient(gradient)"))
    }

    @Test
    fun `节日装饰层默认直接返回且不拦截触控`() {
        assertTrue("默认样式不画任何东西，零开销", styleDecor.contains("if (style == AppearanceStyle.DEFAULT) return"))
        assertTrue(styleDecor.contains("AppearanceStyle.CHRISTMAS -> drawChristmasDecor()"))
        assertTrue(styleDecor.contains("AppearanceStyle.WINTER_SOLSTICE -> drawWinterGlowDecor()"))
        assertTrue("装饰层用 Canvas 自绘", styleDecor.contains("Canvas(modifier = modifier.fillMaxSize())"))
        listOf(
            "pointerInput",
            "clickable",
            "combinedClickable",
            "draggable",
            "detectTapGestures",
            "detectDragGestures",
            "OnTouchListener",
        ).forEach { gesture ->
            assertFalse("装饰层只画图，不能挂手势：$gesture", styleDecor.contains(gesture))
        }
        assertFalse("装饰层不得铺底色，否则盖住页面", styleDecor.contains(".background("))
        assertFalse("装饰层不得吃掉点击", styleDecor.contains("addView(") || styleDecor.contains("AndroidView("))
    }

    @Test
    fun `样式独立存 DataStore 且清理背景不动样式`() {
        assertTrue(store.contains("val KeyStyle = stringPreferencesKey(\"appearance_style\")"))
        assertTrue("读取时按存储值还原样式", store.contains("style = AppearanceStyle.fromStored(preferences[KeyStyle])"))
        assertTrue(
            "setStyle 只写样式键",
            store.contains("suspend fun setStyle(style: AppearanceStyle) { context.appearanceDataStore.edit { it[KeyStyle] = style.name } }"),
        )

        val clearBackground = between(store, "suspend fun clearBackground()", "suspend fun setBackgroundOpacity(")
        assertFalse("移除自定义背景不得顺带清掉样式", clearBackground.contains("KeyStyle"))
        assertFalse("移除自定义背景不得动主题模式", clearBackground.contains("KeyMode"))
        assertFalse("移除自定义背景不得动自定义主题色", clearBackground.contains("KeyColor"))
        assertTrue(clearBackground.contains("it.remove(KeyBackgroundUri)"))
        assertTrue(clearBackground.contains("it.remove(KeyBackgroundKind)"))

        val clearCustomColor = between(store, "suspend fun clearCustomColor()", "suspend fun setBackground(")
        assertFalse("清自定义主题色不得清样式", clearCustomColor.contains("KeyStyle"))
    }

    // ---- 测试工具 ----

    private fun count(text: String, snippet: String): Int {
        var found = 0
        var index = text.indexOf(snippet)
        while (index >= 0) {
            found += 1
            index = text.indexOf(snippet, index + snippet.length)
        }
        return found
    }

    private fun between(text: String, start: String, end: String): String {
        val from = text.indexOf(start)
        assertTrue("源码里找不到起点：$start", from >= 0)
        val to = text.indexOf(end, from + start.length)
        assertTrue("源码里找不到终点：$end", to > from)
        return text.substring(from, to)
    }

    // 归一化源码：只剥行首起始的 KDoc 块注释（源码字符串里也有斜杠加星号的写法，盲目匹配会吃掉代码），再压缩空白。
    private fun code(relativePath: String): String {
        val kdoc = Regex("""(?ms)^[ \t]*/\*.*?\*/""")
        val raw = source(relativePath).replace(kdoc, " ")
        return raw.replace(Regex("""\s+"""), " ").trim()
    }

    private fun source(relativePath: String): String {
        val candidates = listOf(File("."), File("app")).map { it.absoluteFile.normalize() }
        val appDir = candidates.first { File(it, relativePath).isFile }
        return File(appDir, relativePath).readText()
    }
}
