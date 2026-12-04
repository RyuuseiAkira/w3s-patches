# Bypass forced updates

- **Patch name:** `Bypass forced updates`
- **Default:** `true` (enabled)
- **Dependency:** `pairipLicenseBypassPatch`
- **Source:** [`BypassForcedUpdatesPatch.kt`](../patches/src/main/kotlin/app/w3s/patches/w3schools/misc/update/BypassForcedUpdatesPatch.kt)

## What It Does

Prevents the client from locking out older APK builds via `versionConfig.minimumClientBuild`, and disables Google Play in-app review prompts (`[in-app-review]`) on sideloaded installs.

## How It Works

1. Scans `assets/public/_next/static/chunks/*.js` for `W3SAppUpdateProvider`, skipping caller-only chunks that merely import the provider.
2. Matches `MIN_CLIENT_BUILD_GATE_REGEX` (`!e.bypass&&Capacitor.isNativePlatform()&&r?.currentBuild&&t.versionConfig?.minimumClientBuild`) and prepends `!__w3sAkira("bypassForcedUpdates",!0)&&`, bypassing the `"Please update to the latest version to continue."` blocking screen when enabled (runtime-toggleable in **Settings → Akira patches**).
3. Matches `IN_APP_REVIEW_PREPARE_REGEX` in `prepareChapterReview` (`if(a()&&!h)` or `if((0,t.isNativeReviewAvailable)()&&!d)`) and prepends `!__w3sAkira("bypassForcedUpdates",!0)&&` so chapter completion never triggers Google Play's in-app review flow while enabled.

## Error Handling

Safely skips caller chunks that reference `W3SAppUpdateProvider` without defining the gate; throws `PatchException` if zero `minimumClientBuild` checks match across all chunks in `assets/public/_next/static/chunks/`.
