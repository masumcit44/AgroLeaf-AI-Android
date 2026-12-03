# AgroLeaf AI (Android)

AgroLeaf AI is an offline Android app that screens rice-leaf photos for common diseases with an on-device ONNX model. It shows a confidence-aware result in Bangla or English, keeps a local scan history, and lets the user report a wrong result. It is a **screening aid, not a diagnosis**: confirm any suspected disease with an agricultural officer or the Krishi Call Centre (**16123**).

## Screenshots

_Screenshot placeholders — add current app screenshots here._

## Features

- **Onboarding and consent.** On first launch the app shows welcome pages and asks for consent; capture is not reachable until consent is given. The consent flag is stored locally with DataStore, and the welcome pages can be shown again from Settings.
- **Home.** Bilingual (Bangla/English) home screen with a language toggle persisted with DataStore. Rice is the only active crop; wheat, potato, and tomato are shown as coming soon. A safety line opens the phone dialer with 16123 (the user places the call).
- **Capture.** Optional CameraX capture, Android Photo Picker selection, or bundled sample images. Camera permission is requested only when the camera is used.
- **Photo check.** Format/size validation, downsampled decoding with EXIF orientation, and a quality check that warns about dark, bright, or blurry photos. Warnings do not block the user; they can retake or continue.
- **Analysis and result.** The photo is classified on-device by `AgroLeafClassifier` (ONNX Runtime) off the main thread. The result screen depends on the confidence tier:
  - *High*: disease name, confidence, disease card, Bangla audio, and an optional class-activation heat map over the photo.
  - *Medium*: the top two answers and a request to take another photo.
  - *Not sure*: the app says it is not sure instead of guessing.
  - *Not rice*: the not-rice check fired; no disease is shown.
- **History.** Each finished result is saved once to a local Room database (with a small private thumbnail), newest 200 scans kept. The history list opens a detail view where a scan can be reported wrong or deleted.
- **Feedback.** "Report wrong result" (from the result screen or a history entry) records what the leaf really was (a class, not rice, or unsure) plus an optional note, stored locally with the scan.
- **CSV export.** From History, the user can export scan history and feedback as a CSV and share it through the Android share sheet. Photos and thumbnails are never exported.
- **About / About this model / Settings.** App information, model metadata with measured results and known limits per place, language choice, clear-all history, and show-onboarding-again.

There is no account, no server, and no Internet permission. See [Privacy](docs/PRIVACY.md).

## Build

Install JDK 17 or newer and Android SDK packages matching the project configuration (compile SDK API 37, extension level 1; target SDK 35; min SDK 24). In Android Studio, open the repository root and allow Gradle to sync. From PowerShell at the repository root:

```powershell
.\gradlew.bat assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/`.

## Tests and checks

Run unit tests, assemble the debug APK, and run Android lint (the same tasks CI runs in `.github/workflows/android.yml`):

```powershell
.\gradlew.bat testDebugUnitTest assembleDebug lintDebug
```

Instrumented and Compose UI tests are under `app/src/androidTest` and require a connected device or emulator:

```powershell
.\gradlew.bat connectedDebugAndroidTest
```

## Project structure

| Path | Responsibility |
|---|---|
| `app/src/main/java/org/agroleaf/app/` | Application entry point, manual dependency container (`AppContainer`), single activity |
| `.../audio/` | Bundled audio playback and tier/class-to-clip mapping |
| `.../capture/` | Camera/Photo Picker/sample image sources, validation, decoding, EXIF |
| `.../content/` | Asset-backed bilingual disease-card repository |
| `.../core/contracts/` and `.../core/fakes/` | Shared classifier/image/content/history contracts and fakes for tests and previews |
| `.../export/` | History CSV writer and FileProvider share intent |
| `.../history/` | Room database, scan records, retention, private thumbnail storage |
| `.../ml/` | ONNX inference, preprocessing, confidence tiers, abstention, heat map |
| `.../quality/` | Photo-quality assessment |
| `.../ui/` | Compose screens (onboarding, home, capture, quality, result, history, feedback, about, about-model, settings, disease card), navigation, localization, theme |
| `app/src/main/assets/` | Model, metadata, report, sample images, and disease-card content |
| `app/src/main/res/` | Localized strings (`values`, `values-bn`), bundled audio, FileProvider paths |
| `docs/` | Architecture, model card, privacy, release notes, and test plan |

## Model and limitations

The model's architecture, input/output contract, labelled evaluation, dataset sources, and known limitations are documented in the [model card](docs/MODEL_CARD.md). In particular, the combined Sirajganj + Pabna external set is a serious weakness: on 1,000 in-scope photos the card reports 28.7% accuracy (macro-F1 0.397), and the confidence tiers do not protect users there: 66.7% of those photos reach the "high" tier with 28.2% accuracy, and 67.3% of 701 photos of diseases the model does not know get a confident wrong name (mostly tungro). Results on other districts and photo sources are not established by the published evaluation.

AgroLeaf AI is a **screening aid, not a diagnosis**. Do not use it to choose treatment or pesticide. Confirm suspected disease with an agricultural officer or the Krishi Call Centre (**16123**).

## Licences and credits

The shipped model and related model metadata are reused from the team's earlier AgroLeaf web project; the model card describes its training and evaluation. The card credits RiceLeafDiseaseBD v3 and RiceLeafBD real-field data under CC BY 4.0, BanglaRiceLeaf under CC0, and the PlantDoc/COCO subset used for not-rice data. Review the upstream dataset terms before redistributing those materials. Bundled Bangla audio is synthetic speech generated offline with Microsoft Edge neural TTS (`bn-BD-NabanitaNeural`) and was copied byte-identically from the team's earlier web app, as documented in the audio player source. Disease-card references are included with the bundled content. No root-level project licence is currently declared; third-party libraries retain their own licences.

See [CONTRIBUTING.md](CONTRIBUTING.md) for the branch, review, and test workflow, and [Privacy](docs/PRIVACY.md) for on-device data handling.
