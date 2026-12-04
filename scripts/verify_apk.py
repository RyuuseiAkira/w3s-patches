#!/usr/bin/env python3
"""
Local APK / APKS regression verifier for W3Schools Morphe patches.

Reads every regex directly from the Kotlin patch sources, applies all JS chunk
replacements (including Akira patches runtime toggles and finalize UI injection)
against an extracted base.apk or split .apks archive, validates every modified
chunk's JavaScript syntax and __w3sAkira toggle semantics with Node vm, checks
required Dalvik DEX method and string anchors, and audits release git tags/notes.

Usage:
    python scripts/verify_apk.py <path-to-base.apk-or-bundle.apks>
"""

import io
import json
import re
import struct
import subprocess
import sys
import tempfile
import zipfile
from pathlib import Path

ROOT_DIR = Path(__file__).resolve().parent.parent
CHUNKS_PREFIX = "assets/public/_next/static/chunks/"

JS_PATCH_FILES = {
    "UnlimitedEnergyPatch.kt": "patches/src/main/kotlin/app/w3s/patches/w3schools/energy/UnlimitedEnergyPatch.kt",
    "UnlockCurriculumMapPatch.kt": "patches/src/main/kotlin/app/w3s/patches/w3schools/curriculum/UnlockCurriculumMapPatch.kt",
    "BypassForcedUpdatesPatch.kt": "patches/src/main/kotlin/app/w3s/patches/w3schools/misc/update/BypassForcedUpdatesPatch.kt",
    "HideUpgradePromptsPatch.kt": "patches/src/main/kotlin/app/w3s/patches/w3schools/misc/ui/HideUpgradePromptsPatch.kt",
    "EnableDeveloperToolsPatch.kt": "patches/src/main/kotlin/app/w3s/patches/w3schools/misc/debug/EnableDeveloperToolsPatch.kt",
    "FastStartupPatch.kt": "patches/src/main/kotlin/app/w3s/patches/w3schools/misc/startup/FastStartupPatch.kt",
    "DisablePushPromptsPatch.kt": "patches/src/main/kotlin/app/w3s/patches/w3schools/misc/notifications/DisablePushPromptsPatch.kt",
    "AkiraPatchesSettingsPatch.kt": "patches/src/main/kotlin/app/w3s/patches/w3schools/misc/settings/AkiraPatchesSettingsPatch.kt",
}

AKIRA_TOGGLE_SPECS = [
    ("unlimitedEnergy", "Unlimited energy", "Bypass lesson energy drain and show unlimited infinity icons"),
    ("unlockCurriculum", "Unlock curriculum map", "Unlock sequential lessons, exercises, checkpoints, and milestones"),
    ("bypassForcedUpdates", "Bypass forced updates", "Skip remote minimumClientBuild lockouts and review prompts"),
    ("hideUpgradePrompts", "Hide upgrade prompts", "Hide Explore plans and Go unlimited upsell banners"),
    ("enableDevTools", "Developer tools", "Show Billing Debug and Developer Console in Settings"),
    ("fastStartup", "Fast startup", "Boot from cached app config and refresh in the background"),
    ("disablePushPrompts", "Disable push prompts", "Suppress startup push permission prompts and token uploads"),
]

REQUIRED_DEX_METHODS = [
    ("Lcom/pairip/licensecheck/LicenseClient;", "checkLicense", "(Landroid/content/Context;)V"),
    ("Lcom/getcapacitor/CapConfig;", "isWebContentsDebuggingEnabled", "()Z"),
    ("Lcom/facebook/FacebookSdk;", "getAutoLogAppEventsEnabled", "()Z"),
    ("Lcom/facebook/appevents/AppEventsManager;", "start", "()V"),
    (
        "Lcom/revenuecat/purchases/common/diagnostics/DiagnosticsTracker;",
        "trackEvent",
        "(Lcom/revenuecat/purchases/common/diagnostics/DiagnosticsEntry;)V",
    ),
    (
        "Lcom/revenuecat/purchases/common/events/EventsManager;",
        "track",
        "(Lcom/revenuecat/purchases/common/events/FeatureEvent;)V",
    ),
    (
        "Landroidx/credentials/CredentialProviderFactory;",
        "tryCreatePostUProvider",
        "()Landroidx/credentials/CredentialProvider;",
    ),
]

REQUIRED_DEX_STRINGS = [
    b"GooglePlayServicesUtil",
    b"GooglePlayServices not available due to error ",
]


def akira_enabled_expr(key: str, default_enabled: bool = True) -> str:
    def_js = "!0" if default_enabled else "!1"
    return (
        '(globalThis.__w3sAkira??=(function(k,d){try{'
        'var o=JSON.parse(localStorage.getItem("w3s-akira-patches")||"{}");'
        'return!1===o.__enabled?!1:"boolean"==typeof o[k]?o[k]:d'
        f'}}catch(e){{return d}}}}))("{key}",{def_js})'
    )


CONSTANTS_KT = "patches/src/main/kotlin/app/w3s/patches/w3schools/shared/Constants.kt"


def load_shared_ident() -> str:
    src = (ROOT_DIR / CONSTANTS_KT).read_text(encoding="utf-8")
    q3 = '"""'
    m = re.search(rf"const val IDENT = {q3}(.*){q3}", src)
    if not m:
        raise ValueError(f"Could not load IDENT from {CONSTANTS_KT}")
    return m.group(1).replace("${'$'}", "$")


def load_kotlin_regexes(rel_path: str, shared_ident: str) -> dict[str, re.Pattern[str]]:
    src = (ROOT_DIR / rel_path).read_text(encoding="utf-8")
    q3 = '"""'
    ident_match = re.search(rf"private const val IDENT = {q3}(.*){q3}", src)
    ident = ident_match.group(1).replace("${'$'}", "$") if ident_match else shared_ident
    out: dict[str, re.Pattern[str]] = {}
    for m in re.finditer(r"private val (\w+) = Regex\(", src):
        rest = src[m.end() :]
        end = re.search(r"\r?\n\)", rest)
        if not end:
            raise ValueError(f"Missing closing ) for {m.group(1)} in {rel_path}")
        body = rest[: end.start()]
        parts = []
        for lm in re.finditer(rf"{q3}([\s\S]*?){q3}", body):
            part = lm.group(1).replace("${'$'}", "$")
            if ident:
                part = part.replace("$IDENT", ident)
            parts.append(part)
        if not parts:
            raise ValueError(f"Empty Regex body for {m.group(1)} in {rel_path}")
        out[m.group(1)] = re.compile("".join(parts))
    return out


def replace_match(text: str, match: re.Match[str], replacement: str) -> str:
    return text[: match.start()] + replacement + text[match.end() :]


def iter_dex_methods(dex_bytes: bytes) -> set[tuple[str, str, str]]:
    _, string_ids_off = struct.unpack_from("<II", dex_bytes, 56)
    _, type_ids_off = struct.unpack_from("<II", dex_bytes, 64)
    _, proto_ids_off = struct.unpack_from("<II", dex_bytes, 72)
    method_ids_size, method_ids_off = struct.unpack_from("<II", dex_bytes, 88)

    def read_uleb128(off: int) -> tuple[int, int]:
        res = 0
        shift = 0
        while True:
            b = dex_bytes[off]
            off += 1
            res |= (b & 0x7F) << shift
            if not (b & 0x80):
                return res, off
            shift += 7

    str_cache: dict[int, str] = {}

    def get_str(idx: int) -> str:
        if idx in str_cache:
            return str_cache[idx]
        off = struct.unpack_from("<I", dex_bytes, string_ids_off + idx * 4)[0]
        _, off = read_uleb128(off)
        end = dex_bytes.index(0, off)
        val = dex_bytes[off:end].decode("utf-8", "replace")
        str_cache[idx] = val
        return val

    def get_type(idx: int) -> str:
        return get_str(struct.unpack_from("<I", dex_bytes, type_ids_off + idx * 4)[0])

    def get_proto(idx: int) -> str:
        _, ret_idx, params_off = struct.unpack_from("<III", dex_bytes, proto_ids_off + idx * 12)
        params = []
        if params_off:
            sz = struct.unpack_from("<I", dex_bytes, params_off)[0]
            for i in range(sz):
                params.append(get_type(struct.unpack_from("<H", dex_bytes, params_off + 4 + i * 2)[0]))
        return f"({''.join(params)}){get_type(ret_idx)}"

    methods: set[tuple[str, str, str]] = set()
    for i in range(method_ids_size):
        cls_idx, proto_idx, name_idx = struct.unpack_from("<HHI", dex_bytes, method_ids_off + i * 8)
        cls_name = get_type(cls_idx)
        method_name = get_str(name_idx)
        if cls_name.startswith(("Lcom/pairip/", "Lcom/getcapacitor/", "Lcom/facebook/", "Lcom/revenuecat/", "Landroidx/credentials/")):
            methods.add((cls_name, method_name, get_proto(proto_idx)))
    return methods


def load_base_apk(target_path: Path) -> bytes:
    with zipfile.ZipFile(target_path) as zf:
        names = zf.namelist()
        if "classes.dex" in names or any(n.startswith(CHUNKS_PREFIX) for n in names):
            return target_path.read_bytes()
        base_candidates = [n for n in names if n == "base.apk" or n.endswith("/base.apk")]
        if not base_candidates:
            raise FileNotFoundError(f"No base.apk or classes.dex found inside {target_path}")
        return zf.read(base_candidates[0])


def run_js_syntax_and_runtime_check(patched_chunks: dict[str, str]) -> list[str]:
    if not patched_chunks:
        return ["No JS chunks were modified."]
    expr = akira_enabled_expr("unlimitedEnergy")
    with tempfile.TemporaryDirectory(prefix="w3s_verify_") as tmp:
        tmp_dir = Path(tmp)
        for name, content in patched_chunks.items():
            (tmp_dir / name).write_text(content, encoding="utf-8")
        node_script = (
            "const assert = require('node:assert'), fs = require('node:fs'), path = require('node:path'), vm = require('node:vm');"
            f"const dir = {tmp_dir.as_posix()!r};"
            "for (const f of fs.readdirSync(dir).sort()) {"
            "  new vm.Script(fs.readFileSync(path.join(dir, f), 'utf8'), { filename: f });"
            "}"
            "let store = {};"
            "const sandbox = { localStorage: { getItem: k => (k in store ? store[k] : null) } };"
            "sandbox.globalThis = sandbox;"
            f"assert.strictEqual(vm.runInNewContext({expr!r}, sandbox), true);"
            "store['w3s-akira-patches'] = JSON.stringify({ unlimitedEnergy: false, unlockCurriculum: true });"
            "assert.strictEqual(sandbox.__w3sAkira('unlimitedEnergy', true), false);"
            "assert.strictEqual(sandbox.__w3sAkira('unlockCurriculum', true), true);"
            "store['w3s-akira-patches'] = JSON.stringify({ __enabled: false, unlimitedEnergy: true });"
            "assert.strictEqual(sandbox.__w3sAkira('unlimitedEnergy', true), false);"
            "store['w3s-akira-patches'] = '{bad-json';"
            "assert.strictEqual(sandbox.__w3sAkira('unlimitedEnergy', true), true);"
        )
        proc = subprocess.run(["node", "-e", node_script], capture_output=True, text=True)
        if proc.returncode != 0:
            return [f"Node vm.Script/runtime check failed:\n{proc.stderr.strip() or proc.stdout.strip()}"]
    return []


def check_release_tags() -> list[str]:
    if not (ROOT_DIR / ".git").exists():
        return []
    errors: list[str] = []
    print("\n[Release Tag Audit]")

    unmerged = subprocess.run(
        ["git", "-C", str(ROOT_DIR), "tag", "--no-merged", "HEAD"],
        capture_output=True,
        text=True,
        check=True,
    ).stdout.splitlines()
    orphans = [t.strip() for t in unmerged if re.match(r"^v\d+\.\d+\.\d+", t.strip())]
    if orphans:
        for tag in orphans:
            print(f"  MISS orphaned unmerged release tag: {tag}")
            errors.append(
                f"Orphaned release tag not reachable from HEAD: {tag} (semantic-release will collide with it)"
            )
    else:
        print("  OK   no orphaned unmerged release tags")

    merged_dev = subprocess.run(
        ["git", "-C", str(ROOT_DIR), "tag", "--merged", "HEAD", "--sort=-v:refname"],
        capture_output=True,
        text=True,
        check=True,
    ).stdout.splitlines()
    latest_dev = next((t.strip() for t in merged_dev if re.match(r"^v\d+\.\d+\.\d+-dev\.\d+$", t.strip())), None)
    if latest_dev:
        note_ref = f"refs/notes/semantic-release-{latest_dev}"
        has_note = (
            subprocess.run(
                ["git", "-C", str(ROOT_DIR), "show-ref", "--verify", "--quiet", note_ref],
                capture_output=True,
            ).returncode
            == 0
        )
        if has_note:
            note_res = subprocess.run(
                ["git", "-C", str(ROOT_DIR), "notes", f"--ref={note_ref}", "show", latest_dev],
                capture_output=True,
                text=True,
            )
            if note_res.returncode != 0:
                print(f"  MISS {note_ref} does not point at {latest_dev}")
                errors.append(f"Channel note {note_ref} does not match tag {latest_dev}")
            else:
                try:
                    parsed = json.loads(note_res.stdout)
                    if not (isinstance(parsed, dict) and isinstance(parsed.get("channels"), list)):
                        raise ValueError("missing channels list")
                    print(f"  OK   {note_ref} valid JSON ({parsed['channels']})")
                except Exception as exc:
                    print(f"  MISS malformed JSON in {note_ref}: {note_res.stdout.strip()!r}")
                    errors.append(f"Malformed channel note JSON in {note_ref}: {exc}")
        else:
            print(f"  SKIP {note_ref} not fetched locally")

    return errors


def verify(target_path: Path) -> int:
    shared_ident = load_shared_ident()
    rx_by_patch = {name: load_kotlin_regexes(rel, shared_ident) for name, rel in JS_PATCH_FILES.items()}
    base_bytes = load_base_apk(target_path)

    hits: dict[str, list[str]] = {
        f"{patch}.{rx}": []
        for patch, rxs in rx_by_patch.items()
        for rx in rxs
    }
    patched_chunks: dict[str, str] = {}
    all_chunks: dict[str, str] = {}

    with zipfile.ZipFile(io.BytesIO(base_bytes)) as base:
        chunk_entries = sorted(n for n in base.namelist() if n.startswith(CHUNKS_PREFIX) and n.endswith(".js"))
        dex_entries = sorted(n for n in base.namelist() if n.endswith(".dex"))

        for entry in chunk_entries:
            name = entry.rsplit("/", 1)[-1]
            content = base.read(entry).decode("utf-8", "replace")
            changed = False

            # UnlimitedEnergyPatch
            rx_ue = rx_by_patch["UnlimitedEnergyPatch.kt"]
            en_ue = akira_enabled_expr("unlimitedEnergy")
            if "/competency-api/user-energy" in content:
                mg = rx_ue["GET_ENERGY_REGEX"].search(content)
                if mg:
                    snap = f"{mg.group(3)}({{totalEnergy:3,currentEnergy:3,nextRechargeAt:null,rechargeIntervalMinutes:480}})"
                    content = replace_match(content, mg, f"{mg.group(1)}if({en_ue})return {snap};{mg.group(2)}")
                    hits["UnlimitedEnergyPatch.kt.GET_ENERGY_REGEX"].append(name)
                    changed = True
                mc = rx_ue["CONSUME_ENERGY_REGEX"].search(content)
                if mc:
                    snap = f"{mc.group(3)}({{totalEnergy:3,currentEnergy:3,nextRechargeAt:null,rechargeIntervalMinutes:480}})"
                    content = replace_match(
                        content,
                        mc,
                        f"{mc.group(1)}if({en_ue})return{{success:!0,snapshot:{snap}}};{mc.group(2)}",
                    )
                    hits["UnlimitedEnergyPatch.kt.CONSUME_ENERGY_REGEX"].append(name)
                    changed = True

            if "Get unlimited energy!" in content:
                mp = rx_ue["ENERGY_PAGE_REGEX"].search(content)
                if mp:
                    content = replace_match(
                        content,
                        mp,
                        f"{mp.group(1)}(!{en_ue}&&{mp.group(3)}){mp.group(4)}(!{en_ue}&&{mp.group(2)})",
                    )
                    hits["UnlimitedEnergyPatch.kt.ENERGY_PAGE_REGEX"].append(name)
                    changed = True

            if "EnergyTopBarBatteryIcon" in content:
                mt = rx_ue["TOPBAR_ENERGY_REGEX"].search(content)
                if mt:
                    content = replace_match(
                        content,
                        mt,
                        f'key:"energy",label:"Energy",href:"/energy",icon:{en_ue}?{mt.group(3)}:({mt.group(1)}),value:{en_ue}?{mt.group(5)}:({mt.group(4)})',
                    )
                    hits["UnlimitedEnergyPatch.kt.TOPBAR_ENERGY_REGEX"].append(name)
                    changed = True
                mh = rx_ue["CURRICULUM_HEADER_ENERGY_REGEX"].search(content)
                if mh:
                    content = replace_match(content, mh, f"({en_ue}?{mh.group(1)}:({mh.group(0)}))")
                    hits["UnlimitedEnergyPatch.kt.CURRICULUM_HEADER_ENERGY_REGEX"].append(name)
                    changed = True

            if "Energy charges" in content:
                mpr = rx_ue["PROFILE_ENERGY_REGEX"].search(content)
                if mpr:
                    content = replace_match(content, mpr, f"{mpr.group(1)}({en_ue}?{mpr.group(3)}:({mpr.group(2)}))")
                    hits["UnlimitedEnergyPatch.kt.PROFILE_ENERGY_REGEX"].append(name)
                    changed = True

            # UnlockCurriculumMapPatch
            rx_uc = rx_by_patch["UnlockCurriculumMapPatch.kt"]
            en_uc = akira_enabled_expr("unlockCurriculum")
            if "resolveCurriculumAvailability" in content:
                ma = rx_uc["AVAILABILITY_REGEX"].search(content)
                if ma:
                    content = replace_match(content, ma, f"{ma.group(1)}({en_uc}||!{ma.group(2)}){ma.group(3)}")
                    hits["UnlockCurriculumMapPatch.kt.AVAILABILITY_REGEX"].append(name)
                    changed = True
            if "UNLOCK ALL ACTIVITIES" in content:
                mo = rx_uc["OVERVIEW_UPSELL_REGEX"].search(content)
                if mo:
                    content = replace_match(content, mo, f"{mo.group(1)}(!{en_uc}&&{mo.group(2)}){mo.group(3)}")
                    hits["UnlockCurriculumMapPatch.kt.OVERVIEW_UPSELL_REGEX"].append(name)
                    changed = True

            # BypassForcedUpdatesPatch
            rx_bu = rx_by_patch["BypassForcedUpdatesPatch.kt"]
            en_bu = akira_enabled_expr("bypassForcedUpdates")
            if "W3SAppUpdateProvider" in content:
                mu = rx_bu["MIN_CLIENT_BUILD_GATE_REGEX"].search(content)
                if mu:
                    content = replace_match(content, mu, f"!{en_bu}&&{mu.group(1)}&&{mu.group(2)}")
                    hits["BypassForcedUpdatesPatch.kt.MIN_CLIENT_BUILD_GATE_REGEX"].append(name)
                    changed = True
            if "prepareChapterReview" in content:
                mr = rx_bu["IN_APP_REVIEW_PREPARE_REGEX"].search(content)
                if mr:
                    content = replace_match(content, mr, f"{mr.group(1)}!{en_bu}&&{mr.group(2)}")
                    hits["BypassForcedUpdatesPatch.kt.IN_APP_REVIEW_PREPARE_REGEX"].append(name)
                    changed = True

            # HideUpgradePromptsPatch
            rx_hu = rx_by_patch["HideUpgradePromptsPatch.kt"]
            en_hu = akira_enabled_expr("hideUpgradePrompts")
            if "StreakDayCounter" in content and "freezeAvailable" in content:
                ms = rx_hu["STREAK_FREEZE_UPSELL_REGEX"].search(content)
                if ms:
                    content = replace_match(content, ms, f"{ms.group(1)}({en_hu}||{ms.group(2)}){ms.group(3)}")
                    hits["HideUpgradePromptsPatch.kt.STREAK_FREEZE_UPSELL_REGEX"].append(name)
                    changed = True
            if "Go unlimited" in content:
                md = rx_hu["DUEL_GO_UNLIMITED_REGEX"].search(content)
                if md:
                    content = replace_match(content, md, f"{md.group(1)}!{en_hu}&&{md.group(2)}{md.group(3)}")
                    hits["HideUpgradePromptsPatch.kt.DUEL_GO_UNLIMITED_REGEX"].append(name)
                    changed = True

            # EnableDeveloperToolsPatch
            rx_dt = rx_by_patch["EnableDeveloperToolsPatch.kt"]
            en_dt = akira_enabled_expr("enableDevTools")
            if "isDebugToolsEnv" in content:
                mdb = rx_dt["DEBUG_TOOLS_ENV_REGEX"].search(content)
                if mdb:
                    content = replace_match(
                        content,
                        mdb,
                        f"function {mdb.group(1)}({mdb.group(2)}){{return {en_dt}||{mdb.group(3)}}}",
                    )
                    hits["EnableDeveloperToolsPatch.kt.DEBUG_TOOLS_ENV_REGEX"].append(name)
                    changed = True

            # FastStartupPatch
            rx_fs = rx_by_patch["FastStartupPatch.kt"]
            en_fs = akira_enabled_expr("fastStartup")
            if "Fetching initial W3SConfig" in content:
                mfs = rx_fs["CONFIG_INIT_REGEX"].search(content)
                if mfs:
                    init_fn, base_v, load_base, api_v, fetch_api, cache_v, load_cache = (
                        mfs.group(i) for i in range(1, 8)
                    )
                    rep = (
                        f"async function {init_fn}(){{"
                        f"let {base_v}=await {load_base}();"
                        f"if({en_fs}){{let {cache_v}=await {load_cache}();if({cache_v})return {fetch_api}({base_v}),{cache_v}}}"
                        f"let {api_v}=await {fetch_api}({base_v});if({api_v})return {api_v};"
                        f"let {cache_v}=await {load_cache}();return {cache_v}||{base_v}}}"
                    )
                    content = replace_match(content, mfs, rep)
                    hits["FastStartupPatch.kt.CONFIG_INIT_REGEX"].append(name)
                    changed = True

            # DisablePushPromptsPatch
            rx_dp = rx_by_patch["DisablePushPromptsPatch.kt"]
            en_dp = akira_enabled_expr("disablePushPrompts")
            if "Requesting push notification permissions" in content:
                mdp = rx_dp["PUSH_PERMISSION_EFFECT_REGEX"].search(content)
                if mdp:
                    content = replace_match(content, mdp, f"{mdp.group(1)}if({en_dp})return;{mdp.group(2)}")
                    hits["DisablePushPromptsPatch.kt.PUSH_PERMISSION_EFFECT_REGEX"].append(name)
                    changed = True

            all_chunks[name] = content
            if changed:
                patched_chunks[name] = content

        # Simulate AkiraPatchesSettingsPatch finalize{}
        rx_ak = rx_by_patch["AkiraPatchesSettingsPatch.kt"]
        installed_keys = set()
        settings_name = None
        for name, content in list(all_chunks.items()):
            ak_changed = False
            if "__w3sAkira" in content:
                for key, _, _ in AKIRA_TOGGLE_SPECS:
                    if f'"{key}"' in content:
                        installed_keys.add(key)
            if "HAPTICS_ENABLED_PREFIX" in content and "localStorage.clear" in content:
                ml1 = rx_ak["LOGOUT_PRESERVE_ARRAY_REGEX"].search(content)
                if ml1:
                    content = replace_match(content, ml1, f'{ml1.group(1)},"w3s-akira-patches"{ml1.group(2)}')
                    hits["AkiraPatchesSettingsPatch.kt.LOGOUT_PRESERVE_ARRAY_REGEX"].append(name)
                    ak_changed = True
                ml2 = rx_ak["SIGNIN_LOGOUT_FILTER_REGEX"].search(content)
                if ml2:
                    content = replace_match(
                        content,
                        ml2,
                        f'{ml2.group(1)}||{ml2.group(2)}==="w3s-akira-patches"{ml2.group(3)}',
                    )
                    hits["AkiraPatchesSettingsPatch.kt.SIGNIN_LOGOUT_FILTER_REGEX"].append(name)
                    ak_changed = True
            if ak_changed:
                all_chunks[name] = content
                patched_chunks[name] = content
            if (
                settings_name is None
                and "redirectWebToPathfinderBilling" in content
                and "FullPageModal" in content
                and rx_ak["SETTINGS_HEADER_REGEX"].search(content) is not None
            ):
                settings_name = name

        if settings_name is not None:
            content = all_chunks[settings_name]
            m_sw = rx_ak["SWITCH_FN_REGEX"].search(content)
            m_fm = rx_ak["FULL_PAGE_MODAL_REGEX"].search(content)
            m_hd = rx_ak["SETTINGS_HEADER_REGEX"].search(content)
            if m_sw:
                hits["AkiraPatchesSettingsPatch.kt.SWITCH_FN_REGEX"].append(settings_name)
            if m_fm:
                hits["AkiraPatchesSettingsPatch.kt.FULL_PAGE_MODAL_REGEX"].append(settings_name)
            if m_hd:
                hits["AkiraPatchesSettingsPatch.kt.SETTINGS_HEADER_REGEX"].append(settings_name)
                react_mod, haptics_mod = m_hd.group(3), m_hd.group(4)
                state_code = (
                    f'let[__akiraOpen,__setAkiraOpen]=(0,{react_mod}.useState)(!1),'
                    f'[__akiraDirty,__setAkiraDirty]=(0,{react_mod}.useState)(!1),'
                    f'[__akiraCfg,__setAkiraCfg]=(0,{react_mod}.useState)(()=>{{try{{return JSON.parse(localStorage.getItem("w3s-akira-patches")||"{{}}")}}catch{{return{{}}}}}}),'
                    f'__akiraMaster=!1!==__akiraCfg.__enabled,'
                    f'__akiraSave=__next=>{{__setAkiraCfg(__next),__setAkiraDirty(!0);try{{localStorage.setItem("w3s-akira-patches",JSON.stringify(__next))}}catch{{}}try{{(0,{haptics_mod}.getHapticsEnabled)()&&(0,{haptics_mod}.selectionHaptic)()}}catch{{}}}};'
                )
                content = replace_match(content, m_hd, f"{m_hd.group(1)}{state_code}{m_hd.group(2)}")

            m_bl = rx_ak["BILLING_BUTTON_REGEX"].search(content)
            if m_bl:
                hits["AkiraPatchesSettingsPatch.kt.BILLING_BUTTON_REGEX"].append(settings_name)
                jsx_mod, btn_cls, btn_style, title_cls, icon_mod = (
                    m_bl.group(2),
                    m_bl.group(3),
                    m_bl.group(4),
                    m_bl.group(5),
                    m_bl.group(6),
                )
                akira_btn = (
                    f',(0,{jsx_mod}.jsxs)("button",{{type:"button",onClick:()=>__setAkiraOpen(!0),className:{btn_cls},style:{btn_style},'
                    f'children:[(0,{jsx_mod}.jsx)("span",{{className:{title_cls},children:"Akira patches"}}),(0,{jsx_mod}.jsx)({icon_mod}.ChevronRightIcon,{{}})]}})'
                )
                content = replace_match(content, m_bl, f"{m_bl.group(1)}{akira_btn}")

            m_ft = rx_ak["VERSION_FOOTER_REGEX"].search(content)
            if m_ft and m_sw and m_fm and m_bl:
                hits["AkiraPatchesSettingsPatch.kt.VERSION_FOOTER_REGEX"].append(settings_name)
                sw_fn, modal_mod = m_sw.group(1), m_fm.group(1)
                active_specs = [s for s in AKIRA_TOGGLE_SPECS if s[0] in installed_keys]
                items_js = "[" + ",".join(
                    f'{{key:"{k}",title:"{t}",desc:"{d}"}}' for k, t, d in active_specs
                ) + "]"
                helper_cls = "max-w-[275px] font-mono text-sm font-normal leading-[19.6px] text-[color:var(--profile-settings-helper-text)]"
                items_render = (
                    f'(0,{jsx_mod}.jsx)("div",{{className:"w-full flex flex-col gap-5",children:{items_js}.map(__p=>'
                    f'(0,{jsx_mod}.jsxs)("div",{{className:"w-full flex items-start justify-between gap-4",children:['
                    f'(0,{jsx_mod}.jsxs)("div",{{className:"flex-1 flex flex-col gap-2",children:['
                    f'(0,{jsx_mod}.jsx)("span",{{className:{title_cls},children:__p.title}}),'
                    f'(0,{jsx_mod}.jsx)("p",{{className:"{helper_cls}",children:__p.desc}})]}}),'
                    f'(0,{jsx_mod}.jsx)({sw_fn},{{checked:!1!==__akiraCfg[__p.key],disabled:!__akiraMaster,onCheckedChange:__v=>__akiraSave({{...__akiraCfg,[__p.key]:__v}}),ariaLabel:__p.title}})]}},__p.key))}})'
                )
                modal_js = (
                    f',__akiraOpen&&(0,{jsx_mod}.jsx)({modal_mod}.FullPageModal,{{title:"Akira patches",onClose:()=>__setAkiraOpen(!1),'
                    f'contentClassName:"overflow-y-hidden pb-0",children:(0,{jsx_mod}.jsx)("div",{{className:"flex h-full min-h-0 flex-1 flex-col",'
                    f'children:(0,{jsx_mod}.jsx)("div",{{className:"flex min-h-0 flex-1 touch-pan-y flex-col overflow-y-auto overscroll-contain px-6 pb-10 pt-6 [-webkit-overflow-scrolling:touch]",'
                    f'children:(0,{jsx_mod}.jsxs)("div",{{className:"w-full flex flex-col gap-6",children:['
                    f'(0,{jsx_mod}.jsxs)("div",{{className:"w-full flex items-start justify-between gap-4 bg-[color:var(--base-bg-card)] p-4",style:{btn_style},children:['
                    f'(0,{jsx_mod}.jsxs)("div",{{className:"flex-1 flex flex-col gap-2",children:['
                    f'(0,{jsx_mod}.jsx)("span",{{className:{title_cls},children:"Enable Akira patches"}}),'
                    f'(0,{jsx_mod}.jsx)("p",{{className:"{helper_cls}",children:"Master switch for all runtime patches"}})]}}),'
                    f'(0,{jsx_mod}.jsx)({sw_fn},{{checked:__akiraMaster,onCheckedChange:__v=>__akiraSave({{...__akiraCfg,__enabled:__v}}),ariaLabel:"Enable Akira patches"}})]}}),'
                    f'{items_render},'
                    f'(0,{jsx_mod}.jsxs)("div",{{className:"w-full flex flex-col gap-3 pt-2",children:['
                    f'__akiraDirty&&(0,{jsx_mod}.jsx)("p",{{className:"font-mono text-xs font-medium leading-5 text-[color:var(--base-text-primary)]",children:"Changes saved. Tap Apply & reload so cached screens update."}}),'
                    f'(0,{jsx_mod}.jsx)("p",{{className:"font-mono text-xs leading-5 text-[color:var(--profile-settings-helper-text)]",children:"APK-level patches (telemetry, MicroG-RE, Pairip) are applied at build time. Settings persist across sign-out."}}),'
                    f'(0,{jsx_mod}.jsxs)("div",{{className:"grid w-full grid-cols-2 gap-3",children:['
                    f'(0,{jsx_mod}.jsx)("button",{{type:"button",onClick:()=>__akiraSave({{}}),className:"h-11 w-full border-2 border-[color:var(--profile-settings-option-border)] bg-[color:var(--base-bg-card)] px-3 font-pixel text-[10px] uppercase leading-none tracking-[0.28px] text-[color:var(--base-text-primary)]",children:"Reset defaults"}}),'
                    f'(0,{jsx_mod}.jsx)("button",{{type:"button",onClick:()=>window.location.reload(),className:"h-11 w-full border-2 border-[color:var(--profile-settings-option-border)] bg-[color:var(--base-text-primary)] px-3 font-pixel text-[10px] uppercase leading-none tracking-[0.28px] text-[color:var(--base-bg-card)]",children:"Apply & reload"}})]}})]}})]}})}})}})}})'
                )
                content = replace_match(content, m_ft, f"{m_ft.group(1)}{modal_js}")
                patched_chunks[settings_name] = content

        dex_methods: set[tuple[str, str, str]] = set()
        dex_blob = bytearray()
        for dex in dex_entries:
            data = base.read(dex)
            dex_blob.extend(data)
            dex_methods.update(iter_dex_methods(data))

    failures: list[str] = []
    print(f"Target: {target_path} ({len(chunk_entries)} JS chunks, {len(dex_entries)} DEX files)")
    print("\n[JS Matcher Audit]")
    for key, matched in hits.items():
        status = "OK" if matched else "MISS"
        print(f"  {status:4s} {key}: {len(matched)} -> {matched}")
        if not matched:
            failures.append(f"JS matcher had 0 hits: {key}")

    if len(installed_keys) != len(AKIRA_TOGGLE_SPECS):
        failures.append(f"Expected {len(AKIRA_TOGGLE_SPECS)} Akira runtime keys, discovered {sorted(installed_keys)}")
    else:
        print(f"\n[Akira Runtime Discovery]\n  OK   discovered all {len(installed_keys)} runtime toggle keys: {sorted(installed_keys)}")

    syntax_errors = run_js_syntax_and_runtime_check(patched_chunks)
    if syntax_errors:
        failures.extend(syntax_errors)
    else:
        print(f"\n[JS Syntax & Runtime Audit]\n  OK   {len(patched_chunks)} modified chunks parsed cleanly + __w3sAkira ON/OFF/master checks passed")

    print("\n[DEX Fingerprint Audit]")
    for method in REQUIRED_DEX_METHODS:
        present = method in dex_methods
        print(f"  {'OK' if present else 'MISS':4s} {method[0]}->{method[1]}{method[2]}")
        if not present:
            failures.append(f"Missing DEX method: {method}")
    for s in REQUIRED_DEX_STRINGS:
        present = s in dex_blob
        print(f"  {'OK' if present else 'MISS':4s} string {s.decode('utf-8', 'replace')!r}")
        if not present:
            failures.append(f"Missing DEX string: {s!r}")

    failures.extend(check_release_tags())

    if failures:
        print("\nFAILED:")
        for f in failures:
            print(f"  - {f}")
        return 1

    print("\nALL CHECKS PASSED")
    return 0


if __name__ == "__main__":
    if len(sys.argv) != 2:
        print("Usage: python scripts/verify_apk.py <path-to-base.apk-or-bundle.apks>")
        sys.exit(2)
    target = Path(sys.argv[1])
    if not target.is_file():
        print(f"Target file not found: {target}")
        sys.exit(2)
    sys.exit(verify(target))
