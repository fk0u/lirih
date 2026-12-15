package id.biz.litexly.lirih.app.feature

import androidx.compose.ui.graphics.Color
import id.biz.litexly.lirih.app.core.theme.LirihDarkColorScheme
import id.biz.litexly.lirih.app.core.theme.LirihLightColorScheme
import id.biz.litexly.lirih.app.feature.notes.presentation.NoteSyncStatus
import id.biz.litexly.lirih.app.feature.notes.presentation.NotesEffect
import id.biz.litexly.lirih.app.feature.notes.presentation.NotesIntent
import id.biz.litexly.lirih.app.feature.notes.presentation.NotesReducer
import id.biz.litexly.lirih.app.feature.notes.presentation.NotesUiState
import id.biz.litexly.lirih.app.feature.pairing.presentation.PairingIntent
import id.biz.litexly.lirih.app.feature.pairing.presentation.PairingReducer
import id.biz.litexly.lirih.app.feature.pairing.presentation.PairingStage
import id.biz.litexly.lirih.app.feature.pairing.presentation.PairingUiState
import id.biz.litexly.lirih.app.feature.recovery.presentation.RecoveryIntent
import id.biz.litexly.lirih.app.feature.recovery.presentation.RecoveryReducer
import id.biz.litexly.lirih.app.feature.recovery.presentation.RecoveryUiState
import kotlin.math.pow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class FeaturesMviTest {
    @Test
    fun notesInstantBubbleSearchAndTenNoteRecoveryNudge() {
        var state = NotesUiState()
        repeat(10) { i ->
            state = NotesReducer.reduce(state, NotesIntent.ComposerChanged("Note number ${i + 1}")).first
            state = NotesReducer.reduce(state, NotesIntent.SendNote(nowMs = (i + 1).toLong())).first
        }
        assertEquals(10, state.notes.size)
        assertEquals(NoteSyncStatus.PENDING_CLOCK, state.notes.first().syncStatus)
        assertTrue(state.shouldNudgeRecoveryKey)

        // Mark first synced -> clock becomes check
        state = NotesReducer.reduce(state, NotesIntent.MarkSynced(state.notes.first().id)).first
        assertEquals(NoteSyncStatus.SYNCED_CHECK, state.notes.first().syncStatus)

        // Local search filter
        state = NotesReducer.reduce(state, NotesIntent.SearchQueryChanged("number 7")).first
        assertEquals(1, state.visibleNotes.size)
        assertEquals("Note number 7", state.visibleNotes.first().body)

        // Explicit Copy button emits sensitive clipboard effect (I-17)
        val (_, effect) = NotesReducer.reduce(state, NotesIntent.CopyNote(state.notes.first().id))
        val copyEffect = assertIs<NotesEffect.CopyToSensitiveClipboard>(effect)
        assertEquals("Note number 1", copyEffect.text)
    }

    @Test
    fun pairingHoldToConfirmExpiryAndDuplicateAbort() {
        var state = PairingReducer.reduce(PairingUiState(), PairingIntent.StartSession("qr-data"))
        assertEquals(PairingStage.SHOWING_QR, state.stage)

        // Expiry at 0s
        val expired = PairingReducer.reduce(state, PairingIntent.TickSecond(0))
        assertEquals(PairingStage.EXPIRED, expired.stage)

        // Peer joins -> 6-digit SAS -> hold 1.5s confirms
        state = PairingReducer.reduce(state, PairingIntent.PeerJoined("482 917"))
        assertEquals(PairingStage.CONFIRM_SAS, state.stage)
        state = PairingReducer.reduce(state, PairingIntent.UpdateHoldProgress(750L))
        assertEquals(PairingStage.CONFIRM_SAS, state.stage)
        state = PairingReducer.reduce(state, PairingIntent.UpdateHoldProgress(1_500L))
        assertEquals(PairingStage.COMPLETED, state.stage)

        // Duplicate joiner aborts single-use QR (I-12)
        val aborted = PairingReducer.reduce(PairingUiState(stage = PairingStage.SHOWING_QR), PairingIntent.AbortDuplicateJoin)
        assertEquals(PairingStage.ABORTED_REUSE, aborted.stage)
    }

    @Test
    fun recoveryThreeWordVerification() {
        val words = List(24) { "word${it + 1}" }
        var state = RecoveryReducer.reduce(RecoveryUiState(), RecoveryIntent.RevealWords(words))
        state = RecoveryReducer.reduce(state, RecoveryIntent.AnswerChanged(2, "word3"))
        state = RecoveryReducer.reduce(state, RecoveryIntent.AnswerChanged(11, "word12"))
        state = RecoveryReducer.reduce(state, RecoveryIntent.AnswerChanged(23, "wrong"))
        state = RecoveryReducer.reduce(state, RecoveryIntent.VerifyAnswers)
        assertFalse(state.verified)

        state = RecoveryReducer.reduce(state, RecoveryIntent.AnswerChanged(23, "word24"))
        state = RecoveryReducer.reduce(state, RecoveryIntent.VerifyAnswers)
        assertTrue(state.verified)
    }

    @Test
    fun allBrandThemePairsMeetWcagAaContrast() {
        fun relLuminance(c: Color): Double {
            fun chan(v: Float): Double = if (v <= 0.03928f) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)
            return 0.2126 * chan(c.red) + 0.7152 * chan(c.green) + 0.0722 * chan(c.blue)
        }

        fun contrast(
            fg: Color,
            bg: Color,
        ): Double {
            val l1 = relLuminance(fg)
            val l2 = relLuminance(bg)
            return (maxOf(l1, l2) + 0.05) / (minOf(l1, l2) + 0.05)
        }

        val pairs =
            listOf(
                LirihLightColorScheme.onPrimary to LirihLightColorScheme.primary,
                LirihLightColorScheme.onPrimaryContainer to LirihLightColorScheme.primaryContainer,
                LirihLightColorScheme.onSurface to LirihLightColorScheme.surface,
                LirihLightColorScheme.onError to LirihLightColorScheme.error,
                LirihLightColorScheme.onErrorContainer to LirihLightColorScheme.errorContainer,
                LirihDarkColorScheme.onPrimary to LirihDarkColorScheme.primary,
                LirihDarkColorScheme.onPrimaryContainer to LirihDarkColorScheme.primaryContainer,
                LirihDarkColorScheme.onSurface to LirihDarkColorScheme.surface,
                LirihDarkColorScheme.onError to LirihDarkColorScheme.error,
                LirihDarkColorScheme.onErrorContainer to LirihDarkColorScheme.errorContainer,
            )
        for ((fg, bg) in pairs) {
            assertTrue(contrast(fg, bg) >= 4.5, "Contrast pair below WCAG AA 4.5:1")
        }
    }
}
