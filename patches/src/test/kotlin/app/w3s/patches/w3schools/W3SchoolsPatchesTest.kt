// patches/src/test/kotlin/app/w3s/patches/w3schools/W3SchoolsPatchesTest.kt
package app.w3s.patches.w3schools

import app.morphe.patcher.patch.Option
import app.morphe.patcher.patch.OptionException
import app.w3s.patches.w3schools.curriculum.UNLOCK_CURRICULUM_TOGGLE
import app.w3s.patches.w3schools.curriculum.unlockCurriculumMapPatch
import app.w3s.patches.w3schools.energy.UNLIMITED_ENERGY_TOGGLE
import app.w3s.patches.w3schools.energy.unlimitedEnergyPatch
import app.w3s.patches.w3schools.learning.COPY_CODE_BUTTON_TOGGLE
import app.w3s.patches.w3schools.learning.QUIZ_STUDY_HELPER_TOGGLE
import app.w3s.patches.w3schools.learning.copyCodeButtonPatch
import app.w3s.patches.w3schools.learning.quizStudyHelperPatch
import app.w3s.patches.w3schools.misc.debug.ENABLE_DEV_TOOLS_TOGGLE
import app.w3s.patches.w3schools.misc.debug.enableDeveloperToolsPatch
import app.w3s.patches.w3schools.misc.gms.microGRESupportPatch
import app.w3s.patches.w3schools.misc.notifications.DISABLE_PUSH_PROMPTS_TOGGLE
import app.w3s.patches.w3schools.misc.notifications.disablePushPromptsPatch
import app.w3s.patches.w3schools.misc.privacy.disableTelemetryPatch
import app.w3s.patches.w3schools.misc.seasonal.UNLOCK_ADVENT_CALENDAR_TOGGLE
import app.w3s.patches.w3schools.misc.seasonal.unlockAdventCalendarPatch
import app.w3s.patches.w3schools.misc.settings.akiraPatchesSettingsPatch
import app.w3s.patches.w3schools.misc.startup.FAST_STARTUP_TOGGLE
import app.w3s.patches.w3schools.misc.startup.fastStartupPatch
import app.w3s.patches.w3schools.misc.ui.HIDE_UPGRADE_PROMPTS_TOGGLE
import app.w3s.patches.w3schools.misc.ui.SKIP_ONBOARDING_TOURS_TOGGLE
import app.w3s.patches.w3schools.misc.ui.hideUpgradePromptsPatch
import app.w3s.patches.w3schools.misc.ui.skipOnboardingToursPatch
import app.w3s.patches.w3schools.misc.update.BYPASS_FORCED_UPDATES_TOGGLE
import app.w3s.patches.w3schools.misc.update.bypassForcedUpdatesPatch
import app.w3s.patches.w3schools.shared.AkiraRuntime
import app.w3s.patches.w3schools.shared.Constants
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class W3SchoolsPatchesTest {
    private val allToggleSpecs = listOf(
        UNLIMITED_ENERGY_TOGGLE,
        UNLOCK_CURRICULUM_TOGGLE,
        COPY_CODE_BUTTON_TOGGLE,
        QUIZ_STUDY_HELPER_TOGGLE,
        BYPASS_FORCED_UPDATES_TOGGLE,
        HIDE_UPGRADE_PROMPTS_TOGGLE,
        SKIP_ONBOARDING_TOURS_TOGGLE,
        UNLOCK_ADVENT_CALENDAR_TOGGLE,
        ENABLE_DEV_TOOLS_TOGGLE,
        FAST_STARTUP_TOGGLE,
        DISABLE_PUSH_PROMPTS_TOGGLE,
    )

    @Test
    fun `all toggle specs have unique non-blank keys, valid categories, and copy`() {
        val keys = allToggleSpecs.map { it.key }
        assertEquals(11, keys.size)
        assertEquals(keys.size, keys.toSet().size, "Duplicate toggle keys found")
        for (spec in allToggleSpecs) {
            assertTrue(spec.key.isNotBlank())
            assertTrue(spec.title.isNotBlank())
            assertTrue(spec.description.isNotBlank())
            assertTrue(spec.category in Constants.CATEGORY_ORDER, "Unknown category: ${spec.category}")
            assertFalse(spec.key.contains('"'))
        }
    }

    @Test
    fun `enabledExpr and bootstrapScript emit compact runtime calls and master defaults`() {
        val exprTrue = AkiraRuntime.enabledExpr(AkiraRuntime.KEY_UNLIMITED_ENERGY, defaultEnabled = true)
        assertEquals(
            """(globalThis.__w3sAkira?.g("unlimitedEnergy",!0)??!0)""",
            exprTrue,
        )

        val exprFalse = AkiraRuntime.enabledExpr(AkiraRuntime.KEY_FAST_STARTUP, defaultEnabled = false)
        assertEquals(
            """(globalThis.__w3sAkira?.g("fastStartup",!1)??!1)""",
            exprFalse,
        )

        val bootOn = AkiraRuntime.bootstrapScript(startEnabled = true)
        assertTrue(bootOn.contains("""k="w3s-akira-patches",d=!0"""))
        val bootOff = AkiraRuntime.bootstrapScript(startEnabled = false)
        assertTrue(bootOff.contains("""k="w3s-akira-patches",d=!1"""))

        assertEquals("""a\u003c/script>\"b\nc""", AkiraRuntime.jsEscape("a</script>\"b\nc"))
    }

    @Test
    fun `all user-facing patches declare category, description, and W3Schools compatibility`() {
        val allPatches = listOf(
            akiraPatchesSettingsPatch,
            unlimitedEnergyPatch,
            unlockCurriculumMapPatch,
            copyCodeButtonPatch,
            quizStudyHelperPatch,
            bypassForcedUpdatesPatch,
            disableTelemetryPatch,
            hideUpgradePromptsPatch,
            skipOnboardingToursPatch,
            unlockAdventCalendarPatch,
            enableDeveloperToolsPatch,
            fastStartupPatch,
            disablePushPromptsPatch,
            microGRESupportPatch,
        )

        assertEquals(14, allPatches.size)
        assertEquals(allPatches.size, allPatches.map { it.name }.toSet().size)
        for (p in allPatches) {
            assertNotNull(p.name, "Patch name must not be null")
            assertNotNull(p.description, "Patch ${p.name} description must not be null")
            assertNotNull(p.category, "Patch ${p.name} category must not be null")
            assertTrue(p.category in Constants.CATEGORY_ORDER, "Patch ${p.name} has unknown category ${p.category}")
            val compat = p.compatibility
            assertNotNull(compat, "Patch ${p.name} compatibility must not be null")
            assertTrue(
                compat.any { it.packageName == Constants.W3S_PACKAGE_NAME },
                "Patch ${p.name} must target ${Constants.W3S_PACKAGE_NAME}",
            )
        }
    }

    @Test
    fun `patch options expose defaults and enforce validators`() {
        @Suppress("UNCHECKED_CAST")
        val vendorOpt = microGRESupportPatch.options["gmsCoreVendorGroupId"] as Option<String>
        assertEquals("app.revanced", vendorOpt.default)
        try {
            vendorOpt.value = "org.microg"
            assertEquals("org.microg", vendorOpt.value)
            assertFailsWith<OptionException.ValueValidationException> {
                vendorOpt.value = "not valid package!"
            }
            assertFailsWith<OptionException.ValueValidationException> {
                vendorOpt.value = "com.google"
            }
            assertFailsWith<OptionException.ValueValidationException> {
                vendorOpt.value = "com.google.fork"
            }
        } finally {
            vendorOpt.reset()
        }

        @Suppress("UNCHECKED_CAST")
        val startOpt = akiraPatchesSettingsPatch.options["startEnabled"] as Option<Boolean>
        assertEquals(true, startOpt.default)

        @Suppress("UNCHECKED_CAST")
        val titleOpt = akiraPatchesSettingsPatch.options["menuTitle"] as Option<String>
        assertEquals("Akira patches", titleOpt.default)
        try {
            assertFailsWith<OptionException.ValueValidationException> {
                titleOpt.value = "   "
            }
            assertFailsWith<OptionException.ValueValidationException> {
                titleOpt.value = "x".repeat(33)
            }
            assertFailsWith<OptionException.ValueValidationException> {
                titleOpt.value = "Bad\nTitle"
            }
        } finally {
            titleOpt.reset()
        }

        assertEquals(true, disableTelemetryPatch.options["disableMetaSdk"].default)
        assertEquals(true, disableTelemetryPatch.options["disableRevenueCatTelemetry"].default)
    }
}
