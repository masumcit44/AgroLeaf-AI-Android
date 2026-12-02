package org.agroleaf.app.core

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.agroleaf.app.AppContainer
import org.agroleaf.app.core.contracts.ScanRecord
import org.agroleaf.app.core.contracts.Tier
import org.agroleaf.app.core.fakes.FakeClassifier
import org.agroleaf.app.core.fakes.FakeContentRepository
import org.agroleaf.app.core.fakes.FakeHistoryRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SmokeTest {

    @Test
    fun container_wiresFakesByDefault() {
        val container = AppContainer()

        assertTrue(container.classifier is FakeClassifier)
        assertNotNull(container.imageSource)
        assertNotNull(container.contentRepository)
        assertNotNull(container.historyRepository)
    }

    @Test
    fun contentRepository_knowsBlastOnly() {
        val repository = FakeContentRepository()

        assertEquals("blast", repository.card("blast", "bn")?.id)
        assertNull(repository.card("unknown_class", "bn"))
    }

    @Test
    fun historyRepository_savesNewestFirstAndClears() = runTest {
        val repository = FakeHistoryRepository()
        assertTrue(repository.observeAll().first().isEmpty())

        val firstId = repository.save(record(timestampMs = 1L))
        val secondId = repository.save(record(timestampMs = 2L))

        assertEquals(1L, firstId)
        assertEquals(2L, secondId)
        assertEquals(listOf(2L, 1L), repository.observeAll().first().map { it.timestampMs })

        repository.deleteAll()
        assertTrue(repository.observeAll().first().isEmpty())
    }

    private fun record(timestampMs: Long) = ScanRecord(
        id = 0L,
        timestampMs = timestampMs,
        tier = Tier.HIGH,
        top1ClassId = "blast",
        top1Probability = 0.92f,
        thumbnailPath = null,
    )
}
