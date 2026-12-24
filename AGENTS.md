This is an Expo/React Native app. Prioritize mobile-first patterns, performance, and cross-platform compatibility.

## Commands

Use `bunx` instead of `npx` if `bun.lock` is present. Always use `npx expo install <package>` to add SDK-compatible dependencies.

```bash
npx expo start              # dev server
npx expo lint               # lint
npx tsc --noEmit            # typecheck
npx expo-doctor             # diagnose dependency/config issues
npx expo install --fix      # fix incompatible package versions
```

For the native Android app in `native-android/`:

```bash
cd native-android
./gradlew :app:testDebugUnitTest   # unit tests (JVM)
./gradlew :app:assembleDebug       # debug APK
```

Run lint and typecheck before declaring any task done.

## Expo APIs

Check the `expo` major version in `package.json` before touching Expo or React Native APIs. Fetch matching versioned docs at `https://docs.expo.dev/versions/v<major>.0.0/` and `https://docs.expo.dev/llms.txt`; do not answer from memory.

## Navigation & routing

Use **Expo Router**. Routes live in `src/app/`; `_layout.tsx` files define navigators. Keep components, hooks, and utils outside `src/app/`. Import `Link`, `router`, and `useLocalSearchParams` from `expo-router`. Docs: https://docs.expo.dev/router/introduction.md

## Building the native Android app

The native Android app is a Kotlin/Gradle project in `native-android/`. Build it with `./gradlew` from that directory (or `npx gradle` from the repo root). GitHub Actions run the unit tests and debug build on pushes and pull requests (`.github/workflows/android-ci.yml`), and build a release APK on `v*` tags (`.github/workflows/android-release.yml`).

## Rules

- `ios/` and `android/` are generated (Continuous Native Generation). Configure native behavior in `app.json` and config plugins; never edit them by hand.
- Expo Go only bundles its own native modules. Libraries with native code need a development build: `npx expo run:ios|android` or `eas build --profile development`.
- Prefer recommended Expo modules and check available skills before adding dependencies: https://docs.expo.dev/versions/latest/index.md

## Repo docs

Issues use GitHub via `gh` ([`docs/agents/issue-tracker.md`](docs/agents/issue-tracker.md)); canonical labels are in [`docs/agents/triage-labels.md`](docs/agents/triage-labels.md). Domain terms live in [`GLOSSARY.md`](GLOSSARY.md) and decisions in [`docs/adr/`](docs/adr/); see [`docs/agents/domain.md`](docs/agents/domain.md).
