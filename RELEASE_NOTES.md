# StormReady 1.2.0 — First public release

StormReady 1.2.0 is a local-first emergency preparedness app for households in the United States and Mexico. It helps a household make a plan, keep supplies current, coordinate with one another, and review official guidance without requiring an account.

## Highlights

- **Household planning:** household details, preparedness days, pets, medical and accessibility needs, and an evacuation zone set during onboarding.
- **Supply tracking:** quantities, purchase and expiration dates, notes, and seasonal rotations for core supplies.
- **Go-bags:** organize grab-and-go items by household member and see what is still missing.
- **Medical planning:** medications, refill dates, refrigerated items, device backup power needs, and medical contacts, with optional local refill reminders.
- **Communication plans:** contacts, meeting places, and check-in instructions that can be shared without an account.
- **Preparedness drills:** offline scenarios that turn answers into practical next steps.
- **Readiness summary:** weighted preparedness score, top gaps, and seasonal priorities.
- **Map and local guidance:** nearby shelters, evacuation zones, offline map areas, and offline route guidance within saved road coverage.
- **Backup power:** embedded offline power planner under the Power tab.
- **Plan transfer:** export a plan file or transfer to another device by QR code, device to device.
- **English and Spanish:** switch languages from Settings; dates follow the selected language.
- **Light and dark mode**, plus optional device-local PIN lock and privacy controls.

## Limitations

- StormReady is a planning aid, not an emergency alert authority; official local guidance is final, and shelter availability should be confirmed with local authorities.
- Automated evacuation-zone lookup is available for Florida only.
- Offline routes work only inside saved road coverage and exclude live traffic, closures, and turn restrictions.
- New map downloads, address search, shelter refreshes, and some official lookups require an internet connection. Location is requested only after a location-based action.

## Validation

TypeScript typecheck, Expo lint, and the Jest test suite pass. Device-only flows (airplane-mode routing, notifications, QR transfer, app lock, accessibility) are checked manually.
