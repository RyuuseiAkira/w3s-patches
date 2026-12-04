// patches/src/main/kotlin/app/w3s/patches/w3schools/shared/AkiraRuntime.kt
package app.w3s.patches.w3schools.shared

internal data class AkiraToggleSpec(
    val key: String,
    val title: String,
    val description: String,
)

internal object AkiraRuntime {
    const val STORAGE_KEY = "w3s-akira-patches"
    const val HELPER_GLOBAL = "__w3sAkira"

    const val KEY_UNLIMITED_ENERGY = "unlimitedEnergy"
    const val KEY_UNLOCK_CURRICULUM = "unlockCurriculum"
    const val KEY_BYPASS_FORCED_UPDATES = "bypassForcedUpdates"
    const val KEY_HIDE_UPGRADE_PROMPTS = "hideUpgradePrompts"
    const val KEY_ENABLE_DEV_TOOLS = "enableDevTools"
    const val KEY_FAST_STARTUP = "fastStartup"
    const val KEY_DISABLE_PUSH_PROMPTS = "disablePushPrompts"

    val TOGGLE_SPECS: List<AkiraToggleSpec> = listOf(
        AkiraToggleSpec(
            key = KEY_UNLIMITED_ENERGY,
            title = "Unlimited energy",
            description = "Bypass lesson energy drain and show unlimited infinity icons",
        ),
        AkiraToggleSpec(
            key = KEY_UNLOCK_CURRICULUM,
            title = "Unlock curriculum map",
            description = "Unlock sequential lessons, exercises, checkpoints, and milestones",
        ),
        AkiraToggleSpec(
            key = KEY_BYPASS_FORCED_UPDATES,
            title = "Bypass forced updates",
            description = "Skip remote minimumClientBuild lockouts and review prompts",
        ),
        AkiraToggleSpec(
            key = KEY_HIDE_UPGRADE_PROMPTS,
            title = "Hide upgrade prompts",
            description = "Hide Explore plans and Go unlimited upsell banners",
        ),
        AkiraToggleSpec(
            key = KEY_ENABLE_DEV_TOOLS,
            title = "Developer tools",
            description = "Show Billing Debug and Developer Console in Settings",
        ),
        AkiraToggleSpec(
            key = KEY_FAST_STARTUP,
            title = "Fast startup",
            description = "Boot from cached app config and refresh in the background",
        ),
        AkiraToggleSpec(
            key = KEY_DISABLE_PUSH_PROMPTS,
            title = "Disable push prompts",
            description = "Suppress startup push permission prompts and token uploads",
        ),
    )

    fun enabledExpr(key: String, defaultEnabled: Boolean = true): String {
        val defJs = if (defaultEnabled) "!0" else "!1"
        return "(globalThis.$HELPER_GLOBAL??=(function(k,d){try{" +
            "var o=JSON.parse(localStorage.getItem(\"$STORAGE_KEY\")||\"{}\");" +
            "return!1===o.__enabled?!1:\"boolean\"==typeof o[k]?o[k]:d" +
            "}catch(e){return d}}))(\"$key\",$defJs)"
    }
}
