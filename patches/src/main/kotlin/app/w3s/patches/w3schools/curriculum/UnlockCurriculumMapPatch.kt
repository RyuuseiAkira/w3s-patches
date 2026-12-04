// patches/src/main/kotlin/app/w3s/patches/w3schools/curriculum/UnlockCurriculumMapPatch.kt
package app.w3s.patches.w3schools.curriculum

import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.listApkEntries
import app.morphe.patcher.patch.patch
import app.morphe.patcher.patch.resourceFile
import app.w3s.patches.w3schools.misc.pairip.pairipLicenseBypassPatch
import app.w3s.patches.w3schools.shared.AkiraRuntime
import app.w3s.patches.w3schools.shared.Constants.CATEGORY_LEARNING
import app.w3s.patches.w3schools.shared.Constants.CHUNKS_PREFIX
import app.w3s.patches.w3schools.shared.Constants.COMPATIBILITY_W3SCHOOLS
import app.w3s.patches.w3schools.shared.Constants.IDENT

private val AVAILABILITY_REGEX = Regex(
    """(function $IDENT\($IDENT,$IDENT,($IDENT)\)\{let $IDENT=Math\.max\(0,Math\.floor\($IDENT\)\);if\()!\2(\)return\{sequentialBoundaryIndex:$IDENT,bonusUnlockedIndex:null,isLocked:\(\)=>!1,isAccessible:\(\)=>!0\})""",
)

private val OVERVIEW_UPSELL_REGEX = Regex(
    """(\(0,$IDENT\.jsx\)\($IDENT,\{percent:$IDENT\}\),)($IDENT)(&&\(0,$IDENT\.jsx\)\($IDENT,\{\}\))""",
)

@Suppress("unused")
val unlockCurriculumMapPatch = patch(
    name = "Unlock curriculum map",
    description = "Unlocks sequential lessons, checkpoints, and milestones on the curriculum map and removes overview unlock upsell banners. Can be toggled on/off in Settings -> Akira patches.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_W3SCHOOLS)
    category(CATEGORY_LEARNING)

    dependsOn(pairipLicenseBypassPatch)

    execute {
        val chunkEntries = listApkEntries(CHUNKS_PREFIX).filter { it.endsWith(".js") }
        val enabledCheck = AkiraRuntime.enabledExpr(AkiraRuntime.KEY_UNLOCK_CURRICULUM)
        var patchedCount = 0

        for (entry in chunkEntries) {
            val file = resourceFile(entry)
            var content = file.readText()
            var changed = false

            if (content.contains("resolveCurriculumAvailability")) {
                AVAILABILITY_REGEX.find(content)?.let { match ->
                    content = content.replaceRange(
                        match.range,
                        "${match.groupValues[1]}($enabledCheck||!${match.groupValues[2]})${match.groupValues[3]}",
                    )
                    patchedCount++
                    changed = true
                }
            }

            if (content.contains("UNLOCK ALL ACTIVITIES")) {
                OVERVIEW_UPSELL_REGEX.find(content)?.let { match ->
                    content = content.replaceRange(
                        match.range,
                        "${match.groupValues[1]}(!$enabledCheck&&${match.groupValues[2]})${match.groupValues[3]}",
                    )
                    changed = true
                }
            }

            if (changed) {
                file.writeText(content)
            }
        }

        if (patchedCount == 0) {
            throw PatchException("Could not find resolveCurriculumAvailability in $CHUNKS_PREFIX.")
        }
    }
}
