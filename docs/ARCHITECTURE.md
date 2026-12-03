# Architecture

AgroLeaf AI is a single-activity Kotlin/Jetpack Compose application using Navigation Compose and a small manual dependency container. All screens are Compose destinations registered in `ui/navigation/AppNavHost.kt`; route names live in `ui/navigation/Routes.kt`.

## Screen flow

```text
MainActivity
  -> AgroLeafRoot (DataStore language + consent flag, theme, scaffold)
    -> Onboarding (start destination until consent is given)
      -> Home
        -> Capture (CameraX / Android Photo Picker / bundled sample)
          -> decode + validate + EXIF correction
            -> Quality check (warnings do not block; retake or continue)
              -> Analysing (on-device classification, saved to history once)
                -> Result (HIGH / MEDIUM / LOW "not sure" / NOT_RICE)
                  -> Feedback ("report wrong result" for the saved scan)
        -> History -> History detail (report wrong -> Feedback / delete) ; CSV export + share
        -> About -> About this model (bundled model metadata and report)
        -> Settings (language, clear history, show onboarding again)
```

If no consent has been stored, the NavHost starts on Onboarding and capture is unreachable; accepting replaces the back stack with Home. Returning Home ends the current diagnosis and drops the held photo.

## Runtime wiring

- `AgroLeafApp` creates `AppContainer` with the application context.
- With a context, the container provides `AgroLeafClassifier` (ONNX Runtime), `AndroidImageSource`, a lazily loaded `AssetContentRepository` (bilingual disease cards), and `RoomHistoryRepository`. Without a context (JVM/UI tests, previews) it falls back to the fakes in `core.fakes`.
- `MainActivity` creates the DataStore-backed language and consent stores and hosts `AgroLeafRoot` with the container's image source and history repository.
- `AgroLeafRoot` resolves the start destination from the consent flag, applies the stored language and theme, and hosts the NavHost.
- Capture loads images through `AndroidImageSource`; the activity-scoped `CapturedPhotoViewModel` holds the bitmap across configuration changes. `ImageQuality.assess` runs on `Dispatchers.Default`.
- The activity-scoped `ScanAnalysisViewModel` (in `ui.result`) is shared by the Analysing and Result destinations. It classifies the held photo off the main thread, then saves the prediction and a downscaled thumbnail to history exactly once; rotation or returning to the screen neither re-runs nor re-saves. A failed save does not hide the result (the "report wrong" button is then hidden, since there is no scan id).
- The Result screen loads the disease card from the content repository, plays bundled audio through `AudioPlayer`, and renders the class-activation heat map off the main thread when it is available.
- History, History detail, and Feedback read and write the Room repository; Settings calls `HistoryRepository.deleteAll()` on IO (non-cancellable, so thumbnails are not orphaned).
- History CSV export writes to `cacheDir/exports/` via `CsvShare` and shares it through the app's `FileProvider`.
- `AboutModelRoute` reads model metadata and report assets off the main thread.

## Package map

All Kotlin packages are under `org.agroleaf.app`.

| Package | Responsibility |
|---|---|
| root (`AgroLeafApp`, `AppContainer`, `MainActivity`) | Application startup, dependency wiring, single activity |
| `audio` | Bundled audio playback and tier/class-to-clip mapping |
| `capture` | Camera/Photo Picker/sample input, file handling, validation, decoding, EXIF |
| `content` | JSON asset-backed bilingual disease-card repository |
| `core.contracts` | Classifier, image source, prediction, content, and history contracts |
| `core.fakes` | In-memory/fake implementations for tests and previews |
| `export` | History CSV format (`HistoryCsv`) and FileProvider share (`CsvShare`) |
| `history` | Room entities/DAO/database, record mapping, retention (newest 200), private thumbnails |
| `ml` | Model metadata/session, ONNX classifier, preprocessing, outputs, tiers, abstention, heat map |
| `quality` | Image-quality measurement and warnings |
| `ui.onboarding` | Welcome pages, consent store, start-destination logic |
| `ui.home`, `ui.capture`, `ui.quality` | Home, capture, and photo-quality screens |
| `ui.result` | Analysis ViewModel, analysing and result screens, result UI state |
| `ui.card` | Reusable disease-card view and 16123 helpline action |
| `ui.history`, `ui.feedback` | History list/detail and wrong-result feedback |
| `ui.about`, `ui.aboutmodel` | App information; model information, reported metrics, and place-level limits |
| `ui.settings` | Language, clear history, show onboarding again |
| `ui.common.states` | Shared loading, offline, and error views |
| `ui.language` | Language model, localization, and DataStore persistence |
| `ui.navigation` | Routes, NavHost, and captured-photo holder |
| `ui.theme` | Compose theme |

## Model path

`AgroLeafClassifier` loads `model/model_meta.json` and `model/agroleaf.onnx` from app assets, preprocesses an upright bitmap, runs ONNX Runtime, and builds a prediction using tier and abstention logic. It also decodes an optional 7x7 class activation map, which the Result screen can show as a heat map over the model's centre-crop region.

For model design, evaluation, and caveats, see [MODEL_CARD.md](MODEL_CARD.md).
