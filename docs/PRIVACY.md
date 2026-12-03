# Privacy

AgroLeaf AI is designed to work offline. The app manifest explicitly removes the `INTERNET` and `ACCESS_NETWORK_STATE` permissions contributed by dependencies and removes the ONNX Runtime telemetry initializer. The app has no account, no server, and no analytics or telemetry SDK, and it makes no network requests.

## Images

- Camera capture uses the optional `CAMERA` permission and writes the captured image to the app's cache.
- A selected image is provided through Android's Photo Picker; the app reads it locally through the picker URI. The original photo stays managed by the picker/provider outside the app.
- Bundled sample images are read from app assets.
- Decoding, the photo-quality check, and classification all run on-device. The app contains no image-upload path.
- For each saved scan, the app stores a downscaled JPEG thumbnail (longest side at most 256 px) in app-private files (`filesDir/history_thumbs`). Full photos are not stored in history.

## Local preferences, history, and feedback

- The selected Bangla/English language and the onboarding consent flag are stored locally with DataStore.
- Each finished result is saved to a local Room database: predicted class, confidence, tier, and related model output, time, and the thumbnail path. Only the newest 200 scans are kept; older ones and their thumbnails are deleted automatically.
- "Report wrong result" stores the user's chosen label and optional free-text note with that scan, locally only.
- A single scan can be deleted from its history detail screen. Settings has a clear-all action that deletes every record and its thumbnails.
- `android:allowBackup="false"` is set on the application, so app data is not included in Android backups. Android removes app-private data when the app is uninstalled.

## CSV export (user-initiated)

Nothing leaves the app unless the user chooses to share it. When the user taps **Export CSV** on the History screen, the app writes the scan history and feedback (scan id, time, predicted class and score, tier, feedback label, note, and feedback time; no photos or thumbnails) to `cacheDir/exports/`, replacing any earlier export. It then opens the Android share sheet with a `FileProvider` URI; only that folder is exposed, and the app the user picks receives a one-time read grant. What that receiving app does with the file (for example sending it by email or uploading it) is outside AgroLeaf AI's control.

## Helpline

The 16123 (Krishi Call Centre) button uses `ACTION_DIAL`, which only opens the phone dialer with the number filled in; the user decides whether to place the call. No call permission is requested.

## Permissions

The app's own manifest declares only `CAMERA`, for optional camera capture. (The merged manifest also contains AndroidX's app-internal `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`, which protects the app's own broadcast receivers and grants no data access.) Android's Photo Picker is used for gallery selection instead of broad media/storage permissions, and CSV sharing uses a FileProvider instead of storage permissions. No Internet permission is present in the merged app manifest because of the explicit manifest-removal rules.
