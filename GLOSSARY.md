# StormReady Glossary

Domain terms for issues, ADRs, code comments, and UI copy. Use these consistently.

## Core

- **StormReady** — a local, on-device disaster preparedness planner; explicitly *not* an alert system, clinical tool, or weather service. Personal plan data is never uploaded; public read-only lookups (official alerts, shelters, map data, Florida zones) require a connection.
- **Profile** — one household's complete plan. One profile per plan; the schema supports more, but no switching UI has shipped.
- **Zone** — the household's evacuation zone assigned by the local authority. Automated lookup is Florida-only; the model is state-agnostic.
- **State** — the household's US or Mexican state, used for the season model, not evacuation zones.
- **Source authority** — the emergency management body or guide cited by a planning item (e.g., Ready.gov, Protección Civil, National Hurricane Center). A citation, not a data upload.

## Planning

- **Task** — a checklist planning action (e.g., "Set aside drinking water"). Tasks are the plan, not drills.
- **Drill** — a scenario-based exercise that tests the plan (e.g., "Power outage"). A drill can suggest tasks; tasks are never drills.
- **Kit** — the calculated list of supplies for the household (people, infants, days, pets, medical needs). Computed, not stored.
- **Go-bag** — a pre-packed subset of the kit by person or location; stores kit line IDs only, with quantities from `calculateKit`.
- **Readiness score** — a derived 0–100 measure of *plan data* completeness; a planning aid, not a judgment, with no points, levels, or streaks.
- **Season** — a recurring regional risk period (hurricane, wildfire, winter storm) driving the seasonal kit review prompt, not the kit calculation.

## Data

- **Plan file** — a self-contained `.stormready-plan` export of a profile's data. Never uploads; medical and inventory data are excluded by default; zones are never overwritten on import.
- **Kit inventory** — the user's own record of what they own (water and food), with quantities, purchase dates, and expiry dates.
- **Coverage** — the derived ratio of owned to required water (gallons) and food (person-days); never stored.
- **Rotation** — stamping `purchasedAt` to today for undated inventory items, driven by the seasonal check.
- **Seasonal check** — the prompt to review and rotate the kit when a season starts and the kit has not been reviewed since.
- **Evacuation zone** — the household's zone (e.g., "Zone C") from authority polygon data; Florida-only for automated lookup.
- **Shelter** — a designated place for displaced residents, stored offline for display and routing.
- **Drill result** — a local record of a completed drill: answers, duration, and suggested tasks; never shared.
