// patches/src/main/kotlin/app/w3s/patches/w3schools/misc/startup/FastStartupPatch.kt
package app.w3s.patches.w3schools.misc.startup

import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.listApkEntries
import app.morphe.patcher.patch.patch
import app.morphe.patcher.patch.resourceFile
import app.w3s.patches.w3schools.misc.pairip.pairipLicenseBypassPatch
import app.w3s.patches.w3schools.shared.AkiraRuntime
import app.w3s.patches.w3schools.shared.Constants.CATEGORY_SYSTEM
import app.w3s.patches.w3schools.shared.Constants.CHUNKS_PREFIX
import app.w3s.patches.w3schools.shared.Constants.COMPATIBILITY_W3SCHOOLS
import app.w3s.patches.w3schools.shared.Constants.IDENT

private val CONFIG_INIT_REGEX = Regex(
    """async function ($IDENT)\(\)\{\(0,$IDENT\.w3sConsoleInfo\)\("Fetching initial W3SConfig"\);""" +
        """let ($IDENT)=await ($IDENT)\(\);\(0,$IDENT\.w3sConsoleInfo\)\("Loading W3SConfig from API"\);""" +
        """let ($IDENT)=await ($IDENT)\(\2\);if\(\4\)return\(0,$IDENT\.w3sConsoleInfo\)\("Loaded W3SConfig from API"\),\4;""" +
        """let ($IDENT)=await ($IDENT)\(\);return \6\?\(\(0,$IDENT\.w3sConsoleInfo\)\("Using cached config due to API failure"\),\6\):""" +
        """\(\(0,$IDENT\.w3sConsoleWarn\)\("Using base config as fallback"\),\2\)\}""",
)

@Suppress("unused")
val fastStartupPatch = patch(
    name = "Fast startup",
    description = "Boots immediately from cached app config and refreshes in the background instead of blocking cold startup on network. Trade-off: remote config changes apply on the next launch. Can be toggled on/off in Settings -> Akira patches.",
    default = false,
) {
    compatibleWith(COMPATIBILITY_W3SCHOOLS)
    category(CATEGORY_SYSTEM)

    dependsOn(pairipLicenseBypassPatch)

    execute {
        val chunkEntries = listApkEntries(CHUNKS_PREFIX).filter { it.endsWith(".js") }
        val enabledCheck = AkiraRuntime.enabledExpr(AkiraRuntime.KEY_FAST_STARTUP)
        var patchedCount = 0

        for (entry in chunkEntries) {
            val file = resourceFile(entry)
            val content = file.readText()
            if (!content.contains("Fetching initial W3SConfig")) continue

            CONFIG_INIT_REGEX.find(content)?.let { match ->
                val initFn = match.groupValues[1]
                val baseVar = match.groupValues[2]
                val loadBaseFn = match.groupValues[3]
                val apiVar = match.groupValues[4]
                val fetchApiFn = match.groupValues[5]
                val cacheVar = match.groupValues[6]
                val loadCacheFn = match.groupValues[7]

                val replacement = "async function $initFn(){" +
                    "let $baseVar=await $loadBaseFn();" +
                    "if($enabledCheck){let $cacheVar=await $loadCacheFn();if($cacheVar)return $fetchApiFn($baseVar),$cacheVar}" +
                    "let $apiVar=await $fetchApiFn($baseVar);if($apiVar)return $apiVar;" +
                    "let $cacheVar=await $loadCacheFn();return $cacheVar||$baseVar}"

                file.writeText(content.replaceRange(match.range, replacement))
                patchedCount++
            }
        }

        if (patchedCount == 0) {
            throw PatchException("Could not find W3SConfigProvider startup loader in $CHUNKS_PREFIX.")
        }
    }
}
