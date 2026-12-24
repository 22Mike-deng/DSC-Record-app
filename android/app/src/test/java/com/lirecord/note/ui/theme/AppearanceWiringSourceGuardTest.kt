package com.lirecord.note.ui.theme

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 外观设置与「导航」工具的接线守卫（Compose/WebView 无法在纯 JVM 渲染，锁关键源码事实）。
 */
class AppearanceWiringSourceGuardTest {

    private val main = code("src/main/java/com/lirecord/note/MainActivity.kt")
    private val appearanceScreen = code("src/main/java/com/lirecord/note/ui/settings/AppearanceScreen.kt")
    private val settings = code("src/main/java/com/lirecord/note/ui/settings/SettingsScreen.kt")
    private val navigation = code("src/main/java/com/lirecord/note/ui/navigation/Navigation.kt")
    private val toolId = code("src/main/java/com/lirecord/note/domain/model/ToolId.kt")
    private val tools = code("src/main/java/com/lirecord/note/ui/tools/ToolsScreen.kt")
    private val navWeb = code("src/main/java/com/lirecord/note/ui/tools/NavWebScreen.kt")
    private val appearanceBackground = code("src/main/java/com/lirecord/note/ui/theme/AppearanceBackground.kt")

    @Test
    fun `根布局监听外观设置并按模式与背景生成配色`() {
        assertTrue(main.contains("appearanceStore.observe()"))
        assertTrue(main.contains("AppearanceColors.buildPalette("))
        assertTrue("配色按当前内置样式计算", main.contains("style = appearance.style,"))
        assertTrue(main.contains("AppearanceColors.scrimColor("))
        assertTrue("遮罩跟着整套外观设置（含样式）走", main.contains("AppearanceColors.scrimColor(appearance, systemDark)"))
        assertTrue(
            "形状令牌由当前样式从样式表取",
            main.contains("val styleTokens = remember(appearance.style) { LiStyles.of(appearance.style) }"),
        )
        assertTrue("配色与形状一起下发给主题", main.contains("LiRecordTheme(colors = palette, style = styleTokens)"))
        assertTrue("有自定义背景时要铺背景层", main.contains("AppBackground("))
        assertTrue("有背景时底色透明露出媒体层", main.contains("background = Color.Transparent"))
        assertTrue("默认样式不叠装饰层", main.contains("if (appearance.style != AppearanceStyle.DEFAULT) {"))
        assertTrue("节日样式在应用之上叠装饰层", main.contains("ThemeStyleDecor("))
        assertTrue("装饰层只覆盖同尺寸，不参与布局", main.contains("modifier = Modifier.matchParentSize()"))
    }

    @Test
    fun `外观设置页提供四种模式 RGB 与图片视频背景`() {
        assertTrue(appearanceScreen.contains("AppearanceMode.entries.forEach"))
        assertTrue(appearanceScreen.contains("store.setMode(mode)"))
        assertTrue(appearanceScreen.contains("store.setCustomColor(previewArgb)"))
        assertTrue(appearanceScreen.contains("store.clearCustomColor()"))
        assertTrue(appearanceScreen.contains("BackgroundKind.IMAGE"))
        assertTrue(appearanceScreen.contains("BackgroundKind.VIDEO"))
        assertTrue(appearanceScreen.contains("store.clearBackground()"))
        assertTrue("选图取持久读权限，重启后背景仍可读", appearanceScreen.contains("takePersistableUriPermission("))
        assertTrue(appearanceScreen.contains("arrayOf(\"image/*\")"))
        assertTrue(appearanceScreen.contains("arrayOf(\"video/*\")"))
        assertTrue(appearanceScreen.contains("RgbSlider("))
        // 背景透明度 / 模糊度
        assertTrue(appearanceScreen.contains("背景透明度"))
        assertTrue(appearanceScreen.contains("背景模糊度"))
        assertTrue(appearanceScreen.contains("store.setBackgroundOpacity(opacity)"))
        assertTrue(appearanceScreen.contains("store.setBackgroundBlur(blur)"))
        assertTrue(appearanceScreen.contains("BackgroundParamSlider("))
    }

    @Test
    fun `外观页四个模块默认只展开主题模式其余收起`() {
        assertTrue(appearanceScreen.contains("var modeExpanded by rememberSaveable { mutableStateOf(true) }"))
        assertTrue(appearanceScreen.contains("var styleExpanded by rememberSaveable { mutableStateOf(false) }"))
        assertTrue(appearanceScreen.contains("var colorExpanded by rememberSaveable { mutableStateOf(false) }"))
        assertTrue(appearanceScreen.contains("var backgroundExpanded by rememberSaveable { mutableStateOf(false) }"))
        assertTrue("旋转不丢展开状态、重进页面回到默认", count(appearanceScreen, "rememberSaveable { mutableStateOf(") >= 4)
        assertEquals("4 个模块各自绑定展开开关", 4, count(appearanceScreen, "onToggle = {"))
        assertTrue("折叠模块有统一实现", appearanceScreen.contains("private fun CollapsibleModule("))
        assertEquals("定义 1 处 + 调用 4 处", 5, count(appearanceScreen, "CollapsibleModule("))
        // 展开/收起动画
        assertTrue(appearanceScreen.contains("AnimatedVisibility("))
        assertTrue(appearanceScreen.contains("enter = expandVertically() + fadeIn()"))
        assertTrue(appearanceScreen.contains("exit = shrinkVertically() + fadeOut()"))
        // 头部整行可点切换，并给出箭头方向
        assertTrue(appearanceScreen.contains(".clickable(onClick = onToggle)"))
        assertTrue(appearanceScreen.contains("Icons.Filled.KeyboardArrowUp"))
        assertTrue(appearanceScreen.contains("Icons.Filled.KeyboardArrowDown"))
        assertTrue(appearanceScreen.contains("if (expanded) \"收起\" else \"展开\""))
        assertTrue("折叠卡片圆角/描边同样跟随样式", appearanceScreen.contains(".liCardBorder(shape)"))
    }

    @Test
    fun `外观页四个模块头部都显示当前值摘要`() {
        assertTrue("主题模式摘要取当前模式名", appearanceScreen.contains("summary = settings.mode.label"))
        assertTrue("内置样式摘要取当前样式名", appearanceScreen.contains("summary = settings.style.label"))
        assertTrue("主题色摘要：未自定义时提示默认", appearanceScreen.contains("\"默认主题色\""))
        assertTrue("自定义色摘要：显示当前十六进制", appearanceScreen.contains("AppearanceColors.argbToHex(previewArgb)"))
        assertTrue("背景摘要：未设置时提示未设置", appearanceScreen.contains("\"未设置\""))
        assertTrue(appearanceScreen.contains("settings.backgroundKind == BackgroundKind.VIDEO -> \"视频背景\""))
        assertTrue("头部渲染摘要文本", appearanceScreen.contains("text = summary"))
        listOf("主题模式", "内置样式（节日主题）", "主题色（RGB 自定义）", "自定义背景（图片或视频）").forEach { title ->
            assertTrue("缺少模块标题：$title", appearanceScreen.contains(title))
        }
    }

    @Test
    fun `外观页提供节日样式选择并按样式令牌预览`() {
        assertTrue(appearanceScreen.contains("AppearanceStyle.entries.forEach { style ->"))
        assertTrue(appearanceScreen.contains("store.setStyle(style)"))
        assertTrue("选中态跟当前样式比对", appearanceScreen.contains("selected = settings.style == style"))
        assertTrue("预览令牌取自样式表", appearanceScreen.contains("tokens = LiStyles.of(style)"))
        assertTrue(
            "预览配色按当前模式/自定义色 + 该样式现算",
            appearanceScreen.contains("palette = AppearanceColors.buildPalette(") &&
                appearanceScreen.contains("mode = settings.mode,") &&
                appearanceScreen.contains("style = style,"),
        )
        assertTrue(appearanceScreen.contains("private fun StyleCard("))
        assertTrue("预览按钮用样式主按钮圆角", appearanceScreen.contains(".clip(RoundedCornerShape(tokens.primaryButtonRadius.dp))"))
        assertTrue("预览卡片用样式卡片圆角", appearanceScreen.contains(".clip(RoundedCornerShape(tokens.cardRadius.dp))"))
        assertTrue("预览按钮描边用样式按钮描边", appearanceScreen.contains("highlightWidth = tokens.buttonBorderWidth.dp"))
        assertTrue("预览卡片描边用样式卡片描边", appearanceScreen.contains("highlightWidth = tokens.cardBorderWidth.dp"))
        assertTrue("切换后给出提示", appearanceScreen.contains("已切换为「") && appearanceScreen.contains("」样式"))
    }

    @Test
    fun `背景层按透明度与模糊度渲染图片和视频`() {
        assertTrue("底层要铺主题底色，防止透明时露黑", appearanceBackground.contains("background(baseColor)"))
        assertTrue(appearanceBackground.contains("backgroundOpacity / AppearanceSettings.OPACITY_MAX.toFloat()"))
        assertTrue(appearanceBackground.contains("alpha(opacity)"))
        assertTrue("图片模糊用 Compose blur", appearanceBackground.contains(".blur(blurDp.dp)"))
        assertTrue("视频透明度改 View alpha", appearanceBackground.contains("target?.alpha = alphaValue"))
        assertTrue("视频模糊用 RenderEffect（Android 12+）", appearanceBackground.contains("RenderEffect.createBlurEffect"))
        assertTrue(appearanceBackground.contains("Build.VERSION.SDK_INT < Build.VERSION_CODES.S"))
    }

    @Test
    fun `设置页入口与导航注册外观页`() {
        assertTrue(settings.contains("onOpenAppearance: () -> Unit"))
        assertTrue(settings.contains("onClick = onOpenAppearance"))
        assertTrue(settings.contains("主题与背景"))
        assertTrue(navigation.contains("const val APPEARANCE = \"appearance\""))
        assertTrue(navigation.contains("composable(Routes.APPEARANCE)"))
        assertTrue(navigation.contains("AppearanceScreen(onBack = { navController.popBackStack() })"))
        assertTrue(navigation.contains("onOpenAppearance = { navController.navigate(Routes.APPEARANCE) }"))
    }

    @Test
    fun `工具枚举新增导航并映射图标与路由`() {
        assertTrue(toolId.contains("NAV( route = \"tool-nav\", title = \"导航\""))
        assertTrue(toolId.contains("defaultIcon = ToolIcon.LINK"))
        assertTrue(tools.contains("ToolIcon.LINK -> Icons.Filled.Explore"))
        assertTrue(navigation.contains("composable(ToolId.NAV.route)"))
        assertTrue(navigation.contains("NavWebScreen(onBack = { navController.popBackStack() })"))
    }

    @Test
    fun `导航页内嵌目标地址并上下各留百分之五屏高`() {
        assertTrue(
            navWeb.contains("const val NAV_HOME_URL = \"https://zcnsfqyezjqk.doubao.link/app/app_17me6dp6z2e\""),
        )
        assertTrue(navWeb.contains("webView.loadUrl(NAV_HOME_URL)"))
        assertTrue(navWeb.contains("private const val NAV_VERTICAL_GAP_RATIO = 0.05f"))
        assertTrue(
            "留白按容器高度的 5% 算，不再用约束高度",
            navWeb.contains("val gap = (height * NAV_VERTICAL_GAP_RATIO).toInt().coerceAtLeast(0)"),
        )
        assertTrue(
            "网页区靠上下 margin 夹到中间，留白才对得上屏幕边缘",
            navWeb.contains("params.topMargin = gap") && navWeb.contains("params.bottomMargin = gap"),
        )
        assertTrue(
            "在测量前就把 margin 调好，不留一帧全屏",
            navWeb.contains("override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int)") &&
                navWeb.contains("super.onMeasure(widthMeasureSpec, heightMeasureSpec)"),
        )
        assertFalse("旧的 Compose padding 方案已移除", navWeb.contains("padding(top = gapDp"))
        assertTrue("只允许 http(s) 站内跳转", navWeb.contains("scheme != \"http\" && scheme != \"https\""))
        assertTrue("加载失败要有重试", navWeb.contains("重新加载") && navWeb.contains("webView.reload()"))
        assertTrue("离开页面释放 WebView", navWeb.contains("webView.destroy()"))
        assertTrue(navWeb.contains("javaScriptEnabled = true"))
        assertTrue(navWeb.contains("domStorageEnabled = true"))
    }

    @Test
    fun `导航返回胶囊初始在底部且可全屏自由拖动`() {
        assertFalse("旧 Compose 胶囊已删除", navWeb.contains("DraggableBackPill"))
        assertTrue("返回胶囊是原生 TextView", navWeb.contains("private fun buildBackPill(): TextView"))
        assertTrue(navWeb.contains("text = \"← 返回应用\""))
        assertTrue("轻点走系统点击链路返回应用", navWeb.contains("pill.setOnClickListener { onBack() }"))
        assertTrue("松手未拖动时主动触发点击", navWeb.contains("v.performClick()"))
        assertTrue("拖动复用触摸监听", navWeb.contains("backPill.setOnTouchListener(DragTouchListener())"))
        assertTrue(navWeb.contains("private inner class DragTouchListener : View.OnTouchListener"))

        assertTrue(navWeb.contains("MotionEvent.ACTION_DOWN"))
        assertTrue(navWeb.contains("MotionEvent.ACTION_MOVE"))
        assertTrue(navWeb.contains("MotionEvent.ACTION_UP"))
        assertTrue(navWeb.contains("MotionEvent.ACTION_CANCEL"))
        assertTrue("按下记 raw 坐标与起点", navWeb.contains("downRawX = event.rawX") && navWeb.contains("startX = v.x"))
        assertTrue("超过 touchSlop 才算拖动", navWeb.contains("if (!dragging && hypot(dx.toDouble(), dy.toDouble()) > touchSlop)"))
        assertTrue("拖动时消费事件，WebView 不会跟着滚", navWeb.contains("if (dragging) moveBackPill(startX + dx, startY + dy)"))
        assertTrue("触摸事件一律自己消费，不漏给 WebView", navWeb.contains("override fun onTouch(v: View, event: MotionEvent): Boolean"))

        assertTrue("横向夹在整屏内", navWeb.contains("val maxX = (width - backPill.width).coerceAtLeast(0).toFloat()"))
        assertTrue("纵向夹在整屏内（不再只在顶部留白带）", navWeb.contains("val maxY = (height - backPill.height).coerceAtLeast(0).toFloat()"))
        assertTrue(navWeb.contains("backPill.x = x.coerceIn(0f, maxX)"))
        assertTrue(navWeb.contains("backPill.y = y.coerceIn(0f, maxY)"))

        assertTrue("初始左边距 12dp", navWeb.contains("private const val NAV_PILL_START_MARGIN_DP = 12"))
        assertTrue("初始底边距 16dp", navWeb.contains("private const val NAV_PILL_BOTTOM_MARGIN_DP = 16"))
        assertTrue(
            "初始 y 由容器高度减胶囊高度再减底边距算出",
            navWeb.contains("y = (height - backPill.height - dp(NAV_PILL_BOTTOM_MARGIN_DP)).toFloat()"),
        )
        assertTrue("胶囊最后加入并置于最上层", navWeb.contains("backPill.bringToFront()"))
    }

    @Test
    fun `导航容器保持透明只让网页区铺白底`() {
        assertTrue("容器本身不铺底，上下 5% 才能露出主题背景", navWeb.contains("setBackgroundColor(Color.TRANSPARENT)"))
        assertTrue("白底只加在 WebView 上", navWeb.contains("webView.setBackgroundColor(Color.WHITE)"))
        assertEquals("该文件里只有这两处 setBackgroundColor", 2, count(navWeb, "setBackgroundColor("))
        assertTrue("容器是原生 FrameLayout", navWeb.contains(") : FrameLayout(context)"))
        assertFalse("不得给容器或根布局铺白/浅色底", navWeb.contains("background = Color.White"))
        assertFalse("也不得套一层白色 Card/Surface", navWeb.contains("Card(") || navWeb.contains("Surface("))
        assertFalse("留白不得靠 padding 把内容顶开（会挡住背景）", navWeb.contains("padding(top ="))
        assertTrue("透明容器撑满整屏", navWeb.contains("modifier = Modifier.fillMaxSize()"))
    }

    @Test
    fun `导航胶囊首次布局落到底部之后只夹紧不重置`() {
        assertTrue(navWeb.contains("private var pillPlaced = false"))
        assertTrue(
            "布局完成后才定位胶囊，这时才拿到真实容器尺寸",
            navWeb.contains("override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int)") &&
                navWeb.contains("super.onLayout(changed, left, top, right, bottom)") &&
                navWeb.contains("settleBackPill()"),
        )
        assertTrue("容器没有有效尺寸不落位，避免停在 (0,0)", navWeb.contains("if (width <= 0 || height <= 0) return"))
        assertTrue(navWeb.contains("if (backPill.width <= 0 || backPill.height <= 0) return"))
        assertTrue("首次落位只做一次", navWeb.contains("if (!pillPlaced) {") && navWeb.contains("pillPlaced = true"))
        assertTrue("之后按用户拖到的位置夹回可见范围", navWeb.contains("moveBackPill(backPill.x, backPill.y)"))
        assertTrue("用 translation 移动，不触发重新布局", navWeb.contains("backPill.x = x.coerceIn(0f, maxX)"))
        assertFalse("旧的顶部留白带高度算法彻底移除", navWeb.contains("bandHeightPx") || navWeb.contains("bandPx"))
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

    // 归一化源码：去掉行首的 KDoc 块注释与多余空白，避免注释里的字眼误命中。
    // 只剥「行首起始」的块注释：源码字符串里也有斜杠加星号的写法（图片选择器的 MIME 过滤器），
    // 盲目按斜杠星号到星号斜杠匹配会把两个注释之间的整段代码一起吃掉。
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
