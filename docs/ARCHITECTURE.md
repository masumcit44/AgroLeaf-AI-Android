# Architecture (summary)

Single-activity Compose app, MVVM with StateFlow, and manual dependency injection (`AppContainer`).

```
Capture (CameraX / Photo Picker / samples) -> ImageQuality (warning only) -> Preprocessor (Pillow-compatible resize 256,
crop 224, ImageNet normalisation) -> ONNX Runtime session (agroleaf.onnx) -> softmax -> DecideTier + Abstain
-> Result screen (4 states) + Bangla disease card + audio + 16123 -> Room history / feedback (on device only)
```

Shared contracts live in `org.agroleaf.app.core.contracts` (`Classifier`, `Prediction`, `ImageSource`, `ContentRepository`, `HistoryRepository`). Modules depend only on these interfaces.

The app has **no INTERNET permission**: all inference and content work offline from install.
