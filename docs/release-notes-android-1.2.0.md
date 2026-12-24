# StormReady 1.2.0 — Android build notes

**Build:** version `1.2.0` · versionCode `2` · package `org.stormready.app` · runtimeVersion `1.2.0`. Profiles live in `eas.json`: `production` builds an AAB with auto-incrementing versionCode; `preview` builds an internal-distribution APK. Feature list and product limits are in [`RELEASE_NOTES.md`](../RELEASE_NOTES.md).

## Google Play — "What's new"

```text
StormReady 1.2.0 — first public release.

Plan for emergencies without an account:
• Household plan, emergency kit, go-bags, medical and communication plans, drills
• Readiness summary showing what is still missing
• Download a map area and route offline; nearby shelters; Florida evacuation zones
• Transfer a plan to another phone by QR code
• English and Spanish; light and dark themes

Everything stays on your device.
```

## Android-specific notes

- **Map sheet scrolls:** the sheet's `ScrollView` is bounded directly instead of relying on a `maxHeight` clamp Android did not honour.
- **Power tab:** backup-power planner ships as an embedded offline single-file HTML WebView; works in airplane mode.
- **Notification channels:** reminder and refill channels use `LOW` importance with no sound, vibration, or badge; the `alerts` channel is reserved and unused. Channels are created before the permission prompt.
- **Icon and accessibility:** adaptive icon with a monochrome layer for Android 13+ themed icons; the progress bar is an accessible `progressbar`; `__tests__/accessibility-roles.test.ts` rejects roles that crash Android at runtime.
- **Permissions:** fine and coarse location only; camera QR scanning requests no microphone (`recordAudioAndroid: false`).

## Verification

TypeScript typecheck and Expo lint clean; Jest suites cover the app logic. Device checks remain manual: airplane-mode routing, notification delivery, two-device QR round trip, app lock, wipe, and TalkBack walkthrough at 130% font scale in both languages.
