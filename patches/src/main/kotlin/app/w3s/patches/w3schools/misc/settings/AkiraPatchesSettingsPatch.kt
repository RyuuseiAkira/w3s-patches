// patches/src/main/kotlin/app/w3s/patches/w3schools/misc/settings/AkiraPatchesSettingsPatch.kt
package app.w3s.patches.w3schools.misc.settings

import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.listApkEntries
import app.morphe.patcher.patch.patch
import app.morphe.patcher.patch.resourceFile
import app.w3s.patches.w3schools.misc.pairip.pairipLicenseBypassPatch
import app.w3s.patches.w3schools.shared.AkiraRuntime
import app.w3s.patches.w3schools.shared.AkiraToggleSpec
import app.w3s.patches.w3schools.shared.Constants.CATEGORY_INTERFACE
import app.w3s.patches.w3schools.shared.Constants.CHUNKS_PREFIX
import app.w3s.patches.w3schools.shared.Constants.COMPATIBILITY_W3SCHOOLS
import app.w3s.patches.w3schools.shared.Constants.IDENT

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

private fun jsEscape(value: String): String =
    value.replace("\\", "\\\\").replace("\"", "\\\"")

private fun buildPatchListJs(specs: List<AkiraToggleSpec>): String =
    specs.joinToString(prefix = "[", postfix = "]") { spec ->
        """{key:"${jsEscape(spec.key)}",title:"${jsEscape(spec.title)}",desc:"${jsEscape(spec.description)}"}"""
    }

@Suppress("unused")
val akiraPatchesSettingsPatch = patch(
    name = "Akira patches menu",
    description = "Adds an \"Akira patches\" menu in Profile -> Settings matching the app UI to toggle installed JS patches (Unlimited energy, Unlock curriculum map, Bypass forced updates, Hide upgrade prompts, Enable developer tools, Fast startup, Disable push notification prompts) on/off at runtime.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_W3SCHOOLS)
    category(CATEGORY_INTERFACE)

    dependsOn(pairipLicenseBypassPatch)

    finalize {
        val chunkEntries = listApkEntries(CHUNKS_PREFIX).filter { it.endsWith(".js") }
        val installedKeys = mutableSetOf<String>()
        var settingsEntry: String? = null
        val storageKey = AkiraRuntime.STORAGE_KEY

        for (entry in chunkEntries) {
            val file = resourceFile(entry)
            var content = file.readText()
            var changed = false

            if (content.contains(AkiraRuntime.HELPER_GLOBAL)) {
                for (spec in AkiraRuntime.TOGGLE_SPECS) {
                    if (content.contains("\"${spec.key}\"")) {
                        installedKeys.add(spec.key)
                    }
                }
            }

            // Preserve w3s-akira-patches across sign-out localStorage.clear() routines.
            if (content.contains("HAPTICS_ENABLED_PREFIX") && content.contains("localStorage.clear")) {
                LOGOUT_PRESERVE_ARRAY_REGEX.find(content)?.let { match ->
                    content = content.replaceRange(
                        match.range,
                        """${match.groupValues[1]},"$storageKey"${match.groupValues[2]}""",
                    )
                    changed = true
                }
                SIGNIN_LOGOUT_FILTER_REGEX.find(content)?.let { match ->
                    content = content.replaceRange(
                        match.range,
                        """${match.groupValues[1]}||${match.groupValues[2]}==="$storageKey"${match.groupValues[3]}""",
                    )
                    changed = true
                }
            }

            if (changed) {
                file.writeText(content)
            }

            if (
                settingsEntry == null &&
                content.contains("redirectWebToPathfinderBilling") &&
                content.contains("FullPageModal") &&
                SETTINGS_HEADER_REGEX.containsMatchIn(content)
            ) {
                settingsEntry = entry
            }
        }

        val targetEntry = settingsEntry
            ?: throw PatchException("Could not find Profile Settings chunk in $CHUNKS_PREFIX.")

        val file = resourceFile(targetEntry)
        var content = file.readText()

        val switchFn = SWITCH_FN_REGEX.find(content)?.groupValues?.get(1)
            ?: throw PatchException("Could not find toggle switch component in $targetEntry.")
        val modalMod = FULL_PAGE_MODAL_REGEX.find(content)?.groupValues?.get(1)
            ?: throw PatchException("Could not find FullPageModal import in $targetEntry.")
        val headerMatch = SETTINGS_HEADER_REGEX.find(content)
            ?: throw PatchException("Could not find Settings component header in $targetEntry.")
        val reactMod = headerMatch.groupValues[3]
        val hapticsMod = headerMatch.groupValues[4]

        val activeSpecs = AkiraRuntime.TOGGLE_SPECS.filter { it.key in installedKeys }
        val patchItemsJs = buildPatchListJs(activeSpecs)

        val stateHookCode =
            """let[__akiraOpen,__setAkiraOpen]=(0,$reactMod.useState)(!1),""" +
                """[__akiraDirty,__setAkiraDirty]=(0,$reactMod.useState)(!1),""" +
                """[__akiraCfg,__setAkiraCfg]=(0,$reactMod.useState)(()=>{try{return JSON.parse(localStorage.getItem("$storageKey")||"{}")}catch{return{}}}),""" +
                """__akiraMaster=!1!==__akiraCfg.__enabled,""" +
                """__akiraSave=__next=>{__setAkiraCfg(__next),__setAkiraDirty(!0);try{localStorage.setItem("$storageKey",JSON.stringify(__next))}catch{}try{(0,$hapticsMod.getHapticsEnabled)()&&(0,$hapticsMod.selectionHaptic)()}catch{}};"""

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
            """,(0,$jsxMod.jsxs)("button",{type:"button",onClick:()=>__setAkiraOpen(!0),className:$btnClass,style:$btnStyle,children:[(0,$jsxMod.jsx)("span",{className:$titleClass,children:"Akira patches"}),(0,$jsxMod.jsx)($iconMod.ChevronRightIcon,{})]})"""

        content = content.replaceRange(
            billingMatch.range,
            "${billingMatch.groupValues[1]}$akiraButtonJs",
        )

        val footerMatch = VERSION_FOOTER_REGEX.find(content)
            ?: throw PatchException("Could not find Settings version footer in $targetEntry.")

        val helperClass = "max-w-[275px] font-mono text-sm font-normal leading-[19.6px] text-[color:var(--profile-settings-helper-text)]"
        val itemsRenderJs = if (activeSpecs.isEmpty()) {
            """(0,$jsxMod.jsx)("p",{className:"$helperClass",children:"No runtime-toggleable JS patches are included in this APK build."})"""
        } else {
            """(0,$jsxMod.jsx)("div",{className:"w-full flex flex-col gap-5",children:$patchItemsJs.map(__p=>(0,$jsxMod.jsxs)("div",{className:"w-full flex items-start justify-between gap-4",children:[(0,$jsxMod.jsxs)("div",{className:"flex-1 flex flex-col gap-2",children:[(0,$jsxMod.jsx)("span",{className:$titleClass,children:__p.title}),(0,$jsxMod.jsx)("p",{className:"$helperClass",children:__p.desc})]}),(0,$jsxMod.jsx)($switchFn,{checked:!1!==__akiraCfg[__p.key],disabled:!__akiraMaster,onCheckedChange:__v=>__akiraSave({...__akiraCfg,[__p.key]:__v}),ariaLabel:__p.title})]},__p.key))})"""
        }

        val modalJs =
            """,__akiraOpen&&(0,$jsxMod.jsx)($modalMod.FullPageModal,{title:"Akira patches",onClose:()=>__setAkiraOpen(!1),contentClassName:"overflow-y-hidden pb-0",children:(0,$jsxMod.jsx)("div",{className:"flex h-full min-h-0 flex-1 flex-col",children:(0,$jsxMod.jsx)("div",{className:"flex min-h-0 flex-1 touch-pan-y flex-col overflow-y-auto overscroll-contain px-6 pb-10 pt-6 [-webkit-overflow-scrolling:touch]",children:(0,$jsxMod.jsxs)("div",{className:"w-full flex flex-col gap-6",children:[(0,$jsxMod.jsxs)("div",{className:"w-full flex items-start justify-between gap-4 bg-[color:var(--base-bg-card)] p-4",style:$btnStyle,children:[(0,$jsxMod.jsxs)("div",{className:"flex-1 flex flex-col gap-2",children:[(0,$jsxMod.jsx)("span",{className:$titleClass,children:"Enable Akira patches"}),(0,$jsxMod.jsx)("p",{className:"$helperClass",children:"Master switch for all runtime patches"})]}),(0,$jsxMod.jsx)($switchFn,{checked:__akiraMaster,onCheckedChange:__v=>__akiraSave({...__akiraCfg,__enabled:__v}),ariaLabel:"Enable Akira patches"})]}),$itemsRenderJs,(0,$jsxMod.jsxs)("div",{className:"w-full flex flex-col gap-3 pt-2",children:[__akiraDirty&&(0,$jsxMod.jsx)("p",{className:"font-mono text-xs font-medium leading-5 text-[color:var(--base-text-primary)]",children:"Changes saved. Tap Apply & reload so cached screens update."}),(0,$jsxMod.jsx)("p",{className:"font-mono text-xs leading-5 text-[color:var(--profile-settings-helper-text)]",children:"APK-level patches (telemetry, MicroG-RE, Pairip) are applied at build time. Settings persist across sign-out."}),(0,$jsxMod.jsxs)("div",{className:"grid w-full grid-cols-2 gap-3",children:[(0,$jsxMod.jsx)("button",{type:"button",onClick:()=>__akiraSave({}),className:"h-11 w-full border-2 border-[color:var(--profile-settings-option-border)] bg-[color:var(--base-bg-card)] px-3 font-pixel text-[10px] uppercase leading-none tracking-[0.28px] text-[color:var(--base-text-primary)]",children:"Reset defaults"}),(0,$jsxMod.jsx)("button",{type:"button",onClick:()=>window.location.reload(),className:"h-11 w-full border-2 border-[color:var(--profile-settings-option-border)] bg-[color:var(--base-text-primary)] px-3 font-pixel text-[10px] uppercase leading-none tracking-[0.28px] text-[color:var(--base-bg-card)]",children:"Apply & reload"})]})]})]})})})})"""

        content = content.replaceRange(
            footerMatch.range,
            "${footerMatch.groupValues[1]}$modalJs",
        )

        file.writeText(content)
    }
}
