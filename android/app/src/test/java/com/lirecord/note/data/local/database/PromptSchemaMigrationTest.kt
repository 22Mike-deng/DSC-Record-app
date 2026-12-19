package com.lirecord.note.data.local.database

import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v6 → v7 迁移（新增提示词表 prompts）与 KSP 生成的 `7.json` 必须逐字一致。
 *
 * Room 打开数据库时按 `identityHash` 校验真实表结构，`MIGRATION_6_7` 里任何一处
 * 列名 / NOT NULL / 索引列顺序的笔误都会让 1.2.1 → 1.2.2 的升级用户直接崩在
 * `Migration didn't properly handle: prompts`，而纯 JVM 单测跑不到真实 SQLite。
 * 因此这里在文本层面对齐两条事实来源：`app/schemas/.../7.json` 与 `LiRecordDatabase.kt`。
 *
 * 另加两条「结构不变」守卫：
 * - v7 只允许新增 prompts，其余 6 张表必须逐字不变（老用户数据不能被迁移顺手改了）；
 * - `MIGRATION_6_7` 必须留在 `fun build` 之后 —— 既有 [SkillSchemaMigrationTest] 用
 *   「`val MIGRATION_5_6` 到 `fun build`」截取 v6 的建表语句，挪上去就会把 v7 的 SQL 误算进 v6。
 */
class PromptSchemaMigrationTest {

    @Test
    fun `建表语句与 7 json 完全一致`() {
        val expected = promptEntity()["createSql"]!!.jsonPrimitive.content.resolveTableName()
        val actual = migrationStatements().first { it.startsWith("CREATE TABLE") }

        assertEquals(normalize(expected), normalize(actual))
    }

    @Test
    fun `两个索引的名称与列顺序与 7 json 完全一致`() {
        val expected = promptEntity()["indices"]!!.jsonArray
            .map { it.jsonObject["createSql"]!!.jsonPrimitive.content.resolveTableName() }
        val actual = migrationStatements().filter { it.startsWith("CREATE INDEX") }

        assertEquals(expected.map(::normalize), actual.map(::normalize))
    }

    @Test
    fun `索引名与列顺序就是约定的那两条`() {
        val statements = migrationStatements().filter { it.startsWith("CREATE INDEX") }.map(::normalize)

        assertEquals(
            listOf(
                "CREATE INDEX IF NOT EXISTS `idx_prompts_kind_category_updated` " +
                    "ON `prompts` (`kind`, `category`, `updated_at`)",
                "CREATE INDEX IF NOT EXISTS `idx_prompts_kind_updated` " +
                    "ON `prompts` (`kind`, `updated_at`)",
            ),
            statements,
        )
    }

    @Test
    fun `prompts 的每个列都 NOT NULL 且主键自增`() {
        val table = migrationStatements().first { it.startsWith("CREATE TABLE") }
        listOf("kind", "category", "title", "prompt", "created_at", "updated_at").forEach { column ->
            assertTrue(
                "列 $column 必须是 NOT NULL，否则与 7.json 的 notNull 不一致：$table",
                table.contains("`$column` TEXT NOT NULL") || table.contains("`$column` INTEGER NOT NULL"),
            )
        }
        assertTrue(
            "主键必须是自增整型：$table",
            table.contains("`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL"),
        )
    }

    @Test
    fun `迁移语句都是幂等的 IF NOT EXISTS`() {
        val statements = migrationStatements()
        assertEquals("v6 → v7 应当是 1 条建表 + 2 条索引", 3, statements.size)
        statements.forEach { sql ->
            assertTrue("迁移语句缺少 IF NOT EXISTS，半途中断后重跑会直接报错：$sql", sql.contains("IF NOT EXISTS"))
        }
    }

    @Test
    fun `从 6 到 7 只新增 prompts 表其余六张表逐字不变`() {
        val before = entitiesOf("6.json")
        val after = entitiesOf("7.json")

        assertEquals("v7 新增的表应只有 prompts", setOf("prompts"), after.keys - before.keys)
        assertTrue("v7 不应删除任何表", (before.keys - after.keys).isEmpty())

        (before.keys intersect after.keys).sorted().forEach { table ->
            assertEquals(
                "表 $table 的结构在 6 → 7 之间被改动了，但 MIGRATION_6_7 没有对应改动",
                before[table].toString(),
                after[table].toString(),
            )
        }
    }

    @Test
    fun `7 json 版本为 7 且迁移声明从 6 到 7`() {
        val root = schemaRoot("7.json").getValue("database").jsonObject
        assertEquals("7", root["version"]!!.jsonPrimitive.content)

        val source = databaseSource().readText()
        assertTrue(
            "找不到 object : Migration(6, 7)",
            Regex("""object\s*:\s*Migration\(6,\s*7\)""").containsMatchIn(source),
        )
    }

    @Test
    fun `数据库中注册了 MIGRATION_6_7`() {
        val source = databaseSource().readText()
        val registered = source.substringAfter("addMigrations(").substringBefore(")")

        assertTrue("addMigrations 里没有 MIGRATION_6_7，升级用户会因缺少迁移而崩溃", registered.contains("MIGRATION_6_7"))
        listOf(
            "MIGRATION_1_2",
            "MIGRATION_2_3",
            "MIGRATION_3_4",
            "MIGRATION_4_5",
            "MIGRATION_5_6",
            "MIGRATION_6_7",
        ).forEach { name ->
            assertTrue("$name 从 addMigrations 里掉了", registered.contains(name))
        }
    }

    @Test
    fun `MIGRATION_6_7 放在 fun build 之后不影响 v6 的源码截取守卫`() {
        val source = databaseSource().readText()
        val buildAt = source.indexOf("fun build")
        val v7At = source.indexOf("val MIGRATION_6_7")

        assertTrue("找不到 fun build", buildAt >= 0)
        assertTrue("找不到 val MIGRATION_6_7", v7At >= 0)
        assertTrue(
            "MIGRATION_6_7 被放到了 fun build 之前，SkillSchemaMigrationTest 的 `MIGRATION_5_6 .. fun build` " +
                "截取会把 v7 的建表语句误算进 v6",
            v7At > buildAt,
        )

        val v6Block = source.substringAfter("val MIGRATION_5_6").substringBefore("fun build")
        assertFalse("v6 的截取区间里混进了 prompts 建表语句", v6Block.contains("`prompts`"))
        assertFalse("v6 的截取区间里混进了 prompts 索引", v6Block.contains("idx_prompts"))
        assertEquals(
            "v6 的截取区间仍然只应给出 1 条建表 + 2 条索引",
            3,
            v6Block.split("db.execSQL").drop(1)
                .map { chunk -> Regex("\"([^\"]*)\"").findAll(chunk).joinToString("") { it.groupValues[1] } }
                .count { it.isNotBlank() },
        )
    }

    // --- 读取工程文件 -------------------------------------------------------

    private val json = Json { ignoreUnknownKeys = true }

    /** Gradle 单测的工作目录是 app 模块，这里同时兼容从仓库根目录运行的情况。 */
    private fun appDir(): File {
        val candidates = listOf(File("."), File("app"))
        return candidates
            .map { it.absoluteFile.normalize() }
            .firstOrNull { File(it, "schemas").isDirectory }
            ?: throw IllegalStateException(
                "找不到 app 模块目录，当前工作目录：${File(".").absolutePath}",
            )
    }

    private fun schemaRoot(fileName: String): JsonObject {
        val file = File(
            appDir(),
            "schemas/com.lirecord.note.data.local.database.LiRecordDatabase/$fileName",
        )
        assertTrue("缺少 KSP 导出的 $file", file.isFile)
        return json.parseToJsonElement(file.readText()).jsonObject
    }

    /** 按表名索引某个版本 schema 里的全部实体定义。 */
    private fun entitiesOf(fileName: String): Map<String, JsonObject> = schemaRoot(fileName)
        .getValue("database").jsonObject
        .getValue("entities").jsonArray
        .associate { it.jsonObject["tableName"]!!.jsonPrimitive.content to it.jsonObject }

    private fun promptEntity(): JsonObject = entitiesOf("7.json").getValue("prompts")

    private fun databaseSource(): File = File(
        appDir(),
        "src/main/java/com/lirecord/note/data/local/database/LiRecordDatabase.kt",
    )

    /**
     * 取出 `MIGRATION_6_7` 里每条 `execSQL` 的完整 SQL。
     *
     * 区间从 `val MIGRATION_6_7` 定格到「下一个 `val MIGRATION_x_y` 声明」或文件末尾，
     * 这样后续版本在它后面追加 v8 迁移也不会被算进来。
     */
    private fun migrationStatements(): List<String> {
        val source = databaseSource().readText()
        val start = source.indexOf("val MIGRATION_6_7")
        assertTrue("LiRecordDatabase 里找不到 val MIGRATION_6_7", start >= 0)
        val afterStart = source.substring(start + "val MIGRATION_6_7".length)
        val next = Regex("""val\s+MIGRATION_\d+_\d+\s*=""").find(afterStart)
        val end = next?.let { start + "val MIGRATION_6_7".length + it.range.first } ?: source.length

        return source.substring(start, end)
            .split("db.execSQL").drop(1)
            .map { chunk ->
                Regex("\"([^\"]*)\"").findAll(chunk).joinToString("") { it.groupValues[1] }
            }
            .filter { it.isNotBlank() }
    }

    /** schema 里表名写成 `${TABLE_NAME}` 占位符，迁移语句里是真实表名。 */
    private fun String.resolveTableName(): String = replace("\${TABLE_NAME}", "prompts")

    private fun normalize(sql: String): String = sql
        .replace("\${TABLE_NAME}", "prompts")
        .replace(Regex("\\s+"), " ")
        .trim()
        .trimEnd(';')
}
