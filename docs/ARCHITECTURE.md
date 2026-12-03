# Architecture

AgroLeaf AI is a single-activity Kotlin/Jetpack Compose application using Navigation Compose and a small manual dependency container. This document describes the current implementation; several navigation destinations are intentionally still placeholders.

## Current screen flow

```text
MainActivity
  -> AgroLeafRoot (DataStore language, theme, scaffold)
    -> Home
      -> CameraX / Android Photo Picker / bundled sample
        -> decode + validate + EXIF correction
          -> image-quality check (warnings do not block)
            -> Analysis placeholder -> Result placeholder
      -> Settings (Bangla / English)
      -> About -> About this model (reads bundled model metadata and report)
      -> History placeholder / Feedback placeholder
```

The classifier, prediction decisions, Room history, asset-backed disease cards, and audio player exist as components, but the current navigation does not connect them into a completed scan-to-result flow. In particular, proceeding from the photo-quality screen opens an analysis placeholder rather than invoking the classifier. Do not describe the current app as producing a disease result or showing persisted history.

## Runtime wiring

- `AgroLeafApp` creates `AppContainer` with the application context.
- The production container provides `AgroLeafClassifier`, `AndroidImageSource`, and `RoomHistoryRepository`. Its `ContentRepository` currently defaults to `FakeContentRepository`.
- `MainActivity` creates the DataStore-backed language store and hosts `AgroLeafRoot`.
- `AgroLeafRoot` applies the stored language, theme, scaffold, and navigation host.
- Capture loads selected or captured images through `AndroidImageSource`; the activity-scoped `CapturedPhotoViewModel` retains the image across configuration changes. `ImageQuality.assess` runs off the main thread.
- `AboutModelRoute` reads model metadata and report assets off the main thread.

## Package map

All Kotlin packages are under `org.agroleaf.app`.

| Package | Responsibility |
|---|---|
| root (`AgroLeafApp`, `AppContainer`, `MainActivity`) | Application startup, dependency wiring, single activity |
| `audio` | Bundled audio playback and tier/class-to-clip mapping |
| `capture` | Camera/Photo Picker/sample input, file handling, validation, decoding, EXIF |
| `content` | JSON asset-backed disease-card repository |
| `core.contracts` | Classifier, image source, prediction, content, and history contracts |
| `core.fakes` | In-memory/fake implementations for tests and previews |
| `history` | Room entities/DAO/database, record mapping, repository, private thumbnails |
| `ml` | Model metadata/session, ONNX classifier, preprocessing, outputs, tiers, abstention, CAM |
| `quality` | Image-quality measurement and warnings |
| `ui.aboutmodel` | Model information, reported metrics, and place-level limits |
| `ui.capture`, `ui.quality`, `ui.home`, `ui.card` | Compose home, capture, quality, and reusable disease-card UI |
| `ui.common.states` | Shared loading, offline, and error views |
| `ui.language` | Language model, localization, and DataStore persistence |
| `ui.navigation` | Routes, NavHost, settings, and captured-photo holder |
| `ui.theme` | Compose theme |

## Model path (component, not yet connected to navigation)

`AgroLeafClassifier` loads `model/model_meta.json` and `model/agroleaf.onnx` from app assets, preprocesses an upright bitmap, runs ONNX Runtime, and builds a prediction using tier and abstention logic. It also decodes optional class activation maps. The current `ANALYSING` destination is a placeholder and does not call this path.

For model design, evaluation, and caveats, see [MODEL_CARD.md](MODEL_CARD.md).
