package com.lirecord.note.data.local.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.lirecord.note.domain.model.AppearanceMode
import com.lirecord.note.domain.model.AppearanceSettings
import com.lirecord.note.domain.model.AppearanceStyle
import com.lirecord.note.domain.model.BackgroundKind
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.appearanceDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "lirecord_appearance",
)

/**
 * 外观设置存储：主题模式、RGB 自定义主题色、自定义背景（URI + 类型）。
 *
 * 单独一个 DataStore 文件，不动原有业务数据；背景 URI 依赖系统文档选择器授予的
 * 持久读权限（界面层 takePersistableUriPermission），这里只保存字符串。
 */
class AppearanceStore(private val context: Context) {

    fun observe(): Flow<AppearanceSettings> =
        context.appearanceDataStore.data.map { preferences ->
            AppearanceSettings(
                mode = AppearanceMode.fromStored(preferences[KeyMode]),
                customColor = preferences[KeyColor] ?: null,
                backgroundUri = preferences[KeyBackgroundUri]?.takeIf { it.isNotBlank() },
                backgroundKind = BackgroundKind.fromStored(preferences[KeyBackgroundKind]),
                backgroundOpacity = preferences[KeyBackgroundOpacity]
                    ?: AppearanceSettings.OPACITY_MAX,
                backgroundBlur = preferences[KeyBackgroundBlur] ?: AppearanceSettings.BLUR_MIN,
                style = AppearanceStyle.fromStored(preferences[KeyStyle]),
            ).normalized()
        }

    suspend fun setMode(mode: AppearanceMode) {
        context.appearanceDataStore.edit { it[KeyMode] = mode.name }
    }

    /** 只切换内置样式；自定义背景、主题色与模式都保持不变。 */
    suspend fun setStyle(style: AppearanceStyle) {
        context.appearanceDataStore.edit { it[KeyStyle] = style.name }
    }

    suspend fun setCustomColor(argb: Int) {
        context.appearanceDataStore.edit { it[KeyColor] = argb and 0xFFFFFF }
    }

    suspend fun clearCustomColor() {
        context.appearanceDataStore.edit { it.remove(KeyColor) }
    }

    suspend fun setBackground(uri: String, kind: BackgroundKind) {
        context.appearanceDataStore.edit {
            it[KeyBackgroundUri] = uri
            it[KeyBackgroundKind] = kind.name
        }
    }

    suspend fun clearBackground() {
        // 移除背景时把透明度/模糊度一起复位，下次再选背景从原图、清晰状态开始
        context.appearanceDataStore.edit {
            it.remove(KeyBackgroundUri)
            it.remove(KeyBackgroundKind)
            it.remove(KeyBackgroundOpacity)
            it.remove(KeyBackgroundBlur)
        }
    }

    suspend fun setBackgroundOpacity(opacity: Int) {
        context.appearanceDataStore.edit {
            it[KeyBackgroundOpacity] = opacity.coerceIn(
                AppearanceSettings.OPACITY_MIN,
                AppearanceSettings.OPACITY_MAX,
            )
        }
    }

    suspend fun setBackgroundBlur(blur: Int) {
        context.appearanceDataStore.edit {
            it[KeyBackgroundBlur] = blur.coerceIn(
                AppearanceSettings.BLUR_MIN,
                AppearanceSettings.BLUR_MAX,
            )
        }
    }

    private companion object {
        val KeyMode = stringPreferencesKey("appearance_mode")
        val KeyColor = intPreferencesKey("appearance_custom_color")
        val KeyBackgroundUri = stringPreferencesKey("appearance_background_uri")
        val KeyBackgroundKind = stringPreferencesKey("appearance_background_kind")
        val KeyBackgroundOpacity = intPreferencesKey("appearance_background_opacity")
        val KeyBackgroundBlur = intPreferencesKey("appearance_background_blur")
        val KeyStyle = stringPreferencesKey("appearance_style")
    }
}
