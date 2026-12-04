# Unlimited energy

- **Patch name:** `Unlimited energy`
- **Default:** `true` (enabled)
- **Dependency:** `pairipLicenseBypassPatch`
- **Source:** [`UnlimitedEnergyPatch.kt`](../patches/src/main/kotlin/app/w3s/patches/w3schools/energy/UnlimitedEnergyPatch.kt)

## What It Does

Bypasses client-side energy consumption in the bundled Next.js frontend, always reports a full `3/3` energy snapshot, and updates energy UI surfaces to display the unlimited infinity state without mutating global `isFreeUser`.

## How It Works

### 1. API Module Stubs (`/competency-api/user-energy`)

1. Enumerates `.js` files under `assets/public/_next/static/chunks/` via `listApkEntries`.
2. Selects the chunk containing `/competency-api/user-energy` and independently matches `GET_ENERGY_REGEX` and `CONSUME_ENERGY_REGEX`.
3. Prepends `if(__w3sAkira("unlimitedEnergy",!0))return ...;` before each original body so when enabled neither calls `/competency-api/user-energy` or `POST .../decrement` (returning a full `3/3` snapshot via `toSnapshotFn`), while toggling off in **Settings → Akira patches** restores live stock energy behavior.

### 2. Unlimited Energy UI Surfaces

Without changing global `isFreeUser` (which would cause unrelated server-gated UI like Code Duel or League boosts to misreport free accounts as paid), the patch wraps each energy UI widget with `__w3sAkira("unlimitedEnergy",!0)` (falling back to stock UI when toggled off):

- **`/energy` page (`ENERGY_PAGE_REGEX`):** Forces the `/energy` route component (`Get unlimited energy!` chunk) to take the unlimited infinity view (`You have unlimited energy`) with polling disabled.
- **`AppTopBar` (`TOPBAR_ENERGY_REGEX`):** Replaces numeric `currentEnergy` / loading skeleton with `BatteryIcon` + `InfinityIcon`.
- **Curriculum player header (`CURRICULUM_HEADER_ENERGY_REGEX`):** Switches the lesson header energy badge to `BatteryIcon` + `InfinityIcon`.
- **Profile stats tile (`PROFILE_ENERGY_REGEX`):** Displays `InfinityIcon` in the `"Energy charges"` card once loaded.

## Error Handling & Version Resilience

- All regexes capture minified identifiers dynamically (`[A-Za-z_$][\w$]*`).
- Throws `PatchException` if `/competency-api/user-energy` is missing or fails to match `ENERGY_FUNCTIONS_REGEX`. UI-polish regexes degrade cleanly if a UI chunk layout changes.

## Scope & Limitations

- Only client-side lesson energy checks, decrements, and energy UI views are patched.
- Separate server-enforced rate limits (such as **Code Duel** daily quota or paid **Full Access** / **Hero** membership endpoints) are unaffected.
