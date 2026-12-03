# AgroLeaf AI for Android: v1.0.0 (draft)

versionName 1.0.0, versionCode 1.

## What the app does

> **Status of this draft:** the on-device model, quality check, decision logic and heat-map data are built and tested. The result screen, tier UI and helpline button are still in progress (APP-UI-001/002); items below marked *(planned)* are not in this build yet.

AgroLeaf AI checks a photo of a rice leaf for disease. It runs fully offline on the phone, and photos never leave the device.

- **6 rice classes:** healthy, blast, brown spot, leaf smut, tungro and sheath blight.
- **Not-rice gate:** photos that are not rice leaves are rejected instead of being given a disease name. A colour check in the app is a second line of defence.
- **Quality check:** blurry, too dark or too bright photos are flagged before the model runs, so the user can retake them.
- **Confidence tiers** *(logic done, screen planned)*: a High result shows one answer. A Medium result shows the top two and asks for a retake. A Low result abstains ("আমি নিশ্চিত নই", "I am not sure") instead of guessing.
- It is a screening aid, not a diagnosis. The app never names pesticides or doses, and every result will show the 16123 helpline *(planned)*.

## Model

- **Version:** `v2-blend-p2-p3-scratch-gate` (from `app/src/main/assets/model/model_meta.json`).
- **Model:** a blend of MobileNetV3-Large and RegNetY-400MF with a rice/not-rice gate, trained from scratch. The ONNX file is 16.6 MB and runs on ONNX Runtime.
- **Internal test (1,901 rice photos):** macro-F1 0.893 over the 6 rice classes. Full numbers, with their test sets, are in `docs/MODEL_CARD.md`.

## Known limits

- Photos unlike field photos are unreliable. Leaves on white paper score macro-F1 0.37 (BD5 external set, 4 classes only), and photos of a screen score about 0.65.
- **New districts are unreliable:** on Sirajganj + Pabna field photos (external, 1,000 in-scope) accuracy is 28.7%, many photos are wrongly called tungro with high confidence, and diseases the model does not know (e.g. bacterial leaf blight) are usually given a confident wrong name. See `docs/MODEL_CARD.md`.
- Leaf smut comes from a single data source and is most often confused with brown spot.
- About 1 in 4 leaves from other crops pass the not-rice gate.
- The app does not replace an agriculture officer.

## Install: which APK?

The release build makes three APKs:

| APK | For | Size (approx.) |
|---|---|---|
| `app-arm64-v8a-release.apk` | Most phones from about 2017 onward (64-bit) | 53 MB |
| `app-armeabi-v7a-release.apk` | Older or low-end 32-bit phones | 42 MB |
| `app-universal-release.apk` | Any device, including x86_64 emulators. Use it if unsure. | 168 MB |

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
