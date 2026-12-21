package id.biz.litexly.lirih.app.ai

import id.biz.litexly.lirih.app.feature.importwa.domain.LocalNoteClassifier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Default zero-dependency, 100% offline [LocalAiEngine] backed by [LocalNoteClassifier].
 * Always runs on `Dispatchers.Default` so the Android UI thread never stalls.
 */
object HeuristicLocalAiEngine : LocalAiEngine {
    override val backendName: String = "Lirih Local Engine (Offline)"
    override val isNeuralAvailable: Boolean = false

    override suspend fun classifyNote(body: String): String =
        withContext(Dispatchers.Default) {
            LocalNoteClassifier.classify(body)
        }

    override suspend fun summarizeNote(body: String): String =
        withContext(Dispatchers.Default) {
            val firstLine =
                body
                    .lineSequence()
                    .firstOrNull { it.isNotBlank() }
                    ?.trim()
                    .orEmpty()
            if (firstLine.length <= 90) firstLine else "${firstLine.take(87)}…"
        }

    override suspend fun extractTasks(body: String): List<String> =
        withContext(Dispatchers.Default) {
            body
                .lineSequence()
                .map { it.trim() }
                .filter { line ->
                    line.startsWith("[ ] ") ||
                        line.startsWith("- [ ] ") ||
                        line.startsWith("todo", ignoreCase = true) ||
                        line.startsWith("• ")
                }.map {
                    it
                        .removePrefix("[ ] ")
                        .removePrefix("- [ ] ")
                        .removePrefix("• ")
                        .trim()
                }.filter { it.isNotBlank() }
                .take(10)
                .toList()
        }

    override suspend fun describeVaultTrend(folderCounts: Map<String, Int>): String =
        withContext(Dispatchers.Default) {
            val top = folderCounts.maxByOrNull { it.value }
            val total = folderCounts.values.sum()
            if (top == null || total == 0) {
                "Ready to capture your first encrypted thought."
            } else {
                val pct = (top.value * 100) / total
                "${top.key} leads your vault ($pct% of $total notes)."
            }
        }

    /** Advertised backend slots for the modular Local AI / NPU settings section. */
    fun availableBackends(customEngine: LocalAiEngine? = null): List<LocalAiBackendOption> =
        buildList {
            add(
                LocalAiBackendOption(
                    id = "heuristic-offline",
                    displayName = backendName,
                    statusLabel = "Active · Built-in · 0 MB",
                    supportsNpu = false,
                    active = customEngine == null,
                ),
            )
            if (customEngine != null && customEngine !== HeuristicLocalAiEngine) {
                add(
                    LocalAiBackendOption(
                        id = "custom-neural",
                        displayName = customEngine.backendName,
                        statusLabel = if (customEngine.isNeuralAvailable) "Active · On-Device" else "Unavailable",
                        supportsNpu = true,
                        active = customEngine.isNeuralAvailable,
                    ),
                )
            } else {
                add(
                    LocalAiBackendOption(
                        id = "gemma-npu-plugin",
                        displayName = "Gemma / LiteRT-LM (NPU Module)",
                        statusLabel = "Optional plugin · Not bundled",
                        supportsNpu = true,
                        active = false,
                    ),
                )
            }
        }
}
