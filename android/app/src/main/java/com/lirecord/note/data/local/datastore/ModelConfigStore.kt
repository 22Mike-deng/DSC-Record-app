package com.lirecord.note.data.local.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.lirecord.note.domain.model.ModelConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.modelDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "lirecord_model",
)

/**
 * 标题优化模型配置的本地存储。
 *
 * API Key 属于敏感信息，**不写入备份文件**，也不参与任何同步。
 */
class ModelConfigStore(private val context: Context) {

    val config: Flow<ModelConfig> = context.modelDataStore.data.map { preferences ->
        ModelConfig(
            baseUrl = preferences[KEY_BASE_URL] ?: ModelConfig.DEFAULT_BASE_URL,
            modelName = preferences[KEY_MODEL_NAME] ?: ModelConfig.DEFAULT_MODEL,
            apiKey = preferences[KEY_API_KEY].orEmpty(),
        )
    }

    suspend fun current(): ModelConfig = config.first()

    suspend fun save(config: ModelConfig) {
        context.modelDataStore.edit { preferences ->
            preferences[KEY_BASE_URL] = config.baseUrl.trim()
            preferences[KEY_MODEL_NAME] = config.modelName.trim()
            preferences[KEY_API_KEY] = config.apiKey.trim()
        }
    }

    private companion object {
        val KEY_BASE_URL = stringPreferencesKey("base_url")
        val KEY_MODEL_NAME = stringPreferencesKey("model_name")
        val KEY_API_KEY = stringPreferencesKey("api_key")
    }
}
