# AgroLeaf AI (Android)

AgroLeaf AI is an offline-first Android app for checking rice-leaf photos. The repository contains an on-device ONNX classifier and supporting image-processing and decision code. **The current app flow does not yet connect the captured photo to that classifier:** after the photo-quality check, the analysis, result, history, and feedback destinations are placeholders. Treat this build as an incomplete screening prototype, not a working diagnosis service.

## Screenshots

_Screenshot placeholders — add current app screenshots here._

## What is implemented

- A bilingual (Bangla/English) Compose home screen and a language preference persisted with DataStore.
- Optional CameraX capture, Android Photo Picker selection, and bundled sample images. Camera access is requested only when using the camera; picker and sample images do not require it.
- Image format/size validation, downsampled decoding with EXIF orientation, and a photo check that warns about dark, bright, or blurry images without blocking the user from continuing.
- A bundled ONNX Runtime classifier implementation with preprocessing, confidence tiers, abstention logic, and class-activation-map support. It is not currently invoked by the navigation flow.
- An About this model screen with metadata, measured results, and limitations; a reusable disease-card/audio/16123 component; and Room-backed history storage code. The card, audio, and history components are not currently connected to active result/history screens.
- On-device model and content assets; the manifest removes Internet and network-state permissions and the ONNX Runtime telemetry initializer.

The About, onboarding, analysis, result, history, and feedback routes (except the implemented About this model destination) still show placeholders. Wheat, potato, and tomato are shown as coming soon. See [Architecture](docs/ARCHITECTURE.md) for the current wiring.

## Build

Install JDK 17 or newer and Android SDK packages matching the project configuration (compile SDK API 37, extension level 1; target SDK 35). In Android Studio, open the repository root and allow Gradle to sync. From PowerShell at the repository root:

```powershell
.\gradlew.bat assembleDebug
```

## Tests and checks

Run unit tests, assemble the debug APK, and run Android lint:

```powershell
.\gradlew.bat testDebugUnitTest assembleDebug lintDebug
```

Instrumented tests are under `app/src/androidTest` and require a connected device or emulator:

```powershell
.\gradlew.bat connectedDebugAndroidTest
```

## Project structure

| Path | Responsibility |
|---|---|
| `app/src/main/java/org/agroleaf/app/` | Application entry points and manual dependency container |
| `.../capture/` | Camera/photo/sample image sources and validation |
| `.../content/` | Asset-backed disease-card content repository |
| `.../core/contracts/` and `.../core/fakes/` | Shared model/repository contracts and test fakes |
| `.../history/` | Room database, scan records, and private thumbnail storage |
| `.../ml/` | ONNX inference, preprocessing, confidence/abstention, model outputs |
| `.../quality/` | Photo-quality assessment |
| `.../audio/` | Bundled audio playback and clip mapping |
| `.../ui/` | Compose screens, navigation, localization, and theme |
| `app/src/main/assets/` | Model, metadata, report, sample images, and content |
| `app/src/main/res/` | Localized strings and bundled audio/resources |
| `docs/` | Architecture, model card, release notes, and testing notes |

## Model and limitations

The model's architecture, input/output contract, labelled evaluation, dataset sources, and known limitations are documented in the [model card](docs/MODEL_CARD.md). In particular, the combined Sirajganj + Pabna external set is a serious weakness: the card reports 28.7% accuracy on 1,000 in-scope photos and a high-confidence tier that is not reliable there. Other districts and photo sources are not established by the published evaluation.

AgroLeaf AI is a **screening aid, not a diagnosis**. Do not use it to choose treatment or pesticide. Confirm suspected disease with an agricultural officer; the app provides the Krishi Call Centre number **16123**. The current app flow is incomplete and does not yet return a model prediction.

## Licences and credits

The shipped model and related model metadata are reused from the team's earlier AgroLeaf web project (`masumcit44/AgroLeaf_AI-`); the model card describes its training and evaluation. The card credits RiceLeafDiseaseBD v3 and RiceLeafBD real-field data under CC BY 4.0, BanglaRiceLeaf under CC0, and the PlantDoc/COCO subset used for not-rice data. Review the upstream dataset terms before redistributing those materials. Bundled Bangla audio is synthetic speech generated offline with Microsoft Edge neural TTS (`bn-BD-NabanitaNeural`) and was copied byte-identically from the team's earlier web app, as documented in the audio player source. Disease-card references are included with the bundled content. No root-level project licence is currently declared; third-party libraries retain their own licences.

See [CONTRIBUTING.md](CONTRIBUTING.md) for the branch, review, and test workflow, and [Privacy](docs/PRIVACY.md) for on-device data handling.
