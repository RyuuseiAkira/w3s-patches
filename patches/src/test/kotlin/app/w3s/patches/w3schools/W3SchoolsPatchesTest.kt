// patches/src/test/kotlin/app/w3s/patches/w3schools/W3SchoolsPatchesTest.kt
package app.w3s.patches.w3schools

import app.w3s.patches.w3schools.curriculum.unlockCurriculumMapPatch
import app.w3s.patches.w3schools.energy.unlimitedEnergyPatch
import app.w3s.patches.w3schools.misc.debug.enableDeveloperToolsPatch
import app.w3s.patches.w3schools.misc.gms.microGRESupportPatch
import app.w3s.patches.w3schools.misc.notifications.disablePushPromptsPatch
import app.w3s.patches.w3schools.misc.privacy.disableTelemetryPatch
import app.w3s.patches.w3schools.misc.settings.akiraPatchesSettingsPatch
import app.w3s.patches.w3schools.misc.startup.fastStartupPatch
import app.w3s.patches.w3schools.misc.ui.hideUpgradePromptsPatch
import app.w3s.patches.w3schools.misc.update.bypassForcedUpdatesPatch
import app.w3s.patches.w3schools.shared.AkiraRuntime
import app.w3s.patches.w3schools.shared.Constants
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class W3SchoolsPatchesTest {
    @Test
    fun `all toggle specs have unique non-blank keys and copy`() {
        val keys = AkiraRuntime.TOGGLE_SPECS.map { it.key }
        assertEquals(keys.size, keys.toSet().size, "Duplicate toggle keys found")
        for (spec in AkiraRuntime.TOGGLE_SPECS) {
            assertTrue(spec.key.isNotBlank())
            assertTrue(spec.title.isNotBlank())
            assertTrue(spec.description.isNotBlank())
            assertFalse(spec.key.contains('"'))
        }
    }

    @Test
    fun `enabledExpr references global helper, storage key, and default boolean`() {
        val exprTrue = AkiraRuntime.enabledExpr(AkiraRuntime.KEY_UNLIMITED_ENERGY, defaultEnabled = true)
        assertTrue(exprTrue.contains(AkiraRuntime.HELPER_GLOBAL))
        assertTrue(exprTrue.contains(AkiraRuntime.STORAGE_KEY))
        assertTrue(exprTrue.endsWith("""("${AkiraRuntime.KEY_UNLIMITED_ENERGY}",!0)"""))

        val exprFalse = AkiraRuntime.enabledExpr(AkiraRuntime.KEY_FAST_STARTUP, defaultEnabled = false)
        assertTrue(exprFalse.endsWith("""("${AkiraRuntime.KEY_FAST_STARTUP}",!1)"""))
    }

    @Test
    fun `all user-facing patches declare category, description, and W3Schools compatibility`() {
        val allPatches = listOf(
            akiraPatchesSettingsPatch,
            unlimitedEnergyPatch,
            unlockCurriculumMapPatch,
            bypassForcedUpdatesPatch,
            disableTelemetryPatch,
            hideUpgradePromptsPatch,
            enableDeveloperToolsPatch,
            fastStartupPatch,
            disablePushPromptsPatch,
            microGRESupportPatch,
        )

        assertEquals(allPatches.size, allPatches.map { it.name }.toSet().size)
        for (p in allPatches) {
            assertNotNull(p.name, "Patch name must not be null")
            assertNotNull(p.description, "Patch ${p.name} description must not be null")
            assertNotNull(p.category, "Patch ${p.name} category must not be null")
            assertTrue(p.category!!.isNotBlank(), "Patch ${p.name} category must not be blank")
            val compat = p.compatibility
            assertNotNull(compat, "Patch ${p.name} compatibility must not be null")
            assertTrue(
                compat.any { it.packageName == Constants.W3S_PACKAGE_NAME },
                "Patch ${p.name} must target ${Constants.W3S_PACKAGE_NAME}",
            )
        }
    }
}
