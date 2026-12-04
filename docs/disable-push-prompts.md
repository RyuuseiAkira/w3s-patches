# Disable push notification prompts

- **Patch name:** `Disable push notification prompts`
- **Default:** `false` (off by default)
- **Dependency:** `pairipLicenseBypassPatch`
- **Source:** [`DisablePushPromptsPatch.kt`](../patches/src/main/kotlin/app/w3s/patches/w3schools/misc/notifications/DisablePushPromptsPatch.kt)

## What It Does

Prevents W3Schools' startup `useEffect` from requesting Android push notification permissions (`PushNotifications.requestPermissions()`), creating the `high_priority` FCM channel, calling `PushNotifications.register()`, or registering a push token with `/core-api/register-device-endpoint`.

**Trade-off:** Remote push notifications will not be received while this patch is active.

## How It Works

1. Scans `assets/public/_next/static/chunks/*.js` for `"Requesting push notification permissions"`.
2. Matches `PUSH_PERMISSION_EFFECT_REGEX` right at the start of the permission-request `useEffect` and prepends `if(__w3sAkira("disablePushPrompts",!0))return;` before the original guard (runtime-toggleable in **Settings → Akira patches**).

## Error Handling

Throws `PatchException` if zero matching push permission hooks are found across `assets/public/_next/static/chunks/`.
