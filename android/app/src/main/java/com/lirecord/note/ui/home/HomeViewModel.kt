package com.lirecord.note.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.lirecord.note.domain.model.RecordCounts
import com.lirecord.note.domain.model.RecordDetails
import com.lirecord.note.domain.model.RecordType
import com.lirecord.note.domain.repository.RecordRepository
import com.lirecord.note.domain.repository.SkillRepository
import com.lirecord.note.ui.appContainer
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn

data class HomeUiState(
    val counts: RecordCounts = RecordCounts(),
    val recent: List<RecordDetails> = emptyList(),
    val activeType: RecordType? = null,
    /** 创作库里收录的 Skill 条数，与记录统计并列展示。 */
    val skillCount: Int = 0,
    val loaded: Boolean = false,
)

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModel(
    private val recordRepository: RecordRepository,
    private val skillRepository: SkillRepository,
) : ViewModel() {

    private val activeType = MutableStateFlow<RecordType?>(null)

    val uiState: StateFlow<HomeUiState> = combine(
        recordRepository.observeCounts(),
        activeType.flatMapLatest { type -> recordRepository.observeRecent(type, RECENT_LIMIT) },
        activeType,
        skillRepository.observeCount(),
    ) { counts, recent, type, skillCount ->
        HomeUiState(
            counts = counts,
            recent = recent,
            activeType = type,
            skillCount = skillCount,
            loaded = true,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeUiState(),
    )

    fun selectType(type: RecordType?) {
        activeType.value = type
    }

    companion object {
        private const val RECENT_LIMIT = 4

        val Factory = viewModelFactory {
            initializer {
                HomeViewModel(
                    recordRepository = appContainer().recordRepository,
                    skillRepository = appContainer().skillRepository,
                )
            }
        }
    }
}
