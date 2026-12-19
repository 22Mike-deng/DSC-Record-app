package com.lirecord.note.data.backup

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 版本闸门的语义回归：导入只拒绝「比本机更新」的备份。
 *
 * 这条规则决定了 v1 旧备份（`formatVersion = 1`，没有 skills 段）能不能继续导入，
 * 一旦被改成 `!=` 或 `<`，老用户的所有备份会在升级后突然不可用。
 * `importFrom` 依赖 `Context`/`Uri`，纯 JVM 单测跑不到，因此这里直接对实现做守卫。
 */
class BackupFormatVersionGateTest {

    private fun repositorySource(): String {
        val candidates = listOf(File("."), File("app"))
        val appDir = candidates.map { it.absoluteFile.normalize() }
            .first { File(it, "src/main/java/com/lirecord/note/data/backup/JsonBackupRepository.kt").isFile }
        return File(appDir, "src/main/java/com/lirecord/note/data/backup/JsonBackupRepository.kt").readText()
    }

    @Test
    fun `只拒绝大于当前格式版本的备份`() {
        val source = repositorySource()
        val rejectsNewer = Regex(
            """formatVersion\s*>\s*(BackupBundle\.)?CURRENT_FORMAT_VERSION""",
        )
        assertTrue(
            "导入不再以「大于当前版本」为拒绝条件，v1 旧备份可能被误拒",
            rejectsNewer.containsMatchIn(source),
        )
    }

    @Test
    fun `没有把旧版本一并拒掉`() {
        val source = repositorySource()
        val rejectsOlder = Regex(
            """formatVersion\s*(<|!=)\s*(BackupBundle\.)?CURRENT_FORMAT_VERSION""",
        )
        assertFalse(
            "导入把低版本备份也拒了，升级用户将无法导入旧备份",
            rejectsOlder.containsMatchIn(source),
        )
    }

    @Test
    fun `skills 段在备份模型里有缺省值`() {
        // 缺省值是 v1 文件能反序列化成功的前提，改成必填等于让旧备份整体解析失败
        val bundle = BackupBundle(formatVersion = 1, exportedAt = "2026-12-05T10:00:00Z")
        assertTrue(bundle.skills.isEmpty())
    }

    @Test
    fun `prompts 段在备份模型里有缺省值`() {
        // 同理：v1 / v2 文件都没有 prompts 段，改成必填等于让全部历史备份解析失败
        val bundle = BackupBundle(formatVersion = 2, exportedAt = "2026-12-14T10:00:00Z")
        assertTrue(bundle.prompts.isEmpty())
    }

    @Test
    fun `旧格式版本 v1 与 v2 都仍在闸门内`() {
        // 版本闸门是「大于当前才拒」，所以 v1 / v2 必须仍然可导
        assertTrue(
            "v1 旧备份被闸门挡住了",
            1 <= BackupBundle.CURRENT_FORMAT_VERSION,
        )
        assertTrue(
            "v2 旧备份被闸门挡住了",
            2 <= BackupBundle.CURRENT_FORMAT_VERSION,
        )
    }
}
