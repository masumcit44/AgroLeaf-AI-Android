package org.agroleaf.app.ui.onboarding

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.agroleaf.app.ui.navigation.Routes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** APP-UI-004: consent flag persistence and the start-destination decision. */
@OptIn(ExperimentalCoroutinesApi::class)
class ConsentFlagTest {

    @get:Rule
    val tmp = TemporaryFolder()

    @Test
    fun dataStoreConsentIsFalseUntilAcceptedAndThenStays() = runTest(UnconfinedTestDispatcher()) {
        val file = tmp.newFile("onboarding.preferences_pb").also { it.delete() }
        val store = DataStoreConsentStore(PreferenceDataStoreFactory.create(scope = backgroundScope) { file })
        assertFalse(store.accepted.first())
        store.accept()
        assertTrue(store.accepted.first())
        store.accept() // idempotent: accepting a re-shown onboarding again
        assertTrue(store.accepted.first())
        assertTrue(file.length() > 0)
    }

    @Test
    fun inMemoryStoreFollowsTheSameRules() = runTest {
        val store = InMemoryConsentStore()
        assertFalse(store.accepted.first())
        store.accept()
        assertTrue(store.accepted.first())
        assertTrue(InMemoryConsentStore(accepted = true).accepted.first())
    }

    @Test
    fun startDestinationIsOnboardingUntilConsentThenHome() {
        assertNull(StartDestination.resolve(null))
        assertEquals(Routes.ONBOARDING, StartDestination.resolve(false))
        assertEquals(Routes.HOME, StartDestination.resolve(true))
        // Capture is never reachable as a start destination.
        listOf(null, false, true).forEach { assertNotEquals(Routes.CAPTURE, StartDestination.resolve(it)) }
    }

    @Test
    fun startDestinationsAreRegisteredRoutes() {
        listOf(false, true).forEach { assertTrue(StartDestination.resolve(it) in Routes.ALL) }
    }

    @Test
    fun onboardingHasThreePagesEachWithText() {
        assertEquals(3, OnboardingPages.size)
        OnboardingPages.forEach { assertTrue(it.lines.isNotEmpty()) }
    }
}
