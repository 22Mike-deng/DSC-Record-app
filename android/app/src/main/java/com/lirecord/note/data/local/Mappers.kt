package com.lirecord.note.data.local

import com.lirecord.note.data.local.entity.AlbumEntity
import com.lirecord.note.data.local.entity.CategoryEntity
import com.lirecord.note.data.local.entity.CreationRecordEntity
import com.lirecord.note.data.local.relation.AlbumCountRow
import com.lirecord.note.data.local.relation.CategoryCountRow
import com.lirecord.note.data.local.relation.RecordWithRelations
import com.lirecord.note.domain.model.Album
import com.lirecord.note.domain.model.Category
import com.lirecord.note.domain.model.CreationRecord
import com.lirecord.note.domain.model.RecordDetails
import com.lirecord.note.domain.repository.AlbumWithCount
import com.lirecord.note.domain.repository.CategoryWithCount
import java.time.Instant

/** 时间字段以 UTC 毫秒入库，在映射层与 [Instant] 互转。 */

fun CategoryEntity.toDomain(): Category = Category(
    id = id,
    name = name,
    createdAt = Instant.ofEpochMilli(createdAt),
    updatedAt = Instant.ofEpochMilli(updatedAt),
)

fun AlbumEntity.toDomain(): Album = Album(
    id = id,
    name = name,
    createdAt = Instant.ofEpochMilli(createdAt),
    updatedAt = Instant.ofEpochMilli(updatedAt),
)

fun CreationRecordEntity.toDomain(): CreationRecord = CreationRecord(
    id = id,
    type = recordType,
    title = title,
    contentUrl = contentUrl,
    imageUrls = RecordImageUrls.decode(imageUrls),
    prompt = prompt,
    categoryId = categoryId,
    albumId = albumId,
    createdAt = Instant.ofEpochMilli(createdAt),
    updatedAt = Instant.ofEpochMilli(updatedAt),
    pinnedAt = pinnedAt?.let { Instant.ofEpochMilli(it) },
)

fun RecordWithRelations.toDomain(): RecordDetails = RecordDetails(
    record = record.toDomain(),
    category = category.toDomain(),
    album = album?.toDomain(),
)

fun CategoryCountRow.toDomain(): CategoryWithCount = CategoryWithCount(
    category = category.toDomain(),
    recordCount = recordCount,
)

fun AlbumCountRow.toDomain(): AlbumWithCount = AlbumWithCount(
    album = album.toDomain(),
    recordCount = recordCount,
)
