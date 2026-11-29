package com.lirecord.note.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.lirecord.note.data.local.datastore.ModelConfigStore
import com.lirecord.note.data.model.TitleGenerator
import com.lirecord.note.domain.model.ModelConfig
import com.lirecord.note.ui.appContainer
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class ModelSettingsUiState(
    val baseUrl: String = "",
    val modelName: String = "",
    val apiKey: String = "",
    val loaded: Boolean = false,
    val saving: Boolean = false,
) {
    val canSave: Boolean
        get() = baseUrl.isNotBlank() && modelName.isNotBlank() && apiKey.isNotBlank() && !saving
}

/** 测试连接的结果，用于在设置页给出即时反馈。 */
sealed interface ModelTestState {
    data object Idle : ModelTestState
    data object Testing : ModelTestState
    data class Success(val sampleTitle: String) : ModelTestState
    data class Failed(val message: String) : ModelTestState
}

class ModelSettingsViewModel(
    private val store: ModelConfigStore,
    private val titleGenerator: TitleGenerator,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ModelSettingsUiState())
    val uiState: StateFlow<ModelSettingsUiState> = _uiState.asStateFlow()

    private val _saved = MutableStateFlow(0)
    val saved: StateFlow<Int> = _saved.asStateFlow()

    private val _test = MutableStateFlow<ModelTestState>(ModelTestState.Idle)
    val test: StateFlow<ModelTestState> = _test.asStateFlow()

    private var testJob: Job? = null

    init {
        viewModelScope.launch {
            val config = store.current()
            _uiState.value = ModelSettingsUiState(
                baseUrl = config.baseUrl,
                modelName = config.modelName,
                apiKey = config.apiKey,
                loaded = true,
            )
        }
    }

    fun onBaseUrlChange(value: String) {
        _uiState.value = _uiState.value.copy(baseUrl = value)
    }

    fun onModelNameChange(value: String) {
        _uiState.value = _uiState.value.copy(modelName = value)
    }

    fun onApiKeyChange(value: String) {
        _uiState.value = _uiState.value.copy(apiKey = value)
    }

    /**
     * 用当前填写的地址与 Key 发起一次真实的标题生成，验证配置是否可用。
     *
     * 不写入配置、不影响已保存的设置；用的是内置示例提示词。
     */
    fun testConnection() {
        val state = _uiState.value
        val config = ModelConfig(
            baseUrl = state.baseUrl,
            modelName = state.modelName,
            apiKey = state.apiKey,
        )
        if (!config.isReady) {
            _test.value = ModelTestState.Failed("Base URL、模型名称和 API Key 都需要填写")
            return
        }
        testJob?.cancel()
        _test.value = ModelTestState.Testing
        testJob = viewModelScope.launch {
            titleGenerator.suggest(config, SAMPLE_PROMPT, null)
                .onSuccess { _test.value = ModelTestState.Success(it) }
                .onFailure {
                    _test.value = ModelTestState.Failed(it.message ?: "连接失败，请检查配置")
                }
        }
    }

    fun resetTest() {
        testJob?.cancel()
        _test.value = ModelTestState.Idle
    }

    fun save() {
        val state = _uiState.value
        if (!state.canSave) return
        _uiState.value = state.copy(saving = true)
        viewModelScope.launch {
            store.save(
                ModelConfig(
                    baseUrl = state.baseUrl,
                    modelName = state.modelName,
                    apiKey = state.apiKey,
                ),
            )
            _uiState.value = _uiState.value.copy(saving = false)
            _saved.value = _saved.value + 1
        }
    }

    companion object {
        /** 测试连接用的示例提示词，与真实场景接近，便于判断效果。 */
        const val SAMPLE_PROMPT =
            "一只白猫坐在窗台边看雨，暖色调，胶片质感，浅景深，背景是模糊的城市灯光"

        val Factory = viewModelFactory {
            initializer {
                val container = appContainer()
                ModelSettingsViewModel(container.modelConfigStore, container.titleGenerator)
            }
        }
    }
}
