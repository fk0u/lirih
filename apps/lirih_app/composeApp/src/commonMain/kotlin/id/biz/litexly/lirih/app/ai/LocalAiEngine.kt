package id.biz.litexly.lirih.app.ai

/**
 * Decoupled, optional on-device AI / NPU capability contract (I-16: strictly local).
 *
 * This interface sits in its own isolated package so future hardware-accelerated
 * backends (e.g. Gemma via LiteRT-LM / MediaPipe LLM, Qualcomm QNN / MediaTek NeuroPilot
 * NPU delegates, or Apple Core ML) can be plugged in **without touching `lirih_core`
 * or any sync/crypto code**.
 *
 * No note content is ever transmitted over a network by any implementation.
 */
interface LocalAiEngine {
    /** Human-readable backend name shown in Settings (e.g. "Heuristic (Offline)", "Gemma 2B NPU"). */
    val backendName: String

    /** True when a real neural/NPU model runtime is loaded and ready on-device. */
    val isNeuralAvailable: Boolean

    /** Classifies a note body into one of Lirih's smart folders. */
    suspend fun classifyNote(body: String): String

    /** Suggests a concise 1-line summary (strictly local). */
    suspend fun summarizeNote(body: String): String

    /** Extracts actionable checklist items from a note body (strictly local). */
    suspend fun extractTasks(body: String): List<String>

    /** Generates a brief insight caption from category counts (never reads raw note bodies). */
    suspend fun describeVaultTrend(folderCounts: Map<String, Int>): String
}

/** Registry descriptor for optional downloadable/plug-in local AI backends (e.g. Gemma NPU). */
data class LocalAiBackendOption(
    val id: String,
    val displayName: String,
    val statusLabel: String,
    val supportsNpu: Boolean,
    val active: Boolean,
)
