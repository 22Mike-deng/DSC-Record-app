package com.lirecord.note.ui.wordcloud

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.lirecord.note.data.keyword.AnalyzedGroup
import com.lirecord.note.data.keyword.KeywordAnalyzer
import com.lirecord.note.data.keyword.KeywordImportParser
import com.lirecord.note.data.local.datastore.ModelConfigStore
import com.lirecord.note.domain.model.Keyword
import com.lirecord.note.domain.model.KeywordCatalog
import com.lirecord.note.domain.model.KeywordKind
import com.lirecord.note.domain.repository.KeywordRepository
import com.lirecord.note.ui.appContainer
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** AI 分析的三种状态。 */
sealed interface AnalysisState {
    data object Idle : AnalysisState
    data object Running : AnalysisState
    data class Ready(val groups: List<AnalyzedGroup>) : AnalysisState
    data class Failed(val message: String) : AnalysisState
}

data class WordCloudUiState(
    val kind: KeywordKind = KeywordKind.IMAGE,
    val categoryCode: String = KeywordCatalog.image.first().code,
    val keywords: List<Keyword> = emptyList(),
    val loaded: Boolean = false,
    val importing: Boolean = false,
    val exporting: Boolean = false,
    val analysis: AnalysisState = AnalysisState.Idle,
) {
    val categoryLabel: String
        get() = KeywordCatalog.labelOf(kind, categoryCode)

    val categories get() = KeywordCatalog.categories(kind)
}

class WordCloudViewModel(
    private val repository: KeywordRepository,
    private val analyzer: KeywordAnalyzer,
    private val modelConfigStore: ModelConfigStore,
) : ViewModel() {

    private val _uiState = MutableStateFlow(WordCloudUiState())
    val uiState: StateFlow<WordCloudUiState> = _uiState.asStateFlow()

    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    private var observeJob: Job? = null
    private var analysisJob: Job? = null

    init {
        rebind()
    }

    fun selectKind(kind: KeywordKind) {
        if (kind == _uiState.value.kind) return
        val firstCategory = KeywordCatalog.categories(kind).first().code
        _uiState.update { it.copy(kind = kind, categoryCode = firstCategory, keywords = emptyList(), loaded = false) }
        rebind()
    }

    fun selectCategory(code: String) {
        if (code == _uiState.value.categoryCode) return
        _uiState.update { it.copy(categoryCode = code, keywords = emptyList(), loaded = false) }
        rebind()
    }

    private fun rebind() {
        observeJob?.cancel()
        val kind = _uiState.value.kind
        val code = _uiState.value.categoryCode
        observeJob = viewModelScope.launch {
            repository.observe(kind, code).collect { list ->
                _uiState.update { it.copy(keywords = list, loaded = true) }
            }
        }
    }

    fun addKeyword(raw: String) {
        val text = KeywordImportParser.clean(raw)
        if (text.isEmpty()) {
            _messages.trySend("请输入关键词")
            return
        }
        viewModelScope.launch {
            val added = repository.add(_uiState.value.kind, _uiState.value.categoryCode, text)
            _messages.trySend(if (added) "已添加「$text」" else "「$text」已经存在")
        }
    }

    fun deleteKeyword(id: Long) {
        viewModelScope.launch { repository.delete(id) }
    }

    fun copyHint(text: String) {
        _messages.trySend("已复制「$text」")
    }

    fun clearCategory() {
        val state = _uiState.value
        viewModelScope.launch {
            val removed = repository.clearCategory(state.kind, state.categoryCode)
            _messages.trySend("已清空「${state.categoryLabel}」的 $removed 个关键词")
        }
    }

    /** 批量导入到当前子类，自动去重。 */
    fun importBulk(raw: String) {
        val parsed = KeywordImportParser.parse(raw)
        if (parsed.isEmpty()) {
            _messages.trySend("没有识别到关键词")
            return
        }
        val state = _uiState.value
        _uiState.update { it.copy(importing = true) }
        viewModelScope.launch {
            val existing = repository.existingTexts(state.kind, state.categoryCode)
            val diff = KeywordImportParser.diff(existing, parsed)
            val added = repository.addAll(state.kind, state.categoryCode, diff.fresh)
            _uiState.update { it.copy(importing = false) }
            _messages.trySend(
                "导入完成：新增 $added 条" + if (diff.duplicate > 0) "，跳过 ${diff.duplicate} 条重复" else "",
            )
        }
    }

    fun analyze(prompt: String) {
        if (prompt.isBlank()) {
            _uiState.update { it.copy(analysis = AnalysisState.Failed("请先粘贴提示词")) }
            return
        }
        analysisJob?.cancel()
        _uiState.update { it.copy(analysis = AnalysisState.Running) }
        analysisJob = viewModelScope.launch {
            val config = modelConfigStore.current()
            analyzer.analyze(config, prompt, _uiState.value.kind)
                .onSuccess { groups -> _uiState.update { it.copy(analysis = AnalysisState.Ready(groups)) } }
                .onFailure { error ->
                    _uiState.update { it.copy(analysis = AnalysisState.Failed(error.message ?: "分析失败，请重试")) }
                }
        }
    }

    fun dismissAnalysis() {
        analysisJob?.cancel()
        _uiState.update { it.copy(analysis = AnalysisState.Idle) }
    }

    /** 把分析结果按子类分别写入，返回新增条数。 */
    fun applyAnalysis(groups: List<AnalyzedGroup>) {
        val kind = _uiState.value.kind
        viewModelScope.launch {
            var added = 0
            groups.forEach { group ->
                added += repository.addAll(kind, group.categoryCode, group.items)
            }
            dismissAnalysis()
            _messages.trySend("已导入 $added 个关键词")
        }
    }

    fun exportTo(uri: Uri) {
        _uiState.update { it.copy(exporting = true) }
        viewModelScope.launch {
            repository.exportTo(uri)
                .onSuccess { count -> _messages.trySend("已导出 $count 个关键词") }
                .onFailure { _messages.trySend(it.message ?: "导出失败，请重试") }
            _uiState.update { it.copy(exporting = false) }
        }
    }

    fun importFrom(uri: Uri) {
        viewModelScope.launch {
            repository.importFrom(uri)
                .onSuccess { added -> _messages.trySend("导入完成：新增 $added 个关键词") }
                .onFailure { _messages.trySend(it.message ?: "导入失败，请确认文件格式") }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val container = appContainer()
                WordCloudViewModel(
                    repository = container.keywordRepository,
                    analyzer = container.keywordAnalyzer,
                    modelConfigStore = container.modelConfigStore,
                )
            }
        }
    }
}
