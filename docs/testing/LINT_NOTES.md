# Lint notes (APP-REL-002)

`.\gradlew.bat lintDebug` on `develop` at cf8e1ec: **0 errors, 23 warnings**.
After APP-REL-002: **0 errors, 6 warnings** (all listed below, kept on purpose).

## Fixed (no behaviour change)

| Check | Count | Fix |
|---|---|---|
| UnusedResources | 9 | Removed 9 unused strings (`app_subtitle`, `capture_camera_btn`, `capture_gallery_btn_desc`, `capture_err_load_failed`, `title_onboarding`, `title_capture_camera`, `title_capture_gallery`, `title_result`, `title_about`) from `values/` and `values-bn/`. No code, test or XML referenced them. |
| UseKtx | 6 | `Uri.parse(x)` -> `x.toUri()`, `Bitmap.createScaledBitmap(b, w, h, true)` -> `b.scale(w, h, filter = true)`, `Bitmap.createBitmap(...)` -> `createBitmap(...)`. The KTX functions are inline wrappers over the same calls with the same arguments. |
| EmptySuperCall | 2 | Removed `super.onCleared()` in `AnalysisViewModel` and `CapturedPhotoViewModel` (the base method is empty). |

## Kept (with reasons)

| Check | Where | Why it stays |
|---|---|---|
| OldTargetApi | `app/build.gradle.kts` (`targetSdk = 35`) | Raising targetSdk changes runtime behaviour (edge-to-edge, permission and background rules) and needs testing on a real phone first. Out of scope for an RC cleanup. |
| DataExtractionRules | `AndroidManifest.xml` (`allowBackup="false"`) | Adding `dataExtractionRules` changes what Android 12+ copies during device-to-device transfer (today history may still be transferred). It is a privacy improvement worth doing, but it is a behaviour change: follow-up task, decide what to exclude (history DB, thumbnails, DataStore). |
| AppBundleLocaleChanges | `ui/card/DiseaseCardView.kt` (in-app bn/en switch) | Only matters for Play App Bundles with language splits. We ship APKs; if an AAB is published later, set `bundle { language { enableSplit = false } }`. Changing it now has no effect on the APKs. |
| GradleDependency | `gradle/libs.versions.toml` (Compose BOM 2026.11.01 -> 2026.12.00) | Dependency upgrades are not "safe and local"; do them in a separate PR with a full test run. |
| NewerVersionAvailable | `gradle/libs.versions.toml` (Kotlin compose / serialization plugins 2.4.21 -> 2.5.0) (2 warnings) | Same: a Kotlin upgrade affects the whole build; separate PR. |

Device tests (real phone) are still pending; lint does not replace them.
