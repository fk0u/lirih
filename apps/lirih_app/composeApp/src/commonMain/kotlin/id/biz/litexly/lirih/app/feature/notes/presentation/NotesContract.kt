package id.biz.litexly.lirih.app.feature.notes.presentation

import id.biz.litexly.lirih.app.core.mvi.UiEffect
import id.biz.litexly.lirih.app.core.mvi.UiIntent
import id.biz.litexly.lirih.app.core.mvi.UiState

/** Sync status shown on each bubble: small clock -> check, never spinners (§10). */
enum class NoteSyncStatus {
    PENDING_CLOCK,
    SYNCED_CHECK,
}

data class NoteBubbleItem(
    val id: String,
    val body: String,
    val createdAtMs: Long,
    val syncStatus: NoteSyncStatus,
    val hasPhotoAttachment: Boolean = false,
    val folder: String = "",
)

data class NewDeviceBanner(
    val deviceId: String,
    val displayName: String,
)

data class NotesUiState(
    val notes: List<NoteBubbleItem> = emptyList(),
    val composerText: String = "",
    val searchQuery: String = "",
    val isSearchActive: Boolean = false,
    val recoveryKeyBackedUp: Boolean = false,
    val newDeviceBanner: NewDeviceBanner? = null,
    val securityWarning: String? = null,
) : UiState {
    /** Local on-device search filter (I-16: search never leaves the device). */
    val visibleNotes: List<NoteBubbleItem>
        get() =
            if (searchQuery.isBlank()) {
                notes
            } else {
                notes.filter { it.body.contains(searchQuery.trim(), ignoreCase = true) }
            }

    /** Offer Recovery Key backup after the first 10 notes (§6.6). */
    val shouldNudgeRecoveryKey: Boolean
        get() = !recoveryKeyBackedUp && notes.size >= RECOVERY_NUDGE_THRESHOLD

    companion object {
        const val RECOVERY_NUDGE_THRESHOLD: Int = 10
    }
}

sealed interface NotesIntent : UiIntent {
    data class ComposerChanged(
        val text: String,
    ) : NotesIntent

    data class SendNote(
        val nowMs: Long,
        val hasPhoto: Boolean = false,
        val folder: String = "",
    ) : NotesIntent

    data class MarkSynced(
        val noteId: String,
    ) : NotesIntent

    data object MarkAllSynced : NotesIntent

    data class EditNote(
        val noteId: String,
        val newBody: String,
    ) : NotesIntent

    data class DeleteNote(
        val noteId: String,
    ) : NotesIntent

    data class SearchQueryChanged(
        val query: String,
    ) : NotesIntent

    data class ToggleSearch(
        val active: Boolean,
    ) : NotesIntent

    data class CopyNote(
        val noteId: String,
    ) : NotesIntent

    data object DismissRecoveryNudge : NotesIntent

    data class RevokeBannerDevice(
        val deviceId: String,
    ) : NotesIntent
}

sealed interface NotesEffect : UiEffect {
    data class CopyToSensitiveClipboard(
        val text: String,
    ) : NotesEffect

    data class RequestRevokeReAuth(
        val deviceId: String,
    ) : NotesEffect
}

object NotesReducer {
    fun reduce(
        state: NotesUiState,
        intent: NotesIntent,
    ): Pair<NotesUiState, NotesEffect?> =
        when (intent) {
            is NotesIntent.ComposerChanged -> {
                state.copy(composerText = intent.text) to null
            }

            is NotesIntent.SendNote -> {
                val trimmed = state.composerText.trim()
                if (trimmed.isEmpty() && !intent.hasPhoto) {
                    state to null
                } else {
                    val item =
                        NoteBubbleItem(
                            id = "note-${state.notes.size + 1}-${intent.nowMs}",
                            body = if (trimmed.isEmpty()) "[Encrypted photo]" else trimmed,
                            createdAtMs = intent.nowMs,
                            syncStatus = NoteSyncStatus.PENDING_CLOCK,
                            hasPhotoAttachment = intent.hasPhoto,
                            folder = intent.folder,
                        )
                    state.copy(
                        notes = state.notes + item,
                        composerText = "",
                    ) to null
                }
            }

            is NotesIntent.MarkSynced -> {
                state.copy(
                    notes =
                        state.notes.map {
                            if (it.id == intent.noteId) it.copy(syncStatus = NoteSyncStatus.SYNCED_CHECK) else it
                        },
                ) to null
            }

            is NotesIntent.MarkAllSynced -> {
                state.copy(
                    notes = state.notes.map { it.copy(syncStatus = NoteSyncStatus.SYNCED_CHECK) },
                ) to null
            }

            is NotesIntent.EditNote -> {
                val trimmed = intent.newBody.trim()
                if (trimmed.isEmpty()) {
                    state to null
                } else {
                    state.copy(
                        notes =
                            state.notes.map {
                                if (it.id == intent.noteId) {
                                    it.copy(body = trimmed, syncStatus = NoteSyncStatus.PENDING_CLOCK)
                                } else {
                                    it
                                }
                            },
                    ) to null
                }
            }

            is NotesIntent.DeleteNote -> {
                state.copy(
                    notes = state.notes.filterNot { it.id == intent.noteId },
                ) to null
            }

            is NotesIntent.SearchQueryChanged -> {
                state.copy(searchQuery = intent.query) to null
            }

            is NotesIntent.ToggleSearch -> {
                state.copy(
                    isSearchActive = intent.active,
                    searchQuery = if (intent.active) state.searchQuery else "",
                ) to null
            }

            is NotesIntent.CopyNote -> {
                val note = state.notes.firstOrNull { it.id == intent.noteId }
                state to note?.let { NotesEffect.CopyToSensitiveClipboard(it.body) }
            }

            is NotesIntent.DismissRecoveryNudge -> {
                state.copy(recoveryKeyBackedUp = true) to null
            }

            is NotesIntent.RevokeBannerDevice -> {
                state to NotesEffect.RequestRevokeReAuth(intent.deviceId)
            }
        }
}
