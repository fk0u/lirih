package id.biz.litexly.lirih.app.feature

import id.biz.litexly.lirih.app.feature.notes.presentation.NoteSyncStatus
import id.biz.litexly.lirih.app.feature.notes.presentation.NotesIntent
import id.biz.litexly.lirih.app.feature.notes.presentation.NotesReducer
import id.biz.litexly.lirih.app.feature.notes.presentation.NotesUiState
import id.biz.litexly.lirih.app.platform.DesktopVaultPlatformCrypto
import id.biz.litexly.lirih.core.crypto.JvmSodiumCrypto
import id.biz.litexly.lirih.core.errors.LirihResult
import id.biz.litexly.lirih.core.recovery.RecoveryProtocol
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class Phase9FunctionalTest {
    @Test
    fun pbkdf2PinHashVerifiesCorrectPinAndRejectsWrongPin() {
        val (salt1, hash1) = DesktopVaultPlatformCrypto.hashPin("123456")
        val (salt2, hash2) = DesktopVaultPlatformCrypto.hashPin("123456")
        assertNotEquals(salt1, salt2, "Each PIN hash must use a fresh CSPRNG salt")
        assertNotEquals(hash1, hash2)

        assertTrue(DesktopVaultPlatformCrypto.verifyPin("123456", salt1, hash1))
        assertFalse(DesktopVaultPlatformCrypto.verifyPin("654321", salt1, hash1))
        assertFalse(DesktopVaultPlatformCrypto.verifyPin("123456", "not-hex", hash1))
    }

    @Test
    fun bip39RecoveryEntropyEncodesToValid24WordsVerifiedByCore() {
        val entropyHex = DesktopVaultPlatformCrypto.generateRecoveryEntropyHex()
        assertEquals(64, entropyHex.length)
        val words = DesktopVaultPlatformCrypto.entropyHexToMnemonic(entropyHex)
        assertEquals(24, words.size)

        // Cross-check with core RecoveryProtocol.mnemonicToEntropy (verifies BIP39 checksum!)
        val sodium = JvmSodiumCrypto()
        val decoded = assertIs<LirihResult.Ok<ByteArray>>(RecoveryProtocol.mnemonicToEntropy(sodium, words))
        assertEquals(32, decoded.value.size)
    }

    @Test
    fun pairingPayloadIsEphemeralAndSasIsDeterministic() {
        val p1 = DesktopVaultPlatformCrypto.generatePairingSessionPayload("https://notes.example.com")
        val p2 = DesktopVaultPlatformCrypto.generatePairingSessionPayload("https://notes.example.com")
        assertTrue(p1.startsWith("lirih-v1:s="))
        assertNotEquals(p1, p2)

        val sas1 = DesktopVaultPlatformCrypto.derivePairingSas(p1)
        val sas2 = DesktopVaultPlatformCrypto.derivePairingSas(p1)
        assertEquals(sas1, sas2)
        assertEquals(7, sas1.length) // "NNN NNN"
        assertEquals(' ', sas1[3])
    }

    @Test
    fun notesReducerSupportsEditDeleteAndMarkAllSynced() {
        var state = NotesUiState(composerText = "Initial note")
        state = NotesReducer.reduce(state, NotesIntent.SendNote(nowMs = 100L)).first
        assertEquals(1, state.notes.size)
        val noteId = state.notes.first().id
        assertEquals(NoteSyncStatus.PENDING_CLOCK, state.notes.first().syncStatus)

        state = NotesReducer.reduce(state, NotesIntent.MarkAllSynced).first
        assertEquals(NoteSyncStatus.SYNCED_CHECK, state.notes.first().syncStatus)

        state = NotesReducer.reduce(state, NotesIntent.EditNote(noteId, "Edited note")).first
        assertEquals("Edited note", state.notes.first().body)
        assertEquals(NoteSyncStatus.PENDING_CLOCK, state.notes.first().syncStatus)

        state = NotesReducer.reduce(state, NotesIntent.DeleteNote(noteId)).first
        assertTrue(state.notes.isEmpty())
    }
}
