#!/usr/bin/env python3
"""
Local APK / APKS regression verifier for W3Schools Morphe patches.

Reads every regex directly from the Kotlin patch sources, applies all JS chunk
replacements against an extracted base.apk or split .apks archive, validates
every modified chunk's JavaScript syntax with Node vm.Script, and checks
required Dalvik DEX method and string anchors.

Usage:
    python scripts/verify_apk.py <path-to-base.apk-or-bundle.apks>
"""

import io
import json
import os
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
}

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


def load_kotlin_regexes(rel_path: str) -> dict[str, re.Pattern[str]]:
    src = (ROOT_DIR / rel_path).read_text(encoding="utf-8")
    q3 = '"""'
    ident_match = re.search(rf"private const val IDENT = {q3}(.*){q3}", src)
    ident = ident_match.group(1).replace("${'$'}", "$") if ident_match else None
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
    string_ids_size, string_ids_off = struct.unpack_from("<II", dex_bytes, 56)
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
        # Resolve proto lazily only for classes we care about or common targets.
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


def run_js_syntax_check(patched_chunks: dict[str, str]) -> list[str]:
    if not patched_chunks:
        return ["No JS chunks were modified."]
    with tempfile.TemporaryDirectory(prefix="w3s_verify_") as tmp:
        tmp_dir = Path(tmp)
        for name, content in patched_chunks.items():
            (tmp_dir / name).write_text(content, encoding="utf-8")
        node_script = (
            "const fs = require('node:fs'), path = require('node:path'), vm = require('node:vm');"
            f"const dir = {tmp_dir.as_posix()!r};"
            "for (const f of fs.readdirSync(dir).sort()) {"
            "  new vm.Script(fs.readFileSync(path.join(dir, f), 'utf8'), { filename: f });"
            "}"
        )
        proc = subprocess.run(["node", "-e", node_script], capture_output=True, text=True)
        if proc.returncode != 0:
            return [f"Node vm.Script check failed:\n{proc.stderr.strip() or proc.stdout.strip()}"]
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
        has_note = subprocess.run(
            ["git", "-C", str(ROOT_DIR), "show-ref", "--verify", "--quiet", note_ref],
            capture_output=True,
        ).returncode == 0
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
    rx_by_patch = {name: load_kotlin_regexes(rel) for name, rel in JS_PATCH_FILES.items()}
    base_bytes = load_base_apk(target_path)

    hits: dict[str, list[str]] = {
        f"{patch}.{rx}": []
        for patch, rxs in rx_by_patch.items()
        for rx in rxs
    }
    patched_chunks: dict[str, str] = {}

    with zipfile.ZipFile(io.BytesIO(base_bytes)) as base:
        chunk_entries = sorted(n for n in base.namelist() if n.startswith(CHUNKS_PREFIX) and n.endswith(".js"))
        dex_entries = sorted(n for n in base.namelist() if n.endswith(".dex"))

        for entry in chunk_entries:
            name = entry.rsplit("/", 1)[-1]
            orig = base.read(entry).decode("utf-8", "replace")
            content = orig
            changed = False

            # UnlimitedEnergyPatch
            rx_ue = rx_by_patch["UnlimitedEnergyPatch.kt"]
            if "/competency-api/user-energy" in content:
                mg = rx_ue["GET_ENERGY_REGEX"].search(content)
                if mg:
                    snap = f"{mg.group(2)}({{totalEnergy:3,currentEnergy:3,nextRechargeAt:null,rechargeIntervalMinutes:480}})"
                    content = replace_match(content, mg, f"async function {mg.group(1)}(){{return {snap}}}")
                    hits["UnlimitedEnergyPatch.kt.GET_ENERGY_REGEX"].append(name)
                    changed = True
                mc = rx_ue["CONSUME_ENERGY_REGEX"].search(content)
                if mc:
                    snap = f"{mc.group(2)}({{totalEnergy:3,currentEnergy:3,nextRechargeAt:null,rechargeIntervalMinutes:480}})"
                    content = replace_match(content, mc, f"async function {mc.group(1)}(){{return{{success:!0,snapshot:{snap}}}}}")
                    hits["UnlimitedEnergyPatch.kt.CONSUME_ENERGY_REGEX"].append(name)
                    changed = True

            if "Get unlimited energy!" in content:
                mp = rx_ue["ENERGY_PAGE_REGEX"].search(content)
                if mp:
                    content = replace_match(content, mp, f"{mp.group(1)}!1{mp.group(3)}!1")
                    hits["UnlimitedEnergyPatch.kt.ENERGY_PAGE_REGEX"].append(name)
                    changed = True

            if "EnergyTopBarBatteryIcon" in content:
                mt = rx_ue["TOPBAR_ENERGY_REGEX"].search(content)
                if mt:
                    content = replace_match(
                        content,
                        mt,
                        f'key:"energy",label:"Energy",href:"/energy",icon:{mt.group(2)},value:{mt.group(3)}',
                    )
                    hits["UnlimitedEnergyPatch.kt.TOPBAR_ENERGY_REGEX"].append(name)
                    changed = True
                mh = rx_ue["CURRICULUM_HEADER_ENERGY_REGEX"].search(content)
                if mh:
                    content = replace_match(content, mh, mh.group(1))
                    hits["UnlimitedEnergyPatch.kt.CURRICULUM_HEADER_ENERGY_REGEX"].append(name)
                    changed = True

            if "Energy charges" in content:
                mpr = rx_ue["PROFILE_ENERGY_REGEX"].search(content)
                if mpr:
                    content = replace_match(content, mpr, f"{mpr.group(1)}!1?null:{mpr.group(2)}")
                    hits["UnlimitedEnergyPatch.kt.PROFILE_ENERGY_REGEX"].append(name)
                    changed = True

            # UnlockCurriculumMapPatch
            rx_uc = rx_by_patch["UnlockCurriculumMapPatch.kt"]
            if "resolveCurriculumAvailability" in content:
                ma = rx_uc["AVAILABILITY_REGEX"].search(content)
                if ma:
                    content = replace_match(content, ma, f"{ma.group(1)}!0{ma.group(3)}")
                    hits["UnlockCurriculumMapPatch.kt.AVAILABILITY_REGEX"].append(name)
                    changed = True
            if "UNLOCK ALL ACTIVITIES" in content:
                mo = rx_uc["OVERVIEW_UPSELL_REGEX"].search(content)
                if mo:
                    content = replace_match(content, mo, f"{mo.group(1)}!1{mo.group(2)}")
                    hits["UnlockCurriculumMapPatch.kt.OVERVIEW_UPSELL_REGEX"].append(name)
                    changed = True

            # BypassForcedUpdatesPatch
            rx_bu = rx_by_patch["BypassForcedUpdatesPatch.kt"]
            if "W3SAppUpdateProvider" in content:
                mu = rx_bu["MIN_CLIENT_BUILD_GATE_REGEX"].search(content)
                if mu:
                    content = replace_match(content, mu, f"!1&&{mu.group(1)}")
                    hits["BypassForcedUpdatesPatch.kt.MIN_CLIENT_BUILD_GATE_REGEX"].append(name)
                    changed = True
            if "prepareChapterReview" in content:
                mr = rx_bu["IN_APP_REVIEW_PREPARE_REGEX"].search(content)
                if mr:
                    content = replace_match(content, mr, f"{mr.group(1)}!1&&{mr.group(2)}")
                    hits["BypassForcedUpdatesPatch.kt.IN_APP_REVIEW_PREPARE_REGEX"].append(name)
                    changed = True

            # HideUpgradePromptsPatch
            rx_hu = rx_by_patch["HideUpgradePromptsPatch.kt"]
            if "StreakDayCounter" in content and "freezeAvailable" in content:
                ms = rx_hu["STREAK_FREEZE_UPSELL_REGEX"].search(content)
                if ms:
                    content = replace_match(content, ms, f"{ms.group(1)}!0{ms.group(2)}")
                    hits["HideUpgradePromptsPatch.kt.STREAK_FREEZE_UPSELL_REGEX"].append(name)
                    changed = True
            if "Go unlimited" in content:
                md = rx_hu["DUEL_GO_UNLIMITED_REGEX"].search(content)
                if md:
                    content = replace_match(content, md, f"{md.group(1)}!1{md.group(2)}")
                    hits["HideUpgradePromptsPatch.kt.DUEL_GO_UNLIMITED_REGEX"].append(name)
                    changed = True

            # EnableDeveloperToolsPatch
            rx_dt = rx_by_patch["EnableDeveloperToolsPatch.kt"]
            if "isDebugToolsEnv" in content:
                mdb = rx_dt["DEBUG_TOOLS_ENV_REGEX"].search(content)
                if mdb:
                    content = replace_match(content, mdb, f"function {mdb.group(1)}(){{return!0}}")
                    hits["EnableDeveloperToolsPatch.kt.DEBUG_TOOLS_ENV_REGEX"].append(name)
                    changed = True

            # FastStartupPatch
            rx_fs = rx_by_patch["FastStartupPatch.kt"]
            if "Fetching initial W3SConfig" in content:
                mfs = rx_fs["CONFIG_INIT_REGEX"].search(content)
                if mfs:
                    init_fn, base_v, load_base, api_v, fetch_api, cache_v, load_cache = (
                        mfs.group(i) for i in range(1, 8)
                    )
                    rep = (
                        f"async function {init_fn}(){{"
                        f"let {base_v}=await {load_base}(),{cache_v}=await {load_cache}();"
                        f"if({cache_v})return {fetch_api}({base_v}),{cache_v};"
                        f"let {api_v}=await {fetch_api}({base_v});return {api_v}||{base_v}}}"
                    )
                    content = replace_match(content, mfs, rep)
                    hits["FastStartupPatch.kt.CONFIG_INIT_REGEX"].append(name)
                    changed = True

            # DisablePushPromptsPatch
            rx_dp = rx_by_patch["DisablePushPromptsPatch.kt"]
            if "Requesting push notification permissions" in content:
                mdp = rx_dp["PUSH_PERMISSION_EFFECT_REGEX"].search(content)
                if mdp:
                    content = replace_match(content, mdp, f"{mdp.group(1)}return;")
                    hits["DisablePushPromptsPatch.kt.PUSH_PERMISSION_EFFECT_REGEX"].append(name)
                    changed = True

            if changed:
                patched_chunks[name] = content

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

    syntax_errors = run_js_syntax_check(patched_chunks)
    if syntax_errors:
        failures.extend(syntax_errors)
    else:
        print(f"\n[JS Syntax Audit]\n  OK   {len(patched_chunks)} modified chunks parsed cleanly with Node vm.Script")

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
