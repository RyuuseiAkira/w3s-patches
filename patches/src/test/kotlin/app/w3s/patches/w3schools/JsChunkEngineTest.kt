// patches/src/test/kotlin/app/w3s/patches/w3schools/JsChunkEngineTest.kt
package app.w3s.patches.w3schools

import app.morphe.patcher.patch.PatchException
import app.w3s.patches.w3schools.curriculum.UNLOCK_CURRICULUM_TOGGLE
import app.w3s.patches.w3schools.curriculum.unlockCurriculumRules
import app.w3s.patches.w3schools.energy.UNLIMITED_ENERGY_TOGGLE
import app.w3s.patches.w3schools.energy.unlimitedEnergyRules
import app.w3s.patches.w3schools.learning.COPY_CODE_BUTTON_TOGGLE
import app.w3s.patches.w3schools.learning.QUIZ_STUDY_HELPER_TOGGLE
import app.w3s.patches.w3schools.learning.copyCodeButtonRules
import app.w3s.patches.w3schools.learning.quizStudyHelperRules
import app.w3s.patches.w3schools.misc.debug.ENABLE_DEV_TOOLS_TOGGLE
import app.w3s.patches.w3schools.misc.debug.enableDeveloperToolsRules
import app.w3s.patches.w3schools.misc.notifications.DISABLE_PUSH_PROMPTS_TOGGLE
import app.w3s.patches.w3schools.misc.notifications.disablePushPromptsRules
import app.w3s.patches.w3schools.misc.seasonal.UNLOCK_ADVENT_CALENDAR_TOGGLE
import app.w3s.patches.w3schools.misc.seasonal.unlockAdventCalendarRules
import app.w3s.patches.w3schools.misc.settings.akiraLogoutPreserveRules
import app.w3s.patches.w3schools.misc.settings.akiraSettingsModalPostProcessor
import app.w3s.patches.w3schools.misc.startup.FAST_STARTUP_TOGGLE
import app.w3s.patches.w3schools.misc.startup.fastStartupRules
import app.w3s.patches.w3schools.misc.ui.HIDE_UPGRADE_PROMPTS_TOGGLE
import app.w3s.patches.w3schools.misc.ui.SKIP_ONBOARDING_TOURS_TOGGLE
import app.w3s.patches.w3schools.misc.ui.hideUpgradePromptsRules
import app.w3s.patches.w3schools.misc.ui.skipOnboardingToursRules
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
        "${CHUNKS_PREFIX}codeblock.js" to
            """const QUESTION_CODE_BLOCK_CSS="";""" +
            """function d({children:e,label:n="CODE",className:a,bodyClassName:r}){return(0,t.jsxs)("div",{className:(0,s.cn)("question-code-theme question-code-block flex w-full",a),children:[(0,t.jsx)("style",{dangerouslySetInnerHTML:{__html:o}}),(0,t.jsxs)("div",{className:"flex items-center gap-2.5 bg-[color:var(--browser-chrome-bg)] px-2.5 py-1",children:[(0,t.jsx)("div",{className:"flex-1"}),n&&(0,t.jsx)("div",{className:"rounded-full bg-[color:var(--browser-chrome-url-bg)] px-2.5 py-[2px]",children:(0,t.jsx)("span",{className:"block truncate font-mono text-[10px] leading-4 text-[color:var(--browser-chrome-url-text)]",children:n})})]}),(0,t.jsx)("div",{className:(0,s.cn)("overflow-auto p-3 font-mono text-sm leading-6 text-[color:var(--code-viewer-text)]",r),children:e})]})}""" +
            """function g({code:e,label:a="CODE",className:r,pretty:i=!0,language:s,wrap:o=!0}){let g=l(s),u=(0,n.useMemo)(()=>c(e,i,g),[e,i,g]);return(0,t.jsx)(d,{label:a,className:r,bodyClassName:"p-0",children:u})}""",
        "${CHUNKS_PREFIX}quiz.js" to
            """function eT({state:e="disabled",label:t,onClick:i,onLearnWhy:r,showLearnWhy:n=!0,onShowAnswer:O,onSkipTask:s,canSkipTask:a=!1,isSubmitting:o=!1,isAnswerRevealed:l=!1,onToggleCode:c,isCodeShown:h=!1}){return(0,f.jsxs)("div",{children:[("correct"===e||"wrong"===e)&&(0,f.jsx)("p",{children:"Wrong Answer"})]})}""" +
            """function Player(){let e$=(e,t,i=[])=>{g(e?t:null),P(e?i:[]),w([]),_([]),W(null),U(e)};""" +
            """return(0,f.jsx)(eT,{state:tO,label:F?.label??void 0,onClick:()=>{"next"===tO?F?.label?F.next():e7():j?eJ?e7():e0():(()=>{})()},onLearnWhy:()=>B(!0),showLearnWhy:!!e9,onShowAnswer:"fill-in-blank"===ef.type&&0===ef.options.length?()=>{if("fill-in-blank"!==ef.type)return;if(A){_(N.current),E(!1);return}let e=iI(ef);N.current=Z,_(e),E(!0)}:void 0,isAnswerRevealed:A})}""",
        "${CHUNKS_PREFIX}curriculum.js" to
            """// resolveCurriculumAvailability UNLOCK ALL ACTIVITIES""" + "\n" +
            """function f(e,t,r){let n=Math.max(0,Math.floor(t));if(!r)return{sequentialBoundaryIndex:n,bonusUnlockedIndex:null,isLocked:()=>!1,isAccessible:()=>!0};return null}""" +
            """const C=[(0,j.jsx)(B,{percent:p}),u&&(0,j.jsx)(U,{})];""",
        "${CHUNKS_PREFIX}update.js" to
            """// W3SAppUpdateProvider prepareChapterReview syncReminders cancelLocalNotifications""" + "\n" +
            """const g=!u.bypass&&c.Capacitor.isNativePlatform()&&s?.currentBuild&&o.versionConfig?.minimumClientBuild;""" +
            """async function q(e,t){if((0,m.isNativeReviewAvailable)()&&!d)try{let r=await z(e)}catch{}}""" +
            """let P=[h.HAPTICS_ENABLED_PREFIX];async function out(){await (0,a.signOut)();localStorage.clear()}""" +
            """async function U(){if(!r.Capacitor.isNativePlatform())return;let{userId:g}=h;if(!g)return void await K();}""",
        "${CHUNKS_PREFIX}advent.js" to
            """// isAdventVisible getAdventDecemberDay ADVENT_DAYS""" + "\n" +
            """let n="w3s-advent-dev-date";function r(){if("dev"!==(0,t.getEnv)())return null;try{let e=window.localStorage.getItem(n);return e}catch{return null}}""" +
            """function o(e){return 2026!==e.getFullYear()||11!==e.getMonth()?null:e.getDate()}""" +
            """function doors(e,t){return Array.from({length:24},(a,s)=>{var n,l;return{day:s+1,state:(n=s+1,l=e.has(s+1),n>t?"locked":l?"open":n===t?"today":"frozen")}})}""",
        "${CHUNKS_PREFIX}tours.js" to
            """function Tour({userId:e,ready:t}){(0,r.useEffect)(()=>{if(!t||!e)return void o(null);let r=!1;return(async()=>{try{let a=l.storage.getItem(`${'$'}{s.HOME_TOUR_SEEN_PREFIX}${'$'}{e}`)}catch{}})()},[e,t]);""" +
            """(async()=>{let e=`${'$'}{s.CHEST_DIALOG_SEEN_PREFIX}${'$'}{y}-${'$'}{i}`,r=`${'$'}{s.WELCOME_CHEST_SEEN_PREFIX}${'$'}{y}-${'$'}{o}`;return e+r})()}""",
        "${CHUNKS_PREFIX}signin.js" to
            """function clean(){Object.keys(localStorage).filter(e=>e.startsWith(h.HAPTICS_ENABLED_PREFIX));localStorage.clear()}""",
        "${CHUNKS_PREFIX}prompts.js" to
            """// StreakDayCounter freezeAvailable""" + "\n" +
            """const S=[0,!u&&!v?null:(0,j.jsx)(C,{freezesAvailable:s.freezeAvailable}),r&&(0,j.jsx)("button",{type:"button",onClick:o,className:"btn",children:"Go unlimited"}),(0,j.jsx)("button",{type:"button",onClick:h,className:"btn2",children:"Unlock quests"})];""" +
            """async function duel(e){if(!await u.storage.getItem(h.STORAGE_KEYS.duelIntroSeen)){A(e),y("battle");return}v.findRival(e)}""",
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
            copyCodeButtonRules() +
            quizStudyHelperRules() +
            bypassForcedUpdatesRules() +
            hideUpgradePromptsRules() +
            skipOnboardingToursRules() +
            unlockAdventCalendarRules() +
            enableDeveloperToolsRules() +
            fastStartupRules() +
            disablePushPromptsRules() +
            akiraLogoutPreserveRules()

        val toggles = listOf(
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

        val report = JsChunkEngine.apply(
            chunks = syntheticChunks(),
            rules = rules,
            registeredToggles = toggles,
            runtimeBootstrap = AkiraRuntime.bootstrapScript(startEnabled = true),
            postProcessors = listOf(akiraSettingsModalPostProcessor("Akira patches")),
        )

        assertEquals(13, report.modifiedChunks.size)
        assertTrue(report.hitsByRule.values.all { it.isNotEmpty() })

        val settingsOut = report.modifiedChunks.getValue("${CHUNKS_PREFIX}settings.js")
        assertTrue(settingsOut.contains("useSyncExternalStore)(__akiraRt.sub,__akiraRt.snap,__akiraRt.snap)"))
        assertTrue(settingsOut.contains("snap:()=>__akiraEmpty"))
        assertTrue(settingsOut.contains("""cat:"Learning""""))
        assertTrue(settingsOut.contains("""cat:"Interface""""))
        assertTrue(settingsOut.contains("""cat:"System""""))
        assertTrue(settingsOut.contains("onClick:__akiraReset"))
        // Verify HideUpgradePromptsPatch + AkiraPatchesSettingsPatch compose cleanly on the Billing row.
        assertTrue(settingsOut.contains("""children:"Billing""""))
        assertTrue(settingsOut.contains("""children:"Akira patches""""))

        val codeBlockOut = report.modifiedChunks.getValue("${CHUNKS_PREFIX}codeblock.js")
        assertTrue(codeBlockOut.contains("""children:__ok?"COPIED":"COPY""""))

        val quizOut = report.modifiedChunks.getValue("${CHUNKS_PREFIX}quiz.js")
        assertTrue(quizOut.contains("""children:"Fill answer""""))
        assertTrue(quizOut.contains("__akiraFill("))

        val configOut = report.modifiedChunks.getValue("${CHUNKS_PREFIX}config.js")
        assertTrue(configOut.contains(".catch(()=>{}),"))

        val updateOut = report.modifiedChunks.getValue("${CHUNKS_PREFIX}update.js")
        assertTrue(updateOut.contains(""""w3s-akira-patches""""))
        assertTrue(updateOut.contains("disablePushPrompts"))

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
