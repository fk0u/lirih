package id.biz.litexly.lirih.app.feature

import id.biz.litexly.lirih.app.feature.importwa.presentation.ImportWaIntent
import id.biz.litexly.lirih.app.feature.importwa.presentation.ImportWaParseOutcome
import id.biz.litexly.lirih.app.feature.importwa.presentation.ImportWaReducer
import id.biz.litexly.lirih.app.feature.importwa.presentation.ImportWaStage
import id.biz.litexly.lirih.app.feature.importwa.presentation.ImportWaUiState
import id.biz.litexly.lirih.app.feature.importwa.presentation.UnavailableWhatsAppImportParser
import id.biz.litexly.lirih.app.feature.pairing.presentation.FallbackQrMatrixEncoder
import id.biz.litexly.lirih.app.platform.UnavailableBiometricAuthenticator
import id.biz.litexly.lirih.core.importwa.DateOrder
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class Phase8UiStateTest {
    @Test
    fun fallbackQrMatrixEncoderProduces21x21WithThreeFinders() {
        val m1 = FallbackQrMatrixEncoder.encode("lirih-session-123")
        val m2 = FallbackQrMatrixEncoder.encode("lirih-session-123")
        assertEquals(21, m1.size)
        assertEquals(21 * 21, m1.modules.size)
        assertEquals(m1, m2)

        // Three corner finder patterns (outer border, inner ring, 3x3 center)
        assertTrue(m1.get(0, 0))
        assertFalse(m1.get(1, 1))
        assertTrue(m1.get(3, 3))
        assertTrue(m1.get(20, 0))
        assertFalse(m1.get(19, 1))
        assertTrue(m1.get(17, 3))
        assertTrue(m1.get(0, 20))
        assertFalse(m1.get(1, 19))
        assertTrue(m1.get(3, 17))
    }

    @Test
    fun importWaReducerTransitionsThroughAllStages() {
        var state = ImportWaUiState()
        assertEquals(ImportWaStage.SELECT_FILE, state.stage)
        assertEquals(0f, state.progressFraction)

        val preview = listOf("01/02/2026 09:00 — Note A", "03/04/2026 10:00 — Note B")
        state = ImportWaReducer.reduce(state, ImportWaIntent.DateAmbiguous(preview))
        assertEquals(ImportWaStage.DISAMBIGUATE_DATE, state.stage)
        assertEquals(preview, state.previewDateLines)

        state = ImportWaReducer.reduce(state, ImportWaIntent.ChooseDateOrder(DateOrder.DMY))
        assertEquals(ImportWaStage.PREVIEW, state.stage)
        assertTrue(state.previewDateLines.isEmpty())

        state =
            ImportWaReducer.reduce(
                state,
                ImportWaIntent.PreviewReady(totalMessages = 4, omittedMediaCount = 1, skippedSystemMessages = 2),
            )
        assertEquals(4, state.totalMessages)
        assertEquals(1, state.omittedMediaCount)
        assertEquals(2, state.skippedSystemMessages)

        state = ImportWaReducer.reduce(state, ImportWaIntent.BatchProgress(importedSoFar = 2))
        assertEquals(ImportWaStage.IMPORTING, state.stage)
        assertEquals(0.5f, state.progressFraction)

        state = ImportWaReducer.reduce(state, ImportWaIntent.CompletedAndCacheCleared)
        assertEquals(ImportWaStage.DONE, state.stage)
        assertTrue(state.cachedCopyDeleted)
        assertEquals(4, state.importedMessages)
        assertEquals(1f, state.progressFraction)
    }

    @Test
    fun unavailableDefaultsFailClosed() {
        assertFalse(UnavailableBiometricAuthenticator.isAvailable())
        var failed = false
        UnavailableBiometricAuthenticator.authenticate(
            title = "Unlock",
            subtitle = "Test",
            onSuccess = { error("Must not succeed") },
            onFailure = { failed = it.isNotBlank() },
        )
        assertTrue(failed)

        val parsed = UnavailableWhatsAppImportParser.parse("sample", preferDayFirst = true)
        assertIs<ImportWaParseOutcome.Error>(parsed)
    }
}
