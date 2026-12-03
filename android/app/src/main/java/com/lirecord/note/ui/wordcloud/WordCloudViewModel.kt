package com.lirecord.note.ui.wordcloud

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.lirecord.note.data.keyword.AnalysisJob
import com.lirecord.note.data.keyword.AnalysisJobManager
import com.lirecord.note.data.keyword.AnalysisJobStatus
import com.lirecord.note.data.keyword.KeywordImportParser
import com.lirecord.note.data.local.datastore.KeywordCategoryStore
import com.lirecord.note.data.local.datastore.ModelConfigStore
import com.lirecord.note.domain.model.Keyword
import com.lirecord.note.domain.model.KeywordCatalog
import com.lirecord.note.domain.model.KeywordCategory
import com.lirecord.note.domain.model.KeywordFilter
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

data class WordCloudUiState(
    val kind: KeywordKind = KeywordKind.IMAGE,
    val categoryCode: String = KeywordCatalog.image.first().code,
    val categories: List<KeywordCategory> = KeywordCatalog.image,
    val keywords: List<Keyword> = emptyList(),
    /** 当前大类的全部关键词，搜索时用。 */
    val allKeywords: List<Keyword> = emptyList(),
    val query: String = "",
    val loaded: Boolean = false,
    val importing: Boolean = false,
    val exporting: Boolean = false,
    /** AI 分析允许归类的大类；默认只选当前大类。 */
    val aiKinds: Set<KeywordKind> = setOf(KeywordKind.IMAGE),
) {
    val categoryLabel: String
        get() = categories.firstOrNull { it.code == categoryCode }?.label
            ?: KeywordCatalog.labelOf(kind, categoryCode)

    val isAutoKind: Boolean get() = aiKinds.size > 1

    /** 是否处于搜索状态（有输入）。 */
    val isSearching: Boolean get() = query.isNotBlank()

    /**
     * 实际展示的关键词：不搜索时是当前子类，搜索时跨子类模糊匹配整个大类。
     */
    val visibleKeywords: List<Keyword>
        get() = if (isSearching) KeywordFilter.filter(allKeywords, query) else keywords

    fun isCustom(code: String): Boolean = code.startsWith("CUSTOM_")
}

class WordCloudViewModel(
    private val repository: KeywordRepository,
    private val jobManager: AnalysisJobManager,
    private val modelConfigStore: ModelConfigStore,
    private val categoryStore: KeywordCategoryStore,
) : ViewModel() {

    private val _uiState = MutableStateFlow(WordCloudUiState())
    val uiState: StateFlow<WordCloudUiState> = _uiState.asStateFlow()

    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    /** 后台分析任务：由单例管理器持有，退出页面也会继续跑。 */
    val jobs: StateFlow<List<AnalysisJob>> = jobManager.jobs

    private var observeJob: Job? = null
    private var observeKindJob: Job? = null
    private var analysisJob: Job? = null
    private var customCategories: Map<KeywordKind, List<KeywordCategory>> = emptyMap()

    init {
        viewModelScope.launch {
            categoryStore.observe().collect { custom ->
                customCategories = custom
                val kind = _uiState.value.kind
                _uiState.update {
                    it.copy(categories = KeywordCatalog.merge(kind, custom[kind].orEmpty()))
                }
            }
        }
        rebind()
    }

    fun selectKind(kind: KeywordKind) {
        if (kind == _uiState.value.kind) return
        val categories = KeywordCatalog.merge(kind, customCategories[kind].orEmpty())
        _uiState.update {
            it.copy(
                kind = kind,
                categories = categories,
                categoryCode = categories.first().code,
                keywords = emptyList(),
                allKeywords = emptyList(),
                query = "",
                loaded = false,
                aiKinds = setOf(kind),
            )
        }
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
        // 同大类的全量关键词：搜索要跨子类，所以单独订阅一份
        observeKindJob?.cancel()
        observeKindJob = viewModelScope.launch {
            repository.observeKind(kind).collect { list ->
                _uiState.update { it.copy(allKeywords = list) }
            }
        }
    }

    fun setQuery(text: String) {
        _uiState.update { it.copy(query = text) }
    }

    /** 多选删除；返回实际删除条数由界面提示。 */
    fun deleteKeywords(ids: Set<Long>) {
        if (ids.isEmpty()) return
        viewModelScope.launch {
            val removed = repository.deleteAll(ids.toList())
            _messages.trySend("已删除 $removed 个关键词")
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

    // ---- 子类管理 ----

    fun addCategory(label: String) {
        val kind = _uiState.value.kind
        viewModelScope.launch {
            val created = categoryStore.add(kind, label)
            if (created == null) {
                _messages.trySend("子类名不能为空或已存在")
            } else {
                _messages.trySend("已新增子类「${created.label}」")
                _uiState.update { it.copy(categoryCode = created.code, keywords = emptyList(), loaded = false) }
                rebind()
            }
        }
    }

    /** 删除自定义子类；有关键词时拒绝，避免出现孤儿数据。 */
    fun removeCategory(code: String) {
        val state = _uiState.value
        viewModelScope.launch {
            val count = repository.existingTexts(state.kind, code).size
            if (count > 0) {
                _messages.trySend("「${state.categoryLabel}」下还有 $count 个关键词，先清空再删除")
                return@launch
            }
            categoryStore.remove(state.kind, code)
            _messages.trySend("已删除子类")
            // 分类列表由 categoryStore 的 flow 驱动，这里只把当前选中项退回第一项
            _uiState.update {
                it.copy(
                    categoryCode = KeywordCatalog.categories(state.kind).first().code,
                    keywords = emptyList(),
                )
            }
            rebind()
        }
    }

    // ---- 导入 ----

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

    // ---- AI 分析 ----

    fun toggleAiKind(kind: KeywordKind) {
        val current = _uiState.value.aiKinds
        val next = if (kind in current) current - kind else current + kind
        if (next.isEmpty()) {
            _messages.trySend("至少保留一个大类")
            return
        }
        _uiState.update { it.copy(aiKinds = next) }
    }

    /** 投递一条后台分析任务：立刻返回，不阻塞界面。 */
    fun submitAnalysis(prompt: String) {
        if (prompt.isBlank()) {
            _messages.trySend("请先粘贴提示词")
            return
        }
        jobManager.submit(
            prompt = prompt,
            kinds = _uiState.value.aiKinds,
            customCategories = customCategories,
        )
        _messages.trySend("已加入分析任务，可继续投递其他提示词")
    }

    fun cancelJob(id: String) = jobManager.cancel(id)

    fun removeJob(id: String) = jobManager.remove(id)

    /** 用同一条提示词与原大类再投一次，类似对话里的「重试」。 */
    fun resubmit(jobId: String) {
        viewModelScope.launch {
            val job = jobManager.findJob(jobId) ?: return@launch
            jobManager.submit(
                prompt = job.prompt,
                kinds = job.kinds,
                customCategories = customCategories,
            )
            _messages.trySend("已按原提示词重新投递")
        }
    }

    fun clearFinishedJobs() = jobManager.clearFinished()

    /** 把某条任务的结果按「大类 + 子类」写入词云库，写入后该任务从任务栏移除。 */
    fun importJob(id: String) {
        viewModelScope.launch {
            val job = jobManager.findJob(id) ?: return@launch
            if (job.status != AnalysisJobStatus.SUCCESS) return@launch
            var added = 0
            job.groups.forEach { group ->
                added += repository.addAll(group.kind, group.categoryCode, group.items)
            }
            jobManager.markImported(id)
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
                    jobManager = container.analysisJobManager,
                    modelConfigStore = container.modelConfigStore,
                    categoryStore = container.keywordCategoryStore,
                )
            }
        }
    }
}
