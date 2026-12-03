package org.agroleaf.app

import android.content.Context
import org.agroleaf.app.capture.AndroidImageSource
import org.agroleaf.app.core.contracts.Classifier
import org.agroleaf.app.core.contracts.ContentRepository
import org.agroleaf.app.core.contracts.HistoryRepository
import org.agroleaf.app.core.contracts.ImageSource
import org.agroleaf.app.core.fakes.FakeClassifier
import org.agroleaf.app.core.fakes.FakeContentRepository
import org.agroleaf.app.core.fakes.FakeHistoryRepository
import org.agroleaf.app.core.fakes.FakeImageSource
import org.agroleaf.app.ml.AgroLeafClassifier

/**
 * Manual DI container. For APP-CORE-001 every dependency is a fake; later tasks swap in
 * the real implementations here without changing the contracts.
 */
class AppContainer(
    /** With an app context the real on-device model is used; without one (UI/JVM tests) the fake. */
    appContext: Context? = null,
    val classifier: Classifier = appContext?.let { AgroLeafClassifier(it) } ?: FakeClassifier(),
    val imageSource: ImageSource = appContext?.let { AndroidImageSource(it) } ?: FakeImageSource(),
    // APP-UI-002: the bundled bn/en disease cards with an app context, the fake otherwise.
    val contentRepository: ContentRepository =
        appContext?.let { org.agroleaf.app.content.AssetContentRepository(it) } ?: FakeContentRepository(),
    // APP-DATA-003: Room history with an app context, in-memory fake otherwise.
    val historyRepository: HistoryRepository =
        appContext?.let { org.agroleaf.app.history.RoomHistoryRepository.create(it) } ?: FakeHistoryRepository(),
)
