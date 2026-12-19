package com.lirecord.note.data.local

import com.lirecord.note.data.local.entity.PromptEntity
import com.lirecord.note.domain.model.KeywordKind
import com.lirecord.note.domain.model.Prompt
import java.time.Instant

/** 提示词实体 ↔ 领域模型映射；库里的 `kind` 存的是 [KeywordKind.stored]。 */
fun PromptEntity.toDomain(): Prompt = Prompt(
    id = id,
    kind = KeywordKind.fromStored(kind),
    categoryCode = category,
    title = title,
    prompt = prompt,
    createdAt = Instant.ofEpochMilli(createdAt),
    updatedAt = Instant.ofEpochMilli(updatedAt),
)
