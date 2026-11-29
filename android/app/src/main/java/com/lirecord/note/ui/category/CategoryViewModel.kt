package com.lirecord.note.ui.category

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.lirecord.note.data.backup.BackupScope
import com.lirecord.note.domain.repository.BackupExporter
import com.lirecord.note.domain.repository.CategoryRepository
import com.lirecord.note.domain.repository.CategoryWithCount
import com.lirecord.note.domain.repository.DeleteCategoryResult
import com.lirecord.note.domain.repository.SaveResult
import com.lirecord.note.ui.appContainer
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class CategoryUiState(
    val categories: List<CategoryWithCount> = emptyList(),
    val loaded: Boolean = false,
)

class CategoryViewModel(
    private val categoryRepository: CategoryRepository,
    private val backupRepository: BackupExporter,
) : ViewModel() {

    val uiState: StateFlow<CategoryUiState> = categoryRepository.observeCategories()
        .map { CategoryUiState(categories = it, loaded = true) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = CategoryUiState(),
        )

    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    fun create(name: String) {
        viewModelScope.launch {
            when (val result = categoryRepository.createCategory(name)) {
                is SaveResult.Success -> _messages.send("分类已创建")
                SaveResult.DuplicateName -> _messages.send("名称已存在，请换一个名称")
                is SaveResult.Invalid -> _messages.send(result.message)
                is SaveResult.Failure -> _messages.send(result.message)
            }
        }
    }

    fun rename(id: Long, name: String) {
        viewModelScope.launch {
            when (val result = categoryRepository.renameCategory(id, name)) {
                is SaveResult.Success -> _messages.send("名称已更新")
                SaveResult.DuplicateName -> _messages.send("名称已存在，请换一个名称")
                is SaveResult.Invalid -> _messages.send(result.message)
                is SaveResult.Failure -> _messages.send(result.message)
            }
        }
    }

    fun delete(id: Long) {
        viewModelScope.launch {
            when (val result = categoryRepository.deleteCategory(id)) {
                DeleteCategoryResult.Success -> _messages.send("分类已删除")
                is DeleteCategoryResult.HasRecords ->
                    _messages.send("该分类下还有 ${result.recordCount} 条记录，请先移动记录")
                is DeleteCategoryResult.Failure -> _messages.send(result.message)
            }
        }
    }

    /** 只导出该分类下的记录（含记录引用到的分类与专辑）。 */
    fun exportTo(uri: android.net.Uri, categoryId: Long) {
        viewModelScope.launch {
            backupRepository.exportTo(uri, BackupScope.Category(categoryId))
                .onSuccess { _messages.send("已导出该分类的备份") }
                .onFailure { _messages.send(it.message ?: "导出失败，请重试") }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val container = appContainer()
                CategoryViewModel(container.categoryRepository, container.backupRepository)
            }
        }
    }
}
