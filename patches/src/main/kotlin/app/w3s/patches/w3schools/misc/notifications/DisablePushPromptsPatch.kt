// patches/src/main/kotlin/app/w3s/patches/w3schools/misc/notifications/DisablePushPromptsPatch.kt
package app.w3s.patches.w3schools.misc.notifications

import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.listApkEntries
import app.morphe.patcher.patch.patch
import app.morphe.patcher.patch.resourceFile
import app.w3s.patches.w3schools.misc.pairip.pairipLicenseBypassPatch
import app.w3s.patches.w3schools.shared.AkiraRuntime
import app.w3s.patches.w3schools.shared.Constants.CATEGORY_PRIVACY
import app.w3s.patches.w3schools.shared.Constants.CHUNKS_PREFIX
import app.w3s.patches.w3schools.shared.Constants.COMPATIBILITY_W3SCHOOLS
import app.w3s.patches.w3schools.shared.Constants.IDENT

private val PUSH_PERMISSION_EFFECT_REGEX = Regex(
    """(\(0,$IDENT\.useEffect\)\(\(\)=>\{)(if\(!$IDENT\|\|!$IDENT\.Capacitor\.isNativePlatform\(\)\|\|$IDENT\)return;)""" +
        """(?=let $IDENT=!1;return\(async\(\)=>\{\(0,$IDENT\.w3sConsoleLog\)\("Requesting push notification permissions"\))""",
)

@Suppress("unused")
val disablePushPromptsPatch = patch(
    name = "Disable push notification prompts",
    description = "Prevents startup push notification permission prompts and device-token registration on sideloaded builds. Trade-off: remote push notifications will not be received. Can be toggled on/off in Settings -> Akira patches.",
    default = false,
) {
    compatibleWith(COMPATIBILITY_W3SCHOOLS)
    category(CATEGORY_PRIVACY)

    dependsOn(pairipLicenseBypassPatch)

    execute {
        val chunkEntries = listApkEntries(CHUNKS_PREFIX).filter { it.endsWith(".js") }
        val enabledCheck = AkiraRuntime.enabledExpr(AkiraRuntime.KEY_DISABLE_PUSH_PROMPTS)
        var patchedCount = 0

        for (entry in chunkEntries) {
            val file = resourceFile(entry)
            val content = file.readText()
            if (!content.contains("Requesting push notification permissions")) continue

            PUSH_PERMISSION_EFFECT_REGEX.find(content)?.let { match ->
                file.writeText(
                    content.replaceRange(
                        match.range,
                        "${match.groupValues[1]}if($enabledCheck)return;${match.groupValues[2]}",
                    ),
                )
                patchedCount++
            }
        }

        if (patchedCount == 0) {
            throw PatchException("Could not find push notification permission hook in $CHUNKS_PREFIX.")
        }
    }
}
