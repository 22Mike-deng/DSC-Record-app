package com.lirecord.note.ui.record

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.lirecord.note.di.RecordsSelection
import com.lirecord.note.domain.model.RecordDetails
import com.lirecord.note.domain.model.RecordQuery
import com.lirecord.note.domain.model.RecordType
import com.lirecord.note.domain.repository.AlbumRepository
import com.lirecord.note.domain.repository.AlbumWithCount
import com.lirecord.note.domain.repository.CategoryRepository
import com.lirecord.note.domain.repository.CategoryWithCount
import com.lirecord.note.domain.repository.PinResult
import com.lirecord.note.domain.repository.RecordRepository
import com.lirecord.note.ui.appContainer
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class RecordListUiState(
    val type: RecordType = RecordType.IMAGE,
    val records: List<RecordDetails> = emptyList(),
    val categories: List<CategoryWithCount> = emptyList(),
    val albums: List<AlbumWithCount> = emptyList(),
    val categoryFilter: Long? = null,
    val albumFilter: Long? = null,
    val loaded: Boolean = false,
) {
    val hasFilter: Boolean get() = categoryFilter != null || albumFilter != null

    val selectedCategoryName: String?
        get() = categories.firstOrNull { it.category.id == categoryFilter }?.category?.name

    val selectedAlbumName: String?
        get() = albums.firstOrNull { it.album.id == albumFilter }?.album?.name
}

/**
 * 图片与视频共用同一个页面，切换类型只改变查询条件与列表形态，
 * 不再通过导航参数区分（避免同一目的地复用导致参数失效）。
 */
@OptIn(ExperimentalCoroutinesApi::class)
class RecordListViewModel(
    private val selection: RecordsSelection,
    private val recordRepository: RecordRepository,
    categoryRepository: CategoryRepository,
    albumRepository: AlbumRepository,
) : ViewModel() {

    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    private val categoryFilter = MutableStateFlow<Long?>(null)
    private val albumFilter = MutableStateFlow<Long?>(null)

    init {
        // 类型变化（页内切换或从首页“查看全部”带入）时统一清空筛选，
        // 避免某个分类下没有对应类型记录时出现莫名空列表。
        viewModelScope.launch {
            selection.type.collect {
                categoryFilter.value = null
                albumFilter.value = null
            }
        }
    }

    private val records = combine(
        selection.type,
        categoryFilter,
        albumFilter,
    ) { type, categoryId, albumId ->
        RecordQuery(type = type, categoryId = categoryId, albumId = albumId)
    }.flatMapLatest { query -> recordRepository.observeRecords(query) }

    val uiState: StateFlow<RecordListUiState> = combine(
        records,
        categoryRepository.observeCategories(),
        albumRepository.observeAlbums(),
        selection.type,
        combine(categoryFilter, albumFilter) { categoryId, albumId -> categoryId to albumId },
    ) { recordList, categories, albums, type, filters ->
        RecordListUiState(
            type = type,
            records = recordList,
            categories = categories,
            albums = albums,
            categoryFilter = filters.first,
            albumFilter = filters.second,
            loaded = true,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = RecordListUiState(type = selection.type.value),
    )

    /** 切换类型时清空筛选，避免筛选条件在另一类型下无结果。 */
    fun selectType(type: RecordType) {
        selection.set(type)
    }

    fun setCategoryFilter(categoryId: Long?) {
        categoryFilter.value = categoryId
    }

    fun setAlbumFilter(albumId: Long?) {
        albumFilter.value = albumId
    }

    fun clearFilters() {
        categoryFilter.value = null
        albumFilter.value = null
    }

    /** 置顶 / 取消置顶；上限按类型分别计算，超出时只提示、不改数据。 */
    fun togglePin(recordId: Long) {
        val details = uiState.value.records.firstOrNull { it.record.id == recordId } ?: return
        val target = !details.record.isPinned
        viewModelScope.launch {
            when (val result = recordRepository.setPinned(recordId, target)) {
                is PinResult.Success -> _messages.trySend(
                    if (target) "已置顶「${details.record.title}」" else "已取消置顶「${details.record.title}」",
                )

                is PinResult.LimitReached -> _messages.trySend(
                    "${details.record.type.displayName}记录最多置顶 ${result.limit} 条，先取消一条再试",
                )

                is PinResult.Failure -> _messages.trySend(result.message)
            }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val container = appContainer()
                RecordListViewModel(
                    selection = container.recordsSelection,
                    recordRepository = container.recordRepository,
                    categoryRepository = container.categoryRepository,
                    albumRepository = container.albumRepository,
                )
            }
        }
    }
}
