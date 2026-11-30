package com.lirecord.note.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.lirecord.note.data.local.datastore.HistoryEntry
import com.lirecord.note.data.local.datastore.SearchHistoryRules
import com.lirecord.note.data.local.datastore.SearchHistoryStore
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
import kotlinx.coroutines.launch

data class SearchUiState(
    val query: String = "",
    val results: List<RecordDetails> = emptyList(),
    val history: List<HistoryEntry> = emptyList(),
) {
    val hasKeyword: Boolean get() = query.isNotBlank()

    val hasHistory: Boolean get() = history.isNotEmpty()

    /** 搜索框为空时展示的最近搜索：命中次数降序，同次数按最近使用时间降序，最多 10 条。 */
    val recentSearches: List<HistoryEntry>
        get() = SearchHistoryRules.rankRecent(history)

    /** 输入过程中展示的历史词建议：包含匹配，最多 5 条。 */
    val suggestions: List<HistoryEntry>
        get() = SearchHistoryRules.match(history, query)
}

@OptIn(ExperimentalCoroutinesApi::class)
class SearchViewModel(
    recordRepository: RecordRepository,
    private val historyStore: SearchHistoryStore,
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

    val uiState: StateFlow<SearchUiState> = combine(
        query,
        results,
        historyStore.observe(),
    ) { keyword, records, history ->
        SearchUiState(query = keyword, results = records, history = history)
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

    /** 用户按键盘「搜索」键：真正执行一次搜索，此时才写入历史。 */
    fun submit() {
        recordKeyword(query.value)
    }

    /** 点选建议词：立即用它搜索，同时写入历史。 */
    fun applySuggestion(word: String) {
        query.value = word
        recordKeyword(word)
    }

    /** 清空全部搜索历史。 */
    fun clearHistory() {
        viewModelScope.launch { historyStore.clear() }
    }

    /** 只有提交或点选建议才走这里；边输入边记会把噪音写进历史。 */
    private fun recordKeyword(value: String) {
        if (value.isBlank()) return
        viewModelScope.launch { historyStore.record(value) }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val container = appContainer()
                SearchViewModel(
                    recordRepository = container.recordRepository,
                    historyStore = container.searchHistoryStore,
                )
            }
        }
    }
}
