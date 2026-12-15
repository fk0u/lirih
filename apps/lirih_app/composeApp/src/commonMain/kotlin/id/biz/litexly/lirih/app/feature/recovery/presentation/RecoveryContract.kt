package id.biz.litexly.lirih.app.feature.recovery.presentation

import id.biz.litexly.lirih.app.core.mvi.UiIntent
import id.biz.litexly.lirih.app.core.mvi.UiState

data class RecoveryUiState(
    val words: List<String> = emptyList(),
    val checkIndices: List<Int> = listOf(2, 11, 23),
    val answers: Map<Int, String> = emptyMap(),
    val verified: Boolean = false,
    val errorMessage: String? = null,
) : UiState

sealed interface RecoveryIntent : UiIntent {
    data class RevealWords(
        val words: List<String>,
    ) : RecoveryIntent

    data class AnswerChanged(
        val wordIndex: Int,
        val value: String,
    ) : RecoveryIntent

    data object VerifyAnswers : RecoveryIntent
}

object RecoveryReducer {
    fun reduce(
        state: RecoveryUiState,
        intent: RecoveryIntent,
    ): RecoveryUiState =
        when (intent) {
            is RecoveryIntent.RevealWords -> {
                state.copy(words = intent.words, answers = emptyMap(), verified = false, errorMessage = null)
            }

            is RecoveryIntent.AnswerChanged -> {
                state.copy(
                    answers = state.answers + (intent.wordIndex to intent.value),
                    errorMessage = null,
                )
            }

            is RecoveryIntent.VerifyAnswers -> {
                if (state.words.size != 24) {
                    state.copy(errorMessage = "Recovery Key not loaded")
                } else {
                    val allMatch =
                        state.checkIndices.all { idx ->
                            val expected = state.words[idx]
                            val given = state.answers[idx]?.trim()?.lowercase()
                            given == expected
                        }
                    if (allMatch) {
                        state.copy(verified = true, errorMessage = null)
                    } else {
                        state.copy(verified = false, errorMessage = "One or more words do not match. Check your backup.")
                    }
                }
            }
        }
}
