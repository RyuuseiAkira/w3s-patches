// patches/src/main/kotlin/app/w3s/patches/w3schools/misc/ui/EnablePinchToZoomPatch.kt
package app.w3s.patches.w3schools.misc.ui

import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.listApkEntries
import app.morphe.patcher.patch.patch
import app.morphe.patcher.patch.resourceFile
import app.w3s.patches.w3schools.misc.pairip.pairipLicenseBypassPatch
import app.w3s.patches.w3schools.shared.AkiraRuntime
import app.w3s.patches.w3schools.shared.AkiraToggleSpec
import app.w3s.patches.w3schools.shared.Constants.CATEGORY_INTERFACE
import app.w3s.patches.w3schools.shared.Constants.COMPATIBILITY_W3SCHOOLS
import app.w3s.patches.w3schools.shared.JsChunkWorkspace
import app.w3s.patches.w3schools.shared.jsChunkWorkspacePatch

private const val CAPACITOR_CONFIG_PATH = "assets/capacitor.config.json"

private object CapacitorZoomJson {
    val existingKeyRegex = Regex(""""zoomEnabled"\s*:\s*(true|false)""")
}

internal const val PINCH_ZOOM_BOOTSTRAP_SNIPPET =
    """let a=globalThis.__w3sAkira,z="width=device-width, initial-scale=1, maximum-scale=5, user-scalable=yes, viewport-fit=cover",s="width=device-width, initial-scale=1, maximum-scale=1, user-scalable=no, viewport-fit=cover",u=()=>{let v=a?.g("enablePinchZoom",!0)?z:s;document.querySelectorAll('meta[name="viewport"]').forEach(m=>{m.content!==v&&(m.content=v)})},o=()=>{u(),document.head&&new MutationObserver(u).observe(document.head,{childList:!0,subtree:!0,attributes:!0,attributeFilter:["content"]})};"loading"===document.readyState?document.addEventListener("DOMContentLoaded",o,{once:!0}):o(),a?.sub(u)"""

internal val ENABLE_PINCH_ZOOM_TOGGLE = AkiraToggleSpec(
    key = AkiraRuntime.KEY_ENABLE_PINCH_ZOOM,
    title = "Pinch-to-zoom",
    description = "Allow two-finger zoom on lessons, code blocks, and quizzes",
    category = CATEGORY_INTERFACE,
    defaultEnabled = true,
)

internal fun enableCapacitorZoomJson(rawJson: String): String {
    val trimmed = rawJson.trim()
    if (!trimmed.startsWith("{") || !trimmed.endsWith("}")) {
        throw PatchException("Malformed JSON object in $CAPACITOR_CONFIG_PATH.")
    }
    val existingMatch = CapacitorZoomJson.existingKeyRegex.find(rawJson)
    if (existingMatch != null) {
        return rawJson.replaceRange(existingMatch.range, "\"zoomEnabled\": true")
    }
    val openBraceIdx = rawJson.indexOf('{')
    val separator = if (trimmed.substring(1, trimmed.length - 1).isBlank()) "" else ","
    return buildString(rawJson.length + 32) {
        append(rawJson, 0, openBraceIdx + 1)
        append("\n  \"zoomEnabled\": true")
        append(separator)
        append(rawJson, openBraceIdx + 1, rawJson.length)
    }
}

@Suppress("unused")
val enablePinchToZoomPatch = patch(
    name = "Enable pinch-to-zoom",
    description = "Enables native WebView zoom support in Capacitor and unlocks the HTML viewport meta tag so lessons, code blocks, and quizzes support two-finger pinch-to-zoom. Can be toggled live in Settings -> Akira patches.",
    default = false,
) {
    compatibleWith(COMPATIBILITY_W3SCHOOLS)
    category(CATEGORY_INTERFACE)

    dependsOn(pairipLicenseBypassPatch, jsChunkWorkspacePatch)

    execute {
        if (CAPACITOR_CONFIG_PATH !in listApkEntries("assets/")) {
            throw PatchException("Missing $CAPACITOR_CONFIG_PATH in target APK.")
        }
        val configFile = resourceFile(CAPACITOR_CONFIG_PATH)
        val updatedConfig = enableCapacitorZoomJson(configFile.readText())
        configFile.writeText(updatedConfig)

        JsChunkWorkspace.registerToggle(ENABLE_PINCH_ZOOM_TOGGLE)
        JsChunkWorkspace.registerBootstrapSnippet("enablePinchZoom", PINCH_ZOOM_BOOTSTRAP_SNIPPET)
    }
}
