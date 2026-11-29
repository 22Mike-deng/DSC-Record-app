package com.lirecord.note.data.repository

import androidx.room.withTransaction
import com.lirecord.note.data.local.database.LiRecordDatabase
import com.lirecord.note.data.local.entity.CategoryEntity
import com.lirecord.note.data.local.toDomain
import com.lirecord.note.domain.model.Category
import com.lirecord.note.domain.repository.CategoryRepository
import com.lirecord.note.domain.repository.CategoryWithCount
import com.lirecord.note.domain.repository.DeleteCategoryResult
import com.lirecord.note.domain.repository.SaveResult
import com.lirecord.note.domain.validation.NameValidator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class OfflineCategoryRepository(
    private val database: LiRecordDatabase,
) : CategoryRepository {

    private val categoryDao = database.categoryDao()
    private val recordDao = database.recordDao()

    override fun observeCategories(): Flow<List<CategoryWithCount>> =
        categoryDao.observeAllWithCount().map { rows -> rows.map { it.toDomain() } }

    override fun observeCategory(id: Long): Flow<Category?> =
        categoryDao.observeById(id).map { it?.toDomain() }

    override suspend fun getCategory(id: Long): Category? = categoryDao.getById(id)?.toDomain()

    override suspend fun createCategory(name: String): SaveResult {
        val trimmed = name.trim()
        NameValidator.validateCategoryName(trimmed)?.let { return SaveResult.Invalid(it) }
        if (categoryDao.findByName(trimmed) != null) return SaveResult.DuplicateName
        val now = System.currentTimeMillis()
        return try {
            val id = categoryDao.insert(
                CategoryEntity(name = trimmed, createdAt = now, updatedAt = now),
            )
            SaveResult.Success(id)
        } catch (error: Exception) {
            SaveResult.Failure("创建分类失败，请重试")
        }
    }

    override suspend fun renameCategory(id: Long, name: String): SaveResult {
        val trimmed = name.trim()
        NameValidator.validateCategoryName(trimmed)?.let { return SaveResult.Invalid(it) }
        val current = categoryDao.getById(id) ?: return SaveResult.Failure("分类不存在")
        if (current.name == trimmed) return SaveResult.Success(id)
        val duplicate = categoryDao.findByName(trimmed)
        if (duplicate != null && duplicate.id != id) return SaveResult.DuplicateName
        return try {
            categoryDao.update(current.copy(name = trimmed, updatedAt = System.currentTimeMillis()))
            SaveResult.Success(id)
        } catch (error: Exception) {
            SaveResult.Failure("重命名失败，请重试")
        }
    }

    override suspend fun deleteCategory(id: Long): DeleteCategoryResult = try {
        database.withTransaction {
            val recordCount = recordDao.countByCategory(id)
            if (recordCount > 0) {
                // 非空分类拒绝删除，要求用户先移动记录（FR-CAT-05 / 9.5）
                DeleteCategoryResult.HasRecords(recordCount)
            } else {
                val deleted = categoryDao.deleteById(id)
                if (deleted > 0) DeleteCategoryResult.Success
                else DeleteCategoryResult.Failure("分类不存在")
            }
        }
    } catch (error: Exception) {
        DeleteCategoryResult.Failure("删除分类失败，请重试")
    }

    override suspend fun recordCount(categoryId: Long): Int = recordDao.countByCategory(categoryId)
}
