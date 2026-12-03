# AgroLeaf AI (Android) — Master Test Plan

Team **EU_SHADOW** · AI Battle 2026 Build Phase  
Primary repository: `masumcit44/AgroLeaf-AI-Android` (base `develop`, release `main`)  
Test coordinator: **Jahid Hasan** (`jahid-agent`)

## Standard Verification Commands

- Debug build: `./gradlew assembleDebug`
- JVM unit tests: `./gradlew testDebugUnitTest`
- Android lint: `./gradlew lintDebug`
- Instrumented / device tests: `./gradlew connectedDebugAndroidTest`
- CI workflow: [`.github/workflows/android.yml`](../../.github/workflows/android.yml) (runs `assembleDebug`, `testDebugUnitTest`, and `lintDebug` on every PR to `develop`/`main` and push to `develop`)

---

## Per-Module Test Plan (All 25 Modules)

### 1. `APP-COMM-000` — Agent communication test on real PCs (Day 0)

| Module | Owner | Reviewer | Unit Tests | Integration Tests | Manual Tests | Edge Cases |
|---|---|---|---|---|---|---|
| `APP-COMM-000` | Md. Masum Akondha (`central-lead`) | Jahid Hasan (`jahid-agent`) | `python test_agentbus.py` (local suite) | Real PCs: checklist R1–R11 | Check each member's `communication_test.txt` content in `COMPLETION` data | Member offline → fallback; wrong token → `BAD_SIGNATURE` shown; GitHub access missing → clone fails |

### 2. `APP-CORE-001` — Android skeleton, Gradle, shared contracts (Day 1)

| Module | Owner | Reviewer | Unit Tests | Integration Tests | Manual Tests | Edge Cases |
|---|---|---|---|---|---|---|
| `APP-CORE-001` | Tanjil Shaiket (`tanjil-agent`) | Jahid Hasan (`jahid-agent`) | `SmokeTest`, `FakeClassifierTest` | App launches on emulator | Install debug APK on one phone | Gradle sync fails behind slow internet → use Gradle offline cache; JDK mismatch → JDK 17 |

### 3. `APP-ML-001` — Model assets + ModelMeta (Day 1)

| Module | Owner | Reviewer | Unit Tests | Integration Tests | Manual Tests | Edge Cases |
|---|---|---|---|---|---|---|
| `APP-ML-001` | Md. Masum Akondha (`masum-ml`) | Jahid Hasan (`jahid-agent`) | `ModelMetaTest`, `AssetIntegrityTest` | Asset readable from instrumented test | — | Git LFS not used: `agroleaf.onnx` is 16,637,529 bytes (16.6 MB), below GitHub's 100 MB limit |

### 4. `APP-TEST-001` — CI workflow + test plan (Day 1–Day 2)

| Module | Owner | Reviewer | Unit Tests | Integration Tests | Manual Tests | Edge Cases |
|---|---|---|---|---|---|---|
| `APP-TEST-001` | Jahid Hasan (`jahid-agent`) | Tanjil Shaiket (`tanjil-agent`) | — | CI run on PR (`assembleDebug`, `testDebugUnitTest`, `lintDebug`) | Open the GitHub Actions tab on the PR | Runner disk space; Gradle daemon memory (`org.gradle.jvmargs`) |

### 5. `APP-ML-002` — Preprocessor port + parity (Day 2–Day 3)

| Module | Owner | Reviewer | Unit Tests | Integration Tests | Manual Tests | Edge Cases |
|---|---|---|---|---|---|---|
| `APP-ML-002` | Md. Masum Akondha (`masum-ml`) | Jahid Hasan (`jahid-agent`) | `PreprocessorParityTest`, `CenterCropTest`, `ExifRotationTest` | Same output on device (instrumented) | — | Very small images (< 224 px); PNG with alpha; EXIF orientation 6/8; very large images (decode with `inSampleSize` first) |

### 6. `APP-UI-001` — Navigation, theme, Bangla font, Home (Day 2–Day 3)

| Module | Owner | Reviewer | Unit Tests | Integration Tests | Manual Tests | Edge Cases |
|---|---|---|---|---|---|---|
| `APP-UI-001` | Tanjil Shaiket (`tanjil-agent`) | Md. Mehedi Hasan (`mehedi-agent`) | `NavigationTest`, `LanguageToggleTest` | Compose UI test: Home → Capture route | Small-screen phone check | Missing Bangla font on old phones → bundled font (`Noto Sans Bengali`) |

### 7. `APP-DATA-001` — Disease cards repository + strings + no-dose test (Day 2)

| Module | Owner | Reviewer | Unit Tests | Integration Tests | Manual Tests | Edge Cases |
|---|---|---|---|---|---|---|
| `APP-DATA-001` | Md. Mehedi Hasan (`mehedi-agent`) | Jahid Hasan (`jahid-agent`) | `ContentRepositoryTest`, `NoDoseTest` | — | Read 2 cards on a phone | Missing `en` field; malformed JSON → clear error |

### 8. `APP-CAM-001` — CameraX + Photo Picker + EXIF + permissions (Day 3–Day 4)

| Module | Owner | Reviewer | Unit Tests | Integration Tests | Manual Tests | Edge Cases |
|---|---|---|---|---|---|---|
| `APP-CAM-001` | Tanjil Shaiket (`tanjil-agent`) | Md. Mehedi Hasan (`mehedi-agent`) | `FileValidationTest`, `ImageLoaderExifTest` | Compose UI test: pick sample → quality route | 2 phones: camera, gallery, deny permission | Camera in use by another app; low storage; HEIC from gallery (reject with message) |

### 9. `APP-DATA-002` — Audio clips + player (Day 3)

| Module | Owner | Reviewer | Unit Tests | Integration Tests | Manual Tests | Edge Cases |
|---|---|---|---|---|---|---|
| `APP-DATA-002` | Md. Mehedi Hasan (`mehedi-agent`) | Tanjil Shaiket (`tanjil-agent`) | `ClipMapperTest` | — | Listen to all 15 clips on a phone | Silent mode; second tap while playing |

### 10. `APP-ML-003` — ORT classifier + tier + abstain (Day 3–Day 4)

| Module | Owner | Reviewer | Unit Tests | Integration Tests | Manual Tests | Edge Cases |
|---|---|---|---|---|---|---|
| `APP-ML-003` | Md. Masum Akondha (`masum-ml`) | Tanjil Shaiket (`tanjil-agent`) | `DecideTierTest`, `AbstainTest`, `LeafColorTest`, `SoftmaxTest` | `ModelParityInstrumentedTest`, `SampleImagesInstrumentedTest` | Airplane mode: blast sample → `HIGH` blast | Session load failure → error, never a default answer; OOM on old phones; corrupt image |

### 11. `APP-UI-003` — Loading / error / offline state components (Day 3–Day 4)

| Module | Owner | Reviewer | Unit Tests | Integration Tests | Manual Tests | Edge Cases |
|---|---|---|---|---|---|---|
| `APP-UI-003` | Jahid Hasan (`jahid-agent`) | Md. Mehedi Hasan (`mehedi-agent`) | `AppErrorMessagesTest` | Compose test for each state | Force errors on a phone | Text overflow on small screens |

### 12. `APP-CAM-002` — Image-quality check (Day 5)

| Module | Owner | Reviewer | Unit Tests | Integration Tests | Manual Tests | Edge Cases |
|---|---|---|---|---|---|---|
| `APP-CAM-002` | Md. Masum Akondha (`masum-ml`) | Jahid Hasan (`jahid-agent`) | `ImageQualityTest` (synthetic dark/bright/blur arrays) | Capture → quality → analysing | Real dark and blurred photos | Very small images; all-black image |

### 13. `APP-UI-002` — Confidence-aware result screen (Day 5–Day 6)

| Module | Owner | Reviewer | Unit Tests | Integration Tests | Manual Tests | Edge Cases |
|---|---|---|---|---|---|---|
| `APP-UI-002` | Tanjil Shaiket (`tanjil-agent`) | Jahid Hasan (`jahid-agent`) | `ResultViewModelTest`, `CaseSummaryTest` | `ResultScreenTest` per state | Run 6 samples on a phone | Very long disease names in Bangla; screen rotation |

### 14. `APP-DATA-004` — Disease card + guidance view (Day 5)

| Module | Owner | Reviewer | Unit Tests | Integration Tests | Manual Tests | Edge Cases |
|---|---|---|---|---|---|---|
| `APP-DATA-004` | Md. Mehedi Hasan (`mehedi-agent`) | Tanjil Shaiket (`tanjil-agent`) | `DiseaseCardViewTest` | Inside `ResultScreen` | Read on small phone | Empty causes list |

### 15. `APP-DATA-006` — 50-photo robustness set (Day 5)

| Module | Owner | Reviewer | Unit Tests | Integration Tests | Manual Tests | Edge Cases |
|---|---|---|---|---|---|---|
| `APP-DATA-006` | Md. Mehedi Hasan (`mehedi-agent`) | Jahid Hasan (`jahid-agent`) | — | Used in `APP-TEST-002` | Spot-check 10 labels with Jahid | Personal photos with faces: do not use |

### 16. `APP-UI-004` — Onboarding + consent, About, Disclaimer, Privacy (Day 5)

| Module | Owner | Reviewer | Unit Tests | Integration Tests | Manual Tests | Edge Cases |
|---|---|---|---|---|---|---|
| `APP-UI-004` | Jahid Hasan (`jahid-agent`) | Tanjil Shaiket (`tanjil-agent`) | `ConsentFlagTest` | `OnboardingTest` | Fresh install | Reinstall clears consent (expected) |

### 17. `APP-DATA-003` — Room history (+ database owner) (Day 6–Day 7)

| Module | Owner | Reviewer | Unit Tests | Integration Tests | Manual Tests | Edge Cases |
|---|---|---|---|---|---|---|
| `APP-DATA-003` | Md. Mehedi Hasan (`mehedi-agent`) | Jahid Hasan (`jahid-agent`) | — | `HistoryDaoTest` (in-memory Room, instrumented) | Scan 3 times, restart, delete all | Storage full; 500+ scans |

### 18. `APP-FB-001` — Feedback / report wrong result (Day 6–Day 7)

| Module | Owner | Reviewer | Unit Tests | Integration Tests | Manual Tests | Edge Cases |
|---|---|---|---|---|---|---|
| `APP-FB-001` | Jahid Hasan (`jahid-agent`) | Md. Mehedi Hasan (`mehedi-agent`) | `CsvExporterTest` | `FeedbackDaoTest` (instrumented) | Give feedback on 3 scans; export | Feedback for deleted scan; non-ASCII Bangla text in CSV (UTF-8 BOM) |

### 19. `APP-ML-004` — About-this-model data + model card (Day 7)

| Module | Owner | Reviewer | Unit Tests | Integration Tests | Manual Tests | Edge Cases |
|---|---|---|---|---|---|---|
| `APP-ML-004` | Md. Masum Akondha (`masum-ml`) | Md. Mehedi Hasan (`mehedi-agent`) | `ModelReportTest` | About screen shows values | Proofread | — |

### 20. `APP-DATA-005` — About-this-model screen (Day 7)

| Module | Owner | Reviewer | Unit Tests | Integration Tests | Manual Tests | Edge Cases |
|---|---|---|---|---|---|---|
| `APP-DATA-005` | Md. Mehedi Hasan (`mehedi-agent`) | Md. Masum Akondha (`central-lead`) | `AboutModelScreenTest` | Route from Home | Proofread | — |

### 21. `APP-TEST-002` — End-to-end tests + robustness run (Day 8)

| Module | Owner | Reviewer | Unit Tests | Integration Tests | Manual Tests | Edge Cases |
|---|---|---|---|---|---|---|
| `APP-TEST-002` | Jahid Hasan (`jahid-agent`) | Tanjil Shaiket (`tanjil-agent`) | `ScanFlowE2eTest` (JVM) | `ScanFlowE2eTest` (instrumented) | Run on 2 phones | Low memory phone |

#### APP-TEST-002 end-to-end verification

- JVM flow: `.\gradlew.bat testDebugUnitTest --tests org.agroleaf.app.e2e.ScanFlowE2eTest`
- Compose/device flow (uses the bundled real model and Room history): `.\gradlew.bat connectedDebugAndroidTest "-Pandroid.testInstrumentationRunnerArguments.class=org.agroleaf.app.e2e.ScanFlowE2eTest"` (drop the `-P...` argument to run every instrumented test).
- The instrumented flow covers consent (reopened from Settings when already given), clearing history in Settings, sample selection, quality/analysis/result (any tier tag + 16123 button), report-wrong feedback, exactly one history row with the feedback shown in its detail, and clearing history again (History empty). It uses test tags only, so it runs in English or Bangla. It requires a connected Android device or emulator (API 24+) and clears the app's scan history on that device.
- Compile instrumented tests without a device using `.\gradlew.bat assembleDebugAndroidTest`.

### 22. `APP-PERF-001` — Device, memory, size, speed test (Day 8–Day 9)

| Module | Owner | Reviewer | Unit Tests | Integration Tests | Manual Tests | Edge Cases |
|---|---|---|---|---|---|---|
| `APP-PERF-001` | Md. Mehedi Hasan (`mehedi-agent`) | Md. Masum Akondha (`central-lead`) | — | Release APK run | Android Studio Profiler | Thermal throttling: repeat 3x |

### 23. `APP-A11Y-001` — Accessibility + Bangla UX pass (Day 9)

| Module | Owner | Reviewer | Unit Tests | Integration Tests | Manual Tests | Edge Cases |
|---|---|---|---|---|---|---|
| `APP-A11Y-001` | Tanjil Shaiket (`tanjil-agent`) | Md. Mehedi Hasan (`mehedi-agent`) | — | Accessibility Scanner run | TalkBack walk-through | Font scale 200% |

### 24. `APP-DOC-001` — README, CONTRIBUTING, docs (Day 9–Day 10)

| Module | Owner | Reviewer | Unit Tests | Integration Tests | Manual Tests | Edge Cases |
|---|---|---|---|---|---|---|
| `APP-DOC-001` | Jahid Hasan (`jahid-agent`) | Md. Masum Akondha (`central-lead`) | — | — | Follow `README.md` build steps on another PC | — |

### 25. `APP-REL-001` — Release build v1.0 (Day 10)

| Module | Owner | Reviewer | Unit Tests | Integration Tests | Manual Tests | Edge Cases |
|---|---|---|---|---|---|---|
| `APP-REL-001` | Md. Masum Akondha (`masum-ml`) | Jahid Hasan (`jahid-agent`) | — | Release smoke test | Full flow on 2 phones in airplane mode | Lost keystore → keep backup offline |

---

## Checkpoint Test Lists

### Day 4 — `CHECKPOINT 1` (Vertical Slice: Sample Image → Prediction on a Phone, Offline)

- **Integration owner:** Tanjil Shaiket · **Test sign-off:** Jahid Hasan · **Approver:** Md. Masum Akondha
- **Scope / dependencies:** `APP-CORE-001`, `APP-ML-001`, `APP-ML-002`, `APP-ML-003`, `APP-CAM-001` (sample-image path + Photo Picker), `APP-UI-001`, `APP-UI-003`, `APP-DATA-001`, `APP-DATA-002`

| # | Check | Verification / Command | Expected Result |
|---|---|---|---|
| CP1-1 | Full build & JVM unit tests on `develop` | `./gradlew assembleDebug testDebugUnitTest lintDebug` | All unit tests pass; CI green |
| CP1-2 | Model asset & metadata integrity | `ModelMetaTest`, `AssetIntegrityTest` | `agroleaf.onnx` is byte-identical (16,637,529 bytes); 7 classes in exact order |
| CP1-3 | Preprocessor & ORT parity | `PreprocessorParityTest`, `ModelParityInstrumentedTest`, `SampleImagesInstrumentedTest` | Tensor & output match `model_parity.json` within `atol 1e-4`; 6 samples match `samples.json` `classId` |
| CP1-4 | Tier & abstention logic | `DecideTierTest`, `AbstainTest`, `LeafColorTest`, `SoftmaxTest` | All 4 honest states (`HIGH`, `MEDIUM`, `LOW`, `NOT_RICE`) behave identically to web rules |
| CP1-5 | No-dose safety check | `NoDoseTest` | 8 cards load (`bn` + `en`); zero pesticide names or doses in cards or `strings_*.xml` |
| CP1-6 | Sample image → prediction on phone (offline) | Pick sample on device in airplane mode | Sample image flows from capture → ML → result screen without crash or network |
| CP1-7 | Loading, error & Bangla states | `AppErrorMessagesTest` + manual error checks on device | Loading/error/offline views display Bangla text and recovery action |
| CP1-8 | Manual content & audio spot-check | Read 8 disease cards on phone; verify sample/gallery routing | Cards readable on small phone; sample-to-prediction vertical slice signed off |

### Day 7 — `CHECKPOINT 2` (Full Flow End-to-End)

- **Integration owner:** Tanjil Shaiket · **Reviewer / test sign-off:** Jahid Hasan · **Approver:** Md. Masum Akondha
- **Scope / dependencies:** All `CHECKPOINT 1` modules plus `APP-CAM-002`, `APP-UI-002`, `APP-UI-004`, `APP-DATA-003`, `APP-DATA-004`, `APP-DATA-005`, `APP-DATA-006`, `APP-FB-001`, `APP-ML-004`

| # | Check | Verification / Command | Expected Result |
|---|---|---|---|
| CP2-1 | Full build, unit tests & lint on `develop` | `./gradlew assembleDebug testDebugUnitTest lintDebug` | All JVM tests and lint checks pass; CI green |
| CP2-2 | Onboarding & consent gate | `ConsentFlagTest`, `OnboardingTest`, fresh install | 3-page onboarding shown once; capture blocked until consent accepted |
| CP2-3 | Camera, gallery, EXIF & quality check | `FileValidationTest`, `ImageLoaderExifTest`, `ImageQualityTest`, 2-phone check | Camera & gallery work; EXIF orientation correct; dark/bright/blur warns without blocking |
| CP2-4 | Result screen (all 4 states) & safety actions | `ResultViewModelTest`, `CaseSummaryTest`, `ResultScreenTest`, 6-sample phone check | All 4 states reachable; no raw `%` in headline; disclaimer + `16123` dial + share summary work |
| CP2-5 | Disease card view & offline Bangla audio | `DiseaseCardViewTest`, `ClipMapperTest`, 15-clip phone check | All 8 cards render in `bn` + `en`; correct Bangla audio plays offline and stops on leave |
| CP2-6 | Local Room scan history | `HistoryDaoTest` + scan 3x / restart / delete-all on phone | History survives app restart; delete-all empties table and thumbnails; no external storage leak |
| CP2-7 | Feedback & local CSV export | `FeedbackDaoTest`, `CsvExporterTest`, 3-scan feedback check | Feedback saved locally; UTF-8 BOM CSV exports cleanly; photo share requires explicit consent tap |
| CP2-8 | About-this-model & model card metrics | `ModelReportTest`, `AboutModelScreenTest` | Every metric labelled with test set and `n` (`6-class 0.894 n=1,901`, `7-class 0.875 n=3,390`, `BD5 0.37`) |
| CP2-9 | End-to-end airplane-mode & robustness readiness | Full flow in airplane mode on phone + `APP-DATA-006` 50-photo set ready | End-to-end flow succeeds offline with zero crashes; ready for Day 8 `APP-TEST-002` robustness run |
