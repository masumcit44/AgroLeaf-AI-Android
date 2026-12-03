package org.agroleaf.app.ui.language

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/** Persists the chosen app language. */
interface LanguageStore {
    val language: Flow<AppLanguage>
    suspend fun set(language: AppLanguage)
}

/** DataStore-backed store (works offline, survives restarts). */
class DataStoreLanguageStore(private val dataStore: DataStore<Preferences>) : LanguageStore {
    override val language: Flow<AppLanguage> =
        dataStore.data.map { AppLanguage.fromTag(it[KEY]) }

    override suspend fun set(language: AppLanguage) {
        dataStore.edit { it[KEY] = language.tag }
    }

    companion object {
        internal val KEY = stringPreferencesKey("app_language")
    }
}

/** In-memory store for previews and UI tests. */
class InMemoryLanguageStore(initial: AppLanguage = AppLanguage.DEFAULT) : LanguageStore {
    private val state = MutableStateFlow(initial)
    override val language: Flow<AppLanguage> = state
    override suspend fun set(language: AppLanguage) {
        state.value = language
    }
}

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

/** The app-wide language store (one DataStore per process). */
fun Context.languageStore(): LanguageStore = DataStoreLanguageStore(applicationContext.settingsDataStore)
