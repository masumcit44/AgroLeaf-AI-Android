# AgroLeaf AI for Android: v1.0.0 (release candidate)

versionName 1.0.0, versionCode 1.

## What the app does

> **Status:** release candidate. All screens below are in this build and covered by JVM and instrumented (emulator) tests. **Not yet verified on a real phone (device tests pending).**

AgroLeaf AI checks a photo of a rice leaf for disease. It runs fully offline on the phone, and photos never leave the device.

- **6 rice classes:** healthy, blast, brown spot, leaf smut, tungro and sheath blight.
- **Not-rice gate:** photos that are not rice leaves are rejected instead of being given a disease name. A colour check in the app is a second line of defence (dead leaf / other crop).
- **Bangla and English:** the whole app is in Bangla (default) or English; switch any time in Settings.

### Screens and features in this build

- **Onboarding + consent:** welcome pages on first start; the camera cannot be reached until the user accepts. The choice is stored on the phone only (DataStore) and the welcome pages can be shown again from Settings.
- **Home:** take a photo, pick from the gallery, history, about, settings, a bn/en switch and a direct 16123 call button.
- **Photo input:** CameraX camera, the system photo picker (no storage permission), and 6 bundled sample photos to try the app without a field.
- **Quality check:** blurry, too dark or too bright photos are flagged before the model runs so the user can retake. Warnings never block: the user may continue.
- **Analysing screen** while the on-device model runs.
- **Result by confidence tier:**
  - *High:* one answer with confidence, the disease card and Bangla audio. A healthy leaf gets its own reassuring message.
  - *Medium:* the top one or two possibilities and a request for a clearer photo.
  - *Low:* abstains ("আমি নিশ্চিত নই", "I am not sure") with the reason, and points to an agriculture officer / 16123.
  - *Not rice:* "not a rice leaf" (or dead leaf / other crop) with a retake button.
- **Disease card:** what it is, signs, what to do (no pesticide names or doses, ever) and when to call an expert.
- **Bangla audio:** a spoken summary of the result (play / stop).
- **Heat-map toggle:** shows which part of the photo the model looked at (an explanation aid, not a lesion map).
- **16123 helpline:** every result tier has a "Call 16123" button. It opens the dialer only (no call permission).
- **History:** saved on the phone (Room database), newest 200 scans kept, each with a small thumbnail; tap for details.
- **Feedback + CSV export:** "report wrong result" on a saved scan: pick what it really was (6 rice classes, not rice, or "I don't know") with an optional note; it stays on the phone. Export history and feedback as a CSV file through the Android share sheet.
- **About, About this model, Privacy, Settings:** app and team info, the model's measured results by place and its known limits, the privacy statement, language choice, clear history (with confirmation) and show the welcome pages again.
- It is a screening aid, not a diagnosis. The app never names pesticides or doses.

## Model

- **Version:** `v2-blend-p2-p3-scratch-gate` (from `app/src/main/assets/model/model_meta.json`).
- **Model:** a blend of MobileNetV3-Large and RegNetY-400MF with a rice/not-rice gate, trained from scratch. The ONNX file is 16.6 MB and runs on ONNX Runtime.
- **Internal test (1,901 rice photos):** macro-F1 0.893 over the 6 rice classes. Full numbers, with their test sets, are in `docs/MODEL_CARD.md`.

## Known limits

- Photos unlike field photos are unreliable. Leaves on white paper score macro-F1 0.37 (BD5 external set, 4 classes only), and photos of a screen score about 0.65.
- **New districts are unreliable (Sirajganj + Pabna, external field set, measured 2 Dec 2026):** on 1,000 in-scope photos accuracy is 0.287 and macro-F1 0.397 (F1: healthy 0.869, blast 0.158, brown_spot 0.160, sheath_blight 0.401); 482 of 1,000 are predicted **tungro**. The confidence tiers do not protect users here: 66.7% of photos reach "High" with 28.2% accuracy. On 701 photos of 4 diseases the model does not know (bacterial leaf blight, leaf scald, narrow brown leaf spot, rice hispa) only 25.1% get a safe answer and 67.3% get a confident wrong disease, mostly tungro (456 of 701). See `docs/MODEL_CARD.md`.
- Leaf smut comes from a single data source and is most often confused with brown spot.
- About 1 in 4 leaves from other crops pass the not-rice gate.
- **Quality check gap (robustness set):** five of the six x2.5 over-brightened sample photos are **not** flagged as too bright (mean luma 182.1 to 217.7, threshold 220); only blast (221.0) is caught. See `docs/testing/ROBUSTNESS_SET.md`.
- **Not yet verified on a real phone (device tests pending).** All tests so far ran on the JVM and on an emulator; speed, camera behaviour and audio on low-end phones are unmeasured.
- The app does not replace an agriculture officer.

## Install: which APK?

The release build makes three APKs:

| APK | For | Size (measured 3 Dec 2026, R8 release build) |
|---|---|---|
| `app-arm64-v8a-release.apk` | Most phones from about 2017 onward (64-bit). Recommended. | 55.7 MB |
| `app-armeabi-v7a-release.apk` | Older or low-end 32-bit phones | 45.2 MB |
| `app-universal-release.apk` | Any device, including x86_64 emulators. Use it if unsure. | 170.5 MB |

Without `keystore.properties` the files are named `app-<abi>-release-unsigned.apk` and must be signed before install.

To check a phone, run `adb shell getprop ro.product.cpu.abi`, or use a CPU-info app. Android 7.0 (API 24) or newer is required.

## How to sign

Release APKs are unsigned unless a signing file is present. To sign them:

1. Create `keystore.properties` at the repo root. Keep it **local only and never commit it** (it is already in `.gitignore`):

   ```properties
   storeFile=/absolute/path/to/your-release.jks
   storePassword=...
   keyAlias=...
   keyPassword=...
   ```

2. Run `./gradlew assembleRelease`. The APKs in `app/build/outputs/apk/release/` are then signed.

Keep the keystore file outside the repo and back it up. Updates must be signed with the same key.
