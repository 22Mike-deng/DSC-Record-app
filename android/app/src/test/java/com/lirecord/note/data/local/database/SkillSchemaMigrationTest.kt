package com.lirecord.note.data.local.database

import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v5 → v6 迁移与 KSP 生成的 schema 必须逐字一致。
 *
 * Room 打开数据库时会用 `identityHash` 校验实际表结构，`MIGRATION_5_6` 里任何一处
 * 列名 / NOT NULL / DEFAULT / 索引列顺序的笔误都会让升级用户直接崩溃
 * （`Migration didn't properly handle: skills`），而纯 JVM 单测跑不到真实的 SQLite，
 * 所以在文本层面对齐两条事实来源：`app/schemas/.../6.json` 与 `LiRecordDatabase.kt`。
 *
 * 1.2.2 起数据库来到 **v7**（新增 prompts 表）：本类仍只守 v5 → v6 这一段 ——
 * 6.json 是 KSP 生成后入库的定稿，属于历史事实，不该为了迁就新版本被改动；
 * v6 → v7 的守卫单独放在 [PromptSchemaMigrationTest]。
 */
class SkillSchemaMigrationTest {

    @Test
    fun `数据库版本为 7 且导出 schema`() {
        val root = schemaRoot("7.json").jsonObject["database"]!!.jsonObject
        assertEquals("7", root["version"]!!.jsonPrimitive.content)

        val source = databaseSource().readText()
        assertTrue(
            "LiRecordDatabase 未声明 version = 7",
            Regex("""version\s*=\s*7\b""").containsMatchIn(source),
        )
    }

    @Test
    fun `6 json 保持 v6 原样不被改动`() {
        // 6.json 是老用户升级链路的定稿：为迁就新版本去改它，等于掩盖真实的迁移缺陷
        val root = schemaRoot("6.json").jsonObject["database"]!!.jsonObject
        assertEquals("6", root["version"]!!.jsonPrimitive.content)
        assertEquals(
            "v6 应有 6 张表（albums / analysis_jobs / categories / creation_records / keywords / skills）",
            setOf("albums", "analysis_jobs", "categories", "creation_records", "keywords", "skills"),
            entitiesOf("6.json").keys,
        )
    }

    @Test
    fun `建表语句与 schema 完全一致`() {
        val expected = skillsEntity()["createSql"]!!.jsonPrimitive.content.resolveTableName()
        val actual = migrationStatements().first { it.startsWith("CREATE TABLE") }

        assertEquals(normalize(expected), normalize(actual))
    }

    @Test
    fun `两个索引的名称与列顺序与 schema 完全一致`() {
        val expected = skillsEntity()["indices"]!!.jsonArray
            .map { it.jsonObject["createSql"]!!.jsonPrimitive.content.resolveTableName() }
        val actual = migrationStatements().filter { it.startsWith("CREATE INDEX") }

        assertEquals(expected.map(::normalize), actual.map(::normalize))
    }

    @Test
    fun `favorite 列带 DEFAULT 0 且不允许为空`() {
        val table = migrationStatements().first { it.startsWith("CREATE TABLE") }
        assertTrue(
            "favorite 缺少 NOT NULL DEFAULT 0，Room 校验会失败：$table",
            table.contains("`favorite` INTEGER NOT NULL DEFAULT 0"),
        )
        assertTrue("source_url 应为可空列：$table", table.contains("`source_url` TEXT,"))
        assertTrue("pinned_at 应为可空列：$table", table.contains("`pinned_at` INTEGER,"))
    }

    @Test
    fun `从 5 到 6 只新增 skills 表`() {
        val before = entitiesOf("5.json")
        val after = entitiesOf("6.json")

        assertEquals(
            "v6 新增的表应只有 skills",
            setOf("skills"),
            after.keys - before.keys,
        )
        assertTrue("v6 不应删除任何表", (before.keys - after.keys).isEmpty())

        // 其余 5 张表必须逐字不变：迁移里没有改动它们，一旦变了老用户升级就会崩在 Room 校验上
        (before.keys intersect after.keys).sorted().forEach { table ->
            assertEquals(
                "表 $table 的结构在 5 → 6 之间被改动了，但 MIGRATION_5_6 没有对应改动",
                before[table].toString(),
                after[table].toString(),
            )
        }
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

    private fun databaseSource(): File = File(
        appDir(),
        "src/main/java/com/lirecord/note/data/local/database/LiRecordDatabase.kt",
    )

    private fun skillsEntity(): JsonObject = entitiesOf("6.json").getValue("skills")

    /**
     * 取出 `MIGRATION_5_6` 里每条 `execSQL` 的完整 SQL。
     * 源码用字符串拼接书写，所以按 `db.execSQL` 切开后把每段里的字面量依次连起来。
     */
    private fun migrationStatements(): List<String> {
        val source = databaseSource().readText()
        val block = source.substringAfter("val MIGRATION_5_6").substringBefore("fun build")
        return block.split("db.execSQL").drop(1)
            .map { chunk ->
                Regex("\"([^\"]*)\"").findAll(chunk).joinToString("") { it.groupValues[1] }
            }
            .filter { it.isNotBlank() }
    }

    /** schema 里表名写成 `${TABLE_NAME}` 占位符，迁移语句里是真实表名。 */
    private fun String.resolveTableName(): String = replace("\${TABLE_NAME}", "skills")

    private fun normalize(sql: String): String = sql
        .replace("\${TABLE_NAME}", "skills")
        .replace(Regex("\\s+"), " ")
        .trim()
        .trimEnd(';')
}
