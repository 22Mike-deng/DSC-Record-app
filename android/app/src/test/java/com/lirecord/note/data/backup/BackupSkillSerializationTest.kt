package com.lirecord.note.data.backup

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 备份格式的版本与旧文件兼容性约定：
 * - 当前文件版本由 [BackupBundle.CURRENT_FORMAT_VERSION] 标记（1.2.0 起 v2 带 `skills` 段，
 *   1.2.2 起 v3 追加 `prompts` 段）；
 * - 旧文件缺少新增段，解析后为空集合，可以继续导入（导入只拒绝「大于当前版本」）。
 */
class BackupSkillSerializationTest {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    @Test
    fun `当前格式版本为 3`() {
        assertEquals(3, BackupBundle.CURRENT_FORMAT_VERSION)
    }

    @Test
    fun `新备份包含 skills 段并可回读`() {
        val bundle = BackupBundle(
            formatVersion = BackupBundle.CURRENT_FORMAT_VERSION,
            exportedAt = "2026-12-14T00:00:00Z",
            skills = listOf(
                BackupSkill(
                    name = "漫剧老李 Skill",
                    category = "视频",
                    prompt = "安装这个skill：https://github.com/a/b.git",
                    sourceUrl = "https://github.com/a/b.git",
                    favorite = true,
                    pinnedAt = 10L,
                    createdAt = 5L,
                ),
            ),
        )

        val text = json.encodeToString(BackupBundle.serializer(), bundle)
        val decoded = json.decodeFromString(BackupBundle.serializer(), text)

        assertEquals(BackupBundle.CURRENT_FORMAT_VERSION, decoded.formatVersion)
        assertEquals(1, decoded.skills.size)
        val skill = decoded.skills.first()
        assertEquals("漫剧老李 Skill", skill.name)
        assertEquals("视频", skill.category)
        assertEquals("https://github.com/a/b.git", skill.sourceUrl)
        assertTrue(skill.favorite)
        assertEquals(10L, skill.pinnedAt)
        assertEquals(5L, skill.createdAt)
    }

    @Test
    fun `v1 旧备份缺少 skills 段时按空集合处理`() {
        val legacy = """
            {
              "formatVersion": 1,
              "exportedAt": "2026-12-05T10:00:00Z",
              "categories": [],
              "albums": [],
              "records": []
            }
        """.trimIndent()

        val bundle = json.decodeFromString(BackupBundle.serializer(), legacy)

        assertEquals(1, bundle.formatVersion)
        assertTrue(bundle.skills.isEmpty())
        // 导入放行条件：只有「大于当前版本」才算不受支持
        assertTrue(bundle.formatVersion <= BackupBundle.CURRENT_FORMAT_VERSION)
    }

    @Test
    fun `BackupSkill 的可选字段可以省略`() {
        val raw = """{"name":"A","category":"视频","prompt":"p"}"""

        val skill = json.decodeFromString(BackupSkill.serializer(), raw)

        assertNull(skill.sourceUrl)
        assertFalse(skill.favorite)
        assertNull(skill.pinnedAt)
        assertNull(skill.createdAt)
    }
}
