package com.lirecord.note.ui.record

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.lirecord.note.data.backup.BackupScope
import com.lirecord.note.domain.repository.BackupExporter
import com.lirecord.note.data.link.LinkPreviewRepository
import com.lirecord.note.domain.model.RecordDetails
import com.lirecord.note.domain.repository.PinResult
import com.lirecord.note.domain.repository.RecordRepository
import com.lirecord.note.ui.appContainer
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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

/**
 * 详情页状态。
 *
 * 除记录内容外还负责「点封面看大图 / 看播放」的预览解析：
 * 复用编辑页同一套 [LinkPreviewRepository] 与 [PreviewState]，
 * 但详情页只读，不提供「用直链替换」这类写入动作。
 */
class RecordDetailViewModel(
    private val recordId: Long,
    private val recordRepository: RecordRepository,
    private val linkPreviewRepository: LinkPreviewRepository,
    private val backupRepository: BackupExporter,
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

    private val _preview = MutableStateFlow<PreviewState>(PreviewState.Hidden)

    /** 预览弹窗状态，默认收起；用户点封面才发起解析。 */
    val preview: StateFlow<PreviewState> = _preview.asStateFlow()

    private var previewJob: Job? = null

    fun delete() {
        viewModelScope.launch {
            if (recordRepository.deleteRecord(recordId)) {
                _events.send(DetailEvent.Deleted)
            } else {
                _events.send(DetailEvent.Message("删除失败，请重试"))
            }
        }
    }

    /**
     * 置顶 / 取消置顶；上限按类型分别为 10 条，超出时提示先取消一条。
     */
    fun togglePin() {
        val details = uiState.value.details ?: return
        val target = !details.record.isPinned
        viewModelScope.launch {
            when (val result = recordRepository.setPinned(recordId, target)) {
                is PinResult.Success -> _events.send(
                    DetailEvent.Message(if (target) "已置顶这条记录" else "已取消置顶"),
                )

                is PinResult.LimitReached -> _events.send(
                    DetailEvent.Message(
                        "${details.record.type.displayName}记录最多置顶 ${result.limit} 条，先取消一条再试",
                    ),
                )

                is PinResult.Failure -> _events.send(DetailEvent.Message(result.message))
            }
        }
    }

    /**
     * 解析并展示该记录的媒体预览。
     *
     * @param url 记录的原始链接；解析失败时弹窗内会给出原因与「在浏览器打开」。
     */
    fun requestPreview(url: String) {
        val target = url.trim()
        if (target.isEmpty()) {
            _events.trySend(DetailEvent.Message("这条记录没有可预览的链接"))
            return
        }
        previewJob?.cancel()
        _preview.value = PreviewState.Loading
        previewJob = viewModelScope.launch {
            linkPreviewRepository.preview(target)
                .onSuccess { _preview.value = PreviewState.Ready(it) }
                .onFailure {
                    _preview.value = PreviewState.Failed(it.message ?: "预览失败，请稍后重试")
                }
        }
    }

    /** 关闭弹窗：同时取消未完成的解析，避免页面退出后仍占用网络。 */
    fun dismissPreview() {
        previewJob?.cancel()
        previewJob = null
        _preview.value = PreviewState.Hidden
    }

    override fun onCleared() {
        previewJob?.cancel()
        previewJob = null
        _preview.value = PreviewState.Hidden
        super.onCleared()
    }

    /** 只导出这一条记录（含它引用到的分类与专辑）。 */
    fun exportTo(uri: android.net.Uri) {
        viewModelScope.launch {
            backupRepository.exportTo(uri, BackupScope.SingleRecord(recordId))
                .onSuccess { _events.send(DetailEvent.Message("已导出这条记录的备份")) }
                .onFailure { _events.send(DetailEvent.Message(it.message ?: "导出失败，请重试")) }
        }
    }

    companion object {
        fun factory(recordId: Long) = viewModelFactory {
            initializer {
                val container = appContainer()
                RecordDetailViewModel(
                    recordId = recordId,
                    recordRepository = container.recordRepository,
                    linkPreviewRepository = container.linkPreviewRepository,
                    backupRepository = container.backupRepository,
                )
            }
        }
    }
}
