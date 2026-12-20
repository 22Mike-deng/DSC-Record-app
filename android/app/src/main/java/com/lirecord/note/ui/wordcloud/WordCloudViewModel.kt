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
import com.lirecord.note.domain.model.CategoryPins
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
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class WordCloudUiState(
    val kind: KeywordKind = KeywordKind.IMAGE,
    /** 默认选中虚拟子类「全部」；进入页面后由首个置顶子类（若有）接管。 */
    val categoryCode: String = CategoryPins.ALL_CODE,
    val categories: List<KeywordCategory> = KeywordCatalog.image,
    /** 当前大类被置顶的子类 code（最新置顶在前），仅用于展示排序与图钉标记。 */
    val pinnedCodes: List<String> = emptyList(),
    val keywords: List<Keyword> = emptyList(),
    /** 当前大类的全部关键词，搜索与「全部」子类时用。 */
    val allKeywords: List<Keyword> = emptyList(),
    val query: String = "",
    val loaded: Boolean = false,
    val importing: Boolean = false,
    val exporting: Boolean = false,
    /** AI 分析允许归类的大类；默认只选当前大类。 */
    val aiKinds: Set<KeywordKind> = setOf(KeywordKind.IMAGE),
) {
    /** 当前是否选中了虚拟子类「全部」。 */
    val isAllSelected: Boolean get() = CategoryPins.isAll(categoryCode)

    val categoryLabel: String
        get() = when {
            isAllSelected -> CategoryPins.ALL_LABEL
            else -> categories.firstOrNull { it.code == categoryCode }?.label
                ?: KeywordCatalog.labelOf(kind, categoryCode)
        }

    val isAutoKind: Boolean get() = aiKinds.size > 1

    /** 是否处于搜索状态（有输入）。 */
    val isSearching: Boolean get() = query.isNotBlank()

    /**
     * 实际展示的关键词：
     * - 搜索时跨子类模糊匹配整个大类；
     * - 选中「全部」时直接展示当前大类的全部关键词；
     * - 其他情况只看当前子类。
     */
    val visibleKeywords: List<Keyword>
        get() = when {
            isSearching -> KeywordFilter.filter(allKeywords, query)
            isAllSelected -> allKeywords
            else -> keywords
        }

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
    private var pinnedCategories: Map<KeywordKind, List<String>> = emptyMap()

    /** 进入页面时的默认子类只应用一次，之后置顶变化不得再挪动用户自己选的子类。 */
    private var initialSelectionApplied = false

    init {
        viewModelScope.launch {
            // 自定义子类与置顶列表来自同一个 DataStore 的两个 key，合并订阅避免两路刷新打架
            combine(categoryStore.observe(), categoryStore.observePinned()) { custom, pinned ->
                custom to pinned
            }.collect { (custom, pinned) ->
                customCategories = custom
                pinnedCategories = pinned
                val kind = _uiState.value.kind
                val pinnedForKind = pinned[kind].orEmpty()
                val categories = KeywordCatalog.merge(kind, custom[kind].orEmpty(), pinnedForKind)
                if (!initialSelectionApplied) {
                    // 默认选中：有置顶取第一个置顶子类，否则「全部」；首个置顶失效时由 defaultCode 跳过
                    initialSelectionApplied = true
                    val before = _uiState.value.categoryCode
                    val target = CategoryPins.defaultCode(categories.map { it.code }, pinnedForKind)
                    val switched = target != before
                    _uiState.update {
                        it.copy(
                            categories = categories,
                            pinnedCodes = pinnedForKind,
                            categoryCode = target,
                            keywords = if (switched) emptyList() else it.keywords,
                            loaded = if (switched) false else it.loaded,
                        )
                    }
                    // 初态就是「全部」时 init 里的 rebind() 已在订阅全量流，不重复订阅
                    if (switched) rebind()
                } else {
                    // 置顶 / 子类变化只刷新列表与图钉标记，不动当前选中的子类
                    _uiState.update {
                        it.copy(categories = categories, pinnedCodes = pinnedForKind)
                    }
                }
            }
        }
        rebind()
    }

    fun selectKind(kind: KeywordKind) {
        if (kind == _uiState.value.kind) return
        val pinned = pinnedCategories[kind].orEmpty()
        val categories = KeywordCatalog.merge(kind, customCategories[kind].orEmpty(), pinned)
        _uiState.update {
            it.copy(
                kind = kind,
                categories = categories,
                pinnedCodes = pinned,
                // 换大类按同一规则：有置顶取第一个置顶，否则「全部」
                categoryCode = CategoryPins.defaultCode(categories.map { c -> c.code }, pinned),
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
        // 「全部」是虚拟子类：不查数据库，列表由 allKeywords 驱动；loaded 等全量流首帧再置真
        _uiState.update { it.copy(categoryCode = code, keywords = emptyList(), loaded = false) }
        rebind()
    }

    private fun rebind() {
        observeJob?.cancel()
        val state = _uiState.value
        val kind = state.kind
        val code = state.categoryCode
        observeJob = if (CategoryPins.isAll(code)) {
            // 「全部」下不存在具体子类查询，只订阅下面那条全量流
            null
        } else {
            viewModelScope.launch {
                repository.observe(kind, code).collect { list ->
                    _uiState.update { it.copy(keywords = list, loaded = true) }
                }
            }
        }
        // 同大类的全量关键词：搜索与「全部」子类都要用，所以单独订阅一份
        observeKindJob?.cancel()
        observeKindJob = viewModelScope.launch {
            repository.observeKind(kind).collect { list ->
                _uiState.update { current ->
                    current.copy(
                        allKeywords = list,
                        // 只有「全部」视角靠这条流结束加载；具体子类仍由自己的查询置 loaded
                        loaded = current.loaded || current.isAllSelected,
                    )
                }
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
        val state = _uiState.value
        if (state.isAllSelected) {
            _messages.trySend("「全部」下不能添加关键词，请先选择一个子类")
            return
        }
        val text = KeywordImportParser.clean(raw)
        if (text.isEmpty()) {
            _messages.trySend("请输入关键词")
            return
        }
        viewModelScope.launch {
            val added = repository.add(state.kind, state.categoryCode, text)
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
        if (state.isAllSelected) {
            _messages.trySend("「全部」下不能清空，请先选择一个子类")
            return
        }
        viewModelScope.launch {
            val removed = repository.clearCategory(state.kind, state.categoryCode)
            _messages.trySend("已清空「${state.categoryLabel}」的 $removed 个关键词")
        }
    }

    /** 置顶 / 取消置顶子类；置顶后的子类排在最前并带图钉，只影响当前大类的排序，不改变选中项。 */
    fun toggleCategoryPinned(code: String) {
        val state = _uiState.value
        if (CategoryPins.isAll(code)) return
        val label = state.categories.firstOrNull { it.code == code }?.label ?: return
        viewModelScope.launch {
            val pinned = categoryStore.togglePinned(state.kind, code)
            _messages.trySend(
                if (pinned) "已置顶子类「$label」" else "已取消置顶子类「$label」",
            )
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
        val label = state.categories.firstOrNull { it.code == code }?.label.orEmpty()
        // 只有删的是「当前选中」子类时才需要挪走浏览位置：
        // 删别的子类（或当前在「全部」）时，正在看的内容应原样保留，不能被拉回第一个内置子类
        val wasSelected = state.categoryCode == code
        viewModelScope.launch {
            val count = repository.existingTexts(state.kind, code).size
            if (count > 0) {
                _messages.trySend("「$label」下还有 $count 个关键词，先清空再删除")
                return@launch
            }
            categoryStore.remove(state.kind, code)
            _messages.trySend("已删除子类")
            if (!wasSelected) {
                // 分类列表与置顶由 categoryStore 的 flow 自动刷新，当前选中与列表保持不动
                return@launch
            }
            // 当前子类已被删掉：按默认规则回退（有置顶回第一个置顶，否则「全部」）并重新订阅
            _uiState.update {
                val remainingCodes = it.categories.map { category -> category.code }.filterNot { other -> other == code }
                val remainingPinned = it.pinnedCodes.filterNot { pinnedCode -> pinnedCode == code }
                it.copy(
                    categoryCode = CategoryPins.defaultCode(remainingCodes, remainingPinned),
                    keywords = emptyList(),
                    allKeywords = emptyList(),
                    loaded = false,
                )
            }
            rebind()
        }
    }

    // ---- 导入 ----

    fun importBulk(raw: String) {
        if (_uiState.value.isAllSelected) {
            _messages.trySend("「全部」下不能批量导入，请先选择一个子类")
            return
        }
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
