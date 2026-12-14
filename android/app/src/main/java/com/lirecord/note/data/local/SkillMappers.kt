package com.lirecord.note.data.local

import com.lirecord.note.data.local.entity.SkillEntity
import com.lirecord.note.data.local.relation.SkillCategoryRow
import com.lirecord.note.domain.model.Skill
import com.lirecord.note.domain.model.SkillCategoryCount
import java.time.Instant

/** Skill 的实体 ↔ 领域模型映射；`favorite` 在库里是 0/1，对外统一成布尔。 */
fun SkillEntity.toDomain(): Skill = Skill(
    id = id,
    name = name,
    category = category,
    prompt = prompt,
    sourceUrl = sourceUrl?.takeIf { it.isNotBlank() },
    favorite = favorite != 0,
    pinnedAt = pinnedAt?.let { Instant.ofEpochMilli(it) },
    createdAt = Instant.ofEpochMilli(createdAt),
    updatedAt = Instant.ofEpochMilli(updatedAt),
)

fun SkillCategoryRow.toDomain(): SkillCategoryCount = SkillCategoryCount(
    category = category,
    count = count,
)
