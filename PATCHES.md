# Patches

> Generated from `patches-list.json` — **v1.3.0-dev.6** (`dev`) · **10 patches** · back to [README](README.md)

---

## W3Schools (com.w3schools.app.prod)

**Supported versions:**

| 1.0.11 |
| :---: |

| 💊&nbsp;Patch | 📜&nbsp;Description |
|----------|----------------|
| **Akira patches menu** | Adds an "Akira patches" menu in Profile -> Settings matching the app UI to toggle installed JS patches (Unlimited energy, Unlock curriculum map, Bypass forced updates, Hide upgrade prompts, Enable developer tools, Fast startup, Disable push notification prompts) on/off at runtime. |
| **Bypass forced updates** | Prevents remote minimumClientBuild version lockouts and disables Play in-app review prompts on sideloaded builds. Can be toggled on/off in Settings -> Akira patches. |
| **Disable push notification prompts** | Prevents startup push notification permission prompts and device-token registration on sideloaded builds. Trade-off: remote push notifications will not be received. Can be toggled on/off in Settings -> Akira patches. |
| **Disable tracking and analytics** | Disables Meta AppEvents, AdServices attribution, AAID/InstallReferrer harvesting, and RevenueCat diagnostic telemetry while preserving login and billing. Applied at APK build time (not runtime-toggleable). |
| **Enable developer tools** | Unlocks the hidden Billing Debug and Developer Console screens in Settings and enables Android WebView remote debugging (chrome://inspect) without switching away from production APIs. Settings screens can be toggled on/off in Settings -> Akira patches. |
| **Fast startup** | Boots immediately from cached app config and refreshes in the background instead of blocking cold startup on network. Trade-off: remote config changes apply on the next launch. Can be toggled on/off in Settings -> Akira patches. |
| **Hide upgrade prompts** | Hides the Explore plans upsell card on the Streak screen and the Go unlimited link in Code Duel. Can be toggled on/off in Settings -> Akira patches. |
| **MicroG-RE support** | Redirects Google Play Services and Credential Manager to MicroG-RE (or a custom GmsCore vendor group ID) with package and signature spoofing so Google Sign-In works on re-signed builds. Applied at APK build time (not runtime-toggleable). |
| **Unlimited energy** | Bypasses client-side energy consumption, reports full charges, and shows the unlimited energy UI. Can be toggled on/off in Settings -> Akira patches. |
| **Unlock curriculum map** | Unlocks sequential lessons, checkpoints, and milestones on the curriculum map and removes overview unlock upsell banners. Can be toggled on/off in Settings -> Akira patches. |

---
