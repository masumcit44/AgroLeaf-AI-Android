package org.agroleaf.app.ui.language

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** APP-UI-001: Bangla is the default, the toggle flips bn/en, the choice persists. */
@OptIn(ExperimentalCoroutinesApi::class)
class LanguageToggleTest {

    @get:Rule
    val tmp = TemporaryFolder()

    @Test
    fun defaultIsBanglaAndUnknownTagsFallBack() {
        assertEquals(AppLanguage.BN, AppLanguage.DEFAULT)
        assertEquals(AppLanguage.BN, AppLanguage.fromTag(null))
        assertEquals(AppLanguage.BN, AppLanguage.fromTag("fr"))
        assertEquals(AppLanguage.EN, AppLanguage.fromTag("en"))
    }

    @Test
    fun toggleFlipsBetweenBanglaAndEnglish() {
        assertEquals(AppLanguage.EN, AppLanguage.BN.toggled())
        assertEquals(AppLanguage.BN, AppLanguage.EN.toggled())
        assertEquals("bn", AppLanguage.BN.locale.language)
    }

    @Test
    fun dataStoreStorePersistsTheChoice() = runTest(UnconfinedTestDispatcher()) {
        val file = tmp.newFile("settings.preferences_pb").also { it.delete() }
        val store = DataStoreLanguageStore(PreferenceDataStoreFactory.create(scope = backgroundScope) { file })
        assertEquals(AppLanguage.BN, store.language.first())
        store.set(AppLanguage.EN)
        assertEquals(AppLanguage.EN, store.language.first())
        store.set(store.language.first().toggled())
        assertEquals(AppLanguage.BN, store.language.first())
    }

    @Test
    fun inMemoryStoreFollowsTheSameRules() = runTest {
        val store = InMemoryLanguageStore()
        assertEquals(AppLanguage.BN, store.language.first())
        store.set(AppLanguage.EN)
        assertEquals(AppLanguage.EN, store.language.first())
    }
}
