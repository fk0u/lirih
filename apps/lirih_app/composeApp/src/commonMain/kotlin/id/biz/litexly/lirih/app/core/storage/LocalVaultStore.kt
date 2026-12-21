package id.biz.litexly.lirih.app.core.storage

import id.biz.litexly.lirih.app.feature.devices.presentation.DeviceListItem
import id.biz.litexly.lirih.app.feature.notes.presentation.NoteBubbleItem
import id.biz.litexly.lirih.app.feature.notes.presentation.NoteSyncStatus
import id.biz.litexly.lirih.core.crypto.RandomSource
import id.biz.litexly.lirih.core.crypto.SodiumCrypto
import id.biz.litexly.lirih.core.errors.LirihError
import id.biz.litexly.lirih.core.errors.LirihResult
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class PersistedNote(
    val id: String,
    val body: String,
    val createdAtMs: Long,
    val synced: Boolean,
    val hasPhoto: Boolean = false,
    val folder: String = "",
)

@Serializable
data class PersistedDevice(
    val deviceId: String,
    val decryptedName: String,
    val isCurrentDevice: Boolean,
    val inProbation: Boolean,
    val isRevoked: Boolean,
)

@Serializable
data class PersistedVaultSnapshot(
    val schema: Int = 1,
    val serverUrl: String = "",
    val recoveryKeyBackedUp: Boolean = false,
    val notes: List<PersistedNote> = emptyList(),
    val pinSaltHex: String = "",
    val pinHashHex: String = "",
    val recoveryEntropyHex: String = "",
    val lastPinUnlockMs: Long = 0L,
    val lastPinUnlockBootCount: Int = -1,
    val screenshotProtectionEnabled: Boolean = true,
    val notificationPreviewEnabled: Boolean = false,
    val clipboardAutoClearEnabled: Boolean = true,
    val autoLockTimeoutName: String = "ONE_MINUTE",
    val darkModeEnabled: Boolean = false,
    val devices: List<PersistedDevice> = emptyList(),
)

/** Persistence boundary for encrypted local vault snapshots (atomic write, I-3, I-4). */
interface LocalVaultStorage {
    fun loadSnapshot(): PersistedVaultSnapshot?

    fun saveSnapshot(snapshot: PersistedVaultSnapshot)
}

object InMemoryVaultStorage : LocalVaultStorage {
    override fun loadSnapshot(): PersistedVaultSnapshot? = null

    override fun saveSnapshot(snapshot: PersistedVaultSnapshot) = Unit
}

/**
 * Encrypts and decrypts [PersistedVaultSnapshot] using XChaCha20-Poly1305 with
 * a fresh 192-bit CSPRNG nonce (`nonce24 ‖ ciphertext`, I-1, I-3).
 */
object EncryptedSnapshotCodec {
    private val AAD = "lirih/v1/local-snapshot".encodeToByteArray()
    private val JSON = Json { ignoreUnknownKeys = true }

    fun encrypt(
        sodium: SodiumCrypto,
        random: RandomSource,
        key32: ByteArray,
        snapshot: PersistedVaultSnapshot,
    ): LirihResult<ByteArray> {
        val pt = JSON.encodeToString(snapshot).encodeToByteArray()
        val nonce = random.nextBytes(SodiumCrypto.AEAD_NONCE_BYTES)
        return when (val ct = sodium.aeadEncrypt(key32, nonce, pt, AAD)) {
            is LirihResult.Err -> ct
            is LirihResult.Ok -> LirihResult.Ok(nonce + ct.value)
        }
    }

    fun decrypt(
        sodium: SodiumCrypto,
        key32: ByteArray,
        wireBytes: ByteArray,
    ): LirihResult<PersistedVaultSnapshot> {
        if (wireBytes.size < SodiumCrypto.AEAD_NONCE_BYTES + SodiumCrypto.AEAD_TAG_BYTES) {
            return LirihResult.Err(LirihError.InvalidEncoding("Truncated local snapshot"))
        }
        val nonce = wireBytes.copyOfRange(0, SodiumCrypto.AEAD_NONCE_BYTES)
        val ct = wireBytes.copyOfRange(SodiumCrypto.AEAD_NONCE_BYTES, wireBytes.size)
        val pt =
            when (val res = sodium.aeadDecrypt(key32, nonce, ct, AAD)) {
                is LirihResult.Ok -> res.value
                is LirihResult.Err -> return res
            }
        return try {
            LirihResult.Ok(JSON.decodeFromString<PersistedVaultSnapshot>(pt.decodeToString()))
        } catch (_: Exception) {
            LirihResult.Err(LirihError.InvalidEncoding("Corrupted local snapshot JSON"))
        }
    }
}

fun NoteBubbleItem.toPersisted(): PersistedNote =
    PersistedNote(id, body, createdAtMs, syncStatus == NoteSyncStatus.SYNCED_CHECK, hasPhotoAttachment, folder)

fun PersistedNote.toBubble(): NoteBubbleItem =
    NoteBubbleItem(
        id = id,
        body = body,
        createdAtMs = createdAtMs,
        syncStatus = if (synced) NoteSyncStatus.SYNCED_CHECK else NoteSyncStatus.PENDING_CLOCK,
        hasPhotoAttachment = hasPhoto,
        folder = folder,
    )

fun DeviceListItem.toPersisted(): PersistedDevice =
    PersistedDevice(
        deviceId = deviceId,
        decryptedName = decryptedName,
        isCurrentDevice = isCurrentDevice,
        inProbation = inProbation,
        isRevoked = isRevoked,
    )

fun PersistedDevice.toListItem(): DeviceListItem =
    DeviceListItem(
        deviceId = deviceId,
        decryptedName = decryptedName,
        isCurrentDevice = isCurrentDevice,
        inProbation = inProbation,
        isRevoked = isRevoked,
    )
