package com.lirecord.note.data.backup

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 提示词库专属备份里「跑不到单测」的那几层的源码守卫。
 *
 * 编解码已被 [PromptBackupCodecTest] 覆盖，这里守的是导入导出与子类存储的约定：
 * 身份标记不能被加上默认值、身份校验必须早于版本校验、4MB 上限、整批事务、
 * 文件内 + 库内去重、以及「提示词自定义子类」与关键词库彻底隔离的文件名。
 */
class PromptBackupSourceGuardTest {

    private val codecSource = source("src/main/java/com/lirecord/note/data/backup/PromptBackupCodec.kt")
    private val repositorySource =
        source("src/main/java/com/lirecord/note/data/repository/OfflinePromptRepository.kt")
    private val categoryStoreSource =
        source("src/main/java/com/lirecord/note/data/local/datastore/PromptCategoryStore.kt")
    private val keywordCategoryStoreSource =
        source("src/main/java/com/lirecord/note/data/local/datastore/KeywordCategoryStore.kt")

    // ---------------------------------------------------------------- 编解码

    @Test
    fun `身份标记与格式版本是约定的常量`() {
        assertEquals("lirecord-prompts", PromptBackupCodec.KIND)
        assertEquals(1, PromptBackupCodec.FORMAT_VERSION)
    }

    @Test
    fun `kind 不得带非空默认值`() {
        // 一旦写成 val kind: String = KIND，缺 kind 的全量备份 / 词云库备份就会被静默放行
        assertFalse(
            "PromptBackupBundle.kind 带非空默认值，缺 kind 的 JSON 会被当成合法提示词备份",
            Regex("""val\s+kind\s*:\s*String\s*=""").containsMatchIn(codecSource),
        )
        assertTrue(
            "PromptBackupBundle.kind 必须是可空且缺省为 null",
            Regex("""val\s+kind\s*:\s*String\?\s*=\s*null""").containsMatchIn(codecSource),
        )
    }

    @Test
    fun `身份校验必须早于版本校验`() {
        val decode = codecSource.substringAfter("fun decode(raw: String)")
        val kindReject = decode.indexOf("bundle.kind != KIND")
        val versionReject = decode.indexOf("formatVersion > FORMAT_VERSION")

        assertTrue("decode 里找不到身份校验", kindReject >= 0)
        assertTrue("decode 里找不到版本过高判断", versionReject >= 0)
        assertTrue(
            "选错文件必须先报「不是本应用的提示词库备份」，再谈版本",
            kindReject < versionReject,
        )
    }

    @Test
    fun `版本闸门只拒绝非正数与高于当前版本`() {
        val decode = codecSource.substringAfter("fun decode(raw: String)")

        assertTrue("缺少 formatVersion <= 0 的拒绝", decode.contains("formatVersion <= 0"))
        assertTrue("缺少 formatVersion > FORMAT_VERSION 的拒绝", decode.contains("formatVersion > FORMAT_VERSION"))
        assertFalse(
            "把格式版本写死成相等判断（!=）会让旧文件全部不可导入",
            Regex("""formatVersion\s*!=\s*FORMAT_VERSION""").containsMatchIn(decode),
        )
    }

    @Test
    fun `prompts 段保留默认值以兼容手改过的旧文件`() {
        assertTrue(
            "prompts 段没有默认值，缺该字段的文件会整体解析失败",
            Regex("""val\s+prompts\s*:\s*List<PromptBackupItem>\s*=\s*emptyList\(\)""")
                .containsMatchIn(codecSource),
        )
    }

    @Test
    fun `导出时每次都会写出身份标记`() {
        // kind 没有默认值，漏写就是 "kind": null —— 自己导出的文件自己都读不回来
        assertTrue(
            "encode 里没有显式写出 kind = KIND",
            Regex("""PromptBackupBundle\([\s\S]*?kind\s*=\s*KIND""").containsMatchIn(codecSource),
        )
    }

    // ---------------------------------------------------------------- 导入导出

    @Test
    fun `提示词库备份导入有 4MB 上限且边读边计数`() {
        assertTrue(
            "找不到 4MB 上限常量",
            Regex("""4L\s*\*\s*1024\s*\*\s*1024""").containsMatchIn(repositorySource),
        )
        assertTrue(
            "读取时没有按累计字节数中止",
            Regex("""total\s*>\s*PROMPT_BACKUP_MAX_BYTES""").containsMatchIn(repositorySource),
        )
    }

    @Test
    fun `导入整批写入包在事务里并且双层去重`() {
        assertTrue(
            "提示词导入没有使用事务，中途失败会留下半份数据",
            Regex("""database\.withTransaction""").containsMatchIn(repositorySource),
        )
        assertTrue(
            "缺少文件内去重（同一份备份里抄两遍会插两条）",
            Regex("""!seen\.add\(cleaned\.key\)""").containsMatchIn(repositorySource),
        )
        assertTrue(
            "缺少库内去重",
            Regex("""dao\.countDuplicate\(cleaned\.kind,\s*cleaned\.category,\s*cleaned\.prompt,\s*-1L\)""")
                .containsMatchIn(repositorySource),
        )
    }

    @Test
    fun `导入清洗会拒绝无法识别的大类与空子类`() {
        val clean = repositorySource.substringAfter("private fun clean(")
            .substringBefore("private data class CleanedPrompt")

        assertTrue(
            "无法识别的大类没有返回失败",
            clean.contains("KeywordKind.entries.firstOrNull { it.stored == item.kind } ?: return null"),
        )
        assertTrue("空子类没有返回失败", clean.contains("if (category.isEmpty()) return null"))
        assertTrue("没有用 PromptValidator 复核", clean.contains("PromptValidator.validate("))
        assertTrue("校验失败没有返回失败", clean.contains("if (errors.hasError) return null"))
        assertTrue(
            "提示词内部换行不能被压平，只能 trim",
            clean.contains("val prompt = item.prompt.trim()"),
        )
    }

    @Test
    fun `导入时缺失或非正的 createdAt 补当前时间`() {
        assertTrue(
            "createdAt 缺失 / 0 没有被补齐，列表会排到 1970 年",
            Regex("""item\.createdAt\?\.takeIf\s*\{\s*it\s*>\s*0\s*\}\s*\?:\s*now""")
                .containsMatchIn(repositorySource),
        )
    }

    @Test
    fun `导出整库所有大类与空库也允许导出`() {
        val export = repositorySource.substringAfter("override suspend fun exportTo(uri: Uri)")
            .substringBefore("override suspend fun importFrom")

        assertTrue(
            "导出没有取整库提示词（会被当前子类筛选影响）",
            export.contains("dao.getAllForBackup()"),
        )
        assertTrue("导出应返回实际条数", export.contains("prompts.size"))
        assertFalse("导出不该按 kind / category 过滤", export.contains("domain.kind"))
    }

    // ---------------------------------------------------------------- 自定义子类存储

    @Test
    fun `自定义子类 DataStore 与关键词库完全隔离`() {
        val promptName = Regex("""name\s*=\s*"([^"]+)"""")
            .find(categoryStoreSource.substringAfter("promptCategoryDataStore"))
            ?.groupValues
            ?.get(1)
        val keywordName = Regex("""name\s*=\s*"([^"]+)"""")
            .find(keywordCategoryStoreSource.substringAfter("keywordCategoryDataStore"))
            ?.groupValues
            ?.get(1)

        assertEquals("lirecord_prompt_categories", promptName)
        assertEquals("lirecord_keyword_categories", keywordName)
        assertNotEquals("两套子类的 DataStore 文件不能共用", keywordName, promptName)
        assertFalse(
            "提示词子类不该复用关键词库的存储类",
            categoryStoreSource.contains("KeywordCategoryStore") || categoryStoreSource.contains("keywordCategoryDataStore"),
        )
    }

    @Test
    fun `自定义子类重名与空名一律拒绝`() {
        assertTrue("空名没有拒绝", categoryStoreSource.contains("if (name.isEmpty()) return null"))
        assertTrue(
            "内置子类重名没有拒绝",
            Regex("""PromptCatalog\.categories\(kind\)\.any\s*\{\s*it\.label == name\s*\}""")
                .containsMatchIn(categoryStoreSource),
        )
        assertTrue(
            "自定义之间重名没有拒绝",
            Regex("""if \(current\.any \{ it\.label == name \}\) return@edit""")
                .containsMatchIn(categoryStoreSource),
        )
        assertTrue("自定义 code 必须以 CUSTOM_ 开头", categoryStoreSource.contains("PromptCatalog.CUSTOM_PREFIX"))
        assertTrue(
            "只有自定义子类才允许删除",
            Regex("""if \(!code\.startsWith\(PromptCatalog\.CUSTOM_PREFIX\)\) return""")
                .containsMatchIn(categoryStoreSource),
        )
    }

    // ---------------------------------------------------------------- 工具

    private fun source(relativePath: String): String {
        val candidates = listOf(File("."), File("app")).map { it.absoluteFile.normalize() }
        val appDir = candidates.first { File(it, relativePath).isFile }
        return File(appDir, relativePath).readText()
    }
}
