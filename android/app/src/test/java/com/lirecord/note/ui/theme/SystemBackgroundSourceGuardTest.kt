package com.lirecord.note.ui.theme

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 系统内置背景的源码守卫补充（QA 独立验证，Compose 无法在纯 JVM 渲染）：
 * 锁「渲染分支顺序与 modulator 复用」「外观页区块位置 / 选中态 / 文案 / 不弹选择器」
 * 「DataStore 不新增 key、clearBackground 仍清 4 个背景键」这些一改就会悄悄坏掉的事实。
 */
class SystemBackgroundSourceGuardTest {

    private val rawBackground = raw(BACKGROUND)
    private val rawScreen = raw(SCREEN)
    private val rawStore = raw(STORE)
    private val rawDrawables = raw(DRAWABLES)

    private val codeBackground = collapse(rawBackground)
    private val codeScreen = collapse(rawScreen)
    private val codeStore = collapse(rawStore)

    // ---- 渲染层：IMAGE 分支先系统资源、后 AsyncImage，二者复用同一个 mediaModifier ----

    @Test
    fun `系统背景分支在 AsyncImage 之前且复用同一 mediaModifier`() {
        val imageBranch = codeBackground.substringAfter("BackgroundKind.IMAGE -> {")
            .substringBefore("BackgroundKind.VIDEO ->")
        assertTrue("IMAGE 分支不应为空（取不到说明兼容层被改写）", imageBranch.isNotBlank())

        assertTrue(
            "IMAGE 分支按编码查包内资源",
            imageBranch.contains("val systemRes = systemBackgroundDrawable(settings.systemBackgroundCode)"),
        )
        val sysIndex = imageBranch.indexOf("if (systemRes != null) {")
        val imageIndex = imageBranch.indexOf("painter = painterResource(systemRes)")
        val asyncIndex = imageBranch.indexOf("AsyncImage(")
        assertTrue("系统资源命中时先走系统分支", sysIndex >= 0)
        assertTrue("系统分支必须在 AsyncImage 之前", imageIndex > sysIndex)
        assertTrue("AsyncImage 只能是兜底分支", asyncIndex > imageIndex)
        assertTrue("系统分支与兜底分支之间要有 else", imageBranch.contains("} else {"))

        assertTrue(
            "系统背景用 Image + painterResource 裁切铺满，并复用 mediaModifier",
            imageBranch.contains(
                "Image( painter = painterResource(systemRes), contentDescription = null, " +
                    "contentScale = ContentScale.Crop, modifier = mediaModifier, )",
            ),
        )
        assertTrue(
            "自定义图片仍走 AsyncImage 且复用同一个 mediaModifier",
            imageBranch.contains(
                "AsyncImage( model = uri, contentDescription = null, " +
                    "contentScale = ContentScale.Crop, modifier = mediaModifier, )",
            ),
        )
        assertEquals(
            "mediaModifier 只能被这两处媒体视图使用（多一处说明有人另起了一套透明/模糊）",
            2,
            count(imageBranch, "modifier = mediaModifier"),
        )
        assertTrue("模糊半径>0 时叠加 blur", imageBranch.contains("Modifier.fillMaxSize().alpha(opacity).blur(blurDp.dp)"))
        assertTrue("模糊半径=0 时只设 alpha", imageBranch.contains("Modifier.fillMaxSize().alpha(opacity)"))
        assertTrue("系统分支不得引入新的图片加载器", !imageBranch.substring(sysIndex, asyncIndex).contains("AsyncImage"))
    }

    @Test
    fun `VIDEO 与遮罩底色分支保持原样`() {
        val videoBranch = codeBackground.substringAfter("BackgroundKind.VIDEO ->")
            .substringBefore("null -> Unit")
        assertTrue(
            "视频分支参数不变",
            videoBranch.contains(
                "VideoBackground( uri = uri, alpha = opacity, blurRadiusDp = blurDp, modifier = Modifier.fillMaxSize(), )",
            ),
        )
        assertFalse("视频分支不得被系统背景逻辑污染", videoBranch.contains("systemBackgroundDrawable"))
        assertFalse("视频分支不得读包内静态图", videoBranch.contains("painterResource"))
        assertFalse("视频分支不得改走 Coil", videoBranch.contains("AsyncImage"))
        assertTrue("未知类型仍空实现", codeBackground.contains("null -> Unit"))
        assertTrue("有背景时才铺背景层", codeBackground.contains("if (!settings.hasCustomBackground) return"))
        assertTrue("底层仍铺主题底色", codeBackground.contains("background(baseColor)"))
        assertTrue("最上层遮罩不变", codeBackground.contains("Box(modifier = Modifier.fillMaxSize().background(scrimColor))"))
        assertTrue("透明度仍按 OPACITY_MAX 归一", codeBackground.contains("backgroundOpacity / AppearanceSettings.OPACITY_MAX.toFloat()"))
        assertEquals("全文件只保留一处 AsyncImage（自定义图片兜底）", 1, count(rawBackground, "AsyncImage("))
        assertFalse("背景层不得申请持久读权限", rawBackground.contains("takePersistableUriPermission"))
    }

    // ---- 外观页：区块位置、5 张缩略图、选中态、点击只写背景 ----

    @Test
    fun `系统背景区块在原按钮下方 参数滑块上方且按编码表遍历`() {
        val idxPickImage = rawScreen.indexOf("text = \"选择图片\"")
        val idxPickVideo = rawScreen.indexOf("text = \"选择视频\"")
        val idxTitle = rawScreen.indexOf("text = \"系统背景\"")
        val idxHint = rawScreen.indexOf("内置 5 张，点击切换；无需选图与存储权限，离线可用")
        val idxRow = rawScreen.indexOf("LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp))")
        val idxParams = rawScreen.indexOf("if (settings.hasCustomBackground) {")
        listOf(idxPickImage, idxPickVideo, idxTitle, idxHint, idxRow, idxParams).forEach {
            assertTrue("关键区块定位失败", it >= 0)
        }
        assertTrue("系统背景小标题应在图片/视频按钮下方", idxTitle > idxPickVideo && idxPickVideo > idxPickImage)
        assertTrue("说明文案紧跟小标题", idxHint > idxTitle)
        assertTrue("缩略图列表在说明文案下方", idxRow > idxHint)
        assertTrue("透明度/模糊度/移除仍在系统背景列表之后（系统背景同样可用）", idxParams > idxRow)
        assertTrue("按编码表顺序遍历 5 张", codeScreen.contains("items(SystemBackgrounds.codes) { code ->"))
        assertTrue("按编码取资源并判空", codeScreen.contains("val resId = systemBackgroundDrawable(code) if (resId != null) {"))
    }

    @Test
    fun `缩略图为 5 张 56x76dp 圆角 10dp 缩略图并有选中态`() {
        val block = normalizedSystemBlock()
        assertTrue("选中态按系统背景编码比对", block.contains("val selected = settings.systemBackgroundCode == code"))
        assertTrue("缩略图 56x76dp", block.contains("size(width = 56.dp, height = 76.dp)"))
        assertTrue("缩略图圆角 10dp", block.contains("val thumbShape = RoundedCornerShape(10.dp)"))
        assertTrue("裁切铺满", block.contains("contentScale = ContentScale.Crop"))
        assertTrue("缩略图用包内资源", block.contains("painter = painterResource(resId)"))
        assertTrue("选中 2dp / 未选 1dp 边框", block.contains("width = if (selected) 2.dp else 1.dp"))
        assertTrue("选中主色 / 未选分隔线色", block.contains("color = if (selected) colors.primary else colors.line"))
        assertTrue("标签文字就是编码", block.contains("text = code"))
        assertTrue("选中标签加粗", block.contains("fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal"))
        assertTrue("选中标签主色 / 未选次级色", block.contains("color = if (selected) colors.primary else colors.textSecondary"))
        assertTrue("每张都有无障碍描述", block.contains("contentDescription = \"系统背景 \$code\""))
    }

    @Test
    fun `点击系统背景只写背景与提示 不弹选择器不申请权限`() {
        val regex = Regex(
            """store\.setBackground\(\s*SystemBackgrounds\.uriFor\(code\),\s*BackgroundKind\.IMAGE,?\s*\)""",
        )
        assertTrue("点击必须用 uriFor(code) + IMAGE 复用同一背景写入方法", regex.containsMatchIn(rawScreen))

        val block = normalizedSystemBlock()
        assertTrue("点击提示含编码", block.contains("messenger.show(\"已设置系统背景 \$code\")"))
        assertFalse("不得调用图片选择器", block.contains("imagePicker"))
        assertFalse("不得调用视频选择器", block.contains("videoPicker"))
        assertFalse("不得弹系统文档选择器", block.contains("launch("))
        assertFalse("不得申请持久读权限", block.contains("persistReadPermission"))
        assertFalse("不得直接调 takePersistableUriPermission", block.contains("takePersistableUriPermission"))
        assertFalse("系统背景不得写成视频类型", block.contains("BackgroundKind.VIDEO"))
    }

    @Test
    fun `预览与折叠摘要都能表达系统背景 且旧文案与旧按钮仍在`() {
        assertTrue(codeScreen.contains("val systemCode = settings.systemBackgroundCode"))
        assertTrue(codeScreen.contains("val systemRes = systemBackgroundDrawable(systemCode)"))
        assertTrue(
            "预览图读包内资源",
            codeScreen.contains(
                "systemRes != null -> Image( painter = painterResource(systemRes), " +
                    "contentDescription = \"系统背景预览\", contentScale = ContentScale.Crop, " +
                    "modifier = Modifier.fillMaxSize(), )",
            ),
        )
        assertTrue("没有背景时的占位图标仍在", codeScreen.contains("bgUri == null -> Icon("))
        assertTrue("视频占位图标仍在", codeScreen.contains("Icons.Filled.Movie"))
        assertTrue("普通图片预览仍走 AsyncImage", codeScreen.contains("contentDescription = \"图片背景预览\""))
        assertTrue("预览文案标明系统背景编码", codeScreen.contains("systemCode != null -> \"当前：系统背景 \$systemCode\""))
        val idxPreviewSystem = codeScreen.indexOf("systemRes != null -> Image(")
        val idxPreviewNone = codeScreen.indexOf("bgUri == null -> Icon(")
        assertTrue("预览先判系统背景再判未设置", idxPreviewSystem in 0 until idxPreviewNone)
        assertFalse(
            "系统背景预览不得回落到 Coil",
            codeScreen.substring(idxPreviewSystem, idxPreviewNone).contains("AsyncImage"),
        )

        // 折叠摘要优先级：未设置 → 系统背景 → 视频背景 → 图片背景
        assertTrue(
            "摘要顺序与文案：未设置 → 系统背景 → 视频 → 图片",
            codeScreen.contains(
                "summary = when { !settings.hasCustomBackground -> \"未设置\" " +
                    "settings.systemBackgroundCode != null -> \"系统背景 \${settings.systemBackgroundCode}\" " +
                    "settings.backgroundKind == BackgroundKind.VIDEO -> \"视频背景\" " +
                    "else -> \"图片背景\" },",
            ),
        )

        // 旧字面量不能被删（防 UI 回退，AppearanceWiringSourceGuardTest 也依赖）
        listOf(
            "text = \"选择图片\"",
            "text = \"选择视频\"",
            "arrayOf(\"image/*\")",
            "arrayOf(\"video/*\")",
            "takePersistableUriPermission(",
            "text = \"移除自定义背景\"",
            "store.clearBackground()",
            "store.setBackgroundOpacity(opacity)",
            "store.setBackgroundBlur(blur)",
            "\"自定义背景（图片或视频）\"",
        ).forEach { literal ->
            assertTrue("旧界面字面量丢失：$literal", rawScreen.contains(literal))
        }
    }

    // ---- 映射表与资源 ----

    @Test
    fun `映射表五项逐一指向对应资源文件且顺序与编码表一致`() {
        val mapPattern = Regex(""""(00[1-5])" to R\.drawable\.sys_bg_(00[1-5])""")
        val matches = mapPattern.findAll(rawDrawables).map { it.groupValues[1] to it.groupValues[2] }.toList()
        assertEquals("映射表应恰好有 5 项", 5, matches.size)
        matches.forEach { (key, res) ->
            assertEquals("编码 $key 不得映射到别的图：sys_bg_$res", key, res)
            val file = File(appDir(), "src/main/res/drawable-nodpi/sys_bg_$key.jpg")
            assertTrue("映射表里的编码缺少资源文件：sys_bg_$key.jpg", file.isFile)
            assertTrue("资源文件不能为空：sys_bg_$key.jpg", file.length() > 0)
        }
        assertEquals(
            "映射表顺序必须与 codes 一致",
            listOf("001", "002", "003", "004", "005"),
            matches.map { it.first },
        )
        assertTrue(
            "查询函数保持空安全",
            rawDrawables.contains("fun systemBackgroundDrawable(code: String?): Int? = code?.let(systemBackgroundDrawables::get)"),
        )
    }

    // ---- DataStore：不新增 key，清除逻辑仍清 4 个背景键 ----

    @Test
    fun `DataStore 未新增系统背景 key 且背景键只有 uri 与 kind 两个`() {
        assertEquals("stringPreferencesKey 应仍为 4 个（mode/uri/kind/style）", 4, count(rawStore, "stringPreferencesKey("))
        assertEquals("intPreferencesKey 应仍为 3 个（color/opacity/blur）", 3, count(rawStore, "intPreferencesKey("))
        listOf(
            "\"appearance_mode\"",
            "\"appearance_custom_color\"",
            "\"appearance_background_uri\"",
            "\"appearance_background_kind\"",
            "\"appearance_background_opacity\"",
            "\"appearance_background_blur\"",
            "\"appearance_style\"",
        ).forEach { key ->
            assertTrue("既有 key 不得改名/删除：$key", codeStore.contains(key))
        }
        assertTrue("观察路径仍从 backgroundUri 读原样字符串", codeStore.contains("backgroundUri = preferences[KeyBackgroundUri]?.takeIf { it.isNotBlank() }"))
        assertTrue("观察路径仍读出后归一化", codeStore.contains(").normalized()"))
        assertFalse("Store 层不得为系统背景开后门", rawStore.contains("sysbg"))
        assertFalse("Store 层不得依赖 SystemBackgrounds", rawStore.contains("SystemBackgrounds"))
    }

    @Test
    fun `setBackground 只写两个背景键 clearBackground 仍清 4 键且不动样式`() {
        val setBlock = codeStore.substringAfter("suspend fun setBackground(uri: String, kind: BackgroundKind)")
            .substringBefore("suspend fun clearBackground()")
        assertTrue(setBlock.contains("it[KeyBackgroundUri] = uri"))
        assertTrue(setBlock.contains("it[KeyBackgroundKind] = kind.name"))
        assertFalse("设背景不得顺手改样式", setBlock.contains("KeyStyle"))
        assertFalse("设背景不得顺手改模式", setBlock.contains("KeyMode"))
        assertFalse("设背景不得顺手改主题色", setBlock.contains("KeyColor"))

        val clearBlock = codeStore.substringAfter("suspend fun clearBackground()")
            .substringBefore("suspend fun setBackgroundOpacity")
        listOf("KeyBackgroundUri", "KeyBackgroundKind", "KeyBackgroundOpacity", "KeyBackgroundBlur").forEach { key ->
            assertTrue("移除背景必须复位 $key", clearBlock.contains("it.remove($key)"))
        }
        assertEquals("移除背景应恰好清 4 个 key", 4, count(clearBlock, "it.remove("))
        assertFalse("移除背景不得清掉内置样式", clearBlock.contains("KeyStyle"))
        assertFalse("移除背景不得清掉主题模式", clearBlock.contains("KeyMode"))
        assertFalse("移除背景不得清掉主题色", clearBlock.contains("KeyColor"))
    }

    // ---- 测试工具 ----

    /** 归一化后的系统背景区块：从 LazyRow 遍历处到「参数滑块 / 移除按钮」判断之前。 */
    private fun normalizedSystemBlock(): String {
        val start = codeScreen.indexOf("items(SystemBackgrounds.codes)")
        val end = codeScreen.indexOf("if (settings.hasCustomBackground) {", start)
        assertTrue("定位不到系统背景区块", start >= 0 && end > start)
        return codeScreen.substring(start, end)
    }

    private fun appDir(): File =
        listOf(File("."), File("app")).map { it.absoluteFile.normalize() }
            .first { File(it, "src/main/res").isDirectory }

    private fun raw(relativePath: String): String {
        val appDir = listOf(File("."), File("app")).map { it.absoluteFile.normalize() }
            .first { File(it, relativePath).isFile }
        return File(appDir, relativePath).readText()
    }

    /** 去掉行首块注释并把连续空白压成单空格，便于跨行匹配整段代码。 */
    private fun collapse(text: String): String =
        text.replace(Regex("""(?ms)^[ \t]*/\*.*?\*/"""), " ").replace(Regex("""\s+"""), " ").trim()

    private fun count(text: String, snippet: String): Int {
        var found = 0
        var index = text.indexOf(snippet)
        while (index >= 0) {
            found += 1
            index = text.indexOf(snippet, index + snippet.length)
        }
        return found
    }

    private companion object {
        const val BACKGROUND = "src/main/java/com/lirecord/note/ui/theme/AppearanceBackground.kt"
        const val SCREEN = "src/main/java/com/lirecord/note/ui/settings/AppearanceScreen.kt"
        const val STORE = "src/main/java/com/lirecord/note/data/local/datastore/AppearanceStore.kt"
        const val DRAWABLES = "src/main/java/com/lirecord/note/ui/theme/SystemBackgrounds.kt"
    }
}
