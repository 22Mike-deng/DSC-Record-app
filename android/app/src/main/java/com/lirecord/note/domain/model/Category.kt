package com.lirecord.note.domain.model

import java.time.Instant

data class Category(
    val id: Long,
    val name: String,
    val createdAt: Instant,
    val updatedAt: Instant,
)

data class Album(
    val id: Long,
    val name: String,
    val createdAt: Instant,
    val updatedAt: Instant,
)
