# AgroLeaf AI (Android)

Offline Bangla rice-leaf disease screening for Bangladeshi farmers. Team **EU_SHADOW**, AI Battle 2026 Build Phase.

The farmer takes or picks a photo of a rice leaf. A deep-learning model trained from scratch runs **on the phone** with ONNX Runtime, so no internet is needed. The app gives one of four honest answers: a likely disease, two possible diseases, "not sure", or "not a rice leaf". Every answer comes with Bangla guidance, Bangla audio and a one-tap call to the 16123 Krishi Call Centre. The app never gives pesticide doses.

## Stack

- Kotlin, Jetpack Compose (Material 3), Navigation Compose
- CameraX + Android Photo Picker
- Room, DataStore
- ONNX Runtime Android, running the existing model `agroleaf.onnx` (opset 17, 224×224 input, 7 outputs, plus a CAM output)
- JUnit, Compose UI tests, instrumented parity tests against Python-generated fixtures

## Repository layout

| Path | Contents |
|---|---|
| `app/` | Android app (created by APP-CORE-001) |
| `docs/` | Architecture, model card, testing documents |
| `agent-coordination/` | AgentBus CLI and MCP server used by the team's AI agents (no secrets) |

## Build

1. Install Android Studio (JDK bundled) and the Android SDK (platform 35).
2. Clone the repo, open the root folder in Android Studio, and let Gradle sync.
3. Run `./gradlew assembleDebug testDebugUnitTest`.

## Contributing

See [CONTRIBUTING.md](CONTRIBUTING.md). `main` is for releases only. All work goes through task branches → pull request → `develop`.

## Source of reused assets

The model, model metadata, disease cards and Bangla audio are reused from the team's own earlier web project (`masumcit44/AgroLeaf_AI-`). Dataset credits are listed in `docs/`.
