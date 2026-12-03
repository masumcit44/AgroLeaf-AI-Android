# Privacy

AgroLeaf AI is designed to work offline. The app manifest explicitly removes `INTERNET` and `ACCESS_NETWORK_STATE` permissions contributed by dependencies and removes the ONNX Runtime telemetry initializer. The app does not include an analytics SDK or an app-side analytics/telemetry feature. Its current app flow makes no network requests.

## Images

- Camera capture uses the optional `CAMERA` permission and writes the captured image to the app's cache.
- A selected image is provided through Android's Photo Picker; the app reads it locally through the picker URI. The photo may be managed by the picker/provider outside the app.
- Bundled sample images are read from app assets.
- Image decode and the model implementation run on-device. The app contains no image-upload path. The current navigation stops at a photo-quality screen and does not yet invoke the classifier.
- The history thumbnail component stores downscaled thumbnails in app-private files and does not store full photos. Camera cache files and app-private files are not shared by the app with a server.

## Local preferences and history

The selected Bangla/English language is stored locally with DataStore. A Room database and repository implementation support local scan records, retain at most the newest 200 records, and provide a clear-all operation that also deletes stored thumbnails. These are storage components, not a finished user-facing feature: the current history screen is a placeholder, and the scan flow does not currently save a result or expose a clear-all control.

No account or analytics service is configured in the app. `android:allowBackup="false"` is set on the application. Android removes app-private data when the app is uninstalled.

## Permissions

The manifest declares `CAMERA` for optional camera capture. Android's Photo Picker is used for gallery selection instead of broad media/storage permissions. No Internet permission is granted in the merged app manifest by the explicit manifest-removal rules.
