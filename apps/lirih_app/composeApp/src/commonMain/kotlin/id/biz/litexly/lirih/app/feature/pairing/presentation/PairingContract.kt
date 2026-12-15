package id.biz.litexly.lirih.app.feature.pairing.presentation

import id.biz.litexly.lirih.app.core.mvi.UiIntent
import id.biz.litexly.lirih.app.core.mvi.UiState

enum class PairingStage {
    REAUTH_REQUIRED,
    SHOWING_QR,
    CONFIRM_SAS,
    COMPLETED,
    EXPIRED,
    ABORTED_REUSE,
}

data class PairingUiState(
    val stage: PairingStage = PairingStage.REAUTH_REQUIRED,
    val qrPayloadText: String = "",
    val remainingSeconds: Int = QR_TTL_SECONDS,
    val sasCode: String = "",
    val holdProgressMs: Long = 0L,
) : UiState {
    val holdProgressFraction: Float
        get() = (holdProgressMs.toFloat() / HOLD_TO_CONFIRM_MS.toFloat()).coerceIn(0f, 1f)

    companion object {
        const val QR_TTL_SECONDS: Int = 90
        const val HOLD_TO_CONFIRM_MS: Long = 1_500L
        const val QR_WARNING_COPY: String = "Never send or screenshot this QR to anyone, including us."
    }
}

sealed interface PairingIntent : UiIntent {
    data class StartSession(
        val qrPayload: String,
    ) : PairingIntent

    data class TickSecond(
        val secondsLeft: Int,
    ) : PairingIntent

    data class PeerJoined(
        val sasCode: String,
    ) : PairingIntent

    data class UpdateHoldProgress(
        val heldMs: Long,
    ) : PairingIntent

    data object AbortDuplicateJoin : PairingIntent
}

object PairingReducer {
    fun reduce(
        state: PairingUiState,
        intent: PairingIntent,
    ): PairingUiState =
        when (intent) {
            is PairingIntent.StartSession -> {
                state.copy(
                    stage = PairingStage.SHOWING_QR,
                    qrPayloadText = intent.qrPayload,
                    remainingSeconds = PairingUiState.QR_TTL_SECONDS,
                    holdProgressMs = 0L,
                )
            }

            is PairingIntent.TickSecond -> {
                if (state.stage == PairingStage.SHOWING_QR && intent.secondsLeft <= 0) {
                    state.copy(stage = PairingStage.EXPIRED, remainingSeconds = 0, qrPayloadText = "")
                } else {
                    state.copy(remainingSeconds = intent.secondsLeft.coerceAtLeast(0))
                }
            }

            is PairingIntent.PeerJoined -> {
                if (state.stage == PairingStage.SHOWING_QR) {
                    state.copy(stage = PairingStage.CONFIRM_SAS, sasCode = intent.sasCode, holdProgressMs = 0L)
                } else {
                    state
                }
            }

            is PairingIntent.UpdateHoldProgress -> {
                if (state.stage == PairingStage.CONFIRM_SAS) {
                    if (intent.heldMs >= PairingUiState.HOLD_TO_CONFIRM_MS) {
                        state.copy(stage = PairingStage.COMPLETED, holdProgressMs = PairingUiState.HOLD_TO_CONFIRM_MS)
                    } else {
                        state.copy(holdProgressMs = intent.heldMs.coerceAtLeast(0L))
                    }
                } else {
                    state
                }
            }

            is PairingIntent.AbortDuplicateJoin -> {
                state.copy(stage = PairingStage.ABORTED_REUSE, qrPayloadText = "", sasCode = "")
            }
        }
}
