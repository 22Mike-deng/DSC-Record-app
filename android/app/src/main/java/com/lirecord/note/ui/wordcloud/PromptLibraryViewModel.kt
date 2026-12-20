package com.lirecord.note.ui.wordcloud

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.lirecord.note.data.local.datastore.PromptCategoryStore
import com.lirecord.note.domain.model.CategoryPins
import com.lirecord.note.domain.model.KeywordKind
import com.lirecord.note.domain.model.Prompt
import com.lirecord.note.domain.model.PromptCatalog
import com.lirecord.note.domain.model.PromptCategory
import com.lirecord.note.domain.model.PromptFilter
import com.lirecord.note.domain.model.PromptInput
import com.lirecord.note.domain.repository.PromptRepository
import com.lirecord.note.domain.repository.PromptSaveResult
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

data class PromptLibraryUiState(
    val kind: KeywordKind = KeywordKind.IMAGE,
    /** 默认选中虚拟子类「全部」；进入页面后由首个置顶子类（若有）接管。 */
    val categoryCode: String = CategoryPins.ALL_CODE,
    val categories: List<PromptCategory> = PromptCatalog.image,
    /** 当前大类被置顶的子类 code（最新置顶在前），仅用于展示排序与图钉标记。 */
    val pinnedCodes: List<String> = emptyList(),
    /** 当前子类的提示词。 */
    val prompts: List<Prompt> = emptyList(),
    /** 当前大类的全部提示词，搜索与「全部」子类时用。 */
    val allPrompts: List<Prompt> = emptyList(),
    val query: String = "",
    val loaded: Boolean = false,
) {
    /** 当前是否选中了虚拟子类「全部」。 */
    val isAllSelected: Boolean get() = CategoryPins.isAll(categoryCode)

    val categoryLabel: String
        get() = when {
            isAllSelected -> CategoryPins.ALL_LABEL
            else -> categories.firstOrNull { it.code == categoryCode }?.label
                ?: PromptCatalog.labelOf(kind, categoryCode)
        }

    /** 是否处于搜索状态（有输入）。 */
    val isSearching: Boolean get() = query.isNotBlank()

    /**
     * 实际展示的提示词：
     * - 搜索时跨当前大类的所有子类过滤；
     * - 选中「全部」时直接展示当前大类全部提示词；
     * - 其他情况只看当前子类。
     * 过滤全部在 [PromptFilter] 完成，避免 SQL LIKE 只折叠 ASCII 大小写的差异。
     */
    val visiblePrompts: List<Prompt>
        get() = when {
            isSearching -> PromptFilter.filter(allPrompts, query)
            isAllSelected -> allPrompts
            else -> prompts
        }

    fun isCustom(code: String): Boolean = code.startsWith(PromptCatalog.CUSTOM_PREFIX)
}

/**
 * 提示词 Tab 的 ViewModel。
 *
 * 与 [WordCloudViewModel] 完全独立：提示词是整段模板，有独立子类目录与备份，
 * 两类数据互不影响，切 Tab 也不重置各自状态。
 */
class PromptLibraryViewModel(
    private val repository: PromptRepository,
    private val categoryStore: PromptCategoryStore,
) : ViewModel() {

    private val _uiState = MutableStateFlow(PromptLibraryUiState())
    val uiState: StateFlow<PromptLibraryUiState> = _uiState.asStateFlow()

    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    private var observeJob: Job? = null
    private var observeKindJob: Job? = null
    private var customCategories: Map<KeywordKind, List<PromptCategory>> = emptyMap()
    private var pinnedCategories: Map<KeywordKind, List<String>> = emptyMap()

    /** 进入页面时的默认子类只应用一次，之后置顶变化不得再挪动用户自己选的子类。 */
    private var initialSelectionApplied = false

    init {
        viewModelScope.launch {
            // 自定义子类与置顶列表同源，合并订阅避免两路刷新互相覆盖
            combine(categoryStore.observe(), categoryStore.observePinned()) { custom, pinned ->
                custom to pinned
            }.collect { (custom, pinned) ->
                customCategories = custom
                pinnedCategories = pinned
                val kind = _uiState.value.kind
                val pinnedForKind = pinned[kind].orEmpty()
                val categories = PromptCatalog.merge(kind, custom[kind].orEmpty(), pinnedForKind)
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
                            prompts = if (switched) emptyList() else it.prompts,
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
        val categories = PromptCatalog.merge(kind, customCategories[kind].orEmpty(), pinned)
        _uiState.update {
            it.copy(
                kind = kind,
                categories = categories,
                pinnedCodes = pinned,
                // 换大类按同一规则：有置顶取第一个置顶，否则「全部」
                categoryCode = CategoryPins.defaultCode(categories.map { c -> c.code }, pinned),
                prompts = emptyList(),
                allPrompts = emptyList(),
                query = "",
                loaded = false,
            )
        }
        rebind()
    }

    fun selectCategory(code: String) {
        if (code == _uiState.value.categoryCode) return
        // 「全部」是虚拟子类：不查数据库，列表由 allPrompts 驱动
        _uiState.update { it.copy(categoryCode = code, prompts = emptyList(), loaded = false) }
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
                    _uiState.update { it.copy(prompts = list, loaded = true) }
                }
            }
        }
        // 同大类的全量提示词：搜索与「全部」子类都要用，所以单独订阅一份
        observeKindJob?.cancel()
        observeKindJob = viewModelScope.launch {
            repository.observeKind(kind).collect { list ->
                _uiState.update { current ->
                    current.copy(
                        allPrompts = list,
                        loaded = current.loaded || current.isAllSelected,
                    )
                }
            }
        }
    }

    fun setQuery(text: String) {
        _uiState.update { it.copy(query = text) }
    }

    // ---- 写入 ----

    /**
     * 新增 / 编辑提示词。
     *
     * [onResult] 参数为 null 表示写入成功（上层关闭弹窗），非 null 是给弹窗内联展示的
     * 错误文案（如「该子类下已存在相同提示词」）：弹窗被遮住时 toast 看不清，原因必须留在弹窗里。
     */
    fun save(promptId: Long?, input: PromptInput, onResult: (String?) -> Unit) {
        if (promptId == null && _uiState.value.isAllSelected) {
            // 新增必须落在某个具体子类；编辑沿用条目自己的分类，不受「全部」影响
            onResult("「全部」下不能新增提示词，请先选择一个子类")
            return
        }
        viewModelScope.launch {
            val result = if (promptId == null) {
                repository.add(input)
            } else {
                repository.update(promptId, input)
            }
            val error = when (result) {
                is PromptSaveResult.Success -> {
                    _messages.send(if (promptId == null) "已新增提示词" else "已保存修改")
                    null
                }
                PromptSaveResult.Duplicate -> "该子类下已存在相同提示词"
                is PromptSaveResult.Invalid -> result.message
                is PromptSaveResult.Failure -> result.message
            }
            onResult(error)
        }
    }

    fun delete(id: Long) {
        viewModelScope.launch {
            if (repository.delete(id)) {
                _messages.send("已删除提示词")
            } else {
                _messages.send("删除失败，请重试")
            }
        }
    }

    fun deleteSelected(ids: Set<Long>) {
        if (ids.isEmpty()) return
        viewModelScope.launch {
            val removed = repository.deleteAll(ids)
            _messages.send("已删除 $removed 条提示词")
        }
    }

    fun clearCategory() {
        val state = _uiState.value
        if (state.isAllSelected) {
            _messages.trySend("「全部」下不能清空，请先选择一个子类")
            return
        }
        viewModelScope.launch {
            val removed = repository.clearCategory(state.kind, state.categoryCode)
            _messages.send("已清空「${state.categoryLabel}」的 $removed 条提示词")
        }
    }

    /** 置顶 / 取消置顶子类；只改变排序与图钉标记，不改变当前选中的子类。 */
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
                _messages.send("子类名不能为空或已存在")
            } else {
                _messages.send("已新增子类「${created.label}」")
                _uiState.update {
                    it.copy(categoryCode = created.code, prompts = emptyList(), loaded = false)
                }
                rebind()
            }
        }
    }

    /** 删除自定义子类；子类下仍有提示词时拒绝，避免出现孤儿数据。 */
    fun removeCategory(code: String) {
        val state = _uiState.value
        val label = state.categories.firstOrNull { it.code == code }?.label.orEmpty()
        // 只有删的是「当前选中」子类时才需要挪走浏览位置：
        // 删别的子类时用户正在看的子类与列表应原样保留，不能被无端拉回第一个内置子类
        val wasSelected = state.categoryCode == code
        viewModelScope.launch {
            val count = repository.countCategory(state.kind, code)
            if (count > 0) {
                _messages.send("「$label」下还有 $count 条提示词，先清空再删除")
                return@launch
            }
            categoryStore.remove(state.kind, code)
            _messages.send("已删除子类")
            if (!wasSelected) {
                // 子类 chips 由 categoryStore 的 flow 自动刷新，当前选中与提示词列表保持不动
                return@launch
            }
            // 当前子类已被删掉：按默认规则回退（有置顶回第一个置顶，否则「全部」）并重新订阅
            _uiState.update {
                val remainingCodes = it.categories.map { category -> category.code }.filterNot { other -> other == code }
                val remainingPinned = it.pinnedCodes.filterNot { pinnedCode -> pinnedCode == code }
                it.copy(
                    categoryCode = CategoryPins.defaultCode(remainingCodes, remainingPinned),
                    prompts = emptyList(),
                    allPrompts = emptyList(),
                    loaded = false,
                )
            }
            rebind()
        }
    }

    // ---- 导入 / 导出 ----

    fun exportTo(uri: Uri) {
        viewModelScope.launch {
            repository.exportTo(uri)
                .onSuccess { count -> _messages.send("已导出 $count 条提示词") }
                .onFailure { error ->
                    _messages.send(error.message ?: "导出失败，请重新选择保存位置")
                }
        }
    }

    fun importFrom(uri: Uri) {
        viewModelScope.launch {
            repository.importFrom(uri)
                .onSuccess { summary -> _messages.send(summary.message) }
                .onFailure { error -> _messages.send(error.message ?: "导入失败，请确认文件格式") }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val container = appContainer()
                PromptLibraryViewModel(
                    repository = container.promptRepository,
                    categoryStore = container.promptCategoryStore,
                )
            }
        }
    }
}
