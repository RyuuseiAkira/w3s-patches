# Unlock Lynx Advent calendar

- **Patch name:** `Unlock Lynx Advent calendar`
- **Category:** `Interface`
- **Default:** `false` (off by default)
- **Runtime toggle:** Settings → Akira patches (`unlockAdventCalendar`, reload required)
- **Dependencies:** `pairipLicenseBypassPatch`, `jsChunkWorkspacePatch`
- **Target version:** W3Schools `1.0.11+` *(Advent was introduced in `1.0.11`)*
- **Source:** [`UnlockAdventCalendarPatch.kt`](../patches/src/main/kotlin/app/w3s/patches/w3schools/misc/seasonal/UnlockAdventCalendarPatch.kt)

## What It Does

- Unlocks the 24-door **Lynx Advent Calendar** (`/advent` tab in bottom/side navigation) outside December 2026 by returning `Math.min(24, date.getDate())` instead of `null` in `getAdventDecemberDay`.
- Enables W3Schools' built-in `localStorage["w3s-advent-dev-date"]` (`YYYY-MM-DD`, e.g. `"2026-12-24"`) date preview override on production builds (normally restricted to `"dev" === getEnv()`).

> [!NOTE]
> Unlocks client-side calendar browsing, doors, hints, and UI animations year-round; server-side cosmetic reward claims still depend on W3Schools' backend date validation.
