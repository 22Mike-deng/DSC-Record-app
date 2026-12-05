package com.lirecord.note.ui.record

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.lirecord.note.data.link.LinkPreviewRepository
import com.lirecord.note.data.link.ShareTextParser
import com.lirecord.note.data.local.datastore.DraftPayload
import com.lirecord.note.data.local.datastore.DraftStore
import com.lirecord.note.data.local.datastore.ModelConfigStore
import com.lirecord.note.data.model.TitleGenerator
import com.lirecord.note.domain.model.MediaPreview
import com.lirecord.note.domain.model.ImageSource
import com.lirecord.note.domain.model.MAX_IMAGES
import com.lirecord.note.domain.model.RecordInput
import com.lirecord.note.domain.model.RecordType
import com.lirecord.note.domain.repository.AlbumRepository
import com.lirecord.note.domain.repository.AlbumWithCount
import com.lirecord.note.domain.repository.CategoryRepository
import com.lirecord.note.domain.repository.CategoryWithCount
import com.lirecord.note.domain.repository.RecordRepository
import com.lirecord.note.domain.repository.SaveResult
import com.lirecord.note.domain.validation.RecordValidationErrors
import com.lirecord.note.domain.validation.RecordValidator
import com.lirecord.note.ui.appContainer
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class EditorUiState(
    val type: RecordType = RecordType.IMAGE,
    val title: String = "",
    val contentUrl: String = "",
    /** 图片记录：来源是网络链接还是相册本地图。视频恒为 LINK。 */
    val imageSource: ImageSource = ImageSource.LINK,
    val imageUrls: List<String> = emptyList(),
    val prompt: String = "",
    val categoryId: Long? = null,
    val albumId: Long? = null,
    val editingId: Long? = null,
    val categories: List<CategoryWithCount> = emptyList(),
    val albums: List<AlbumWithCount> = emptyList(),
    val errors: RecordValidationErrors = RecordValidationErrors.None,
    val showErrors: Boolean = false,
    val submitting: Boolean = false,
    val ready: Boolean = false,
    val defaultsApplied: Boolean = false,
    /** 用户是否真正改动过内容，用于返回时判断是否需要放弃确认。 */
    val dirty: Boolean = false,
) {
    val isEditing: Boolean get() = editingId != null

    val selectedCategoryName: String?
        get() = categories.firstOrNull { it.category.id == categoryId }?.category?.name

    val selectedAlbumName: String?
        get() = albums.firstOrNull { it.album.id == albumId }?.album?.name
}

sealed interface EditorEvent {
    data class Saved(val recordId: Long) : EditorEvent
    data class Message(val text: String) : EditorEvent
    data object MissingRecord : EditorEvent
}

/** 链接预览的三种可见状态；默认收起，用户主动展开才发起解析。 */
sealed interface PreviewState {
    data object Hidden : PreviewState
    data object Loading : PreviewState
    data class Ready(val preview: MediaPreview) : PreviewState
    data class Failed(val message: String) : PreviewState
}

/** 标题优化的三种状态；点「优化」后才发起请求。 */
sealed interface TitleSuggestionState {
    data object Hidden : TitleSuggestionState
    data object Loading : TitleSuggestionState
    data class Ready(val title: String) : TitleSuggestionState
    data class Failed(val message: String) : TitleSuggestionState
}

class RecordEditorViewModel(
    private val editingId: Long?,
    private val initialType: RecordType,
    private val recordRepository: RecordRepository,
    private val categoryRepository: CategoryRepository,
    private val albumRepository: AlbumRepository,
    private val linkPreviewRepository: LinkPreviewRepository,
    private val titleGenerator: TitleGenerator,
    private val modelConfigStore: ModelConfigStore,
    private val draftStore: DraftStore,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        EditorUiState(type = initialType, editingId = editingId),
    )
    val uiState: StateFlow<EditorUiState> = _uiState.asStateFlow()

    private val _events = Channel<EditorEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    private val _preview = MutableStateFlow<PreviewState>(PreviewState.Hidden)
    val preview: StateFlow<PreviewState> = _preview.asStateFlow()

    private var previewJob: Job? = null

    private val _previewExtraIndex = MutableStateFlow<Int?>(null)

    private val _titleSuggestion = MutableStateFlow<TitleSuggestionState>(TitleSuggestionState.Hidden)
    val titleSuggestion: StateFlow<TitleSuggestionState> = _titleSuggestion.asStateFlow()

    private var titleJob: Job? = null

    private var draftJob: Job? = null

    private val draftKey: String
        get() = editingId?.let { "record_$it" } ?: "new_${_uiState.value.type.name}"

    init {
        observeCollections()
        load()
    }

    /** 分类、专辑列表持续观察，新建后无需手动刷新（FR-EDIT-04）。 */
    private fun observeCollections() {
        viewModelScope.launch {
            categoryRepository.observeCategories().collect { categories ->
                _uiState.update { state ->
                    val next = state.copy(categories = categories)
                    val shouldDefault = !state.isEditing &&
                        state.categoryId == null &&
                        !state.defaultsApplied &&
                        categories.isNotEmpty()
                    if (shouldDefault) {
                        next.copy(
                            categoryId = categories.first().category.id,
                            defaultsApplied = true,
                        )
                    } else {
                        next
                    }
                }
            }
        }
        viewModelScope.launch {
            albumRepository.observeAlbums().collect { albums ->
                _uiState.update { it.copy(albums = albums) }
            }
        }
    }

    private fun load() {
        viewModelScope.launch {
            if (editingId != null) {
                val details = recordRepository.getRecord(editingId)
                if (details == null) {
                    _uiState.update { it.copy(ready = true) }
                    _events.send(EditorEvent.MissingRecord)
                    return@launch
                }
                val record = details.record
                val draft = draftStore.load("record_$editingId")
                val source = draft ?: DraftPayload(
                    type = record.type.name,
                    title = record.title,
                    contentUrl = record.contentUrl,
                    imageUrls = record.imageUrls,
                    prompt = record.prompt,
                    categoryId = record.categoryId,
                    albumId = record.albumId,
                )
                _uiState.update {
                    it.copy(
                        type = record.type,
                        title = source.title,
                        contentUrl = source.contentUrl,
                        imageSource = ImageSource.of(source.contentUrl),
                        imageUrls = source.imageUrls,
                        prompt = source.prompt,
                        categoryId = source.categoryId ?: record.categoryId,
                        albumId = source.albumId,
                        categories = it.categories,
                        albums = it.albums,
                        ready = true,
                        defaultsApplied = true,
                    )
                }
            } else {
                val draft = draftStore.load("new_${initialType.name}")
                _uiState.update {
                    it.copy(
                        title = draft?.title.orEmpty(),
                        contentUrl = draft?.contentUrl.orEmpty(),
                        imageSource = ImageSource.of(draft?.contentUrl),
                        imageUrls = draft?.imageUrls.orEmpty(),
                        prompt = draft?.prompt.orEmpty(),
                        categoryId = draft?.categoryId,
                        albumId = draft?.albumId,
                        ready = true,
                    )
                }
            }
        }
    }

    fun onTypeChange(type: RecordType) {
        if (_uiState.value.isEditing) return
        mutate { it.copy(type = type) }
    }

    fun onTitleChange(value: String) = mutate { it.copy(title = value) }

    /**
     * 作品链接输入。
     *
     * 如果粘贴进来的是分享口令（夹带文案），自动抽出其中的链接并立刻发起预览；
     * 纯链接输入保持原样，不影响手动输入。
     */
    fun onUrlChange(value: String) {
        val extracted = ShareTextParser.extractFirst(value)
        if (extracted != null && ShareTextParser.isShareText(value)) {
            mutate { it.copy(contentUrl = extracted) }
            _events.trySend(EditorEvent.Message("已识别出分享口令中的链接"))
            requestPreview()
        } else {
            mutate { it.copy(contentUrl = value) }
        }
    }

    /**
     * 切换图片来源。两类来源的输入形态完全不同，切换时清空已填的图片，
     * 避免出现「首图是链接、附加图是本地文件」这种说不清的组合。
     */
    fun onSourceChange(source: ImageSource) = mutate { state ->
        if (state.imageSource == source) return@mutate state
        state.copy(
            imageSource = source,
            contentUrl = "",
            imageUrls = emptyList(),
            errors = state.errors.copy(contentUrl = null),
        )
    }

    /**
     * 写入一张相册图片的本地地址。
     *
     * @param index null 表示首图，否则是「其他图片」的下标（0 起）。
     */
    fun setLocalImage(index: Int?, url: String) = mutate { state ->
        if (index == null) {
            state.copy(contentUrl = url, errors = state.errors.copy(contentUrl = null))
        } else {
            val slots = state.imageUrls.toMutableList()
            while (slots.size <= index) slots.add("")
            slots[index] = url
            state.copy(imageUrls = slots, errors = state.errors.copy(contentUrl = null))
        }
    }

    /** 图片记录：新增一个空位（首图之外最多 4 个）。 */
    fun addImageSlot() = mutate { state ->
        if (state.imageUrls.size >= MAX_IMAGES - 1) {
            state
        } else {
            state.copy(imageUrls = state.imageUrls + "")
        }
    }

    fun onImageUrlChange(index: Int, value: String) = mutate { state ->
        if (index !in state.imageUrls.indices) {
            state
        } else {
            state.copy(
                imageUrls = state.imageUrls.toMutableList().also { it[index] = value },
            )
        }
    }

    fun removeImageSlot(index: Int) = mutate { state ->
        if (index !in state.imageUrls.indices) {
            state
        } else {
            state.copy(imageUrls = state.imageUrls.filterIndexed { i, _ -> i != index })
        }
    }

    fun onPromptChange(value: String) = mutate { it.copy(prompt = value) }

    fun onCategorySelected(categoryId: Long) = mutate { it.copy(categoryId = categoryId) }

    fun onAlbumSelected(albumId: Long?) = mutate { it.copy(albumId = albumId) }

    /** 编辑页内直接新建分类（FR-EDIT-04）。 */
    fun createCategory(name: String) {
        viewModelScope.launch {
            when (val result = categoryRepository.createCategory(name)) {
                is SaveResult.Success -> {
                    _uiState.update { it.copy(categoryId = result.id, defaultsApplied = true) }
                    _events.send(EditorEvent.Message("分类已创建"))
                }

                SaveResult.DuplicateName -> _events.send(EditorEvent.Message("名称已存在，请换一个名称"))
                is SaveResult.Invalid -> _events.send(EditorEvent.Message(result.message))
                is SaveResult.Failure -> _events.send(EditorEvent.Message(result.message))
            }
        }
    }

    fun save() {
        val state = _uiState.value
        if (state.submitting) return

        val input = state.toInput()
        val errors = RecordValidator.validate(input)
        _uiState.update { it.copy(showErrors = true, errors = errors) }
        if (errors.hasError) {
            _events.trySend(EditorEvent.Message(errors.firstMessage ?: "请先完善必填内容"))
            return
        }

        _uiState.update { it.copy(submitting = true) }
        viewModelScope.launch {
            val result = if (editingId != null) {
                recordRepository.updateRecord(editingId, input)
            } else {
                recordRepository.createRecord(input)
            }
            when (result) {
                is SaveResult.Success -> {
                    draftJob?.cancel()
                    draftStore.clear(draftKey)
                    _events.send(EditorEvent.Saved(result.id))
                }

                is SaveResult.Invalid -> {
                    _uiState.update { it.copy(submitting = false) }
                    _events.send(EditorEvent.Message(result.message))
                }

                SaveResult.DuplicateName -> {
                    _uiState.update { it.copy(submitting = false) }
                    _events.send(EditorEvent.Message("记录内容重复"))
                }

                is SaveResult.Failure -> {
                    _uiState.update { it.copy(submitting = false) }
                    _events.send(EditorEvent.Message(result.message))
                }
            }
        }
    }

    /**
     * 点「优化」：读取当前提示词，让模型总结一个标题。
     *
     * @param instruction 用户附加的要求（例如"更文艺一点"），用于「继续」时细化。
     */
    fun suggestTitle(instruction: String = "") {
        val snapshot = _uiState.value
        if (snapshot.prompt.isBlank()) {
            _events.trySend(EditorEvent.Message("先填写提示词，模型才能总结标题"))
            return
        }
        titleJob?.cancel()
        _titleSuggestion.value = TitleSuggestionState.Loading
        titleJob = viewModelScope.launch {
            val config = modelConfigStore.current()
            if (!config.isReady) {
                _titleSuggestion.value = TitleSuggestionState.Failed(
                    "还没有配置模型，请到「设置 → 标题优化模型」填写 API Key",
                )
                return@launch
            }
            titleGenerator.suggest(config, snapshot.prompt, instruction)
                .onSuccess { _titleSuggestion.value = TitleSuggestionState.Ready(it) }
                .onFailure {
                    _titleSuggestion.value = TitleSuggestionState.Failed(
                        it.message ?: "生成失败，请稍后重试",
                    )
                }
        }
    }

    /** 采用模型给出的标题，写回输入框。 */
    fun applySuggestedTitle(title: String) {
        mutate { it.copy(title = title.take(120)) }
        dismissTitleSuggestion()
        _events.trySend(EditorEvent.Message("已使用生成的标题"))
    }

    fun dismissTitleSuggestion() {
        titleJob?.cancel()
        _titleSuggestion.value = TitleSuggestionState.Hidden
    }

    /**
     * 展开预览：按当前输入解析可播放/可展示的媒体地址。
     *
     * @param extraIndex 非空时预览"其他图片"里第 index 条，替换直链也只会写回那一条。
     */
    fun requestPreview(extraIndex: Int? = null) {
        val state = _uiState.value
        val url = if (extraIndex == null) {
            state.contentUrl.trim()
        } else {
            state.imageUrls.getOrNull(extraIndex)?.trim().orEmpty()
        }
        if (url.isEmpty()) {
            _events.trySend(EditorEvent.Message("请先填写链接"))
            return
        }
        _previewExtraIndex.value = extraIndex
        previewJob?.cancel()
        _preview.value = PreviewState.Loading
        previewJob = viewModelScope.launch {
            linkPreviewRepository.preview(url)
                .onSuccess { _preview.value = PreviewState.Ready(it) }
                .onFailure {
                    _preview.value = PreviewState.Failed(it.message ?: "预览失败，请稍后重试")
                }
        }
    }

    fun dismissPreview() {
        previewJob?.cancel()
        _preview.value = PreviewState.Hidden
        _previewExtraIndex.value = null
    }

    /** 用解析出的直链替换输入框内容，由用户主动选择。 */
    fun applyResolvedUrl(resolvedUrl: String) {
        val extraIndex = _previewExtraIndex.value
        if (extraIndex == null) {
            mutate { it.copy(contentUrl = resolvedUrl) }
            _events.trySend(EditorEvent.Message("已替换为解析后的直链"))
        } else {
            onImageUrlChange(extraIndex, resolvedUrl)
            _events.trySend(EditorEvent.Message("已替换第 ${extraIndex + 2} 张的直链"))
        }
        dismissPreview()
    }

    /** 当前正在预览"其他图片"的第几条；null 表示预览的是首图链接。 */
    val previewExtraIndex: StateFlow<Int?> = _previewExtraIndex.asStateFlow()

    /** 用户明确放弃编辑：清除草稿，避免下次进入仍是旧输入。 */
    fun discard() {        draftJob?.cancel()
        viewModelScope.launch { draftStore.clear(draftKey) }
    }

    private fun mutate(transform: (EditorUiState) -> EditorUiState) {
        _uiState.update { current ->
            val next = transform(current).copy(dirty = true)
            if (next.showErrors) next.copy(errors = RecordValidator.validate(next.toInput())) else next
        }
        scheduleDraftSave()
    }

    private fun scheduleDraftSave() {
        draftJob?.cancel()
        draftJob = viewModelScope.launch {
            delay(500)
            val state = _uiState.value
            if (!state.ready) return@launch
            draftStore.save(
                draftKey,
                DraftPayload(
                    type = state.type.name,
                    title = state.title,
                    contentUrl = state.contentUrl,
                    imageUrls = state.imageUrls.filter { it.isNotBlank() },
                    prompt = state.prompt,
                    categoryId = state.categoryId,
                    albumId = state.albumId,
                ),
            )
        }
    }

    companion object {
        fun factory(recordId: Long?, type: RecordType) = viewModelFactory {
            initializer {
                val container = appContainer()
                RecordEditorViewModel(
                    editingId = recordId,
                    initialType = type,
                    recordRepository = container.recordRepository,
                    categoryRepository = container.categoryRepository,
                    albumRepository = container.albumRepository,
                    linkPreviewRepository = container.linkPreviewRepository,
                    titleGenerator = container.titleGenerator,
                    modelConfigStore = container.modelConfigStore,
                    draftStore = container.draftStore,
                )
            }
        }
    }
}

private fun EditorUiState.toInput() = RecordInput(
    type = type,
    title = title,
    contentUrl = contentUrl,
    imageUrls = imageUrls.filter { it.isNotBlank() },
    prompt = prompt,
    categoryId = categoryId,
    albumId = albumId,
)
