This is a native Android app written in Kotlin and Jetpack Compose. The Gradle project is in the repository root.

## Commands

```bash
./gradlew :app:testDebugUnitTest   # unit tests (JVM)
./gradlew :app:assembleDebug       # debug APK
./gradlew :app:installDebug        # install on connected device or emulator
```

Run the unit tests and debug build before declaring any task done.

## Code layout

- `app/src/main/java/com/stormready/android/data/` — plan models, pure logic, repositories, and offline map helpers.
- `app/src/main/java/com/stormready/android/ui/` — Compose screens, navigation, and view model.
- `app/src/main/java/com/stormready/android/reminders/` — notification scheduling.
- `app/src/main/res/` — icons, launcher mipmaps, and theme resources.
- `app/src/test/` — JVM unit tests for pure Kotlin logic.

## Rules

- Prefer Compose Material3 components and the existing helpers in `ui/`.
- Keep pure logic in `data/` so it can be tested on the JVM without Android.
- User-facing copy is bilingual: use `Strings.t(en, es)` in Compose or `LocalStrings.current` in UI code.
- Add new `Plan` fields with defaults so existing stored plans still deserialize.
- Never edit generated `build/` folders or commit APKs.
- Keep `docs/FEATURES.md` and `docs/maps-architecture.md` current when behavior changes.

## Repo docs

Issues use GitHub via `gh` ([`docs/agents/issue-tracker.md`](docs/agents/issue-tracker.md)); canonical labels are in [`docs/agents/triage-labels.md`](docs/agents/triage-labels.md). Domain terms live in [`GLOSSARY.md`](GLOSSARY.md) and decisions in [`docs/adr/`](docs/adr/); see [`docs/agents/domain.md`](docs/agents/domain.md).
