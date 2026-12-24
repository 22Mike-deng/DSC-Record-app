package com.lirecord.note.ui.theme

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 外观设置与「导航」工具的接线守卫（Compose/WebView 无法在纯 JVM 渲染，锁关键源码事实）。
 */
class AppearanceWiringSourceGuardTest {

    private val main = norm(source("src/main/java/com/lirecord/note/MainActivity.kt"))
    private val appearanceScreen = norm(source("src/main/java/com/lirecord/note/ui/settings/AppearanceScreen.kt"))
    private val settings = norm(source("src/main/java/com/lirecord/note/ui/settings/SettingsScreen.kt"))
    private val navigation = norm(source("src/main/java/com/lirecord/note/ui/navigation/Navigation.kt"))
    private val toolId = norm(source("src/main/java/com/lirecord/note/domain/model/ToolId.kt"))
    private val tools = norm(source("src/main/java/com/lirecord/note/ui/tools/ToolsScreen.kt"))
    private val navWeb = norm(source("src/main/java/com/lirecord/note/ui/tools/NavWebScreen.kt"))
    private val appearanceBackground = norm(source("src/main/java/com/lirecord/note/ui/theme/AppearanceBackground.kt"))

    @Test
    fun `根布局监听外观设置并按模式与背景生成配色`() {
        assertTrue(main.contains("appearanceStore.observe()"))
        assertTrue(main.contains("AppearanceColors.buildPalette("))
        assertTrue(main.contains("AppearanceColors.scrimColor("))
        assertTrue(main.contains("LiRecordTheme(colors = palette)"))
        assertTrue("有自定义背景时要铺背景层", main.contains("AppBackground("))
        assertTrue("有背景时底色透明露出媒体层", main.contains("background = Color.Transparent"))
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
    fun `导航页内嵌目标地址并上下各留 5% 间距`() {
        assertTrue(
            navWeb.contains("const val NAV_HOME_URL = \"https://zcnsfqyezjqk.doubao.link/app/app_17me6dp6z2e\""),
        )
        assertTrue(navWeb.contains("webView.loadUrl(NAV_HOME_URL)"))
        assertTrue(navWeb.contains("private const val NAV_VERTICAL_GAP_RATIO = 0.05f"))
        assertTrue(navWeb.contains("val bandPx = constraints.maxHeight * NAV_VERTICAL_GAP_RATIO"))
        assertTrue(navWeb.contains("padding(top = gapDp, bottom = gapDp)"))
        assertTrue("只允许 http(s) 站内跳转", navWeb.contains("scheme != \"http\" && scheme != \"https\""))
        assertTrue("加载失败要有重试", navWeb.contains("重新加载") && navWeb.contains("webView.reload()"))
        assertTrue("离开页面释放 WebView", navWeb.contains("webView.destroy()"))
        assertTrue(navWeb.contains("javaScriptEnabled = true"))
        assertTrue(navWeb.contains("domStorageEnabled = true"))
    }

    @Test
    fun `导航返回按钮位于顶部留白带内且可自由拖动`() {
        assertTrue(navWeb.contains("DraggableBackPill("))
        assertTrue(navWeb.contains("bandHeightPx = bandPx"))
        assertTrue(navWeb.contains("text = \"返回应用\""))
        assertTrue(navWeb.contains("clickable(onClick = onBack)"))
        assertTrue("拖动用 detectDragGestures", navWeb.contains("detectDragGestures {"))
        assertTrue("横向夹在屏宽内", navWeb.contains("(position.x + dragAmount.x).coerceIn(0f, maxX)"))
        assertTrue("纵向夹在顶部留白带内", navWeb.contains("(position.y + dragAmount.y).coerceIn(0f, maxY)"))
        assertTrue(navWeb.contains("(bandHeightPx - pillSize.height).coerceAtLeast(0f)"))
        assertTrue(navWeb.contains(".offset { IntOffset(position.x.roundToInt(), position.y.roundToInt()) }"))
    }

    private fun norm(text: String): String = text.replace(Regex("""\s+"""), " ").trim()

    private fun source(relativePath: String): String {
        val candidates = listOf(File("."), File("app")).map { it.absoluteFile.normalize() }
        val appDir = candidates.first { File(it, relativePath).isFile }
        return File(appDir, relativePath).readText()
    }
}
