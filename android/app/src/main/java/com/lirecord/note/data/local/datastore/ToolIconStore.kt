package com.lirecord.note.data.local.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.lirecord.note.domain.model.ToolIcon
import com.lirecord.note.domain.model.ToolId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.toolIconDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "lirecord_tool_icons",
)

/** 工具卡片的自定义图标：只存 ToolIcon 枚举名，没存过就用工具默认图标。 */
class ToolIconStore(private val context: Context) {

    val icons: Flow<Map<ToolId, ToolIcon>> = context.toolIconDataStore.data.map { preferences ->
        ToolId.entries.mapNotNull { tool ->
            ToolIcon.fromStored(preferences[Key(tool)])?.let { tool to it }
        }.toMap()
    }

    suspend fun setIcon(tool: ToolId, icon: ToolIcon?) {
        context.toolIconDataStore.edit { preferences ->
            if (icon == null) preferences.remove(Key(tool)) else preferences[Key(tool)] = icon.name
        }
    }

    private fun Key(tool: ToolId) = stringPreferencesKey("icon_${tool.name}")
}
