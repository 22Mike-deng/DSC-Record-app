package com.lirecord.note.ui.collection

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.lirecord.note.domain.model.RecordDetails
import com.lirecord.note.domain.model.RecordQuery
import com.lirecord.note.domain.model.RecordType
import com.lirecord.note.domain.repository.AlbumRepository
import com.lirecord.note.domain.repository.CategoryRepository
import com.lirecord.note.domain.repository.RecordRepository
import com.lirecord.note.ui.appContainer
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

enum class CollectionKind(val isCategory: Boolean, val route: String) {
    CATEGORY(true, "category"),
    ALBUM(false, "album"),
    ;

    companion object {
        fun fromRoute(value: String?): CollectionKind =
            if (value == ALBUM.route) ALBUM else CATEGORY
    }
}

data class CollectionUiState(
    val kind: CollectionKind = CollectionKind.CATEGORY,
    val name: String = "",
    val records: List<RecordDetails> = emptyList(),
    val loaded: Boolean = false,
) {
    val imageCount: Int get() = records.count { it.record.type == RecordType.IMAGE }
    val videoCount: Int get() = records.count { it.record.type == RecordType.VIDEO }
}

class CollectionViewModel(
    private val kind: CollectionKind,
    collectionId: Long,
    recordRepository: RecordRepository,
    categoryRepository: CategoryRepository,
    albumRepository: AlbumRepository,
) : ViewModel() {

    private val nameFlow: Flow<String?> = if (kind.isCategory) {
        categoryRepository.observeCategory(collectionId).map { it?.name }
    } else {
        albumRepository.observeAlbum(collectionId).map { it?.name }
    }

    private val query = RecordQuery(
        categoryId = if (kind.isCategory) collectionId else null,
        albumId = if (kind.isCategory) null else collectionId,
    )

    val uiState: StateFlow<CollectionUiState> = combine(
        nameFlow,
        recordRepository.observeRecords(query),
    ) { name, records ->
        CollectionUiState(
            kind = kind,
            name = name.orEmpty(),
            records = records,
            loaded = true,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = CollectionUiState(kind = kind),
    )

    companion object {
        fun factory(kind: CollectionKind, id: Long) = viewModelFactory {
            initializer {
                val container = appContainer()
                CollectionViewModel(
                    kind = kind,
                    collectionId = id,
                    recordRepository = container.recordRepository,
                    categoryRepository = container.categoryRepository,
                    albumRepository = container.albumRepository,
                )
            }
        }
    }
}
