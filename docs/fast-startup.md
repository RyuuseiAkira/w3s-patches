# Fast startup

- **Patch name:** `Fast startup`
- **Default:** `false` (off by default)
- **Dependency:** `pairipLicenseBypassPatch`
- **Source:** [`FastStartupPatch.kt`](../patches/src/main/kotlin/app/w3s/patches/w3schools/misc/startup/FastStartupPatch.kt)

## What It Does

Switches `W3SConfigProvider` cold-start initialization to stale-while-revalidate so launches after the first run render immediately from cached `w3s-mobile-app-config` instead of blocking on `GET /core-api/mobile-app-config`.

**Trade-off:** Remote configuration updates are still fetched in the background on launch, but take effect starting on the next cold launch (first launch with an empty cache still awaits the network response with fallback to base config).

## How It Works

1. Scans `assets/public/_next/static/chunks/*.js` for `"Fetching initial W3SConfig"`.
2. Matches `CONFIG_INIT_REGEX` on the config bootstrapper function (`E()`).
3. Rewrites it to check `if(__w3sAkira("fastStartup",!0))` first — on cache hit, triggers the error-catching API refresh in the background and returns the cached config immediately; when toggled off in **Settings → Akira patches**, falls through to stock network-first startup.

## Error Handling

Throws `PatchException` if zero matching config loaders are found across `assets/public/_next/static/chunks/`.
