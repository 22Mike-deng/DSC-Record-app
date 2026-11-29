package com.lirecord.note.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.lirecord.note.domain.model.RecordDetails
import com.lirecord.note.domain.model.RecordQuery
import com.lirecord.note.domain.repository.RecordRepository
import com.lirecord.note.ui.appContainer
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn

data class SearchUiState(
    val query: String = "",
    val results: List<RecordDetails> = emptyList(),
) {
    val hasKeyword: Boolean get() = query.isNotBlank()
}

@OptIn(ExperimentalCoroutinesApi::class)
class SearchViewModel(
    recordRepository: RecordRepository,
) : ViewModel() {

    private val query = MutableStateFlow("")

    private val results = query.flatMapLatest { keyword ->
        val trimmed = keyword.trim()
        if (trimmed.isEmpty()) {
            flowOf(emptyList())
        } else {
            recordRepository.observeRecords(RecordQuery(keyword = trimmed))
        }
    }

    val uiState: StateFlow<SearchUiState> = combine(query, results) { keyword, records ->
        SearchUiState(query = keyword, results = records)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SearchUiState(),
    )

    fun onQueryChange(value: String) {
        query.value = value
    }

    fun clear() {
        query.value = ""
    }

    fun applySuggestion(word: String) {
        query.value = word
    }

    companion object {
        val Factory = viewModelFactory {
            initializer { SearchViewModel(appContainer().recordRepository) }
        }
    }
}
