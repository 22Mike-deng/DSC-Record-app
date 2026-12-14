package com.lirecord.note.data.backup

import com.lirecord.note.domain.model.Skill
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

/**
 * Skills 备份的「跨格式误判」防线。
 *
 * 应用里同时存在三套 JSON：
 * 1. 设置页全量备份 [BackupBundle]：无 `kind`，`formatVersion = 2`，也带 `skills` 段；
 * 2. 词云库备份：无 `kind`，`formatVersion = 1`，只有 `keywords`；
 * 3. 本文件 `lirecord-skills`。
 *
 * 三者字段高度重叠，只要解析侧用「`kind` 默认值 + `skills` 默认空列表」，
 * 用户把 1/2 选进 Skills 导入就会被静默当成空备份（或反过来报「版本过高」）。
 * 这些用例把「必须拒绝 + 拒绝文案必须指向选错文件」钉死在编解码层。
 */
class SkillsBackupCrossFormatTest {

    private fun assertRejectedAsNotSkillsBackup(raw: String) {
        val error = assertThrows(SkillsBackupException::class.java) {
            SkillsBackupCodec.decode(raw)
        }
        val message = error.message.orEmpty()
        assertTrue("必须提示选错文件，实际提示：$message", message.contains("不是"))
        assertTrue("必须点明是 Skills 备份，实际提示：$message", message.contains("Skills"))
        assertTrue("不能把选错文件说成版本过高，实际提示：$message", !message.contains("版本过高"))
    }

    /** 设置页全量备份（v2）：没有 kind，formatVersion 更高，且 skills 段结构与本格式一致。 */
    private val fullBackupJson = """
        {
          "formatVersion": 2,
          "exportedAt": "2026-12-14T08:00:00Z",
          "categories": [ { "id": 1, "name": "默认", "createdAt": 1, "updatedAt": 1 } ],
          "albums": [],
          "records": [],
          "skills": [
            {
              "name": "漫剧老李 Skill",
              "category": "视频",
              "prompt": "安装这个skill",
              "sourceUrl": "https://github.com/example/x.git",
              "favorite": true,
              "createdAt": 1700000000000
            }
          ]
        }
    """.trimIndent()

    /** 词云库备份：没有 kind、没有 skills，formatVersion 恰好等于 1 —— 最容易被误判为「空 Skills 备份」。 */
    private val keywordBackupJson = """
        {
          "formatVersion": 1,
          "exportedAt": "2026-12-14T08:00:00Z",
          "keywords": [
            { "kind": "subject", "category": "人物", "text": "少女" }
          ]
        }
    """.trimIndent()

    @Test
    fun `设置页全量备份不能被当成 Skills 备份`() {
        assertRejectedAsNotSkillsBackup(fullBackupJson)
    }

    @Test
    fun `词云库备份不能被当成空 Skills 备份`() {
        assertRejectedAsNotSkillsBackup(keywordBackupJson)
    }

    @Test
    fun `空对象不能被当成空 Skills 备份`() {
        assertRejectedAsNotSkillsBackup("{}")
    }

    @Test
    fun `显式 kind 为 null 也要被拒`() {
        assertRejectedAsNotSkillsBackup(
            """{ "kind": null, "formatVersion": 1, "skills": [] }""",
        )
    }

    @Test
    fun `只有 skills 与版本号而缺 kind 时不能导入`() {
        assertRejectedAsNotSkillsBackup(
            """
            {
              "formatVersion": 1,
              "skills": [ { "name": "a", "category": "b", "prompt": "c" } ]
            }
            """.trimIndent(),
        )
    }

    @Test
    fun `kind 大小写不同视为别的文件`() {
        assertRejectedAsNotSkillsBackup(
            """{ "kind": "LiRecord-Skills", "formatVersion": 1, "skills": [] }""",
        )
    }

    @Test
    fun `kind 带多余空格视为别的文件`() {
        assertRejectedAsNotSkillsBackup(
            """{ "kind": " lirecord-skills ", "formatVersion": 1, "skills": [] }""",
        )
    }

    @Test
    fun `kind 正确但版本更高时提示升级应用`() {
        val error = assertThrows(SkillsBackupException::class.java) {
            SkillsBackupCodec.decode(
                """{ "kind": "lirecord-skills", "formatVersion": 2, "skills": [] }""",
            )
        }
        val message = error.message.orEmpty()
        assertTrue("实际提示：$message", message.contains("版本过高"))
        assertTrue("实际提示：$message", message.contains("v2"))
    }

    @Test
    fun `kind 正确但版本为 0 时提示重新导出`() {
        val error = assertThrows(SkillsBackupException::class.java) {
            SkillsBackupCodec.decode(
                """{ "kind": "lirecord-skills", "formatVersion": 0, "skills": [] }""",
            )
        }
        assertTrue("实际提示：${error.message}", error.message.orEmpty().contains("不受支持"))
    }

    @Test
    fun `空字符串与空白文件被拒`() {
        listOf("", "   ", "\n").forEach { raw ->
            assertThrows(
                "输入：<$raw>",
                SkillsBackupException::class.java,
            ) { SkillsBackupCodec.decode(raw) }
        }
    }

    @Test
    fun `顶层是数组或标量时被拒`() {
        listOf("[]", "[1,2,3]", "\"lirecord-skills\"", "123", "null").forEach { raw ->
            assertThrows(
                "输入：$raw",
                SkillsBackupException::class.java,
            ) { SkillsBackupCodec.decode(raw) }
        }
    }

    @Test
    fun `条目缺必填字段时整份文件被拒`() {
        val error = assertThrows(SkillsBackupException::class.java) {
            SkillsBackupCodec.decode(
                """
                {
                  "kind": "lirecord-skills",
                  "formatVersion": 1,
                  "skills": [ { "name": "只有名字" } ]
                }
                """.trimIndent(),
            )
        }
        assertTrue("实际提示：${error.message}", error.message.orEmpty().contains("Skills 备份"))
    }

    @Test
    fun `空库导出的文件必须是空数组且带三个身份字段`() {
        val fixed = Instant.parse("2026-12-14T08:00:00Z")
        val text = SkillsBackupCodec.encode(emptyList(), now = fixed)

        assertTrue("必须写出空的 skills 数组，实际：$text", text.contains("\"skills\": []"))
        assertTrue(text.contains("\"kind\": \"lirecord-skills\""))
        assertTrue(text.contains("\"formatVersion\": 1"))
        assertTrue(text.contains(fixed.toString()))
        assertTrue("空数组仍要能读回空列表", SkillsBackupCodec.decode(text).isEmpty())
    }

    @Test
    fun `多条目往返时转义字符与空白处理都保真`() {
        val one = Skill(
            id = 1L,
            name = "带\"引号\"的名字",
            category = "写作",
            prompt = "第一行\t制表符\n第二行 \\反斜杠\\\n  第四行 😀 缩进",
            sourceUrl = null,
            favorite = true,
            pinnedAt = Instant.ofEpochMilli(1_700_000_999_000),
            createdAt = Instant.ofEpochMilli(1_600_000_000_000),
            updatedAt = Instant.ofEpochMilli(1_600_000_000_000),
        )
        val two = Skill(
            id = 2L,
            name = " 首尾有空格的名称 ",
            category = "视频",
            prompt = "  只有首尾空白需要去掉  ",
            sourceUrl = "  https://github.com/example/y.git  ",
            favorite = false,
            pinnedAt = null,
            createdAt = Instant.ofEpochMilli(1_650_000_000_000),
            updatedAt = Instant.ofEpochMilli(1_650_000_000_000),
        )

        val text = SkillsBackupCodec.encode(listOf(one, two), now = Instant.EPOCH)
        val items = SkillsBackupCodec.decode(text)

        assertEquals(2, items.size)
        val first = items[0]
        assertEquals(one.name, first.name)
        assertEquals(one.prompt, first.prompt)
        assertNull("空来源导出为 null", first.sourceUrl)
        assertTrue(first.favorite)
        assertEquals(one.pinnedAt?.toEpochMilli(), first.pinnedAt)
        assertEquals(one.createdAt.toEpochMilli(), first.createdAt)

        val second = items[1]
        assertEquals("首尾空白的名称按原样写出，导入侧再 trim", two.name.trim(), second.name.trim())
        assertEquals("只有首尾空白被去掉，中间不动", "只有首尾空白需要去掉", second.prompt)
        assertEquals("https://github.com/example/y.git", second.sourceUrl)
        assertEquals(false, second.favorite)
        assertNull(second.pinnedAt)
    }

    @Test
    fun `导出顺序与传入顺序一致`() {
        fun skill(id: Long) = Skill(
            id = id,
            name = "n$id",
            category = "c",
            prompt = "p$id",
            createdAt = Instant.ofEpochMilli(id),
            updatedAt = Instant.ofEpochMilli(id),
        )
        val items = SkillsBackupCodec.decode(
            SkillsBackupCodec.encode(listOf(skill(3), skill(1), skill(2))),
        )
        assertEquals(listOf("n3", "n1", "n2"), items.map { it.name })
    }

    @Test
    fun `编解码不篡改 createdAt 与 pinnedAt 的原始数值`() {
        val raw = """
            {
              "kind": "lirecord-skills",
              "formatVersion": 1,
              "exportedAt": "2026-12-14T08:00:00Z",
              "skills": [
                { "name": "a", "category": "b", "prompt": "c", "createdAt": 0, "pinnedAt": 946684800000 }
              ]
            }
        """.trimIndent()

        val item = SkillsBackupCodec.decode(raw).single()
        // createdAt = 0 属于「旧文件」，补当前时间发生在导入层；编解码层不得擅自改写
        assertEquals(0L, item.createdAt)
        assertEquals(946684800000L, item.pinnedAt)
    }

    @Test
    fun `超大文本可在编解码层解析，4MB 限制只属于文件读取层`() {
        // 8000 字提示词 × 40 条 ≈ 320 KB，远小于 4 MB 上限，但足以覆盖正常上限内的大文件
        val prompt = "提".repeat(8_000)
        val skills = (1..40).map { index ->
            Skill(
                id = index.toLong(),
                name = "Skill $index",
                category = "视频",
                prompt = prompt,
                createdAt = Instant.ofEpochMilli(index.toLong()),
                updatedAt = Instant.ofEpochMilli(index.toLong()),
            )
        }
        val text = SkillsBackupCodec.encode(skills)
        assertTrue("构造的文件应超过 300 KB", text.length > 300_000)
        assertEquals(40, SkillsBackupCodec.decode(text).size)
    }
}
