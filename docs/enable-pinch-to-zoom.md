# Enable pinch-to-zoom

- **Patch name:** `Enable pinch-to-zoom`
- **Category:** `Interface`
- **Default:** `false` (off by default)
- **Runtime toggle:** Settings → Akira patches (`enablePinchZoom`, live-toggled without reload)
- **Dependencies:** `pairipLicenseBypassPatch`, `jsChunkWorkspacePatch`
- **Source:** [`EnablePinchToZoomPatch.kt`](../patches/src/main/kotlin/app/w3s/patches/w3schools/misc/ui/EnablePinchToZoomPatch.kt)

## What It Does

Enables two-finger pinch-to-zoom across lessons, wide syntax-highlighted code blocks, diagrams, and quiz screens, which W3Schools disables by default on Android (`WebSettings.setSupportZoom(false)` + `maximum-scale=1, user-scalable=no`).

## How It Works

1. **Capacitor native WebView config (`assets/capacitor.config.json`):**
   - Sets `"zoomEnabled": true` at the top level of `assets/capacitor.config.json`. Capacitor's `Bridge.initWebView()` reads `CapConfig.isZoomableWebView()` at startup and enables `WebSettings.setSupportZoom(true)` and `WebSettings.setBuiltInZoomControls(true)` (with on-screen zoom buttons hidden).
2. **Viewport meta sync & `MutationObserver` (`PINCH_ZOOM_BOOTSTRAP_SNIPPET`):**
   - Registered via `JsChunkWorkspace.registerBootstrapSnippet` in `turbopack-*.js`.
   - Rewrites `<meta name="viewport">` to `width=device-width, initial-scale=1, maximum-scale=5, user-scalable=yes, viewport-fit=cover` when `enablePinchZoom` is enabled, or restores stock `maximum-scale=1, user-scalable=no` immediately when toggled off in **Settings → Akira patches**.
   - Attaches a guarded `MutationObserver` on `document.head` so Next.js App Router route transitions cannot reset the viewport meta tag back to `user-scalable=no`.
