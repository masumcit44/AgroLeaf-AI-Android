package org.agroleaf.app.ui.onboarding

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/**
 * APP-UI-004: remembers that the user went through onboarding and ticked
 * "I understand this is not a final diagnosis". Until then the app starts on onboarding.
 */
interface ConsentStore {
    val accepted: Flow<Boolean>
    suspend fun accept()
}

/** DataStore-backed consent flag (on this phone only, survives restarts). */
class DataStoreConsentStore(private val dataStore: DataStore<Preferences>) : ConsentStore {
    override val accepted: Flow<Boolean> = dataStore.data.map { it[KEY] == true }

    override suspend fun accept() {
        dataStore.edit { it[KEY] = true }
    }

    companion object {
        internal val KEY = booleanPreferencesKey("consent_accepted_v1")
    }
}

/** In-memory store for previews and UI tests. */
class InMemoryConsentStore(accepted: Boolean = false) : ConsentStore {
    private val state = MutableStateFlow(accepted)
    override val accepted: Flow<Boolean> = state
    override suspend fun accept() {
        state.value = true
    }
}

// A separate file from the language DataStore: one DataStore instance per file per process.
private val Context.onboardingDataStore: DataStore<Preferences> by preferencesDataStore(name = "onboarding")

/** The app-wide consent store. */
fun Context.consentStore(): ConsentStore = DataStoreConsentStore(applicationContext.onboardingDataStore)
