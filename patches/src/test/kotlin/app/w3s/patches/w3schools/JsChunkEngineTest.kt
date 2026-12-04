// patches/src/test/kotlin/app/w3s/patches/w3schools/JsChunkEngineTest.kt
package app.w3s.patches.w3schools

import app.morphe.patcher.patch.PatchException
import app.w3s.patches.w3schools.curriculum.UNLOCK_CURRICULUM_TOGGLE
import app.w3s.patches.w3schools.curriculum.unlockCurriculumRules
import app.w3s.patches.w3schools.energy.UNLIMITED_ENERGY_TOGGLE
import app.w3s.patches.w3schools.energy.unlimitedEnergyRules
import app.w3s.patches.w3schools.misc.debug.ENABLE_DEV_TOOLS_TOGGLE
import app.w3s.patches.w3schools.misc.debug.enableDeveloperToolsRules
import app.w3s.patches.w3schools.misc.notifications.DISABLE_PUSH_PROMPTS_TOGGLE
import app.w3s.patches.w3schools.misc.notifications.disablePushPromptsRules
import app.w3s.patches.w3schools.misc.settings.akiraLogoutPreserveRules
import app.w3s.patches.w3schools.misc.settings.akiraSettingsModalPostProcessor
import app.w3s.patches.w3schools.misc.startup.FAST_STARTUP_TOGGLE
import app.w3s.patches.w3schools.misc.startup.fastStartupRules
import app.w3s.patches.w3schools.misc.ui.HIDE_UPGRADE_PROMPTS_TOGGLE
import app.w3s.patches.w3schools.misc.ui.hideUpgradePromptsRules
import app.w3s.patches.w3schools.misc.update.BYPASS_FORCED_UPDATES_TOGGLE
import app.w3s.patches.w3schools.misc.update.bypassForcedUpdatesRules
import app.w3s.patches.w3schools.shared.AkiraRuntime
import app.w3s.patches.w3schools.shared.ChunkRule
import app.w3s.patches.w3schools.shared.Constants.CHUNKS_PREFIX
import app.w3s.patches.w3schools.shared.JsChunkEngine
import app.w3s.patches.w3schools.shared.JsChunkWorkspace
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class JsChunkEngineTest {
    private fun syntheticChunks(): Map<String, String> = mapOf(
        "${CHUNKS_PREFIX}turbopack-test.js" to
            """(globalThis.TURBOPACK||(globalThis.TURBOPACK=[])).push([void 0,{otherChunks:[]}]);""",
        "${CHUNKS_PREFIX}energy.js" to
            """const U="/competency-api/user-energy";""" +
            """async function a(){return s(n((await (0,i.apiRequest)(u())).userEnergy))}""" +
            """async function b(){try{let e=await (0,i.apiRequest)(`${'$'}{u()}/decrement`,{method:"POST"}),t=s(n(e.userEnergy));return{success:!0,snapshot:t}}catch(e){return{success:!1,snapshot:null}}}""" +
            """function P(){let{isFreeUser:r}=(0,a.useUser)(),{energy:n}=(0,b.useEnergy)({enabled:r&&!l});return r?(0,j.jsx)("div",{children:"Get unlimited energy!"}):null}""" +
            """const T={key:"energy",label:"Energy",href:"/energy",icon:r&&!o?(0,j.jsx)(X,{}):r?(0,j.jsx)(I.EnergyTopBarBatteryIcon,{chargeCount:e.chargeCount}):(0,j.jsx)(I.BatteryIcon,{}),value:r&&!o?(0,j.jsx)("span",{className:"a"}):r?e.currentEnergy:(0,j.jsx)(I.InfinityIcon,{})};""" +
            """const H=a?b?(0,j.jsxs)(j.Fragment,{children:[(0,j.jsx)("div",{className:"c",children:(0,j.jsx)(I.EnergyTopBarBatteryIcon,{chargeCount:e.chargeCount})}),(0,j.jsx)("p",{className:"p",children:e.currentEnergy})]}):(0,j.jsx)(S,{}):(0,j.jsxs)(j.Fragment,{children:[(0,j.jsx)("div",{className:"c",children:(0,j.jsx)(I.BatteryIcon,{})}),(0,j.jsx)("p",{className:"p",children:(0,j.jsx)(I.InfinityIcon,{})})]});""" +
            """const R=(0,j.jsx)("div",{title:"Energy charges",children:r?e?e.currentEnergy:(0,j.jsx)(I.InfinityIcon,{}):null});""",
        "${CHUNKS_PREFIX}curriculum.js" to
            """// resolveCurriculumAvailability UNLOCK ALL ACTIVITIES""" + "\n" +
            """function f(e,t,r){let n=Math.max(0,Math.floor(t));if(!r)return{sequentialBoundaryIndex:n,bonusUnlockedIndex:null,isLocked:()=>!1,isAccessible:()=>!0};return null}""" +
            """const C=[(0,j.jsx)(B,{percent:p}),u&&(0,j.jsx)(U,{})];""",
        "${CHUNKS_PREFIX}update.js" to
            """// W3SAppUpdateProvider prepareChapterReview""" + "\n" +
            """const g=!u.bypass&&c.Capacitor.isNativePlatform()&&s?.currentBuild&&o.versionConfig?.minimumClientBuild;""" +
            """async function q(e,t){if((0,m.isNativeReviewAvailable)()&&!d)try{let r=await z(e)}catch{}}""" +
            """let P=[h.HAPTICS_ENABLED_PREFIX];async function out(){await (0,a.signOut)();localStorage.clear()}""",
        "${CHUNKS_PREFIX}signin.js" to
            """function clean(){Object.keys(localStorage).filter(e=>e.startsWith(h.HAPTICS_ENABLED_PREFIX));localStorage.clear()}""",
        "${CHUNKS_PREFIX}prompts.js" to
            """// StreakDayCounter freezeAvailable""" + "\n" +
            """const S=[0,!u&&!v?null:(0,j.jsx)(C,{freezesAvailable:s.freezeAvailable}),r&&(0,j.jsx)("button",{type:"button",onClick:o,className:"btn",children:"Go unlimited"})];""",
        "${CHUNKS_PREFIX}config.js" to
            """// isDebugToolsEnv""" + "\n" +
            """function isDebugToolsEnv(e){return"develop"===e||"staging"===e}""" +
            """async function load(){(0,l.w3sConsoleInfo)("Fetching initial W3SConfig");let e=await base();(0,l.w3sConsoleInfo)("Loading W3SConfig from API");let t=await api(e);if(t)return(0,l.w3sConsoleInfo)("Loaded W3SConfig from API"),t;let r=await cache();return r?((0,l.w3sConsoleInfo)("Using cached config due to API failure"),r):((0,l.w3sConsoleWarn)("Using base config as fallback"),e)}""",
        "${CHUNKS_PREFIX}push.js" to
            """function Push(){(0,r.useEffect)(()=>{if(!a||!c.Capacitor.isNativePlatform()||d)return;let e=!1;return(async()=>{(0,l.w3sConsoleLog)("Requesting push notification permissions")})()},[])}""",
        "${CHUNKS_PREFIX}settings.js" to
            """function Sw({checked:e=!1,onCheckedChange:t}){return null}""" +
            """function K({onOpenModal:e}){let t=(0,a.useRouter)(),{themePreference:n,setTheme:r}=(0,b.useTheme)(),{stage:o}=(0,c.useW3SConfig)(),i=(0,d.isDebugToolsEnv)(o),[u,s]=(0,R.useState)({}),[p,l]=(0,R.useState)(null),m=C.Capacitor.isNativePlatform(),h=(0,R.useSyncExternalStore)(H.subscribeHaptics,H.getHapticsEnabled,H.getHapticsEnabled);""" +
            """return(0,j.jsxs)("div",{children:[(0,j.jsxs)("button",{type:"button",onClick:()=>{(0,B.redirectWebToPathfinderBilling)()||t.push("/billing/")},className:cls,style:st,children:[(0,j.jsx)("span",{className:tcls,children:"Billing"}),(0,j.jsx)(I.ChevronRightIcon,{})]}),(0,j.jsx)("div",{className:"w-full pt-2",children:(0,j.jsx)(V,{className:"text-center text-[color:var(--profile-settings-helper-text)]"})}),(0,j.jsx)(M.FullPageModal,{})]})}""",
    )

    @Test
    fun `all production JS rules and settings modal execute in one pass and produce valid JS`() {
        val rules = unlimitedEnergyRules() +
            unlockCurriculumRules() +
            bypassForcedUpdatesRules() +
            hideUpgradePromptsRules() +
            enableDeveloperToolsRules() +
            fastStartupRules() +
            disablePushPromptsRules() +
            akiraLogoutPreserveRules()

        val toggles = listOf(
            UNLIMITED_ENERGY_TOGGLE,
            UNLOCK_CURRICULUM_TOGGLE,
            BYPASS_FORCED_UPDATES_TOGGLE,
            HIDE_UPGRADE_PROMPTS_TOGGLE,
            ENABLE_DEV_TOOLS_TOGGLE,
            FAST_STARTUP_TOGGLE,
            DISABLE_PUSH_PROMPTS_TOGGLE,
        )

        val report = JsChunkEngine.apply(
            chunks = syntheticChunks(),
            rules = rules,
            registeredToggles = toggles,
            runtimeBootstrap = AkiraRuntime.bootstrapScript(startEnabled = true),
            postProcessors = listOf(akiraSettingsModalPostProcessor("Akira patches")),
        )

        assertEquals(9, report.modifiedChunks.size)
        assertTrue(report.hitsByRule.values.all { it.isNotEmpty() })

        val settingsOut = report.modifiedChunks.getValue("${CHUNKS_PREFIX}settings.js")
        assertTrue(settingsOut.contains("useSyncExternalStore)(__akiraRt.sub,__akiraRt.snap,__akiraRt.snap)"))
        assertTrue(settingsOut.contains("snap:()=>__akiraEmpty"))
        assertTrue(settingsOut.contains("""cat:"Learning""""))
        assertTrue(settingsOut.contains("""cat:"System""""))
        assertTrue(settingsOut.contains("onClick:__akiraReset"))

        val configOut = report.modifiedChunks.getValue("${CHUNKS_PREFIX}config.js")
        assertTrue(configOut.contains(".catch(()=>{}),"))

        val updateOut = report.modifiedChunks.getValue("${CHUNKS_PREFIX}update.js")
        assertTrue(updateOut.contains(""""w3s-akira-patches""""))

        val signinOut = report.modifiedChunks.getValue("${CHUNKS_PREFIX}signin.js")
        assertTrue(signinOut.contains("""==="w3s-akira-patches""""))

        verifyWithNodeIfAvailable(report.modifiedChunks)
    }

    @Test
    fun `engine fails fast when a required rule has zero matches or turbopack is missing`() {
        assertFailsWith<PatchException> {
            JsChunkEngine.apply(
                chunks = mapOf("${CHUNKS_PREFIX}empty.js" to "console.log(1);"),
                rules = fastStartupRules(),
            )
        }

        assertFailsWith<PatchException> {
            JsChunkEngine.apply(
                chunks = mapOf("${CHUNKS_PREFIX}not-turbopack.js" to "console.log(1);"),
                rules = emptyList(),
                runtimeBootstrap = AkiraRuntime.bootstrapScript(),
            )
        }

        val dupRule = ChunkRule("dup.id", { true }, Regex("a")) { "b" }
        assertFailsWith<PatchException> {
            JsChunkEngine.apply(
                chunks = mapOf("${CHUNKS_PREFIX}a.js" to "a"),
                rules = listOf(dupRule, dupRule),
            )
        }

        // Bootstrap injection stays idempotent even when re-applied with a different startEnabled flag.
        val firstPass = JsChunkEngine.apply(
            chunks = mapOf("${CHUNKS_PREFIX}turbopack-a.js" to "console.log(1);"),
            rules = emptyList(),
            runtimeBootstrap = AkiraRuntime.bootstrapScript(startEnabled = true),
        )
        val secondPass = JsChunkEngine.apply(
            chunks = firstPass.modifiedChunks,
            rules = emptyList(),
            runtimeBootstrap = AkiraRuntime.bootstrapScript(startEnabled = false),
        )
        assertTrue(secondPass.modifiedChunks.isEmpty())
    }

    @Test
    fun `workspace isolates concurrent threads`() {
        JsChunkWorkspace.reset()
        try {
            JsChunkWorkspace.registerToggle(UNLIMITED_ENERGY_TOGGLE)
            var workerSawEmpty = false
            val worker = Thread {
                workerSawEmpty = JsChunkWorkspace.snapshotToggles().isEmpty()
                JsChunkWorkspace.registerToggle(FAST_STARTUP_TOGGLE)
                JsChunkWorkspace.clear()
            }
            worker.start()
            worker.join()
            assertTrue(workerSawEmpty)
            assertEquals(listOf(UNLIMITED_ENERGY_TOGGLE), JsChunkWorkspace.snapshotToggles())
        } finally {
            JsChunkWorkspace.clear()
        }
    }

    private fun verifyWithNodeIfAvailable(modifiedChunks: Map<String, String>) {
        val nodeCmd = if (System.getProperty("os.name").lowercase().contains("win")) "node.exe" else "node"
        val check = runCatching { ProcessBuilder(nodeCmd, "--version").start().waitFor() }.getOrDefault(-1)
        if (check != 0) return

        val tmpDir = Files.createTempDirectory("w3s_js_test_").toFile()
        try {
            for ((entry, code) in modifiedChunks) {
                File(tmpDir, entry.substringAfterLast('/')).writeText(code)
            }
            val bootOn = AkiraRuntime.bootstrapScript(startEnabled = true)
            val bootOff = AkiraRuntime.bootstrapScript(startEnabled = false)
            val script = """
                const assert = require('node:assert');
                const fs = require('node:fs');
                const path = require('node:path');
                const vm = require('node:vm');
                const dir = ${quoteJs(tmpDir.absolutePath)};
                for (const f of fs.readdirSync(dir)) {
                  new vm.Script(fs.readFileSync(path.join(dir, f), 'utf8'), { filename: f });
                }
                let reads = 0, store = {};
                const listeners = {};
                const mkBox = () => {
                  const box = {
                    localStorage: {
                      getItem: k => { reads++; return k in store ? store[k] : null; },
                      setItem: (k, v) => { store[k] = String(v); },
                    },
                    addEventListener: (ev, fn) => { listeners[ev] = fn; },
                  };
                  box.globalThis = box;
                  return box;
                };
                const b1 = mkBox();
                vm.runInNewContext(${quoteJs(bootOn)}, b1);
                const rt = b1.__w3sAkira;
                assert.strictEqual(rt.g('unlimitedEnergy', true), true);
                assert.strictEqual(rt.g('fastStartup', false), false);
                assert.strictEqual(reads, 1, 'Expected O(1) cached localStorage read');
                const snap1 = rt.snap();
                assert.strictEqual(rt.snap(), snap1, 'useSyncExternalStore requires referential stability');
                let notified = 0;
                const unsub = rt.sub(() => { notified++; });
                rt.s({ unlimitedEnergy: false });
                assert.strictEqual(notified, 1);
                assert.notStrictEqual(rt.snap(), snap1);
                assert.strictEqual(rt.g('unlimitedEnergy', true), false);
                rt.s({ __enabled: false, unlimitedEnergy: true });
                assert.strictEqual(rt.g('unlimitedEnergy', true), false);
                rt.r();
                assert.strictEqual(rt.g('unlimitedEnergy', true), true);
                unsub();
                store['w3s-akira-patches'] = '{corrupt';
                listeners.storage({ key: 'w3s-akira-patches' });
                assert.strictEqual(rt.g('unlimitedEnergy', true), true);
                store = {};
                const b2 = mkBox();
                vm.runInNewContext(${quoteJs(bootOff)}, b2);
                assert.strictEqual(b2.__w3sAkira.def(), false);
                assert.strictEqual(b2.__w3sAkira.g('unlimitedEnergy', true), false);
                b2.__w3sAkira.s({ __enabled: true });
                assert.strictEqual(b2.__w3sAkira.g('unlimitedEnergy', true), true);
            """.trimIndent()

            val proc = ProcessBuilder(nodeCmd, "-e", script)
                .redirectErrorStream(true)
                .start()
            val out = proc.inputStream.bufferedReader().readText()
            val exit = proc.waitFor()
            assertEquals(0, exit, "Node JS syntax/runtime verification failed:\n$out")
        } finally {
            tmpDir.deleteRecursively()
        }
    }

    private fun quoteJs(value: String): String =
        "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "\\r") + "\""
}
