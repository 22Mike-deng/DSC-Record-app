package com.lirecord.note.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.lirecord.note.data.local.datastore.ModelConfigStore
import com.lirecord.note.domain.model.ModelConfig
import com.lirecord.note.ui.appContainer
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

class ModelSettingsViewModel(
    private val store: ModelConfigStore,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ModelSettingsUiState())
    val uiState: StateFlow<ModelSettingsUiState> = _uiState.asStateFlow()

    private val _saved = MutableStateFlow(0)
    val saved: StateFlow<Int> = _saved.asStateFlow()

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
        val Factory = viewModelFactory {
            initializer {
                ModelSettingsViewModel(appContainer().modelConfigStore)
            }
        }
    }
}
