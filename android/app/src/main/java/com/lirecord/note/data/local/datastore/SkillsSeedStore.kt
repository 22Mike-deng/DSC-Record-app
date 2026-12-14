package com.lirecord.note.data.local.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.skillsSeedDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "lirecord_skills_seed",
)

/**
 * 示例 Skill 的补种标记。
 *
 * 单开一个 DataStore 文件，和业务表解耦：只要标记写过一次就不再补种，
 * 用户主动删除示例后也不会在下次启动时被加回来。
 */
class SkillsSeedStore(private val context: Context) {

    private val key = booleanPreferencesKey(KEY_SEEDED)

    val seeded: Flow<Boolean> = context.skillsSeedDataStore.data.map { it[key] == true }

    suspend fun isSeeded(): Boolean = seeded.first()

    suspend fun markSeeded() {
        context.skillsSeedDataStore.edit { preferences -> preferences[key] = true }
    }

    private companion object {
        const val KEY_SEEDED = "skills_seeded"
    }
}
