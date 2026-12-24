# Release history

Historical build plans and technical specs were retired; they described the tree at the time they were written, not current behavior. For the app as it is today, read [`docs/FEATURES.md`](../FEATURES.md), [`docs/maps-architecture.md`](../maps-architecture.md), [`GLOSSARY.md`](../../GLOSSARY.md), and [`docs/adr/`](../adr/).

- **v1.1 "Ready Kit"** — first-run onboarding, household-driven kit calculator, manual evacuation-zone verification, opt-in local reminders, and versioned on-device storage with migrations.
- **v1.2 "Resilience"** — inventory and expiry tracking, go-bags, medical and communication plans, QR/file plan transfer, scenario drills, readiness score, zone provider registry, privacy/wipe/PIN lock, Spanish localization, and the offline Power planner. Multi-household profiles, travel mode, and a home-screen widget were deferred.
- **v1.3 "Native Android"** — native Kotlin/Jetpack Compose app becomes the default project; five-step onboarding and shared home location; Settings moved to Home; new adaptive app icon; ABI-split APKs for ARM64, ARM32, x86_64, and universal devices.

Release highlights and limitations are in [`RELEASE_NOTES.md`](../../RELEASE_NOTES.md). Earlier release history is kept in [`docs/release-notes-native-android-alpha.md`](../release-notes-native-android-alpha.md).
