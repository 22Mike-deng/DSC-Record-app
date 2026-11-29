package com.lirecord.note.ui.settings

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.lirecord.note.data.backup.BackupScope
import com.lirecord.note.data.backup.JsonBackupRepository
import com.lirecord.note.ui.appContainer
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SettingsUiState(
    val exporting: Boolean = false,
    val importing: Boolean = false,
    val pendingImportUri: Uri? = null,
)

class SettingsViewModel(
    private val backupRepository: JsonBackupRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    fun export(uri: Uri) {
        if (_uiState.value.exporting) return
        _uiState.update { it.copy(exporting = true) }
        viewModelScope.launch {
            backupRepository.exportTo(uri, BackupScope.All)
                .onSuccess { _messages.send("备份已保存到所选位置") }
                .onFailure { _messages.send(it.message ?: "导出失败，请重试") }
            _uiState.update { it.copy(exporting = false) }
        }
    }

    /** 用户选择文件后先进入确认步骤，不直接写入数据库（FR-BACKUP-05）。 */
    fun onImportPicked(uri: Uri) {
        _uiState.update { it.copy(pendingImportUri = uri) }
    }

    fun cancelImport() {
        _uiState.update { it.copy(pendingImportUri = null) }
    }

    fun confirmImport() {
        val uri = _uiState.value.pendingImportUri ?: return
        if (_uiState.value.importing) return
        _uiState.update { it.copy(pendingImportUri = null, importing = true) }
        viewModelScope.launch {
            backupRepository.importFrom(uri)
                .onSuccess { summary -> _messages.send(summary.message) }
                .onFailure { _messages.send(it.message ?: "导入失败，现有数据未改变") }
            _uiState.update { it.copy(importing = false) }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer { SettingsViewModel(appContainer().backupRepository) }
        }
    }
}
