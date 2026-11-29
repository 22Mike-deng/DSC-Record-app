package com.lirecord.note.ui.album

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.lirecord.note.data.backup.BackupScope
import com.lirecord.note.domain.repository.BackupExporter
import com.lirecord.note.domain.repository.AlbumRepository
import com.lirecord.note.domain.repository.AlbumWithCount
import com.lirecord.note.domain.repository.DeleteAlbumResult
import com.lirecord.note.domain.repository.SaveResult
import com.lirecord.note.ui.appContainer
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class AlbumUiState(
    val albums: List<AlbumWithCount> = emptyList(),
    val loaded: Boolean = false,
)

class AlbumViewModel(
    private val albumRepository: AlbumRepository,
    private val backupRepository: BackupExporter,
) : ViewModel() {

    val uiState: StateFlow<AlbumUiState> = albumRepository.observeAlbums()
        .map { AlbumUiState(albums = it, loaded = true) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = AlbumUiState(),
        )

    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    fun create(name: String) {
        viewModelScope.launch {
            when (val result = albumRepository.createAlbum(name)) {
                is SaveResult.Success -> _messages.send("专辑已创建")
                SaveResult.DuplicateName -> _messages.send("名称已存在，请换一个名称")
                is SaveResult.Invalid -> _messages.send(result.message)
                is SaveResult.Failure -> _messages.send(result.message)
            }
        }
    }

    fun rename(id: Long, name: String) {
        viewModelScope.launch {
            when (val result = albumRepository.renameAlbum(id, name)) {
                is SaveResult.Success -> _messages.send("名称已更新")
                SaveResult.DuplicateName -> _messages.send("名称已存在，请换一个名称")
                is SaveResult.Invalid -> _messages.send(result.message)
                is SaveResult.Failure -> _messages.send(result.message)
            }
        }
    }

    fun delete(id: Long) {
        viewModelScope.launch {
            when (val result = albumRepository.deleteAlbum(id)) {
                DeleteAlbumResult.Success -> _messages.send("专辑已删除，记录已保留")
                is DeleteAlbumResult.Failure -> _messages.send(result.message)
            }
        }
    }

    /** 只导出该专辑下的记录（含记录引用到的分类与专辑）。 */
    fun exportTo(uri: android.net.Uri, albumId: Long) {
        viewModelScope.launch {
            backupRepository.exportTo(uri, BackupScope.Album(albumId))
                .onSuccess { _messages.send("已导出该专辑的备份") }
                .onFailure { _messages.send(it.message ?: "导出失败，请重试") }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val container = appContainer()
                AlbumViewModel(container.albumRepository, container.backupRepository)
            }
        }
    }
}
