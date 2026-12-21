package id.biz.litexly.lirih.app.ai

/** Metadata for an optional downloadable on-device AI / NLP model pack. */
data class LocalAiModelSpec(
    val id: String,
    val name: String,
    val description: String,
    val sizeLabel: String,
    val supportsNpu: Boolean,
    val builtIn: Boolean,
    val defaultUrl: String = "",
    val fileName: String = "",
)

/** Live download/install state for a model pack shown inside Settings. */
sealed interface ModelInstallState {
    data object NotInstalled : ModelInstallState

    data class Downloading(
        val progressFraction: Float,
        val bytesDownloaded: Long,
    ) : ModelInstallState

    data class Installed(
        val filePath: String,
        val sha256Hex: String,
        val sizeBytes: Long,
    ) : ModelInstallState

    data class Error(
        val message: String,
    ) : ModelInstallState
}

/**
 * Platform-backed streaming model downloader writing strictly into app-private
 * storage (`filesDir/ai_models/` or `~/.lirih/ai_models/`). Never sends note data.
 */
interface LocalAiModelManager {
    fun listInstalled(): Map<String, ModelInstallState.Installed>

    suspend fun downloadModel(
        spec: LocalAiModelSpec,
        downloadUrl: String,
        onProgress: (fraction: Float, bytesRead: Long) -> Unit,
    ): Result<ModelInstallState.Installed>

    fun deleteModel(spec: LocalAiModelSpec): Boolean
}

object NoOpLocalAiModelManager : LocalAiModelModelManagerFallback()

abstract class LocalAiModelModelManagerFallback : LocalAiModelManager {
    override fun listInstalled(): Map<String, ModelInstallState.Installed> = emptyMap()

    override suspend fun downloadModel(
        spec: LocalAiModelSpec,
        downloadUrl: String,
        onProgress: (fraction: Float, bytesRead: Long) -> Unit,
    ): Result<ModelInstallState.Installed> = Result.failure(IllegalStateException("Model downloader unavailable on this build."))

    override fun deleteModel(spec: LocalAiModelSpec): Boolean = false
}

/** Official catalog of modular on-device AI / NLP backends supported by Lirih. */
object LocalAiModelCatalog {
    val MODELS: List<LocalAiModelSpec> =
        listOf(
            LocalAiModelSpec(
                id = "lirih-nlp-builtin",
                name = "Lirih Local NLP Engine",
                description = "Instant bilingual (ID/EN) smart-folder categorizer, checklist & topic extractor.",
                sizeLabel = "0 MB · Built-in",
                supportsNpu = false,
                builtIn = true,
            ),
            LocalAiModelSpec(
                id = "gemma-litert-npu",
                name = "Gemma 2B / LiteRT-LM (NPU Pack)",
                description = "Optional on-device neural model pack (provide a direct HTTPS .litertlm / .task URL to download).",
                sizeLabel = "External pack · NPU ready",
                supportsNpu = true,
                builtIn = false,
                fileName = "gemma_litert_npu.bin",
            ),
            LocalAiModelSpec(
                id = "lirih-topic-vocab",
                name = "Extended Multilingual NLP Pack",
                description = "Optional custom dictionary/vocabulary pack for deeper topic clustering offline.",
                sizeLabel = "External pack · Offline",
                supportsNpu = false,
                builtIn = false,
                fileName = "lirih_topic_vocab.bin",
            ),
        )
}
