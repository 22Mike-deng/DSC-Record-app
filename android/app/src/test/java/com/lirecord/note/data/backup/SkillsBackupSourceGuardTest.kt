package com.lirecord.note.data.backup

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Skills 备份里「跑不到单测」的那几层的源码守卫。
 *
 * `importFrom` / `exportTo` / 菜单入口都依赖 `Context`、`Uri`、Room 与 Compose，
 * 本模块没有 Robolectric，纯 JVM 单测只能覆盖编解码。为了不让这些约束在后续改动中
 * 悄悄消失（例如把 `kind` 加回默认值、把 4MB 上限删掉、把取消回调的判空去掉），
 * 这里按 [BackupFormatVersionGateTest] 的方式直接对实现做守卫。
 */
class SkillsBackupSourceGuardTest {

    private fun source(relativePath: String): String {
        val candidates = listOf(File("."), File("app")).map { it.absoluteFile.normalize() }
        val appDir = candidates.first { File(it, relativePath).isFile }
        return File(appDir, relativePath).readText()
    }

    private val codecSource = source("src/main/java/com/lirecord/note/data/backup/SkillsBackupCodec.kt")
    private val repositorySource =
        source("src/main/java/com/lirecord/note/data/repository/OfflineSkillRepository.kt")
    private val screenSource = source("src/main/java/com/lirecord/note/ui/skills/SkillsScreen.kt")

    // ---------------------------------------------------------------- 编解码

    @Test
    fun `kind 不能有非空默认值`() {
        // 有默认值 = 缺 kind 的文件也能解析成功，跨格式文件就会被静默接受
        assertFalse(
            "SkillsBackupBundle.kind 带默认值，缺 kind 的备份会被当成合法文件",
            Regex("""val\s+kind\s*:\s*String\s*=""").containsMatchIn(codecSource),
        )
    }

    @Test
    fun `身份校验必须早于版本校验`() {
        val kindCheck = codecSource.indexOf("KIND")
        assertTrue("没有找到 kind 身份校验", kindCheck >= 0)
        val versionReject = Regex("""formatVersion\s*>\s*FORMAT_VERSION""").find(codecSource)
        assertTrue("没有找到版本过高判断", versionReject != null)
        assertTrue(
            "选错文件必须先报「不是 Skills 备份」，再谈版本",
            kindCheck < versionReject!!.range.first,
        )
    }

    @Test
    fun `skills 段保留默认值以兼容旧文件`() {
        // 反过来把 skills 改必填，会让手改过 / 云盘精简过字段的旧文件整体解析失败
        assertTrue(
            "skills 段没有默认值，旧文件会解析失败",
            Regex("""val\s+skills\s*:\s*List<SkillsBackupItem>\s*=\s*emptyList\(\)""")
                .containsMatchIn(codecSource),
        )
    }

    // ---------------------------------------------------------------- 导入导出

    @Test
    fun `导入读取文件时有 4MB 上限`() {
        assertTrue(
            "找不到 4MB 上限常量",
            Regex("""4L\s*\*\s*1024\s*\*\s*1024""").containsMatchIn(repositorySource),
        )
        assertTrue(
            "读取时没有按累计字节数中止",
            Regex("""total\s*>\s*BACKUP_MAX_BYTES""").containsMatchIn(repositorySource),
        )
    }

    @Test
    fun `导入整批写入必须包在事务里`() {
        assertTrue(
            "导入没有使用事务，中途失败会留下半份数据",
            Regex("""database\.withTransaction""").containsMatchIn(repositorySource),
        )
        assertTrue(
            "导入没有在库内去重",
            Regex("""dao\.countDuplicate""").containsMatchIn(repositorySource),
        )
    }

    @Test
    fun `导入时对缺失或非正的 createdAt 补当前时间`() {
        assertTrue(
            "createdAt 缺失 / 0 没有被补齐，列表会排到 1970 年",
            Regex("""createdAt\s*=\s*item\.createdAt\?\.takeIf\s*\{""").containsMatchIn(repositorySource),
        )
        assertTrue(
            "pinnedAt 必须原样恢复",
            Regex("""pinnedAt\s*=\s*item\.pinnedAt""").containsMatchIn(repositorySource),
        )
    }

    @Test
    fun `导出提示词只去首尾空白`() {
        assertTrue(
            "导出侧把提示词压平了，内部换行会丢",
            Regex("""prompt\s*=\s*skill\.prompt\.trim\(\)""").containsMatchIn(codecSource),
        )
    }

    // ---------------------------------------------------------------- 界面入口

    @Test
    fun `取消选择文件时不弹提示`() {
        val guarded = Regex("""if\s*\(\s*uri\s*!=\s*null\s*\)\s*viewModel\.(importFrom|exportTo)""")
        val calls = guarded.findAll(screenSource).map { it.groupValues[1] }.toSet()
        assertEquals("导入与导出的 SAF 回调都要先判空", setOf("importFrom", "exportTo"), calls)
    }

    @Test
    fun `顶栏更多菜单两项都可达且文案与实现一致`() {
        assertTrue("没有「更多」入口", screenSource.contains("Icons.Filled.MoreVert"))
        assertTrue("缺少导入菜单项", screenSource.contains("\"导入 Skills 备份\""))
        assertTrue("缺少导出菜单项", screenSource.contains("\"导出 Skills 备份\""))
        assertTrue(
            "导出文件名不符合约定",
            screenSource.contains("\"DSC-Record-Skills.lirecord.json\""),
        )
    }
}
