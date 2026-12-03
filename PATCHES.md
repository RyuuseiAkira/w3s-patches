# Patches

> Generated from `patches-list.json` — **v1.3.0-dev.2** (`dev`) · **9 patches** · back to [README](README.md)

---

## W3Schools (com.w3schools.app.prod)

**Supported versions:**

| 1.0.11 |
| :---: |

| 💊&nbsp;Patch | 📜&nbsp;Description |
|----------|----------------|
| **Bypass forced updates** | Prevents remote minimumClientBuild version lockouts and disables Play in-app review prompts on sideloaded builds. |
| **Disable push notification prompts** | Prevents startup push notification permission prompts and device-token registration on sideloaded builds. Trade-off: remote push notifications will not be received. |
| **Disable tracking and analytics** | Disables Meta AppEvents, AdServices attribution, AAID/InstallReferrer harvesting, and RevenueCat diagnostic telemetry while preserving login and billing. |
| **Enable developer tools** | Unlocks the hidden Billing Debug and Developer Console screens in Settings and enables Android WebView remote debugging (chrome://inspect) without switching away from production APIs. |
| **Fast startup** | Boots immediately from cached app config and refreshes in the background instead of blocking cold startup on network. Trade-off: remote config changes apply on the next launch. |
| **Hide upgrade prompts** | Hides the Explore plans upsell card on the Streak screen and the Go unlimited link in Code Duel. |
| **MicroG-RE support** | Redirects Google Play Services and Credential Manager to MicroG-RE (app.revanced.android.gms) with package and signature spoofing so Google Sign-In works on re-signed builds. |
| **Unlimited energy** | Bypasses client-side energy consumption, reports full charges, and shows the unlimited energy UI. |
| **Unlock curriculum map** | Unlocks sequential lessons, checkpoints, and milestones on the curriculum map and removes overview unlock upsell banners. |

---
