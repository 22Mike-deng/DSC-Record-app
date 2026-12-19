package com.lirecord.note.data.local.dao

import java.io.File
import java.lang.reflect.Method
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 守卫提示词搜索的「单一来源」架构：过滤只发生在 [com.lirecord.note.domain.model.PromptFilter]。
 *
 * 一旦把搜索词塞回 SQL（`LIKE '%' || :keyword || '%'`），语义立刻分叉：SQLite 的 `LIKE`
 * 只折叠 ASCII 大小写（`Ärger` ↔ `ärger` 搜不到），多词 AND 也无法用单个 LIKE 表达，
 * 还会顺带把 `%` `_` 变成通配符。这里双管齐下：
 * - 反射锁 DAO 签名（`observe` 只有 2 个参数、`observeKind` 只有 1 个），谁塞回 keyword 参数立刻红；
 * - 源码锁 SQL 体（去注释后不得出现 LIKE / keyword / 通配符拼接）。
 */
class PromptDaoSearchContractTest {

    private val observe: Method = PromptDao::class.java.methods
        .firstOrNull { it.name == "observe" }
        ?: throw AssertionError("PromptDao 里找不到 observe")

    private val observeKind: Method = PromptDao::class.java.methods
        .firstOrNull { it.name == "observeKind" }
        ?: throw AssertionError("PromptDao 里找不到 observeKind")

    // ---------------------------------------------------------------- 签名

    @Test
    fun `observe 只有大类和子类两个参数`() {
        assertEquals(
            "observe 的参数个数变了：搜索词很可能又被塞回 SQL 粗筛",
            2,
            observe.parameterCount,
        )
        assertEquals(
            "observe 的两个参数都应是字符串（kind / category）",
            listOf(String::class.java, String::class.java),
            observe.parameterTypes.toList(),
        )
    }

    @Test
    fun `observeKind 只有一个参数`() {
        assertEquals(
            "observeKind 的参数个数变了：跨子类搜索不该由 SQL 承担",
            1,
            observeKind.parameterCount,
        )
        assertEquals(String::class.java, observeKind.parameterTypes.single())
    }

    @Test
    fun `两个查询都返回列表流`() {
        listOf("observe" to observe, "observeKind" to observeKind).forEach { (name, method) ->
            assertTrue(
                "$name 应返回 Flow<List<PromptEntity>>，实际是 ${method.returnType}",
                method.returnType.name == "kotlinx.coroutines.flow.Flow",
            )
        }
    }

    // ---------------------------------------------------------------- SQL 体

    @Test
    fun `DAO 里没有 LIKE 也没有 keyword 参数`() {
        val code = codeWithoutComments()

        assertFalse("DAO 里出现了 LIKE，搜索语义被搬到了 SQL", code.contains("LIKE", ignoreCase = true))
        assertFalse("DAO 里出现了 :keyword 之类的搜索参数", code.contains(":keyword", ignoreCase = true))
        assertFalse("SQL 里出现了通配符拼接", code.contains("'%'"))
    }

    @Test
    fun `observe 只按大类和子类取数并按更新时间倒序`() {
        val sql = sqlOf("observe")

        assertEquals(
            "observe 的取数条件与排序变了：$sql",
            "select * from prompts where kind = :kind and category = :category " +
                "order by updated_at desc, id desc",
            sql,
        )
    }

    @Test
    fun `observeKind 只按大类取数不夹带子类条件`() {
        val sql = sqlOf("observeKind")

        assertEquals(
            "observeKind 的取数条件与排序变了：$sql",
            "select * from prompts where kind = :kind order by updated_at desc, id desc",
            sql,
        )
        assertFalse("跨子类搜索不该带 category 条件：$sql", sql.contains("category"))
    }

    @Test
    fun `去重判断用完全相等而不是模糊匹配`() {
        val sql = sqlOf("countDuplicate")

        assertTrue("重复判定必须三列全等：$sql", sql.contains("kind = :kind"))
        assertTrue("重复判定必须限定子类：$sql", sql.contains("and category = :category"))
        assertTrue("重复判定必须比对提示词正文：$sql", sql.contains("and prompt = :prompt"))
        assertTrue("编辑时要排除自身：$sql", sql.contains("and id != :excludeid"))
        assertFalse("重复判定不能用 LIKE：$sql", sql.contains("like"))
    }

    @Test
    fun `清空子类只删当前大类当前子类`() {
        val sql = sqlOf("clearCategory")

        assertEquals(
            "清空子类必须限定 kind + category，否则会误删别的子类",
            "delete from prompts where kind = :kind and category = :category",
            sql,
        )
    }

    @Test
    fun `整批导出按大类和子类稳定排序`() {
        val sql = sqlOf("getAllForBackup")

        assertEquals(
            "备份导出顺序变了，导出的文件将不再可比对：$sql",
            "select * from prompts order by kind, category, updated_at desc, id desc",
            sql,
        )
    }

    // ---------------------------------------------------------------- 仓库层

    @Test
    fun `仓库层未把搜索词传给 DAO`() {
        val repository = readSource(
            "src/main/java/com/lirecord/note/data/repository/OfflinePromptRepository.kt",
        )
        assertTrue(repository.contains("dao.observe(kind.stored, categoryCode)"))
        assertTrue(repository.contains("dao.observeKind(kind.stored)"))
        assertFalse(
            "仓库层出现了把 query 传给 DAO 的调用",
            Regex("""dao\.(observe|observeKind)\([^)]*query""").containsMatchIn(repository),
        )
    }

    // ---------------------------------------------------------------- 工具

    private fun readSource(relativePath: String): String {
        val candidates = listOf(File("."), File("app")).map { it.absoluteFile.normalize() }
        val appDir = candidates.first { File(it, relativePath).isFile }
        return File(appDir, relativePath).readText()
    }

    /** 去掉 KDoc 与行注释后的 DAO 源码：注释里解释「为什么不用 LIKE」不该被误判。 */
    private fun codeWithoutComments(): String =
        readSource("src/main/java/com/lirecord/note/data/local/dao/PromptDao.kt")
            .replace(Regex("""/\*.*?\*/""", setOf(RegexOption.DOT_MATCHES_ALL)), "")
            .replace(Regex("""//.*"""), "")

    /**
     * 取某个 DAO 方法上 `@Query` 里的 SQL，压成小写单行。
     * 同时兼容三引号多行写法与单行写法，不依赖缩进或换行位置。
     * 三引号内容用「不跨三引号」的写法匹配，避免回溯到下一个方法的 SQL 上。
     */
    private fun sqlOf(functionName: String): String {
        val triple = "\"\"\""
        val pattern = Regex(
            "@Query\\(\\s*(?:" + triple + "((?:(?!" + triple + ")[\\s\\S])*)" + triple +
                "|\"([^\"]*)\")\\s*,?\\s*\\)\\s*(?:suspend\\s+)?fun\\s+" + functionName + "\\(",
        )
        val match = pattern.find(codeWithoutComments())
            ?: throw AssertionError("PromptDao 里找不到 $functionName 的 @Query")
        val raw = match.groupValues[1].ifEmpty { match.groupValues[2] }
        return raw.replace(Regex("""\s+"""), " ").trim().lowercase()
    }
}
