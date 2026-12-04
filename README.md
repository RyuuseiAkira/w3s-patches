# 🧩 W3Schools Patches

Morphe patches for **W3Schools** (`com.w3schools.app.prod`).

## ➕ Add to Morphe

**One tap** (open on the phone that runs Morphe Manager):
[**Add to Morphe**](https://morphe.software/add-source?github=RyuuseiAkira/w3s-patches)

**Manually:** Morphe Manager → patch sources **+** → **Remote** → paste
`https://github.com/RyuuseiAkira/w3s-patches`
Enable **Use pre-releases** on the source if you want `dev` builds ahead of `main`.

Uninstall the Play Store version of W3Schools first. The patched build is signed with a different key.
For Google Sign-In, install [**MicroG-RE**](https://github.com/MorpheApp/MicroG-RE/releases)
(`app.revanced.android.gms`) and add your Google account there before signing in.

> GPLv3 · Not affiliated with W3Schools. Targets the W3Schools versions in the patch list below.
> *Akira patches menu* adds an in-app **Settings → Akira patches** screen to toggle installed JS patches on/off at runtime (APK-level patches like *Disable tracking and analytics* and *MicroG-RE support* are build-time only).
> *MicroG-RE support* (Google Sign-In on re-signed builds), *Enable developer tools* (`/billing-debug`, `/devconsole`, and `chrome://inspect`), *Fast startup*, and *Disable push notification prompts* are **off by default**.
> Chapter lessons and exercises are unlocked via *Unlock curriculum map* and *Unlimited energy*, and all patches include an internal Pairip license check bypass so sideloaded builds start cleanly.
> Server-enforced features (Code Duel daily cap, Full Access, certification exams, avatar asset claims, backend League XP boost, and the static Daily Quests placeholder UI) remain controlled by W3Schools' servers.

## 🩹 Patches

<!-- PATCHES_START EXPANDED -->
> **[v1.3.0-dev.9](https://github.com/RyuuseiAkira/w3s-patches/releases/tag/v1.3.0-dev.9)**&nbsp;&nbsp;•&nbsp;&nbsp;14 patches total
<details open>
<summary>📦 W3Schools&nbsp;&nbsp;•&nbsp;&nbsp;14 patches</summary>
<br>

**🎯 Supported versions:**

| 1.0.11 |
| :---: |

| 💊&nbsp;Patch | 📜&nbsp;Description |
|----------|----------------|
| **Akira patches menu** | Adds an "Akira patches" menu in Profile -> Settings matching the app UI to toggle installed JS patches (Unlimited energy, Unlock curriculum map, Copy code button, Quiz study helper, Bypass forced updates, Hide upgrade prompts, Skip onboarding tours, Unlock Lynx Advent calendar, Enable developer tools, Fast startup, Disable push notification prompts) on/off at runtime. |
| **Bypass forced updates** | Prevents remote minimumClientBuild version lockouts and disables Play in-app review prompts on sideloaded builds. Can be toggled on/off in Settings -> Akira patches. |
| **Copy code button** | Adds a one-tap Copy button to lesson and quiz code blocks so snippets copy cleanly on mobile. Can be toggled on/off in Settings -> Akira patches. |
| **Disable push notification prompts** | Prevents startup push notification permission prompts, device-token registration, and local streak/energy reminder nags on sideloaded builds. Trade-off: push and local reminders will not be received. Can be toggled on/off in Settings -> Akira patches. |
| **Disable tracking and analytics** | Disables Meta AppEvents, AdServices attribution, AAID/InstallReferrer harvesting, and RevenueCat diagnostic telemetry while preserving login and billing. Applied at APK build time (not runtime-toggleable). |
| **Enable developer tools** | Unlocks the hidden Billing Debug and Developer Console screens in Settings and enables Android WebView remote debugging (chrome://inspect) without switching away from production APIs. Settings screens can be toggled on/off in Settings -> Akira patches. |
| **Fast startup** | Boots immediately from cached app config and refreshes in the background instead of blocking cold startup on network. Trade-off: remote config changes apply on the next launch. Can be toggled on/off in Settings -> Akira patches. |
| **Hide upgrade prompts** | Hides the Explore plans upsell card on Streak, Go unlimited in Code Duel, Unlock quests in Daily Quests, and the Billing row in Settings. Can be toggled on/off in Settings -> Akira patches. |
| **MicroG-RE support** | Redirects Google Play Services and Credential Manager to MicroG-RE (or a custom GmsCore vendor group ID) with package and signature spoofing so Google Sign-In works on re-signed builds. Applied at APK build time (not runtime-toggleable). |
| **Quiz study helper** | Adds Fill answer and Learn why controls before submitting and unlocks Show answer across all quiz question types when you get stuck. Can be toggled on/off in Settings -> Akira patches. |
| **Skip onboarding tours** | Suppresses spotlight tours on Home and Advent, map chest intro popups, and the Code Duel battle intro modal. Can be toggled on/off in Settings -> Akira patches. |
| **Unlimited energy** | Bypasses client-side energy consumption, reports full charges, and shows the unlimited energy UI. Can be toggled on/off in Settings -> Akira patches. |
| **Unlock Lynx Advent calendar** | Unlocks the 24-door Lynx Advent Calendar tab year-round, unfreezes missed past doors, unlocks future doors so all 24 activities are playable, and enables w3s-advent-dev-date outside dev builds. Can be toggled on/off in Settings -> Akira patches. |
| **Unlock curriculum map** | Unlocks sequential lessons, checkpoints, and milestones on the curriculum map and removes overview unlock upsell banners. Can be toggled on/off in Settings -> Akira patches. |

</details>
<!-- PATCHES_END -->

## 📚 Documentation

Technical notes, bytecode hooks, regex targets, and client/server scope live in [`docs/`](docs/README.md):

- [Akira patches menu](docs/akira-patches-menu.md)
- [Unlimited energy](docs/unlimited-energy.md)
- [Unlock curriculum map](docs/unlock-curriculum-map.md)
- [Copy code button](docs/copy-code-button.md)
- [Quiz study helper](docs/quiz-study-helper.md)
- [Bypass forced updates](docs/bypass-forced-updates.md)
- [Disable tracking and analytics](docs/disable-telemetry.md)
- [Hide upgrade prompts](docs/hide-upgrade-prompts.md)
- [Skip onboarding tours](docs/skip-onboarding-tours.md)
- [Unlock Lynx Advent calendar](docs/unlock-advent-calendar.md)
- [Enable developer tools](docs/enable-developer-tools.md)
- [Fast startup](docs/fast-startup.md)
- [Disable push notification prompts](docs/disable-push-prompts.md)
- [MicroG-RE support](docs/microg-re-support.md)
- [Pairip bypass & client/server boundaries](docs/pairip-and-limitations.md)

## 🛠️ Building locally

- `python scripts/verify_apk.py <base.apk|bundle.apks>` → verify all JS regexes, syntax, and DEX anchors locally
- `./gradlew buildAndroid` → the bundle lands in `patches/build/libs/patches-*.mpp`
- Patch that file with [Morphe Desktop](https://github.com/MorpheApp/morphe-desktop) like any other bundle.

## 📜 License

[GNU General Public License v3.0](LICENSE).

## 🙏 Credits

- Built with [MorpheApp/morphe-patches-template](https://github.com/MorpheApp/morphe-patches-template) and [MorpheApp/morphe-patcher](https://github.com/MorpheApp/morphe-patcher) (GPLv3).
- **MicroG-RE support**: adapted from [MorpheApp/morphe-patches](https://github.com/MorpheApp/morphe-patches) GmsCore support (GPLv3) for [MorpheApp/MicroG-RE](https://github.com/MorpheApp/MicroG-RE).
