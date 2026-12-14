package com.lirecord.note.ui.skills

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.lirecord.note.domain.model.Skill
import com.lirecord.note.domain.model.SkillCategoryCount
import com.lirecord.note.domain.model.SkillInput
import com.lirecord.note.domain.repository.SkillRepository
import com.lirecord.note.domain.repository.SkillSaveResult
import com.lirecord.note.ui.appContainer
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SkillsUiState(
    /** 当前类别 + 搜索条件下命中的列表，排序由数据层保证。 */
    val skills: List<Skill> = emptyList(),
    val categories: List<SkillCategoryCount> = emptyList(),
    val selectedCategory: String? = null,
    val query: String = "",
    /** 全库条数，与筛选无关（标题副文案用）。 */
    val totalCount: Int = 0,
    val loaded: Boolean = false,
) {
    val isSearching: Boolean get() = query.isNotBlank()
}

@OptIn(ExperimentalCoroutinesApi::class)
class SkillsViewModel(
    private val repository: SkillRepository,
) : ViewModel() {

    private data class Filters(val category: String?, val query: String)

    private val selectedCategory = MutableStateFlow<String?>(null)
    private val query = MutableStateFlow("")

    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    private val filters = combine(selectedCategory, query) { category, keyword ->
        Filters(category = category, query = keyword)
    }

    val uiState: StateFlow<SkillsUiState> = combine(
        filters.flatMapLatest { current ->
            repository.observeSkills(current.category, current.query)
                .map { skills -> current to skills }
        },
        repository.observeCategories(),
        repository.observeCount(),
    ) { (current, skills), categories, total ->
        SkillsUiState(
            skills = skills,
            categories = categories,
            selectedCategory = current.category,
            query = current.query,
            totalCount = total,
            loaded = true,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SkillsUiState(),
    )

    init {
        viewModelScope.launch {
            // 选中的类别被删空（改类别 / 删最后一条）后自动回到「全部」，
            // 否则列表会卡在一个已经不存在的过滤条件上，看起来像「没有数据」。
            repository.observeCategories().collect { items ->
                val current = selectedCategory.value
                if (current != null && items.none { it.category == current }) {
                    selectedCategory.value = null
                }
            }
        }
    }

    fun selectCategory(category: String?) {
        selectedCategory.value = category
    }

    fun setQuery(value: String) {
        query.value = value
    }

    fun clearQuery() {
        query.value = ""
    }

    /**
     * 新增 / 编辑。
     *
     * [onResult] 在写入结束后回调：参数为 null 表示成功（弹窗可关闭），
     * 非 null 是给弹窗内联展示的错误文案（如「已存在相同提示词」）。
     * 用回调而不是只发 toast，是为了在弹窗盖住全局提示时用户仍能看到原因。
     */
    fun save(skillId: Long?, input: SkillInput, onResult: (String?) -> Unit) {
        viewModelScope.launch {
            val result = if (skillId == null) {
                repository.add(input)
            } else {
                repository.update(skillId, input)
            }
            val error = when (result) {
                is SkillSaveResult.Success -> {
                    _messages.send(if (skillId == null) "已新增 Skill" else "已保存修改")
                    null
                }
                SkillSaveResult.Duplicate -> "已存在相同提示词"
                is SkillSaveResult.Invalid -> result.message
                is SkillSaveResult.Failure -> result.message
            }
            onResult(error)
        }
    }

    fun delete(id: Long) {
        viewModelScope.launch {
            if (repository.delete(id)) {
                _messages.send("已删除 Skill")
            } else {
                _messages.send("删除失败，请重试")
            }
        }
    }

    fun togglePin(skill: Skill) {
        viewModelScope.launch {
            val target = !skill.isPinned
            if (repository.setPinned(skill.id, target)) {
                _messages.send(if (target) "已置顶" else "已取消置顶")
            } else {
                _messages.send("操作失败，请重试")
            }
        }
    }

    fun toggleFavorite(skill: Skill) {
        viewModelScope.launch {
            val target = !skill.favorite
            if (repository.setFavorite(skill.id, target)) {
                _messages.send(if (target) "已收藏" else "已取消收藏")
            } else {
                _messages.send("操作失败，请重试")
            }
        }
    }

    /** 兜底补种：Application 里的补种若还没跑完，进入页面时再执行一次（幂等）。 */
    fun seedSampleIfNeeded() {
        viewModelScope.launch { repository.seedSampleIfNeeded() }
    }

    /**
     * 导出 Skills 专属备份。
     *
     * 导出是「选完保存位置就开始写」，几百条只是几毫秒的 IO，
     * 因此不做进度条，完成后一条 toast 即可。也不拦截空库：允许导出 0 条。
     */
    fun exportTo(uri: Uri) {
        viewModelScope.launch {
            repository.exportTo(uri)
                .onSuccess { count -> _messages.send("已导出 $count 条 Skills") }
                .onFailure { error ->
                    _messages.send(error.message ?: "导出失败，请重新选择保存位置")
                }
        }
    }

    /** 导入 Skills 专属备份；统计文案（新增 / 跳过重复 / 失败）由结果自带。 */
    fun importFrom(uri: Uri) {
        viewModelScope.launch {
            repository.importFrom(uri)
                .onSuccess { summary -> _messages.send(summary.message) }
                .onFailure { error -> _messages.send(error.message ?: "导入失败，请确认文件格式") }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer { SkillsViewModel(appContainer().skillRepository) }
        }
    }
}
