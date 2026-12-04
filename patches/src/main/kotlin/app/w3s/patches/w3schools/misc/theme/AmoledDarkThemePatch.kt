// patches/src/main/kotlin/app/w3s/patches/w3schools/misc/theme/AmoledDarkThemePatch.kt
package app.w3s.patches.w3schools.misc.theme

import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.listApkEntries
import app.morphe.patcher.patch.patch
import app.morphe.patcher.patch.resourceFile
import app.w3s.patches.w3schools.misc.pairip.pairipLicenseBypassPatch
import app.w3s.patches.w3schools.shared.AkiraRuntime
import app.w3s.patches.w3schools.shared.AkiraToggleSpec
import app.w3s.patches.w3schools.shared.ChunkRule
import app.w3s.patches.w3schools.shared.Constants.CATEGORY_INTERFACE
import app.w3s.patches.w3schools.shared.Constants.CHUNKS_PREFIX
import app.w3s.patches.w3schools.shared.Constants.COMPATIBILITY_W3SCHOOLS
import app.w3s.patches.w3schools.shared.Constants.IDENT
import app.w3s.patches.w3schools.shared.JsChunkWorkspace
import app.w3s.patches.w3schools.shared.jsChunkWorkspacePatch
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private const val AMOLED_SELECTOR = "html.dark.akira-amoled"
private const val MIN_EXPECTED_AMOLED_VARS = 20

private val STATUS_BAR_DARK_COLOR_REGEX = Regex(
    """(function $IDENT\(($IDENT)\)\{$IDENT=\{dark:\2,color:\2\?)"#2c2c2c"(:"#ffffff"\},$IDENT\(\)\})""",
)

internal const val AMOLED_BOOTSTRAP_SNIPPET =
    """let a=globalThis.__w3sAkira,f=()=>document.documentElement?.classList.toggle("akira-amoled",!!a?.g("amoledDarkTheme",!0));f(),document.addEventListener("DOMContentLoaded",f,{once:!0}),a?.sub(f)"""

internal val AMOLED_DARK_THEME_TOGGLE = AkiraToggleSpec(
    key = AkiraRuntime.KEY_AMOLED_DARK_THEME,
    title = "AMOLED dark theme",
    description = "True #000000 black surfaces when Dark theme is active",
    category = CATEGORY_INTERFACE,
    defaultEnabled = true,
)

private object AmoledCssGenerator {
    val darkBlockRegex = Regex("""\.dark\{([^}]+)\}""")
    val hexColorRegex = Regex("""^#([0-9a-fA-F]{3}|[0-9a-fA-F]{6})$""")
    val hslTripletRegex = Regex("""^(\d+(?:\.\d+)?)\s+(\d+(?:\.\d+)?)%\s+(\d+(?:\.\d+)?)%$""")

    val preservedNameTokens = listOf(
        "-text",
        "-ink",
        "-foreground",
        "-icon",
        "-shadow",
        "-border",
        "-outline",
        "-ring",
        "-thumb",
    )

    fun scaleNeutralHexIfEligible(raw: String): String? {
        val hexMatch = hexColorRegex.matchEntire(raw) ?: return null
        val digits = hexMatch.groupValues[1]
        val (r, g, b) = if (digits.length == 3) {
            Triple(
                digits.substring(0, 1).repeat(2).toInt(16),
                digits.substring(1, 2).repeat(2).toInt(16),
                digits.substring(2, 3).repeat(2).toInt(16),
            )
        } else {
            Triple(
                digits.substring(0, 2).toInt(16),
                digits.substring(2, 4).toInt(16),
                digits.substring(4, 6).toInt(16),
            )
        }

        val rf = r / 255.0
        val gf = g / 255.0
        val bf = b / 255.0
        val max = maxOf(rf, gf, bf)
        val min = minOf(rf, gf, bf)
        val l = (max + min) / 2.0
        if (l !in 0.03..0.35) return null

        val delta = max - min
        val s = if (delta == 0.0) 0.0 else delta / (1.0 - abs(2.0 * l - 1.0))
        if (s >= 0.12) return null

        val h = when {
            delta == 0.0 -> 0.0
            max == rf -> {
                var seg = (gf - bf) / delta
                if (seg < 0.0) seg += 6.0
                seg / 6.0
            }
            max == gf -> (((bf - rf) / delta) + 2.0) / 6.0
            else -> (((rf - gf) / delta) + 4.0) / 6.0
        }

        val newL = l * 0.25
        val (nr, ng, nb) = hslToRgb(h, s, newL)
        return String.format(Locale.US, "#%02x%02x%02x", nr, ng, nb)
    }

    fun scaleNeutralHslTripletIfEligible(raw: String): String? {
        val match = hslTripletRegex.matchEntire(raw) ?: return null
        val hRaw = match.groupValues[1]
        val sRaw = match.groupValues[2]
        val s = sRaw.toDoubleOrNull() ?: return null
        val l = match.groupValues[3].toDoubleOrNull() ?: return null
        if (s > 12.0 || l !in 3.0..35.0) return null

        val scaledL = String.format(Locale.US, "%.2f", l * 0.25)
            .trimEnd('0')
            .trimEnd('.')
        return "$hRaw $sRaw% $scaledL%"
    }

    private fun hslToRgb(h: Double, s: Double, l: Double): Triple<Int, Int, Int> {
        if (s == 0.0) {
            val v = (l * 255.0).roundToInt().coerceIn(0, 255)
            return Triple(v, v, v)
        }
        val q = if (l < 0.5) l * (1.0 + s) else l + s - l * s
        val p = 2.0 * l - q
        val r = (hueToRgb(p, q, h + 1.0 / 3.0) * 255.0).roundToInt().coerceIn(0, 255)
        val g = (hueToRgb(p, q, h) * 255.0).roundToInt().coerceIn(0, 255)
        val b = (hueToRgb(p, q, h - 1.0 / 3.0) * 255.0).roundToInt().coerceIn(0, 255)
        return Triple(r, g, b)
    }

    private fun hueToRgb(p: Double, q: Double, rawT: Double): Double {
        var t = rawT
        if (t < 0.0) t += 1.0
        if (t > 1.0) t -= 1.0
        return when {
            t < 1.0 / 6.0 -> p + (q - p) * 6.0 * t
            t < 1.0 / 2.0 -> q
            t < 2.0 / 3.0 -> p + (q - p) * (2.0 / 3.0 - t) * 6.0
            else -> p
        }
    }
}

internal fun generateAmoledCssOverride(cssTexts: Iterable<String>): String {
    val overrides = LinkedHashMap<String, String>()
    overrides["--background"] = "0 0% 0%"
    overrides["--base-background"] = "#000000"
    overrides["--clash-bg"] = "#000000"

    val explicitKeys = overrides.keys.toSet()

    for (css in cssTexts) {
        for (block in AmoledCssGenerator.darkBlockRegex.findAll(css)) {
            val declarations = block.groupValues[1].split(';')
            for (rawDecl in declarations) {
                val colonIdx = rawDecl.indexOf(':')
                if (colonIdx <= 0) continue
                val propName = rawDecl.substring(0, colonIdx).trim()
                if (!propName.startsWith("--") || propName in explicitKeys) continue
                if (AmoledCssGenerator.preservedNameTokens.any { propName.contains(it) }) continue

                val propVal = rawDecl.substring(colonIdx + 1).trim()
                val remapped = AmoledCssGenerator.scaleNeutralHexIfEligible(propVal)
                    ?: AmoledCssGenerator.scaleNeutralHslTripletIfEligible(propVal)
                    ?: continue
                overrides[propName] = remapped
            }
        }
    }

    val body = overrides.entries.joinToString(";") { (k, v) -> "$k:$v" }
    return "$AMOLED_SELECTOR{$body}"
}

internal fun amoledStatusBarRules(): List<ChunkRule> {
    val enabledCheck = AkiraRuntime.enabledExpr(
        AMOLED_DARK_THEME_TOGGLE.key,
        AMOLED_DARK_THEME_TOGGLE.defaultEnabled,
    )
    return listOf(
        ChunkRule(
            id = "AmoledDarkTheme.statusBarColor",
            prefilter = { it.contains("StatusBar") && it.contains("\"#2c2c2c\"") },
            regex = STATUS_BAR_DARK_COLOR_REGEX,
            transform = { match ->
                "${match.groupValues[1]}($enabledCheck?\"#000000\":\"#2c2c2c\")${match.groupValues[3]}"
            },
        ),
    )
}

@Suppress("unused")
val amoledDarkThemePatch = patch(
    name = "AMOLED dark theme",
    description = "Replaces dark-mode charcoal surfaces with true #000000 black and syncs the native status bar color when Dark theme is active. Can be toggled live in Settings -> Akira patches.",
    default = false,
) {
    compatibleWith(COMPATIBILITY_W3SCHOOLS)
    category(CATEGORY_INTERFACE)

    dependsOn(pairipLicenseBypassPatch, jsChunkWorkspacePatch)

    execute {
        val cssEntries = listApkEntries(CHUNKS_PREFIX)
            .filter { it.endsWith(".css") }
            .sorted()

        val cssByEntry = LinkedHashMap<String, String>(cssEntries.size)
        for (entry in cssEntries) {
            cssByEntry[entry] = resourceFile(entry).readText()
        }

        val primaryEntry = cssByEntry.entries.firstOrNull { (_, text) ->
            text.contains(".dark{") && text.contains("--base-background:")
        }?.key ?: throw PatchException(
            "Could not find primary .dark theme stylesheet in $CHUNKS_PREFIX.",
        )

        val overrideRule = generateAmoledCssOverride(cssByEntry.values)
        val propertyCount = overrideRule.count { it == ';' } + 1
        if (propertyCount < MIN_EXPECTED_AMOLED_VARS) {
            throw PatchException(
                "AMOLED CSS generator remapped only $propertyCount dark-mode properties (expected >= $MIN_EXPECTED_AMOLED_VARS).",
            )
        }

        val primaryCss = cssByEntry.getValue(primaryEntry)
        if (!primaryCss.contains("$AMOLED_SELECTOR{")) {
            resourceFile(primaryEntry).writeText(primaryCss + overrideRule)
        }

        JsChunkWorkspace.registerToggle(AMOLED_DARK_THEME_TOGGLE)
        JsChunkWorkspace.registerBootstrapSnippet("amoledDarkTheme", AMOLED_BOOTSTRAP_SNIPPET)
        JsChunkWorkspace.registerRules("AMOLED dark theme", amoledStatusBarRules())
    }
}
