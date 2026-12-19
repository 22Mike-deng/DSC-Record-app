package com.lirecord.note.data.backup

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 全量备份 v3 里「跑不到单测」的那几层的源码守卫（`importFrom` / `exportTo` 依赖
 * `Context`、`Uri` 与 Room，本模块没有 Robolectric）。
 *
 * 锁住的约定：
 * - `prompts` 只在整库导出（`BackupScope.All`）时出现，子集导出不带；
 * - 提示词合并在同一个事务里，文件内 + 库内双层去重，非法条目计入失败但不阻断其余条目；
 * - 导入时缺失 / 非正的 `createdAt` 补当前时间；导出只做 `trim`，不压平换行与缩进。
 */
class BackupPromptsSourceGuardTest {

    private val repositorySource: String = File(
        appDir(),
        "src/main/java/com/lirecord/note/data/backup/JsonBackupRepository.kt",
    ).readText()

    // ---------------------------------------------------------------- 导出

    @Test
    fun `prompts 只在整库导出时带上`() {
        assertTrue(
            "prompts 段不再受 BackupScope.All 约束，子集导出会带上整库提示词",
            Regex(
                """val\s+prompts\s*=\s*if\s*\(\s*scope\s*==\s*BackupScope\.All\s*\)\s*""" +
                    """database\.promptDao\(\)\.getAllForBackup\(\)\s*else\s*emptyList\(\)""",
            ).containsMatchIn(repositorySource),
        )
    }

    @Test
    fun `skills 与 prompts 的导出闸门保持一致`() {
        assertTrue(
            "skills 的整库闸门被改动",
            Regex(
                """val\s+skills\s*=\s*if\s*\(\s*scope\s*==\s*BackupScope\.All\s*\)\s*""" +
                    """database\.skillDao\(\)\.getAllForBackup\(\)\s*else\s*emptyList\(\)""",
            ).containsMatchIn(repositorySource),
        )
    }

    @Test
    fun `导出把提示词逐字段搬进备份形态`() {
        val mapping = Regex(
            """prompts = prompts\.map \{ prompt ->([\s\S]*?)\r?\n\s+\},\r?\n""",
        ).find(repositorySource)?.groupValues?.get(1)
            ?: throw AssertionError("找不到 prompts 的备份映射段")

        assertTrue("备份里丢了类别编码：$mapping", mapping.contains("kind = prompt.kind"))
        assertTrue("备份里丢了子类编码：$mapping", mapping.contains("category = prompt.category"))
        assertTrue("导出把提示词压平了，内部换行会丢：$mapping", mapping.contains("prompt = prompt.prompt"))
        assertTrue("备份里丢了标题：$mapping", mapping.contains("title = prompt.title"))
        assertTrue("备份里丢了创建时间：$mapping", mapping.contains("createdAt = prompt.createdAt"))
        assertFalse(
            "备份形态不该带本地自增 id：$mapping",
            Regex("""(?m)^\s*id\s*=""").containsMatchIn(mapping),
        )
    }

    // ---------------------------------------------------------------- 导入

    @Test
    fun `提示词合并在事务内进行`() {
        val transactionAt = repositorySource.indexOf("database.withTransaction")
        val promptDaoAt = repositorySource.indexOf("val promptDao = database.promptDao()")

        assertTrue("找不到 database.withTransaction", transactionAt >= 0)
        assertTrue("找不到提示词合并段", promptDaoAt >= 0)
        assertTrue(
            "提示词汇总不在事务里，中途失败会留下半份提示词",
            promptDaoAt > transactionAt,
        )
    }

    @Test
    fun `文件内与库内双层去重`() {
        val promptBlock = promptMergeBlock()

        assertTrue("缺少文件内去重（同一份备份里抄两遍会插两条）", promptBlock.contains("seenPrompts"))
        assertTrue(
            "缺少库内去重：$promptBlock",
            Regex("""promptDao\.countDuplicate\(\s*kind\.stored,\s*category,\s*prompt,\s*-1L,?\s*\)""")
                .containsMatchIn(promptBlock),
        )
        assertTrue("去重命中应计入 skippedPrompts", promptBlock.contains("skippedPrompts++"))
        assertTrue("成功写入应计入 addedPrompts", promptBlock.contains("addedPrompts++"))
    }

    @Test
    fun `非法提示词计入失败但不阻断其余条目`() {
        val promptBlock = promptMergeBlock()

        assertTrue(
            "无法识别的大类必须让该条失败，而不是落进 prompts 表",
            promptBlock.contains("KeywordKind.entries.firstOrNull { it.stored == item.kind }"),
        )
        assertTrue("空子类必须失败", promptBlock.contains("category.isEmpty()"))
        assertTrue("失败计数缺失", promptBlock.contains("failed++"))
        assertTrue(
            "必须用 PromptValidator 复核后才落库",
            promptBlock.contains("PromptValidator.validate(") && promptBlock.contains("PromptInput("),
        )
        assertTrue("失败条目必须 return@forEach 继续处理下一条", promptBlock.contains("return@forEach"))
    }

    @Test
    fun `缺失或非正的 createdAt 补当前时间`() {
        val promptBlock = promptMergeBlock()

        assertTrue(
            "createdAt 缺失 / 0 / 负数没有被补齐，列表会排到 1970 年",
            Regex("""item\.createdAt\?\.takeIf\s*\{\s*it\s*>\s*0\s*\}\s*\?:\s*System\.currentTimeMillis\(\)""")
                .containsMatchIn(promptBlock),
        )
    }

    @Test
    fun `导入不碰提示词自定义子类的 DataStore`() {
        // 全量备份只带提示词本身；自定义子类由独立的 DataStore 管理，导入不该去改它
        assertFalse(
            "全量导入动了提示词自定义子类，可能覆盖用户手建的子类",
            repositorySource.contains("PromptCategoryStore") || repositorySource.contains("promptCategory"),
        )
    }

    @Test
    fun `整库导入的体积上限不变`() {
        assertTrue(
            "全量备份的 8MB 上限被改动",
            Regex("""const\s+val\s+MAX_BYTES\s*=\s*8L\s*\*\s*1024\s*\*\s*1024""")
                .containsMatchIn(repositorySource),
        )
        assertTrue(
            "读取时不再按累计字节数中止",
            Regex("""total\s*>\s*MAX_BYTES""").containsMatchIn(repositorySource),
        )
    }

    // ---------------------------------------------------------------- 工具

    /** 从 `val promptDao = ...` 到 `return ImportSummary` 之前的提示词合并段。 */
    private fun promptMergeBlock(): String {
        val start = repositorySource.indexOf("val promptDao = database.promptDao()")
        assertTrue("找不到提示词合并段", start >= 0)
        return repositorySource.substring(start).substringBefore("return ImportSummary")
    }

    private companion object {
        fun appDir(): File {
            val candidates = listOf(File("."), File("app")).map { it.absoluteFile.normalize() }
            return candidates.first { File(it, "schemas").isDirectory }
        }
    }
}
