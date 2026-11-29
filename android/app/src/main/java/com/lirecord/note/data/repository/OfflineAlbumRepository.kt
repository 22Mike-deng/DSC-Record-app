package com.lirecord.note.data.repository

import androidx.room.withTransaction
import com.lirecord.note.data.local.database.LiRecordDatabase
import com.lirecord.note.data.local.entity.AlbumEntity
import com.lirecord.note.data.local.toDomain
import com.lirecord.note.domain.model.Album
import com.lirecord.note.domain.repository.AlbumRepository
import com.lirecord.note.domain.repository.AlbumWithCount
import com.lirecord.note.domain.repository.DeleteAlbumResult
import com.lirecord.note.domain.repository.SaveResult
import com.lirecord.note.domain.validation.NameValidator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class OfflineAlbumRepository(
    private val database: LiRecordDatabase,
) : AlbumRepository {

    private val albumDao = database.albumDao()

    override fun observeAlbums(): Flow<List<AlbumWithCount>> =
        albumDao.observeAllWithCount().map { rows -> rows.map { it.toDomain() } }

    override fun observeAlbum(id: Long): Flow<Album?> =
        albumDao.observeById(id).map { it?.toDomain() }

    override suspend fun getAlbum(id: Long): Album? = albumDao.getById(id)?.toDomain()

    override suspend fun createAlbum(name: String): SaveResult {
        val trimmed = name.trim()
        NameValidator.validateAlbumName(trimmed)?.let { return SaveResult.Invalid(it) }
        if (albumDao.findByName(trimmed) != null) return SaveResult.DuplicateName
        val now = System.currentTimeMillis()
        return try {
            val id = albumDao.insert(AlbumEntity(name = trimmed, createdAt = now, updatedAt = now))
            SaveResult.Success(id)
        } catch (error: Exception) {
            SaveResult.Failure("创建专辑失败，请重试")
        }
    }

    override suspend fun renameAlbum(id: Long, name: String): SaveResult {
        val trimmed = name.trim()
        NameValidator.validateAlbumName(trimmed)?.let { return SaveResult.Invalid(it) }
        val current = albumDao.getById(id) ?: return SaveResult.Failure("专辑不存在")
        if (current.name == trimmed) return SaveResult.Success(id)
        val duplicate = albumDao.findByName(trimmed)
        if (duplicate != null && duplicate.id != id) return SaveResult.DuplicateName
        return try {
            albumDao.update(current.copy(name = trimmed, updatedAt = System.currentTimeMillis()))
            SaveResult.Success(id)
        } catch (error: Exception) {
            SaveResult.Failure("重命名失败，请重试")
        }
    }

    override suspend fun deleteAlbum(id: Long): DeleteAlbumResult = try {
        database.withTransaction {
            // 外键 ON DELETE SET NULL 负责解除关联，记录本身保留（FR-ALB-05）
            val deleted = albumDao.deleteById(id)
            if (deleted > 0) DeleteAlbumResult.Success else DeleteAlbumResult.Failure("专辑不存在")
        }
    } catch (error: Exception) {
        DeleteAlbumResult.Failure("删除专辑失败，请重试")
    }
}
