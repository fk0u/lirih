package id.biz.litexly.lirih.app.feature.importwa.presentation

import id.biz.litexly.lirih.app.core.mvi.UiIntent
import id.biz.litexly.lirih.app.core.mvi.UiState
import id.biz.litexly.lirih.core.importwa.DateOrder

enum class ImportWaStage {
    SELECT_FILE,
    DISAMBIGUATE_DATE,
    PREVIEW,
    IMPORTING,
    DONE,
}

data class ImportWaUiState(
    val stage: ImportWaStage = ImportWaStage.SELECT_FILE,
    val previewDateLines: List<String> = emptyList(),
    val totalMessages: Int = 0,
    val importedMessages: Int = 0,
    val omittedMediaCount: Int = 0,
    val skippedSystemMessages: Int = 0,
    val cachedCopyDeleted: Boolean = false,
) : UiState {
    val progressFraction: Float
        get() = if (totalMessages <= 0) 0f else (importedMessages.toFloat() / totalMessages.toFloat()).coerceIn(0f, 1f)

    companion object {
        const val DELETE_ZIP_REMINDER: String =
            "Cached copy deleted. Remember to delete the original plaintext WhatsApp .zip file so it does not sync to cloud backups."
    }
}

sealed interface ImportWaIntent : UiIntent {
    data class DateAmbiguous(
        val previewLines: List<String>,
    ) : ImportWaIntent

    data class ChooseDateOrder(
        val order: DateOrder,
    ) : ImportWaIntent

    data class PreviewReady(
        val totalMessages: Int,
        val omittedMediaCount: Int,
        val skippedSystemMessages: Int,
    ) : ImportWaIntent

    data class BatchProgress(
        val importedSoFar: Int,
    ) : ImportWaIntent

    data object CompletedAndCacheCleared : ImportWaIntent
}

object ImportWaReducer {
    fun reduce(
        state: ImportWaUiState,
        intent: ImportWaIntent,
    ): ImportWaUiState =
        when (intent) {
            is ImportWaIntent.DateAmbiguous -> {
                state.copy(stage = ImportWaStage.DISAMBIGUATE_DATE, previewDateLines = intent.previewLines)
            }

            is ImportWaIntent.ChooseDateOrder -> {
                state.copy(stage = ImportWaStage.PREVIEW, previewDateLines = emptyList())
            }

            is ImportWaIntent.PreviewReady -> {
                state.copy(
                    stage = ImportWaStage.PREVIEW,
                    totalMessages = intent.totalMessages,
                    omittedMediaCount = intent.omittedMediaCount,
                    skippedSystemMessages = intent.skippedSystemMessages,
                )
            }

            is ImportWaIntent.BatchProgress -> {
                state.copy(stage = ImportWaStage.IMPORTING, importedMessages = intent.importedSoFar)
            }

            is ImportWaIntent.CompletedAndCacheCleared -> {
                state.copy(
                    stage = ImportWaStage.DONE,
                    importedMessages = state.totalMessages,
                    cachedCopyDeleted = true,
                )
            }
        }
}
