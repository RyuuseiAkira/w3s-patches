# AMOLED dark theme

- **Patch name:** `AMOLED dark theme`
- **Category:** `Interface`
- **Default:** `false` (off by default)
- **Runtime toggle:** Settings → Akira patches (`amoledDarkTheme`, live-toggled without reload)
- **Dependencies:** `pairipLicenseBypassPatch`, `jsChunkWorkspacePatch`
- **Source:** [`AmoledDarkThemePatch.kt`](../patches/src/main/kotlin/app/w3s/patches/w3schools/misc/theme/AmoledDarkThemePatch.kt)

## What It Does

Replaces W3Schools' charcoal dark-mode surfaces (`#2c2c2c`, `#3e3b3a`, `hsl(24 10% 6%)`) with true `#000000` OLED black and darkened elevation tiers while preserving text contrast, pixel borders, shadows, brand green (`#04aa6d`), and Light mode. Also syncs the native Android Capacitor `StatusBar` background color to `#000000` whenever Dark mode is active.

## How It Works

1. **Build-time CSS palette generation (`generateAmoledCssOverride`):**
   - Scans `.dark{...}` blocks across `assets/public/_next/static/chunks/*.css` (`f744d361e2fcd2f1.css` + `cbf50dc378f40335.css` on `1.0.11`, `1098af7b1b28772d.css` on `1.0.8`).
   - Explicitly maps `--background:0 0% 0%`, `--base-background:#000000`, and `--clash-bg:#000000`.
   - Scales neutral low-lightness surface colors (hex `#RGB`/`#RRGGBB` with saturation `< 0.12` and lightness `0.03..0.35`, plus bare HSL triplets `H S% L%` with `S <= 12%` and `L` in `3%..35%`) down by `0.25x` so cards and panels retain subtle OLED depth above `#000000`.
   - Preserves semantic contrast/chrome variables (`*-text*`, `*-ink*`, `*-foreground*`, `*-icon*`, `*-shadow*`, `*-border*`, `*-outline*`, `*-ring*`, `*-thumb*`) and saturated brand accents untouched.
   - Appends a higher-specificity `html.dark.akira-amoled{...}` rule (43 remapped custom properties) to the primary `.dark` stylesheet so Light mode (`html:not(.dark)`) is never affected.
2. **Pre-React bootstrap class sync (`AMOLED_BOOTSTRAP_SNIPPET`):**
   - Registered via `JsChunkWorkspace.registerBootstrapSnippet` in `turbopack-*.js` so `document.documentElement.classList.toggle("akira-amoled", ...)` runs before first paint (no charcoal flash) and subscribes to `__w3sAkira.sub(...)` for instant live toggling.
3. **Capacitor `StatusBar` dark color (`AmoledDarkTheme.statusBarColor`):**
   - Rewrites the status-bar theme helper in `5fd20c524085bd6d.js` (`1.0.11`) / `0fcff5840ab5df0b.js` (`1.0.8`) to emit `"#000000"` instead of `"#2c2c2c"` when dark mode and `amoledDarkTheme` are active.
