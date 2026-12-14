package com.lirecord.note.data.local

import com.lirecord.note.data.local.entity.SkillEntity
import com.lirecord.note.data.local.relation.SkillCategoryRow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

/**
 * 实体 ↔ 领域模型映射：库里 `favorite` 是 0/1，来源可能是空串，置顶用可空时间戳。
 * 映射错会让「收藏」永远为真、「来源」按钮永远出现，所以单独锁住这几条规则。
 */
class SkillMappersTest {

    private fun entity(
        favorite: Int = 0,
        sourceUrl: String? = null,
        pinnedAt: Long? = null,
        createdAt: Long = 1_000L,
        updatedAt: Long = 2_000L,
    ) = SkillEntity(
        id = 7,
        name = "漫剧老李 Skill",
        category = "视频",
        prompt = "安装这个skill：https://github.com/a/b.git",
        sourceUrl = sourceUrl,
        favorite = favorite,
        pinnedAt = pinnedAt,
        createdAt = createdAt,
        updatedAt = updatedAt,
    )

    @Test
    fun `favorite 0 与 1 映射为布尔`() {
        assertFalse(entity(favorite = 0).toDomain().favorite)
        assertTrue(entity(favorite = 1).toDomain().favorite)
    }

    @Test
    fun `非 0 的 favorite 也视为已收藏`() {
        assertTrue(entity(favorite = 5).toDomain().favorite)
    }

    @Test
    fun `来源为 null 或空白时视为没有来源`() {
        assertNull(entity(sourceUrl = null).toDomain().sourceUrl)
        assertNull(entity(sourceUrl = "   ").toDomain().sourceUrl)
        assertFalse(entity(sourceUrl = "   ").toDomain().hasSource)
    }

    @Test
    fun `置顶时间映射为 Instant 且 isPinned 一致`() {
        val pinned = entity(pinnedAt = 1_700_000_000_000L).toDomain()
        assertEquals(Instant.ofEpochMilli(1_700_000_000_000L), pinned.pinnedAt)
        assertTrue(pinned.isPinned)

        val normal = entity(pinnedAt = null).toDomain()
        assertNull(normal.pinnedAt)
        assertFalse(normal.isPinned)
        assertEquals(Instant.ofEpochMilli(1_000L), normal.createdAt)
        assertEquals(Instant.ofEpochMilli(2_000L), normal.updatedAt)
    }

    @Test
    fun `git 来源不能一键打开但可以复制`() {
        val gitSkill = entity(sourceUrl = "git@github.com:c/d.git").toDomain()
        assertTrue(gitSkill.hasSource)
        assertNull(gitSkill.webSourceUrl)

        val webSkill = entity(sourceUrl = "https://github.com/c/d").toDomain()
        assertEquals("https://github.com/c/d", webSkill.webSourceUrl)
    }

    @Test
    fun `类别行映射保留条数`() {
        val row = SkillCategoryRow(category = "视频", count = 3).toDomain()
        assertEquals("视频", row.category)
        assertEquals(3, row.count)
    }
}
