# StormReady — Features

StormReady is a local-first emergency preparedness app for households in the United States and Mexico. Personal plan data stays on the device; no account is required. This document summarizes each feature; internal offline mapping and routing live in [`maps-architecture.md`](./maps-architecture.md).

- **Household planning:** people, infants, preparedness days, pets, vehicle, medical and accessibility needs, country/state, and county. Household details drive kit quantities, checklist steps, and drills.
- **Home location:** shared address and coordinates saved during onboarding or from Home. Alerts, zone lookup, shelters, and maps use it; Home prompts when it is missing.
- **Emergency kit & personalization:** calculated supply list derived from household composition and verified zone, with quantities, units, and official source citations.
- **Inventory & supply tracking:** ownership, quantities, purchase and expiration dates, notes, shelf-life rotations, coverage against the kit, and replace-now expiry alerts.
- **Preparedness checklist:** categorized tasks with automatic on-device progress; Home shows overall completion and the next incomplete step.
- **Go-bags:** personal, vehicle, work, kids, home, and custom bag templates with per-member packing state and readiness.
- **Medical planning:** medications (dose, schedule, days, refrigeration, refill dates, pharmacy), medical devices and backup power hours, contacts, and allergies.
- **Communication planning:** emergency contacts, meeting points, check-in cadence and fallback, and backup contacts.
- **Scenario drills:** offline exercises (power outage, shelter in place, evacuation walk, home medical hour, phones down) with suggested follow-up tasks.
- **Readiness summary:** derived 0–100 score from weighted factors, with top gaps and seasonal checks.
- **Backup power (Power tab):** embedded, self-contained offline WebView planner for device backup hours, longer-outage call lists, and next steps.
- **Alerts and updates:** official alert checks by saved home location or entered address, with severity, instructions, and offline snapshots. StormReady is a planning aid, not an alert authority.
- **Onboarding:** five steps — language, household, home location, evacuation zone, and ready summary. Manual or Florida automated zone verification with staleness handling and source provenance; country-aware US/Mexico guidance.
- **Settings:** opened from the top right of Home. Light/dark theme, language, opt-in local reminders, saved-plan export/import and QR transfer, trusted sources, and about.
- **Privacy & internationalization:** plan data stays on-device; English and Spanish with locale-aware dates and country-specific guidance.

## Screens

- **Home:** preparedness progress, next steps, alert guidance, home location card, and Settings button.
- **Prepare:** household details, kit, checklist, zone/destination planning.
- **Map:** shelters, evacuation zone, offline map areas, on-device route guidance.
- **Updates:** alerts and local guidance.
- **Power:** backup power planner.
- **Settings:** appearance, language, reminders, saved plan, trusted guidance, about.

Automated evacuation-zone lookup is Florida-only; elsewhere use the zone published by the local emergency authority.
