# Contributing

## Branches and changes

- Base task branches on `develop`, the integration branch. `main` is reserved for releases.
- Use `agent/<agent-id>/<TASK-ID>-slug`, for example `agent/<agent-id>/APP-123-add-settings`.
- Keep changes focused and commits small. Do not include generated local configuration or unrelated files.
- Never commit secrets, tokens, `.env` files, `agent.env`, `local.properties`, keystores, signing properties, or personal data.

## Tests and review

Before requesting review, run the project checks from the repository root in PowerShell:

```powershell
.\gradlew.bat testDebugUnitTest assembleDebug lintDebug
```

CI (`.github/workflows/android.yml`) runs the same three tasks on pull requests to `develop` and `main` and on pushes to `develop`. Compose UI and instrumented tests live in `app/src/androidTest`; run them with `.\gradlew.bat connectedDebugAndroidTest` on a device or emulator when you change a screen, Room schema, or on-device inference.

Include the commands run and their result in the pull request. Tests are required; add or update focused tests for behavior changes. A reviewer who did not implement the change must independently test the relevant behavior and report the result. UI changes should include screenshots.

Room schema changes must bump the database version and commit the exported schema under `app/schemas/`.

Put user-facing Bangla strings in `app/src/main/res/values-bn/strings.xml` and English strings in `app/src/main/res/values/strings.xml`; avoid hard-coded user-facing text in Kotlin.

## Pull requests

Open pull requests against `develop`. Use `[TASK-ID] Short description` as the title. Complete this template in the pull request description:

```markdown
## Summary
<!-- What changed and why? -->

## Acceptance criteria
- [ ] ...

## Tests
- [ ] `.\gradlew.bat testDebugUnitTest assembleDebug lintDebug`
- Result:
- Independent tester and result:

## Screenshots (for UI changes)
<!-- Add before/after screenshots, or explain why not applicable. -->

## Checklist
- [ ] No secrets, local.properties, keystores, or personal data included
- [ ] Bangla strings are in values-bn when applicable
- [ ] Docs are updated when behavior or setup changes
```
