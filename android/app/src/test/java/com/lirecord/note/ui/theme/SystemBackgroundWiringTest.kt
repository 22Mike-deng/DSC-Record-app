package com.lirecord.note.ui.theme

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 系统内置背景的接线守卫（Compose 无法在纯 JVM 渲染，锁关键源码事实）：
 * 映射表、根布局渲染分支、外观页的缩略图选择与预览。
 */
class SystemBackgroundWiringTest {

    private val systemBackgrounds = source("src/main/java/com/lirecord/note/ui/theme/SystemBackgrounds.kt")
    private val appearanceBackground = source("src/main/java/com/lirecord/note/ui/theme/AppearanceBackground.kt")
    private val appearanceScreen = source("src/main/java/com/lirecord/note/ui/settings/AppearanceScreen.kt")

    @Test
    fun `系统背景映射表把 001 到 005 映射到对应 drawable`() {
        assertTrue(systemBackgrounds.contains("val systemBackgroundDrawables: Map<String, Int> = mapOf("))
        listOf("001", "002", "003", "004", "005").forEach { code ->
            assertTrue(
                "缺少映射：$code -> R.drawable.sys_bg_$code",
                systemBackgrounds.contains("\"$code\" to R.drawable.sys_bg_$code"),
            )
        }
        assertTrue(
            "需要空安全查询函数",
            systemBackgrounds.contains("fun systemBackgroundDrawable(code: String?): Int? = code?.let(systemBackgroundDrawables::get)"),
        )
    }

    @Test
    fun `背景层对系统背景走 painterResource 并保留透明度与模糊`() {
        assertTrue("系统背景按编码查资源", appearanceBackground.contains("systemBackgroundDrawable(settings.systemBackgroundCode)"))
        assertTrue("系统背景用 painterResource 加载包内图", appearanceBackground.contains("painter = painterResource(systemRes)"))
        assertTrue("系统背景用 Image 渲染", appearanceBackground.contains("Image("))
        assertTrue("自定义图片仍走 AsyncImage", appearanceBackground.contains("AsyncImage("))
        assertTrue("透明度仍作用在媒体层", appearanceBackground.contains(".alpha(opacity)"))
        assertTrue("模糊仍作用在媒体层", appearanceBackground.contains(".blur(blurDp.dp)"))
        assertTrue("裁剪铺满语义不变", appearanceBackground.contains("contentScale = ContentScale.Crop"))
        assertFalse("背景层不应处理持久化权限", appearanceBackground.contains("persistReadPermission"))
    }

    @Test
    fun `外观页提供系统背景缩略图选择预览与摘要`() {
        assertTrue("模块内新增系统背景小标题", appearanceScreen.contains("\"系统背景\""))
        assertTrue("给出免权限离线说明", appearanceScreen.contains("内置 5 张，点击切换；无需选图与存储权限，离线可用"))
        assertTrue("缩略图横向列表", appearanceScreen.contains("LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp))"))
        assertTrue("按编码表遍历", appearanceScreen.contains("items(SystemBackgrounds.codes)"))
        assertTrue("按编码取资源", appearanceScreen.contains("systemBackgroundDrawable(code)"))
        assertTrue("点击写入系统背景 URI", appearanceScreen.contains("SystemBackgrounds.uriFor(code)"))
        assertTrue("点击复用同一背景写入方法", appearanceScreen.contains("store.setBackground("))
        assertTrue("点击给出提示", appearanceScreen.contains("已设置系统背景"))
        assertTrue("选中态按编码比对", appearanceScreen.contains("val selected = settings.systemBackgroundCode == code"))
        assertTrue("选中边框用主色", appearanceScreen.contains("if (selected) colors.primary else colors.line"))
        assertTrue("缩略图用包内资源", appearanceScreen.contains("painter = painterResource(resId)"))
        assertTrue("预览区也支持系统背景", appearanceScreen.contains("painter = painterResource(systemRes)"))
        assertTrue("预览文案标明系统背景", appearanceScreen.contains("\"当前：系统背景 \$systemCode\""))
        assertTrue(
            "折叠摘要显示系统背景编码",
            appearanceScreen.contains(
                "settings.systemBackgroundCode != null -> \"系统背景 \${settings.systemBackgroundCode}\"",
            ),
        )
        // 既有字面量保持不动（AppearanceWiringSourceGuardTest 依赖）
        assertTrue(appearanceScreen.contains("arrayOf(\"image/*\")"))
        assertTrue(appearanceScreen.contains("arrayOf(\"video/*\")"))
        assertTrue(appearanceScreen.contains("takePersistableUriPermission("))
        assertTrue(appearanceScreen.contains("settings.backgroundKind == BackgroundKind.VIDEO -> \"视频背景\""))
    }

    @Test
    fun `系统背景选择不走系统选择器也不申请权限`() {
        // 取出 LazyRow 内点击回调所在的小片段，确认只调用 setBackground 与提示
        val start = appearanceScreen.indexOf("items(SystemBackgrounds.codes)")
        assertTrue("找不到系统背景列表", start >= 0)
        val end = appearanceScreen.indexOf("if (settings.hasCustomBackground) {", start)
        assertTrue("找不到系统背景区块结尾", end > start)
        val block = appearanceScreen.substring(start, end)
        assertFalse("系统背景点击不得调用图片选择器", block.contains("imagePicker"))
        assertFalse("系统背景点击不得调用视频选择器", block.contains("videoPicker"))
        assertFalse("系统背景点击不得申请持久化权限", block.contains("persistReadPermission"))
        assertFalse("系统背景点击不得弹系统文档选择器", block.contains("launch("))
        assertTrue("系统背景点击走背景写入", block.contains("store.setBackground("))
        assertTrue("系统背景点击给提示", block.contains("已设置系统背景 \$code"))
    }

    // ---- 测试工具 ----

    private fun source(relativePath: String): String {
        val candidates = listOf(File("."), File("app")).map { it.absoluteFile.normalize() }
        val appDir = candidates.first { File(it, relativePath).isFile }
        return File(appDir, relativePath).readText()
    }
}
