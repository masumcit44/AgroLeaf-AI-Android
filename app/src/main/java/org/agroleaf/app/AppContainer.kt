package org.agroleaf.app

import org.agroleaf.app.core.contracts.Classifier
import org.agroleaf.app.core.contracts.ContentRepository
import org.agroleaf.app.core.contracts.HistoryRepository
import org.agroleaf.app.core.contracts.ImageSource
import org.agroleaf.app.core.fakes.FakeClassifier
import org.agroleaf.app.core.fakes.FakeContentRepository
import org.agroleaf.app.core.fakes.FakeHistoryRepository
import org.agroleaf.app.core.fakes.FakeImageSource

/**
 * Manual DI container. For APP-CORE-001 every dependency is a fake; later tasks swap in
 * the real implementations here without changing the contracts.
 */
class AppContainer(
    val classifier: Classifier = FakeClassifier(),
    val imageSource: ImageSource = FakeImageSource(),
    val contentRepository: ContentRepository = FakeContentRepository(),
    val historyRepository: HistoryRepository = FakeHistoryRepository(),
)
