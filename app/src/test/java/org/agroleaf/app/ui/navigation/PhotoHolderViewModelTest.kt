package org.agroleaf.app.ui.navigation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.CreationExtras
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.agroleaf.app.ui.common.states.AppError
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import kotlin.reflect.KClass

/** APP-UI-001: photo holder load / clear logic (JVM, String stands in for Bitmap). */
@OptIn(ExperimentalCoroutinesApi::class)
class PhotoHolderViewModelTest {
    private lateinit var dispatcher: TestDispatcher

    @Before
    fun setUp() {
        dispatcher = StandardTestDispatcher()
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun holder() = PhotoHolderViewModel<String>(ioDispatcher = dispatcher)

    @Test
    fun loadStoresPhotoAndConsumeReturnsToIdle() = runTest(dispatcher) {
        val vm = holder()
        vm.load { "leaf" }
        assertEquals(PhotoLoadState.Loading, vm.loadState.value)
        advanceUntilIdle()
        assertEquals("leaf", vm.photo.value)
        assertEquals(PhotoLoadState.Loaded, vm.loadState.value)
        vm.consumeLoaded()
        assertEquals(PhotoLoadState.Idle, vm.loadState.value)
        assertEquals("leaf", vm.photo.value)
    }

    @Test
    fun loaderFailuresMapToAppErrors() = runTest(dispatcher) {
        val vm = holder()
        vm.load { error("bad file") }
        advanceUntilIdle()
        assertEquals(PhotoLoadState.Failed(AppError.IMAGE_UNREADABLE), vm.loadState.value)
        assertNull(vm.photo.value)
        vm.dismissError()
        assertEquals(PhotoLoadState.Idle, vm.loadState.value)

        vm.load { throw OutOfMemoryError() }
        advanceUntilIdle()
        assertEquals(PhotoLoadState.Failed(AppError.OUT_OF_MEMORY), vm.loadState.value)
    }

    @Test
    fun clearDropsPhotoAndCancelsLoad() = runTest(dispatcher) {
        val vm = holder()
        vm.set("old")
        vm.load { "new" }
        vm.clear()
        advanceUntilIdle()
        assertNull(vm.photo.value)
        assertEquals(PhotoLoadState.Idle, vm.loadState.value)
    }

    @Test
    fun returningHomeClearsOnlyOnHome() {
        val vm = holder()
        vm.set("leaf")
        listOf(Routes.CAPTURE, Routes.QUALITY, Routes.ANALYSING, Routes.RESULT, null).forEach {
            vm.onDestinationChanged(it)
            assertEquals("leaf", vm.photo.value)
        }
        vm.onDestinationChanged(Routes.HOME)
        assertNull(vm.photo.value)
        assertTrue(PhotoHolderViewModel.shouldClearPhotoOn(Routes.HOME))
        assertFalse(PhotoHolderViewModel.shouldClearPhotoOn(Routes.QUALITY))
    }

    @Test
    fun onClearedDropsPhoto() {
        val store = ViewModelStore()
        val factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: KClass<T>, extras: CreationExtras): T = holder() as T
        }
        val vm = ViewModelProvider.create(store, factory)[PhotoHolderViewModel::class]
        @Suppress("UNCHECKED_CAST")
        (vm as PhotoHolderViewModel<String>).set("leaf")
        store.clear()
        assertNull(vm.photo.value)
    }
}
