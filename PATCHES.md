# Patches

> Generated from `patches-list.json` — **v1.3.0-dev.10** (`dev`) · **19 patches** · back to [README](README.md)

---

## W3Schools (com.w3schools.app.prod)

**Supported versions:**

| 1.0.11 |
| :---: |

| 💊&nbsp;Patch | 📜&nbsp;Description |
|----------|----------------|
| **AMOLED dark theme** | Replaces dark-mode charcoal surfaces with true #000000 black and syncs the native status bar color when Dark theme is active. Can be toggled live in Settings -> Akira patches. |
| **Akira patches menu** | Adds an "Akira patches" menu in Profile -> Settings, matching the app UI, to turn installed runtime patches on/off grouped by category. |
| **Bypass forced updates** | Prevents remote minimumClientBuild version lockouts and disables Play in-app review prompts on sideloaded builds. Can be toggled on/off in Settings -> Akira patches. |
| **Copy code button** | Adds a one-tap Copy button to lesson and quiz code blocks so snippets copy cleanly on mobile. Can be toggled on/off in Settings -> Akira patches. |
| **Customize navigation bar** | Hides selected competitive and promotional navigation items (Code Clash, Weekly Quests, Leaderboard / League, and Certificates) across the bottom tab bar and tablet side navigation. Can be toggled live in Settings -> Akira patches. |
| **Disable push notification prompts** | Prevents startup push notification permission prompts, device-token registration, and local streak/energy reminder nags on sideloaded builds. Trade-off: push and local reminders will not be received. Can be toggled on/off in Settings -> Akira patches. |
| **Disable tracking and analytics** | Disables Meta AppEvents, AdServices attribution, AAID/InstallReferrer harvesting, RevenueCat diagnostic telemetry, and WebView Google Tag Manager while preserving login and billing. Applied at APK build time (not runtime-toggleable). |
| **Enable developer tools** | Unlocks the hidden Billing Debug and Developer Console screens in Settings and enables Android WebView remote debugging (chrome://inspect) without switching away from production APIs. Settings screens can be toggled on/off in Settings -> Akira patches. |
| **Enable pinch-to-zoom** | Enables native WebView zoom support in Capacitor and unlocks the HTML viewport meta tag so lessons, code blocks, and quizzes support two-finger pinch-to-zoom. Can be toggled live in Settings -> Akira patches. |
| **Fast startup** | Boots immediately from cached app config and refreshes in the background instead of blocking cold startup on network. Trade-off: remote config changes apply on the next launch. Can be toggled on/off in Settings -> Akira patches. |
| **Hide upgrade prompts** | Hides the Explore plans upsell card on Streak, Go unlimited in Code Duel, Unlock quests in Daily Quests, and the Billing row in Settings. Can be toggled on/off in Settings -> Akira patches. |
| **Instant dialogue** | Renders Lynx speech bubbles and lesson intros immediately instead of revealing text character-by-character. Can be toggled on/off in Settings -> Akira patches. |
| **MicroG-RE support** | Redirects Google Play Services and Credential Manager to MicroG-RE (or a custom GmsCore vendor group ID) with package and signature spoofing so Google Sign-In works on re-signed builds. Applied at APK build time (not runtime-toggleable). |
| **Mute Code Duel music** | Defaults Code Duel background music to muted when no explicit preference has been saved, while still respecting the in-game audio toggle and preserving your choice across sign-out. Can be toggled on/off in Settings -> Akira patches. |
| **Quiz study helper** | Adds Fill answer and Learn why controls before submitting and unlocks Show answer across all quiz question types when you get stuck. Can be toggled on/off in Settings -> Akira patches. |
| **Skip onboarding tours** | Suppresses spotlight tours on Home and Advent, map chest intro popups, and the Code Duel battle intro modal. Can be toggled on/off in Settings -> Akira patches. |
| **Unlimited energy** | Bypasses client-side energy consumption, reports full charges, and shows the unlimited energy UI. Can be toggled on/off in Settings -> Akira patches. |
| **Unlock Lynx Advent calendar** | Unlocks the 24-door Lynx Advent Calendar tab year-round, unfreezes missed past doors, unlocks future doors so all 24 activities are playable, and enables w3s-advent-dev-date outside dev builds. Can be toggled on/off in Settings -> Akira patches. |
| **Unlock curriculum map** | Unlocks sequential lessons, checkpoints, and milestones on the curriculum map and removes overview unlock upsell banners. Can be toggled on/off in Settings -> Akira patches. |

---
