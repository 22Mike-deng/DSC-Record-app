package com.lirecord.note.data.backup

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 全量备份 v3（1.2.2 起）新增 `prompts` 段的兼容性约定。
 *
 * - v1 / v2 旧文件没有该段：解析为空集合，导入行为与 v1.2.1 完全一致；
 * - v3 文件带 `prompts` 段：每个字段都能原样回读；
 * - `prompts` 必须保留默认值：改成必填等于让全部旧备份解析失败。
 */
class BackupPromptsSerializationTest {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    @Test
    fun `v2 旧备份缺少 prompts 段时为空集合`() {
        val legacy = """
            {
              "formatVersion": 2,
              "exportedAt": "2026-12-14T10:00:00Z",
              "categories": [],
              "albums": [],
              "records": [],
              "skills": [
                { "name": "老李 Skill", "category": "视频", "prompt": "安装这个skill", "favorite": true }
              ]
            }
        """.trimIndent()

        val bundle = json.decodeFromString(BackupBundle.serializer(), legacy)

        assertEquals(2, bundle.formatVersion)
        assertEquals(1, bundle.skills.size)
        assertTrue("v2 备份不该凭空多出提示词", bundle.prompts.isEmpty())
        assertTrue("v2 备份必须仍被版本闸门放行", bundle.formatVersion <= BackupBundle.CURRENT_FORMAT_VERSION)
    }

    @Test
    fun `v1 旧备份解析后 skills 与 prompts 都是空集合`() {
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
        assertTrue(bundle.prompts.isEmpty())
        assertTrue(bundle.formatVersion <= BackupBundle.CURRENT_FORMAT_VERSION)
    }

    @Test
    fun `v3 新备份带 prompts 段并可原样回读`() {
        val bundle = BackupBundle(
            formatVersion = BackupBundle.CURRENT_FORMAT_VERSION,
            exportedAt = "2026-12-19T08:00:00Z",
            prompts = listOf(
                BackupPrompt(
                    title = "雨夜赛博朋克",
                    kind = "IMAGE",
                    category = "PORTRAIT",
                    prompt = "第一行：霓虹街景 🎬\n第二行：保留缩进\n  第三行",
                    createdAt = 1_700_000_000_000,
                ),
                BackupPrompt(
                    title = "",
                    kind = "VIDEO",
                    category = "CAMERA",
                    prompt = "慢推镜头",
                    createdAt = 1_700_000_001_000,
                ),
            ),
        )

        val text = json.encodeToString(BackupBundle.serializer(), bundle)
        val decoded = json.decodeFromString(BackupBundle.serializer(), text)

        assertTrue("v3 导出必须写出 prompts 段：$text", text.contains("\"prompts\""))
        assertTrue("v3 导出必须写出 formatVersion 3：$text", text.contains("\"formatVersion\":3"))
        assertEquals(3, decoded.formatVersion)
        assertTrue("v3 备份不该凭空多出 skills", decoded.skills.isEmpty())
        assertEquals(2, decoded.prompts.size)

        val first = decoded.prompts[0]
        assertEquals("雨夜赛博朋克", first.title)
        assertEquals("IMAGE", first.kind)
        assertEquals("PORTRAIT", first.category)
        assertEquals("第一行：霓虹街景 🎬\n第二行：保留缩进\n  第三行", first.prompt)
        assertEquals(1_700_000_000_000L, first.createdAt!!)

        val second = decoded.prompts[1]
        assertEquals("无标题导出为空串", "", second.title)
        assertEquals("VIDEO", second.kind)
        assertEquals("CAMERA", second.category)
    }

    @Test
    fun `BackupPrompt 的 title 与 createdAt 可以省略`() {
        val raw = """{"kind":"COMBO","category":"WORKFLOW","prompt":"先分镜再出图"}"""

        val prompt = json.decodeFromString(BackupPrompt.serializer(), raw)

        assertEquals("", prompt.title)
        assertNull("缺省 createdAt 必须保持 null，由导入层补当前时间", prompt.createdAt)
        assertEquals("COMBO", prompt.kind)
        assertEquals("WORKFLOW", prompt.category)
    }

    @Test
    fun `BackupPrompt 不带本地自增 id`() {
        val text = json.encodeToString(
            BackupPrompt.serializer(),
            BackupPrompt(title = "A", kind = "IMAGE", category = "PORTRAIT", prompt = "p", createdAt = 1L),
        )

        assertFalse("备份形态里不该出现本地 id，跨设备没有意义：$text", text.contains("\"id\""))
    }

    @Test
    fun `v3 的 prompts 为空数组时与不写该段等价`() {
        val withSection = """
            {"formatVersion":3,"exportedAt":"2026-12-19T08:00:00Z","prompts":[]}
        """.trimIndent()
        val withoutSection = """
            {"formatVersion":3,"exportedAt":"2026-12-19T08:00:00Z"}
        """.trimIndent()

        assertTrue(json.decodeFromString(BackupBundle.serializer(), withSection).prompts.isEmpty())
        assertTrue(json.decodeFromString(BackupBundle.serializer(), withoutSection).prompts.isEmpty())
    }
}
