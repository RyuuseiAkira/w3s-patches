# Akira patches menu

- **Patch name:** `Akira patches menu`
- **Default:** `true` (enabled)
- **Dependency:** `pairipLicenseBypassPatch`
- **Sources:**
  - [`AkiraPatchesSettingsPatch.kt`](../patches/src/main/kotlin/app/w3s/patches/w3schools/misc/settings/AkiraPatchesSettingsPatch.kt)
  - [`AkiraRuntime.kt`](../patches/src/main/kotlin/app/w3s/patches/w3schools/shared/AkiraRuntime.kt)

## What It Does

Adds an **"Akira patches"** settings option card inside **Profile → Settings** (right below **Billing**), opening W3Schools' native `FullPageModal` with matching pixel-art toggle switches (`--toggle-track-*`, `--toggle-thumb-*`, `--profile-settings-option-border`), light/dark theme variables, and haptic tap feedback.

Inside **Akira patches**, users can:

- Toggle a **Master switch (`Enable Akira patches`)** to temporarily disable/re-enable all runtime JS patches at once (dimming individual rows when off).
- Toggle each installed JS patch individually without rebuilding or reinstalling the APK:
  - **Unlimited energy** (`unlimitedEnergy`)
  - **Unlock curriculum map** (`unlockCurriculum`)
  - **Bypass forced updates** (`bypassForcedUpdates`)
  - **Hide upgrade prompts** (`hideUpgradePrompts`)
  - **Developer tools** (`enableDevTools` — toggles `/billing-debug` and `/devconsole` in Settings; WebView `chrome://inspect` remains enabled at the APK level)
  - **Fast startup** (`fastStartup`)
  - **Disable push prompts** (`disablePushPrompts`)
- Tap **Reset defaults** to clear custom overrides back to patch defaults, or **Apply & reload** (`window.location.reload()`) so cached screens and React state immediately reflect toggled settings.

## Runtime Storage Schema & Logout Persistence

All runtime toggle flags are stored in `window.localStorage["w3s-akira-patches"]` as JSON, e.g.:

```json
{
  "__enabled": true,
  "unlimitedEnergy": true,
  "unlockCurriculum": true
}
```

Every runtime-toggleable JS patch reads its flag through `globalThis.__w3sAkira(key, true)`. Missing keys default to enabled (`true`) so stock behavior after patching is unchanged until toggled off.

`AkiraPatchesSettingsPatch` also appends `"w3s-akira-patches"` to both `performLogout` (`LOGOUT_PRESERVE_ARRAY_REGEX`) and sign-in logout cleanup (`SIGNIN_LOGOUT_FILTER_REGEX`) so settings persist across sign-out and account switching.

## How It Works

1. Each JS patch wraps its modification in `AkiraRuntime.enabledExpr(key)`, keeping the original W3Schools logic intact when toggled off.
2. In `finalize {}` (after all selected patches finish `execute {}`), `AkiraPatchesSettingsPatch` scans `assets/public/_next/static/chunks/*.js` statelessly for `__w3sAkira` keys to discover exactly which JS patches are built into the APK.
3. Locates the Profile Settings chunk (`1b17b77b40879706.js` on `1.0.11`, `984f4c4ffdf78e37.js` on `1.0.8`), dynamically resolves the module's React, haptics, `ChevronRightIcon`, `FullPageModal`, and pixel switch identifiers, injects the `"Akira patches"` button below **Billing**, and renders the modal inside the Settings component.

## Build-Time-Only Patches

Patches that modify Dalvik bytecode or `AndroidManifest.xml` (`Disable tracking and analytics`, `MicroG-RE support`, and the internal `pairipLicenseBypassPatch`) are applied at APK build time and cannot be toggled from WebView `localStorage`.
