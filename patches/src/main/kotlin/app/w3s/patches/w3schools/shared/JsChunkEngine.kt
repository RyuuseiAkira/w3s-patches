// patches/src/main/kotlin/app/w3s/patches/w3schools/shared/JsChunkEngine.kt
package app.w3s.patches.w3schools.shared

import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.listApkEntries
import app.morphe.patcher.patch.patch
import app.morphe.patcher.patch.resourceFile
import app.w3s.patches.w3schools.shared.Constants.CHUNKS_PREFIX

internal enum class MatchMode {
    FIRST,
    ALL,
}

internal data class ChunkRule(
    val id: String,
    val prefilter: (String) -> Boolean,
    val regex: Regex,
    val minHits: Int = 1,
    val maxHits: Int = Int.MAX_VALUE,
    val mode: MatchMode = MatchMode.FIRST,
    val transform: (MatchResult) -> String,
)

internal fun interface ChunkPostProcessor {
    fun process(
        chunks: MutableMap<String, String>,
        modifiedKeys: MutableSet<String>,
        registeredToggles: List<AkiraToggleSpec>,
        hitsByRule: MutableMap<String, MutableList<String>>,
    )
}

internal data class ChunkTransformReport(
    val modifiedChunks: Map<String, String>,
    val hitsByRule: Map<String, List<String>>,
)

internal object JsChunkEngine {
    const val RUNTIME_BOOTSTRAP_RULE_ID = "AkiraRuntime.bootstrap"

    private fun isTurbopackChunk(entryName: String): Boolean {
        val base = entryName.substringAfterLast('/')
        return base.startsWith("turbopack-") && base.endsWith(".js")
    }

    fun apply(
        chunks: Map<String, String>,
        rules: List<ChunkRule>,
        registeredToggles: List<AkiraToggleSpec> = emptyList(),
        runtimeBootstrap: String? = null,
        postProcessors: List<ChunkPostProcessor> = emptyList(),
    ): ChunkTransformReport {
        val working = LinkedHashMap<String, String>(chunks.size)
        working.putAll(chunks)
        val modifiedKeys = LinkedHashSet<String>()
        val hitsByRule = LinkedHashMap<String, MutableList<String>>()
        for (rule in rules) {
            hitsByRule[rule.id] = mutableListOf()
        }

        if (runtimeBootstrap != null) {
            val turbopackEntries = working.keys.filter(::isTurbopackChunk)
            if (turbopackEntries.isEmpty()) {
                throw PatchException(
                    "Could not find Turbopack runtime chunk (turbopack-*.js) in $CHUNKS_PREFIX.",
                )
            }
            val bootstrapHits = mutableListOf<String>()
            for (entry in turbopackEntries) {
                val original = working[entry] ?: continue
                if (!original.startsWith(runtimeBootstrap)) {
                    working[entry] = runtimeBootstrap + original
                    modifiedKeys.add(entry)
                }
                bootstrapHits.add(entry.substringAfterLast('/'))
            }
            hitsByRule[RUNTIME_BOOTSTRAP_RULE_ID] = bootstrapHits
        }

        for ((entry, initialContent) in working.entries) {
            var content = initialContent
            var changed = false
            val shortName = entry.substringAfterLast('/')

            for (rule in rules) {
                if (!rule.prefilter(content)) continue
                when (rule.mode) {
                    MatchMode.FIRST -> {
                        val match = rule.regex.find(content) ?: continue
                        content = content.replaceRange(match.range, rule.transform(match))
                        hitsByRule.getValue(rule.id).add(shortName)
                        changed = true
                    }
                    MatchMode.ALL -> {
                        val matches = rule.regex.findAll(content).toList()
                        if (matches.isEmpty()) continue
                        val sb = StringBuilder(content.length + 128)
                        var cursor = 0
                        for (match in matches) {
                            sb.append(content, cursor, match.range.first)
                            sb.append(rule.transform(match))
                            cursor = match.range.last + 1
                            hitsByRule.getValue(rule.id).add(shortName)
                        }
                        sb.append(content, cursor, content.length)
                        content = sb.toString()
                        changed = true
                    }
                }
            }

            if (changed) {
                working[entry] = content
                modifiedKeys.add(entry)
            }
        }

        for (rule in rules) {
            val count = hitsByRule.getValue(rule.id).size
            if (count < rule.minHits || count > rule.maxHits) {
                throw PatchException(
                    "JS rule '${rule.id}' matched $count time(s) in $CHUNKS_PREFIX " +
                        "(expected ${rule.minHits}..${rule.maxHits}).",
                )
            }
        }

        for (processor in postProcessors) {
            processor.process(working, modifiedKeys, registeredToggles, hitsByRule)
        }

        val modified = LinkedHashMap<String, String>(modifiedKeys.size)
        for (key in modifiedKeys) {
            val updated = working[key]
            if (updated != null) {
                modified[key] = updated
            }
        }

        return ChunkTransformReport(
            modifiedChunks = modified,
            hitsByRule = hitsByRule.mapValues { it.value.toList() },
        )
    }
}

internal object JsChunkWorkspace {
    private val rules = mutableListOf<ChunkRule>()
    private val toggles = LinkedHashMap<String, AkiraToggleSpec>()
    private val postProcessors = mutableListOf<ChunkPostProcessor>()
    private var needsRuntimeBootstrap = false
    private var runtimeStartEnabled = true

    fun reset() {
        rules.clear()
        toggles.clear()
        postProcessors.clear()
        needsRuntimeBootstrap = false
        runtimeStartEnabled = true
    }

    fun registerRules(vararg chunkRules: ChunkRule) {
        rules.addAll(chunkRules)
    }

    fun registerRules(chunkRules: Iterable<ChunkRule>) {
        rules.addAll(chunkRules)
    }

    fun registerToggle(spec: AkiraToggleSpec) {
        toggles[spec.key] = spec
        needsRuntimeBootstrap = true
    }

    fun configureRuntime(startEnabled: Boolean) {
        runtimeStartEnabled = startEnabled
        needsRuntimeBootstrap = true
    }

    fun registerPostProcessor(processor: ChunkPostProcessor) {
        postProcessors.add(processor)
    }

    fun snapshotRules(): List<ChunkRule> = rules.toList()

    fun snapshotToggles(): List<AkiraToggleSpec> = toggles.values.toList()

    fun snapshotPostProcessors(): List<ChunkPostProcessor> = postProcessors.toList()

    fun shouldInjectBootstrap(): Boolean = needsRuntimeBootstrap

    fun isRuntimeStartEnabled(): Boolean = runtimeStartEnabled
}

/**
 * Internal workspace patch that executes before all JS patches to reset registration state,
 * and finalizes last (Morphe runs finalize blocks in reverse execution order) to apply every
 * registered JS chunk transform in a single pass over `assets/public/_next/static/chunks/`.
 */
val jsChunkWorkspacePatch = patch {
    execute {
        JsChunkWorkspace.reset()
    }

    finalize {
        try {
            val rules = JsChunkWorkspace.snapshotRules()
            val toggles = JsChunkWorkspace.snapshotToggles()
            val postProcessors = JsChunkWorkspace.snapshotPostProcessors()
            val injectBootstrap = JsChunkWorkspace.shouldInjectBootstrap()

            if (rules.isEmpty() && postProcessors.isEmpty() && !injectBootstrap) {
                return@finalize
            }

            val chunkEntries = listApkEntries(CHUNKS_PREFIX)
                .filter { it.endsWith(".js") }
                .sorted()

            val chunks = LinkedHashMap<String, String>(chunkEntries.size)
            for (entry in chunkEntries) {
                chunks[entry] = resourceFile(entry).readText()
            }

            val bootstrap = if (injectBootstrap) {
                AkiraRuntime.bootstrapScript(startEnabled = JsChunkWorkspace.isRuntimeStartEnabled())
            } else {
                null
            }

            val report = JsChunkEngine.apply(
                chunks = chunks,
                rules = rules,
                registeredToggles = toggles,
                runtimeBootstrap = bootstrap,
                postProcessors = postProcessors,
            )

            for ((entry, updatedContent) in report.modifiedChunks) {
                resourceFile(entry).writeText(updatedContent)
            }
        } finally {
            JsChunkWorkspace.reset()
        }
    }
}
