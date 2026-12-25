package com.lirecord.note.domain.model

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 发版一致性守卫（QA 独立验证）：versionName / versionCode 必须与更新记录最新一条对齐，
 * 并且本次「外观自定义背景新增系统背景」不改数据库结构（Room 仍 v7、无新增 schema 文件）。
 */
class ReleaseVersionGuardTest {

    /** 工程根：Gradle 单测的工作目录可能是模块目录（app）也可能是工程根，两种都要能定位。 */
    private val root: File by lazy {
        listOf(File(".").absoluteFile.normalize(), File("..").absoluteFile.normalize())
            .first { File(it, "app/build.gradle.kts").isFile }
    }
    private val gradle: String by lazy { File(root, "app/build.gradle.kts").readText() }
    private val database: String by lazy {
        File(root, "app/src/main/java/com/lirecord/note/data/local/database/LiRecordDatabase.kt").readText()
    }

    @Test
    fun `versionName 与 versionCode 对得上 1_3_3 与 39`() {
        val versionName = Regex("""versionName\s*=\s*"([^"]+)"""").find(gradle)?.groupValues?.get(1)
        val versionCode = Regex("""versionCode\s*=\s*(\d+)""").find(gradle)?.groupValues?.get(1)?.toIntOrNull()
        assertEquals("versionName 应为 1.3.3", "1.3.3", versionName)
        assertEquals("versionCode 应为 39", 39, versionCode)
        assertEquals(
            "更新记录最新一条必须与 versionName 一致，否则设置页「更新记录」会落后于安装包",
            versionName,
            AppChangelog.entries.first().version,
        )
        assertEquals("发版日期", "2026-12-25", AppChangelog.entries.first().date)
        assertTrue(
            "打包产物命名沿用 DSC-Record-app-v\${versionName}",
            gradle.contains("DSC-Record-app-v\${versionName}"),
        )
    }

    @Test
    fun `Room 版本仍为 7 且未新增 schema 文件`() {
        assertTrue("数据库版本应为 7：本次只加外观资源与领域规则", database.contains("version = 7,"))
        val schemaDir = File(root, "app/schemas/com.lirecord.note.data.local.database.LiRecordDatabase")
        assertTrue("找不到 Room schema 目录", schemaDir.isDirectory)
        val jsonFiles = schemaDir.listFiles { file -> file.isFile && file.name.endsWith(".json") }
            ?.map { it.name } ?: emptyList()
        assertEquals(
            "schema 文件应仍只有 1~7.json（不新增也不删除）",
            (1..7).map { "$it.json" }.sorted(),
            jsonFiles.sorted(),
        )
    }
}
