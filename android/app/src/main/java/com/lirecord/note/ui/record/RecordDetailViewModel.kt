package com.lirecord.note.ui.record

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.lirecord.note.domain.model.RecordDetails
import com.lirecord.note.domain.repository.RecordRepository
import com.lirecord.note.ui.appContainer
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class RecordDetailUiState(
    val details: RecordDetails? = null,
    val loaded: Boolean = false,
)

sealed interface DetailEvent {
    data object Deleted : DetailEvent
    data class Message(val text: String) : DetailEvent
}

class RecordDetailViewModel(
    private val recordId: Long,
    private val recordRepository: RecordRepository,
) : ViewModel() {

    val uiState: StateFlow<RecordDetailUiState> = recordRepository.observeRecord(recordId)
        .map { RecordDetailUiState(details = it, loaded = true) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = RecordDetailUiState(),
        )

    private val _events = Channel<DetailEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    fun delete() {
        viewModelScope.launch {
            if (recordRepository.deleteRecord(recordId)) {
                _events.send(DetailEvent.Deleted)
            } else {
                _events.send(DetailEvent.Message("删除失败，请重试"))
            }
        }
    }

    companion object {
        fun factory(recordId: Long) = viewModelFactory {
            initializer {
                RecordDetailViewModel(recordId, appContainer().recordRepository)
            }
        }
    }
}
