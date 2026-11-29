package com.lirecord.note.domain.repository

import com.lirecord.note.domain.model.Album
import com.lirecord.note.domain.model.Category
import kotlinx.coroutines.flow.Flow

/** 分类及其记录数量（数量由 SQL 聚合计算，不落库）。 */
data class CategoryWithCount(val category: Category, val recordCount: Int)

data class AlbumWithCount(val album: Album, val recordCount: Int)

interface CategoryRepository {
    fun observeCategories(): Flow<List<CategoryWithCount>>
    fun observeCategory(id: Long): Flow<Category?>
    suspend fun getCategory(id: Long): Category?
    suspend fun createCategory(name: String): SaveResult
    suspend fun renameCategory(id: Long, name: String): SaveResult
    suspend fun deleteCategory(id: Long): DeleteCategoryResult
    suspend fun recordCount(categoryId: Long): Int
}

interface AlbumRepository {
    fun observeAlbums(): Flow<List<AlbumWithCount>>
    fun observeAlbum(id: Long): Flow<Album?>
    suspend fun getAlbum(id: Long): Album?
    suspend fun createAlbum(name: String): SaveResult
    suspend fun renameAlbum(id: Long, name: String): SaveResult
    /** 删除专辑只解除关联，不删除记录（FR-ALB-05）。 */
    suspend fun deleteAlbum(id: Long): DeleteAlbumResult
}
