package com.lirecord.note.data.backup

import com.lirecord.note.domain.model.KeywordKind
import com.lirecord.note.domain.model.Prompt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

/**
 * 提示词库专属备份的编解码约定与跨格式防线。
 *
 * 应用里同时存在多套 JSON：设置页全量备份（无 `kind`、带 `formatVersion = 3` 与 `prompts` 段）、
 * Skills 备份（`kind = lirecord-skills`）、词云库备份（无 `kind`、`formatVersion = 1`）。
 * 这些用例锁住「必须拒绝 + 拒绝文案指向选错文件」，绝不出现「导入完成：新增 0 条」或「版本过高」。
 */
class PromptBackupCodecTest {

    private val exportedAt = Instant.parse("2026-12-19T08:00:00Z")

    private fun prompt(
        id: Long = 1L,
        kind: KeywordKind = KeywordKind.IMAGE,
        category: String = "PORTRAIT",
        title: String = "",
        prompt: String = "雨夜街道，霓虹灯牌",
        createdAt: Instant = Instant.ofEpochMilli(1_700_000_000_000),
    ) = Prompt(
        id = id,
        kind = kind,
        categoryCode = category,
        title = title,
        prompt = prompt,
        createdAt = createdAt,
        updatedAt = createdAt,
    )

    private fun assertRejectedAsNotPromptBackup(raw: String) {
        val error = assertThrows(PromptBackupException::class.java) {
            PromptBackupCodec.decode(raw)
        }
        val message = error.message.orEmpty()
        assertEquals("不是本应用的提示词库备份", message)
        assertTrue("不能把选错文件说成版本过高，实际提示：$message", !message.contains("版本过高"))
    }

    @Test
    fun `导出再导入后每个字段都保持不变`() {
        val one = prompt(
            kind = KeywordKind.IMAGE,
            category = "PORTRAIT",
            title = "雨夜赛博朋克",
            prompt = "第一行：霓虹街景 🎬\n第二行：保留换行\n  第三行：保留缩进",
            createdAt = Instant.ofEpochMilli(1_699_000_000_000),
        )
        val two = prompt(
            id = 2L,
            kind = KeywordKind.VIDEO,
            category = "CAMERA",
            title = "",
            prompt = "  慢推镜头，从街角推近人物  ",
            createdAt = Instant.ofEpochMilli(1_700_000_999_000),
        )
        val three = prompt(
            id = 3L,
            kind = KeywordKind.COMBO,
            category = "WORKFLOW",
            title = "工作流",
            prompt = "先分镜再出图",
        )

        val text = PromptBackupCodec.encode(listOf(one, two, three), now = exportedAt)
        val items = PromptBackupCodec.decode(text)

        assertEquals(3, items.size)
        val first = items[0]
        assertEquals("雨夜赛博朋克", first.title)
        assertEquals("IMAGE", first.kind)
        assertEquals("PORTRAIT", first.category)
        assertEquals(one.prompt, first.prompt)
        assertEquals(one.createdAt.toEpochMilli(), first.createdAt)

        val second = items[1]
        assertEquals("无标题导出为空串", "", second.title)
        assertEquals("VIDEO", second.kind)
        assertEquals("提示词只去首尾空白，内部原样", "慢推镜头，从街角推近人物", second.prompt)

        val third = items[2]
        assertEquals("COMBO", third.kind)
        assertEquals("WORKFLOW", third.category)

        assertTrue("导出时间固定为传入的 now", text.contains(exportedAt.toString()))
        assertTrue("文件必须带身份标记", text.contains("\"kind\": \"lirecord-prompts\""))
        assertTrue(text.contains("\"formatVersion\": 1"))
    }

    @Test
    fun `空库也能导出并解析回空列表`() {
        val text = PromptBackupCodec.encode(emptyList(), now = exportedAt)
        assertTrue("必须写出空的 prompts 数组，实际：$text", text.contains("\"prompts\": []"))
        assertTrue(PromptBackupCodec.decode(text).isEmpty())
    }

    @Test
    fun `缺省 createdAt 在编解码层保持 null 由导入层补齐`() {
        val raw = """
            {
              "kind": "lirecord-prompts",
              "formatVersion": 1,
              "exportedAt": "2026-12-19T08:00:00Z",
              "prompts": [
                { "kind": "IMAGE", "category": "PORTRAIT", "prompt": "只有正文" }
              ]
            }
        """.trimIndent()

        val item = PromptBackupCodec.decode(raw).single()
        assertNull(item.createdAt)
        assertEquals("", item.title)
        assertEquals("只有正文", item.prompt)
    }

    @Test
    fun `缺 kind 的 JSON 被拒为不是提示词库备份`() {
        assertRejectedAsNotPromptBackup(
            """{ "formatVersion": 1, "prompts": [] }""",
        )
    }

    @Test
    fun `kind 为 null 被拒`() {
        assertRejectedAsNotPromptBackup(
            """{ "kind": null, "formatVersion": 1, "prompts": [] }""",
        )
    }

    @Test
    fun `kind 为空串被拒`() {
        assertRejectedAsNotPromptBackup(
            """{ "kind": "", "formatVersion": 1, "prompts": [] }""",
        )
    }

    @Test
    fun `其他 kind 一律被拒`() {
        listOf(
            "lirecord-skills",
            "lirecord-keywords",
            "LiRecord-Prompts",
            " lirecord-prompts ",
            "lirecord-prompts-extra",
        ).forEach { kind ->
            assertRejectedAsNotPromptBackup(
                """{ "kind": "$kind", "formatVersion": 1, "prompts": [] }""",
            )
        }
    }

    @Test
    fun `空对象首报选错文件而不是版本问题`() {
        assertRejectedAsNotPromptBackup("{}")
    }

    @Test
    fun `其余 kind 标错的词云库备份同样先报选错文件`() {
        // 词云库备份现在没有 kind，但用户自己加了 kind 也不该被当成提示词库备份
        assertRejectedAsNotPromptBackup(
            """{ "kind": "lirecord-keywords", "formatVersion": 1, "keywords": [] }""",
        )
    }

    @Test
    fun `空对象与顶层数组被拒`() {
        listOf("{}", "[]", "[1,2,3]", "\"lirecord-prompts\"", "123", "null").forEach { raw ->
            assertThrows(
                "输入：$raw",
                PromptBackupException::class.java,
            ) { PromptBackupCodec.decode(raw) }
        }
    }

    @Test
    fun `身份正确但版本更高时提示升级应用`() {
        val error = assertThrows(PromptBackupException::class.java) {
            PromptBackupCodec.decode(
                """{ "kind": "lirecord-prompts", "formatVersion": 2, "prompts": [] }""",
            )
        }
        val message = error.message.orEmpty()
        assertTrue("实际提示：$message", message.contains("版本过高"))
        assertTrue("实际提示：$message", message.contains("v2"))
    }

    @Test
    fun `身份正确但版本为 0 或负数时提示不受支持`() {
        listOf(0, -1).forEach { version ->
            val error = assertThrows(PromptBackupException::class.java) {
                PromptBackupCodec.decode(
                    """{ "kind": "lirecord-prompts", "formatVersion": $version, "prompts": [] }""",
                )
            }
            assertTrue("v$version 实际提示：${error.message}", error.message.orEmpty().contains("不受支持"))
        }
    }

    @Test
    fun `非法 JSON 提示不是提示词库备份 JSON`() {
        listOf("", "   ", "{", "not json").forEach { raw ->
            val error = assertThrows(PromptBackupException::class.java) {
                PromptBackupCodec.decode(raw)
            }
            assertEquals("文件不是提示词库备份 JSON", error.message)
        }
    }

    @Test
    fun `条目缺必填字段时整份文件被拒`() {
        val error = assertThrows(PromptBackupException::class.java) {
            PromptBackupCodec.decode(
                """
                {
                  "kind": "lirecord-prompts",
                  "formatVersion": 1,
                  "prompts": [ { "title": "只有标题" } ]
                }
                """.trimIndent(),
            )
        }
        assertEquals("文件不是提示词库备份 JSON", error.message)
    }

    @Test
    fun `设置页全量备份 v3 不能被当成提示词库备份`() {
        val fullBackup = """
            {
              "formatVersion": 3,
              "exportedAt": "2026-12-19T08:00:00Z",
              "categories": [],
              "albums": [],
              "records": [],
              "skills": [],
              "prompts": [
                { "title": "", "kind": "IMAGE", "category": "PORTRAIT", "prompt": "雨夜街道", "createdAt": 1 }
              ]
            }
        """.trimIndent()
        assertRejectedAsNotPromptBackup(fullBackup)
    }

    @Test
    fun `设置页全量备份 v3 即使版本号更高也先报选错文件`() {
        val fullBackup = """
            {
              "formatVersion": 9,
              "exportedAt": "2026-12-19T08:00:00Z",
              "prompts": []
            }
        """.trimIndent()
        assertRejectedAsNotPromptBackup(fullBackup)
    }

    @Test
    fun `Skills 备份不能被当成提示词库备份`() {
        assertRejectedAsNotPromptBackup(
            """
            {
              "kind": "lirecord-skills",
              "formatVersion": 1,
              "exportedAt": "2026-12-19T08:00:00Z",
              "skills": [ { "name": "A", "category": "视频", "prompt": "B" } ]
            }
            """.trimIndent(),
        )
    }

    @Test
    fun `词云库备份不能被当成提示词库备份`() {
        assertRejectedAsNotPromptBackup(
            """
            {
              "formatVersion": 1,
              "exportedAt": "2026-12-19T08:00:00Z",
              "keywords": [ { "kind": "IMAGE", "category": "STYLE", "text": "赛博朋克" } ]
            }
            """.trimIndent(),
        )
    }
}
