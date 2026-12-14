package com.lirecord.note.data.backup

import com.lirecord.note.domain.model.Skill
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

/**
 * Skills 专属备份的编解码约定。
 *
 * 这些用例只跑纯 JVM：Uri / Room 那一层由界面与手工验证覆盖，
 * 这里锁住的是「文件写出去还能原样读回来」以及三类拒绝消息。
 */
class SkillsBackupCodecTest {

    private val exportedAt = Instant.parse("2026-12-14T08:00:00Z")

    private fun skill(
        name: String = "漫剧老李 Skill",
        category: String = "视频",
        prompt: String = "安装这个skill：https://github.com/lixiaoxiao9888-create/manju-laoli-skill.git",
        sourceUrl: String? = "https://github.com/lixiaoxiao9888-create/manju-laoli-skill.git",
        favorite: Boolean = false,
        pinnedAt: Instant? = null,
        createdAt: Instant = Instant.ofEpochMilli(1_700_000_000_000),
    ) = Skill(
        id = 1L,
        name = name,
        category = category,
        prompt = prompt,
        sourceUrl = sourceUrl,
        favorite = favorite,
        pinnedAt = pinnedAt,
        createdAt = createdAt,
        updatedAt = createdAt,
    )

    @Test
    fun `导出再导入后每个字段都保持不变`() {
        val original = skill(
            name = "分镜脚本 Skill",
            category = "写作",
            // 中文 + emoji + 内部换行：提示词的换行是内容的一部分，不能被压平
            prompt = "第一行：写分镜 🎬\n第二行：保留换行\n  第三行：保留缩进",
            sourceUrl = "https://github.com/example/shot-script.git",
            favorite = true,
            pinnedAt = Instant.ofEpochMilli(1_700_000_123_456),
            createdAt = Instant.ofEpochMilli(1_699_000_000_000),
        )

        val text = SkillsBackupCodec.encode(listOf(original), now = exportedAt)
        val items = SkillsBackupCodec.decode(text)

        assertEquals(1, items.size)
        val restored = items.first()
        assertEquals(original.name, restored.name)
        assertEquals(original.category, restored.category)
        assertEquals(original.prompt, restored.prompt)
        assertEquals(original.sourceUrl, restored.sourceUrl)
        assertTrue(restored.favorite)
        assertEquals(original.pinnedAt?.toEpochMilli(), restored.pinnedAt)
        assertEquals(original.createdAt.toEpochMilli(), restored.createdAt)
        assertTrue("导出时间固定为传入的 now", text.contains(exportedAt.toString()))
        assertTrue("文件必须带身份标记", text.contains(SkillsBackupCodec.KIND))
    }

    @Test
    fun `空来源导出为 null 而不是空字符串`() {
        val text = SkillsBackupCodec.encode(listOf(skill(sourceUrl = "   ")), now = exportedAt)
        assertNull(SkillsBackupCodec.decode(text).first().sourceUrl)
    }

    @Test
    fun `空库也能编码出可解析的文件`() {
        val text = SkillsBackupCodec.encode(emptyList(), now = exportedAt)
        assertTrue(SkillsBackupCodec.decode(text).isEmpty())
    }

    @Test
    fun `kind 不匹配时提示不是本应用的备份`() {
        val raw = """
            {
              "kind": "lirecord-full-backup",
              "formatVersion": 1,
              "exportedAt": "2026-12-14T08:00:00Z",
              "skills": []
            }
        """.trimIndent()

        val error = assertThrows(SkillsBackupException::class.java) {
            SkillsBackupCodec.decode(raw)
        }
        assertTrue(
            "实际提示：${error.message}",
            error.message.orEmpty().contains("不是本应用的 Skills 备份"),
        )
    }

    @Test
    fun `更高版本被拒且提示版本过高`() {
        val raw = """
            {
              "kind": "lirecord-skills",
              "formatVersion": 2,
              "exportedAt": "2026-12-14T08:00:00Z",
              "skills": []
            }
        """.trimIndent()

        val error = assertThrows(SkillsBackupException::class.java) {
            SkillsBackupCodec.decode(raw)
        }
        assertTrue("实际提示：${error.message}", error.message.orEmpty().contains("版本过高"))
        assertTrue("应带上具体版本号", error.message.orEmpty().contains("v2"))
    }

    @Test
    fun `非正版本号同样按不支持处理`() {
        val raw = """
            {
              "kind": "lirecord-skills",
              "formatVersion": 0,
              "exportedAt": "2026-12-14T08:00:00Z",
              "skills": []
            }
        """.trimIndent()

        val error = assertThrows(SkillsBackupException::class.java) {
            SkillsBackupCodec.decode(raw)
        }
        assertTrue("实际提示：${error.message}", error.message.orEmpty().contains("不受支持"))
    }

    @Test
    fun `只有必填字段的旧文件可以解析且可选字段取默认值`() {
        val raw = """
            {
              "kind": "lirecord-skills",
              "formatVersion": 1,
              "exportedAt": "2026-12-14T08:00:00Z",
              "skills": [
                {
                  "name": "极简 Skill",
                  "category": "其他",
                  "prompt": "只写提示词"
                }
              ]
            }
        """.trimIndent()

        val item = SkillsBackupCodec.decode(raw).single()
        assertEquals("极简 Skill", item.name)
        assertEquals("其他", item.category)
        assertEquals("只写提示词", item.prompt)
        assertNull(item.sourceUrl)
        assertEquals(false, item.favorite)
        assertNull(item.pinnedAt)
        assertNull(item.createdAt)
    }

    @Test
    fun `未知字段被忽略以便向前兼容`() {
        val raw = """
            {
              "kind": "lirecord-skills",
              "formatVersion": 1,
              "exportedAt": "2026-12-14T08:00:00Z",
              "futureField": "ignored",
              "skills": [
                { "name": "a", "category": "b", "prompt": "c", "tags": ["x"] }
              ]
            }
        """.trimIndent()

        assertEquals("a", SkillsBackupCodec.decode(raw).single().name)
    }

    @Test
    fun `非法 JSON 被拒且提示不是 Skills 备份`() {
        val error = assertThrows(SkillsBackupException::class.java) {
            SkillsBackupCodec.decode("这不是 JSON {{{")
        }
        assertTrue(
            "实际提示：${error.message}",
            error.message.orEmpty().contains("文件不是 Skills 备份 JSON"),
        )
    }

    @Test
    fun `缺少 skills 段视为空备份`() {
        val raw = """
            { "kind": "lirecord-skills", "formatVersion": 1, "exportedAt": "2026-12-14T08:00:00Z" }
        """.trimIndent()

        assertTrue(SkillsBackupCodec.decode(raw).isEmpty())
    }
}
