package com.lirecord.note.ui.tools

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.lirecord.note.data.local.datastore.ToolIconStore
import com.lirecord.note.domain.model.ToolIcon
import com.lirecord.note.domain.model.ToolId
import com.lirecord.note.ui.appContainer
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ToolsViewModel(private val store: ToolIconStore) : ViewModel() {

    val icons: StateFlow<Map<ToolId, ToolIcon>> = store.icons.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyMap(),
    )

    fun setIcon(tool: ToolId, icon: ToolIcon) {
        viewModelScope.launch { store.setIcon(tool, icon) }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer { ToolsViewModel(appContainer().toolIconStore) }
        }
    }
}
