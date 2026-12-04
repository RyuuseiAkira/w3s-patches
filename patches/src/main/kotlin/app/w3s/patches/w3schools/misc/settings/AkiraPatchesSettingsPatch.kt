// patches/src/main/kotlin/app/w3s/patches/w3schools/misc/settings/AkiraPatchesSettingsPatch.kt
package app.w3s.patches.w3schools.misc.settings

import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.booleanOption
import app.morphe.patcher.patch.patch
import app.morphe.patcher.patch.stringOption
import app.w3s.patches.w3schools.misc.pairip.pairipLicenseBypassPatch
import app.w3s.patches.w3schools.shared.AkiraRuntime
import app.w3s.patches.w3schools.shared.AkiraToggleSpec
import app.w3s.patches.w3schools.shared.ChunkPostProcessor
import app.w3s.patches.w3schools.shared.ChunkRule
import app.w3s.patches.w3schools.shared.Constants.CATEGORY_INTERFACE
import app.w3s.patches.w3schools.shared.Constants.CATEGORY_ORDER
import app.w3s.patches.w3schools.shared.Constants.CHUNKS_PREFIX
import app.w3s.patches.w3schools.shared.Constants.COMPATIBILITY_W3SCHOOLS
import app.w3s.patches.w3schools.shared.Constants.IDENT
import app.w3s.patches.w3schools.shared.JsChunkWorkspace
import app.w3s.patches.w3schools.shared.jsChunkWorkspacePatch

private const val MAX_MENU_TITLE_LENGTH = 32

private val SWITCH_FN_REGEX = Regex(
    """function ($IDENT)\(\{checked:$IDENT=!1,onCheckedChange:""",
)

private val FULL_PAGE_MODAL_REGEX = Regex(
    """($IDENT)\.FullPageModal""",
)

private val SETTINGS_HEADER_REGEX = Regex(
    """(function $IDENT\(\{onOpenModal:$IDENT\}\)\{)(let $IDENT=\(0,$IDENT\.useRouter\)\(\),\{themePreference:$IDENT,setTheme:$IDENT\}=\(0,$IDENT\.useTheme\)\(\),\{stage:$IDENT\}=\(0,$IDENT\.useW3SConfig\)\(\),$IDENT=\(0,$IDENT\.isDebugToolsEnv\)\($IDENT\),\[$IDENT,$IDENT\]=\(0,($IDENT)\.useState\)\(\{\}\),\[$IDENT,$IDENT\]=\(0,\3\.useState\)\(null\),$IDENT=$IDENT\.Capacitor\.isNativePlatform\(\),$IDENT=\(0,\3\.useSyncExternalStore\)\(($IDENT)\.subscribeHaptics,\4\.getHapticsEnabled,\4\.getHapticsEnabled\))""",
)

private val BILLING_BUTTON_REGEX = Regex(
    """(\(0,($IDENT)\.jsxs\)\("button",\{type:"button",onClick:\(\)=>\{\(0,$IDENT\.redirectWebToPathfinderBilling\)\(\)\|\|$IDENT\.push\("/billing/"\)\},className:($IDENT),style:($IDENT),children:\[\(0,\2\.jsx\)\("span",\{className:($IDENT),children:"Billing"\}\),\(0,\2\.jsx\)\(($IDENT)\.ChevronRightIcon,\{\}\)\]\}\))""",
)

private val VERSION_FOOTER_REGEX = Regex(
    """(\(0,$IDENT\.jsx\)\("div",\{className:"w-full pt-2",children:\(0,$IDENT\.jsx\)\($IDENT,\{className:"text-center text-\[color:var\(--profile-settings-helper-text\)\]"\}\)\}\))""",
)

private val LOGOUT_PRESERVE_ARRAY_REGEX = Regex(
    """(let $IDENT=\[[^\]]*?$IDENT\.HAPTICS_ENABLED_PREFIX[^\]]*?)(\];async function $IDENT\(\)\{await \(0,$IDENT\.signOut\)\(\))""",
)

private val SIGNIN_LOGOUT_FILTER_REGEX = Regex(
    """(Object\.keys\(localStorage\)\.filter\(($IDENT)=>\2\.startsWith\($IDENT\.HAPTICS_ENABLED_PREFIX\))(\))""",
)

private fun buildGroupedSectionsJs(specs: List<AkiraToggleSpec>): String {
    val grouped = LinkedHashMap<String, MutableList<AkiraToggleSpec>>()
    for (category in CATEGORY_ORDER) {
        grouped[category] = mutableListOf()
    }
    for (spec in specs) {
        grouped.getOrPut(spec.category) { mutableListOf() }.add(spec)
    }

    return grouped.entries
        .filter { it.value.isNotEmpty() }
        .joinToString(prefix = "[", postfix = "]") { (cat, items) ->
            val itemsJs = items.joinToString(prefix = "[", postfix = "]") { spec ->
                val defJs = if (spec.defaultEnabled) "!0" else "!1"
                val reloadJs = if (spec.requiresReload) "!0" else "!1"
                """{key:"${AkiraRuntime.jsEscape(spec.key)}",title:"${AkiraRuntime.jsEscape(spec.title)}",desc:"${AkiraRuntime.jsEscape(spec.description)}",def:$defJs,reload:$reloadJs}"""
            }
            """{cat:"${AkiraRuntime.jsEscape(cat)}",items:$itemsJs}"""
        }
}

internal fun isValidMenuTitle(value: String?): Boolean {
    val trimmed = value?.trim() ?: return false
    return trimmed.length in 1..MAX_MENU_TITLE_LENGTH && trimmed.none { it < ' ' }
}

internal fun akiraLogoutPreserveRules(): List<ChunkRule> {
    val storageKey = AkiraRuntime.STORAGE_KEY
    return listOf(
        ChunkRule(
            id = "AkiraPatchesSettings.logoutPreserveArray",
            prefilter = { it.contains("HAPTICS_ENABLED_PREFIX") && it.contains("localStorage.clear") },
            regex = LOGOUT_PRESERVE_ARRAY_REGEX,
            transform = { match ->
                """${match.groupValues[1]},"$storageKey"${match.groupValues[2]}"""
            },
        ),
        ChunkRule(
            id = "AkiraPatchesSettings.signInLogoutFilter",
            prefilter = { it.contains("HAPTICS_ENABLED_PREFIX") && it.contains("localStorage.clear") },
            regex = SIGNIN_LOGOUT_FILTER_REGEX,
            transform = { match ->
                """${match.groupValues[1]}||${match.groupValues[2]}==="$storageKey"${match.groupValues[3]}"""
            },
        ),
    )
}

internal fun akiraSettingsModalPostProcessor(
    menuTitle: String = "Akira patches",
): ChunkPostProcessor = ChunkPostProcessor { chunks, modifiedKeys, registeredToggles, hitsByRule ->
    val targetEntry = chunks.entries.firstOrNull { (_, text) ->
        text.contains("redirectWebToPathfinderBilling") &&
            text.contains("FullPageModal") &&
            SETTINGS_HEADER_REGEX.containsMatchIn(text)
    }?.key ?: throw PatchException("Could not find Profile Settings chunk in $CHUNKS_PREFIX.")

    var content = chunks.getValue(targetEntry)
    val shortName = targetEntry.substringAfterLast('/')
    val escapedTitle = AkiraRuntime.jsEscape(menuTitle)

    val switchFn = SWITCH_FN_REGEX.find(content)?.groupValues?.get(1)
        ?: throw PatchException("Could not find toggle switch component in $targetEntry.")
    val modalMod = FULL_PAGE_MODAL_REGEX.find(content)?.groupValues?.get(1)
        ?: throw PatchException("Could not find FullPageModal import in $targetEntry.")
    val headerMatch = SETTINGS_HEADER_REGEX.find(content)
        ?: throw PatchException("Could not find Settings component header in $targetEntry.")
    val reactMod = headerMatch.groupValues[3]
    val hapticsMod = headerMatch.groupValues[4]

    // Referentially stable empty snapshot prevents useSyncExternalStore tear/loop if bootstrap hasn't run.
    val stateHookCode =
        """let __akiraEmpty={},""" +
            """__akiraRt=globalThis.${AkiraRuntime.HELPER_GLOBAL}||{g:(k,f)=>f,s:()=>{},r:()=>{},snap:()=>__akiraEmpty,sub:()=>()=>{},def:()=>!0},""" +
            """[__akiraOpen,__setAkiraOpen]=(0,$reactMod.useState)(!1),""" +
            """[__akiraDirty,__setAkiraDirty]=(0,$reactMod.useState)(!1),""" +
            """__akiraCfg=(0,$reactMod.useSyncExternalStore)(__akiraRt.sub,__akiraRt.snap,__akiraRt.snap),""" +
            """__akiraMaster="boolean"==typeof __akiraCfg.__enabled?__akiraCfg.__enabled:__akiraRt.def(),""" +
            """__akiraSave=__next=>{__akiraRt.s(__next),__setAkiraDirty(!0);try{(0,$hapticsMod.getHapticsEnabled)()&&(0,$hapticsMod.selectionHaptic)()}catch{}},""" +
            """__akiraReset=()=>{Object.keys(__akiraCfg).length>0&&__akiraSave({})};"""

    content = content.replaceRange(
        headerMatch.range,
        "${headerMatch.groupValues[1]}$stateHookCode${headerMatch.groupValues[2]}",
    )

    val billingMatch = BILLING_BUTTON_REGEX.find(content)
        ?: throw PatchException("Could not find Billing button in $targetEntry.")
    val jsxMod = billingMatch.groupValues[2]
    val btnClass = billingMatch.groupValues[3]
    val btnStyle = billingMatch.groupValues[4]
    val titleClass = billingMatch.groupValues[5]
    val iconMod = billingMatch.groupValues[6]

    val akiraButtonJs =
        """,(0,$jsxMod.jsxs)("button",{type:"button",onClick:()=>__setAkiraOpen(!0),className:$btnClass,style:$btnStyle,children:[(0,$jsxMod.jsx)("span",{className:$titleClass,children:"$escapedTitle"}),(0,$jsxMod.jsx)($iconMod.ChevronRightIcon,{})]})"""

    content = content.replaceRange(
        billingMatch.range,
        "${billingMatch.groupValues[1]}$akiraButtonJs",
    )

    val footerMatch = VERSION_FOOTER_REGEX.find(content)
        ?: throw PatchException("Could not find Settings version footer in $targetEntry.")

    val helperClass = "max-w-[275px] font-mono text-sm font-normal leading-[19.6px] text-[color:var(--profile-settings-helper-text)]"
    val sectionsJs = buildGroupedSectionsJs(registeredToggles)
    val itemsRenderJs = if (registeredToggles.isEmpty()) {
        """(0,$jsxMod.jsx)("p",{className:"$helperClass",children:"No runtime-toggleable JS patches are included in this APK build."})"""
    } else {
        """(0,$jsxMod.jsx)("div",{className:"w-full flex flex-col gap-6",children:$sectionsJs.map(__sec=>(0,$jsxMod.jsxs)("div",{className:"w-full flex flex-col gap-4",children:[(0,$jsxMod.jsx)("p",{className:"font-pixel text-[10px] uppercase leading-none tracking-[0.28px] text-[color:var(--profile-settings-helper-text)]",children:__sec.cat}),(0,$jsxMod.jsx)("div",{className:"w-full flex flex-col gap-5",children:__sec.items.map(__p=>(0,$jsxMod.jsxs)("div",{className:"w-full flex items-start justify-between gap-4",children:[(0,$jsxMod.jsxs)("div",{className:"flex-1 flex flex-col gap-2",children:[(0,$jsxMod.jsxs)("span",{className:$titleClass,children:[__p.title,__p.reload&&(0,$jsxMod.jsx)("span",{className:"ml-1.5 font-mono text-xs font-normal text-[color:var(--profile-settings-helper-text)]",children:"(reload)"})]}),(0,$jsxMod.jsx)("p",{className:"$helperClass",children:__p.desc})]}),(0,$jsxMod.jsx)($switchFn,{checked:"boolean"==typeof __akiraCfg[__p.key]?__akiraCfg[__p.key]:__p.def,disabled:!__akiraMaster,onCheckedChange:__v=>__akiraSave({...__akiraCfg,[__p.key]:__v}),ariaLabel:__p.title})]},__p.key))})]},__sec.cat))})"""
    }

    val modalJs =
        """,__akiraOpen&&(0,$jsxMod.jsx)($modalMod.FullPageModal,{title:"$escapedTitle",onClose:()=>__setAkiraOpen(!1),contentClassName:"overflow-y-hidden pb-0",children:(0,$jsxMod.jsx)("div",{className:"flex h-full min-h-0 flex-1 flex-col",children:(0,$jsxMod.jsx)("div",{className:"flex min-h-0 flex-1 touch-pan-y flex-col overflow-y-auto overscroll-contain px-6 pb-10 pt-6 [-webkit-overflow-scrolling:touch]",children:(0,$jsxMod.jsxs)("div",{className:"w-full flex flex-col gap-6",children:[(0,$jsxMod.jsxs)("div",{className:"w-full flex items-start justify-between gap-4 bg-[color:var(--base-bg-card)] p-4",style:$btnStyle,children:[(0,$jsxMod.jsxs)("div",{className:"flex-1 flex flex-col gap-2",children:[(0,$jsxMod.jsx)("span",{className:$titleClass,children:"Enable $escapedTitle"}),(0,$jsxMod.jsx)("p",{className:"$helperClass",children:"Master switch for all runtime patches"})]}),(0,$jsxMod.jsx)($switchFn,{checked:__akiraMaster,onCheckedChange:__v=>__akiraSave({...__akiraCfg,__enabled:__v}),ariaLabel:"Enable $escapedTitle"})]}),$itemsRenderJs,(0,$jsxMod.jsxs)("div",{className:"w-full flex flex-col gap-3 pt-2",children:[__akiraDirty&&(0,$jsxMod.jsx)("p",{className:"font-mono text-xs font-medium leading-5 text-[color:var(--base-text-primary)]",children:"Changes saved. Tap Apply & reload so cached screens update."}),(0,$jsxMod.jsx)("p",{className:"font-mono text-xs leading-5 text-[color:var(--profile-settings-helper-text)]",children:"APK-level patches (telemetry, MicroG-RE, Pairip) are applied at build time. Settings persist across sign-out."}),(0,$jsxMod.jsxs)("div",{className:"grid w-full grid-cols-2 gap-3",children:[(0,$jsxMod.jsx)("button",{type:"button",onClick:__akiraReset,className:"h-11 w-full border-2 border-[color:var(--profile-settings-option-border)] bg-[color:var(--base-bg-card)] px-3 font-pixel text-[10px] uppercase leading-none tracking-[0.28px] text-[color:var(--base-text-primary)]",children:"Reset defaults"}),(0,$jsxMod.jsx)("button",{type:"button",onClick:()=>window.location.reload(),className:"h-11 w-full border-2 border-[color:var(--profile-settings-option-border)] bg-[color:var(--base-text-primary)] px-3 font-pixel text-[10px] uppercase leading-none tracking-[0.28px] text-[color:var(--base-bg-card)]",children:"Apply & reload"})]})]})]})})})})"""

    content = content.replaceRange(
        footerMatch.range,
        "${footerMatch.groupValues[1]}$modalJs",
    )

    chunks[targetEntry] = content
    modifiedKeys.add(targetEntry)
    hitsByRule["AkiraPatchesSettings.settingsModal"] = mutableListOf(shortName)
}

@Suppress("unused")
val akiraPatchesSettingsPatch = patch(
    name = "Akira patches menu",
    description = "Adds an \"Akira patches\" menu in Profile -> Settings matching the app UI to toggle installed JS patches (Unlimited energy, Unlock curriculum map, Copy code button, Quiz study helper, Bypass forced updates, Hide upgrade prompts, Skip onboarding tours, Unlock Lynx Advent calendar, Enable developer tools, Fast startup, Disable push notification prompts) on/off at runtime.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_W3SCHOOLS)
    category(CATEGORY_INTERFACE)

    val startEnabled by booleanOption(
        key = "startEnabled",
        default = true,
        title = "Start with patches enabled",
        description = "Initial state of the master switch on first launch. Set to false to boot with runtime patches disabled until turned on inside Settings.",
    )

    val menuTitle by stringOption(
        key = "menuTitle",
        default = "Akira patches",
        title = "Menu title",
        description = "Label displayed on the Settings row and modal header (1-32 characters).",
        validator = { isValidMenuTitle(it) },
    )

    dependsOn(pairipLicenseBypassPatch, jsChunkWorkspacePatch)

    execute {
        val initialMaster = startEnabled ?: true
        val resolvedTitle = menuTitle?.trim()?.takeIf { it.isNotEmpty() } ?: "Akira patches"

        JsChunkWorkspace.configureRuntime(startEnabled = initialMaster)
        JsChunkWorkspace.registerRules(akiraLogoutPreserveRules())
        JsChunkWorkspace.registerPostProcessor(akiraSettingsModalPostProcessor(resolvedTitle))
    }
}
