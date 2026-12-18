package id.biz.litexly.lirih

import android.content.Context
import id.biz.litexly.lirih.app.core.storage.LocalVaultStorage
import id.biz.litexly.lirih.app.core.storage.PersistedVaultSnapshot
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

/**
 * Atomic, hardware-keystore-encrypted local vault storage on Android (I-4, I-17).
 * Stored inside app-private `filesDir` with `allowBackup="false"`.
 */
class AndroidEncryptedVaultStorage(
    context: Context,
    private val keystore: AndroidHardwareKeystore,
) : LocalVaultStorage {
    private val file = File(context.filesDir, "lirih_vault.enc")
    private val tmpFile = File(context.filesDir, "lirih_vault.enc.tmp")
    private val json = Json { ignoreUnknownKeys = true }

    override fun loadSnapshot(): PersistedVaultSnapshot? {
        if (!file.exists()) return null
        return try {
            val wrapped = file.readBytes()
            val plaintext = keystore.unwrapWithDeviceKey(wrapped)
            json.decodeFromString<PersistedVaultSnapshot>(plaintext.decodeToString())
        } catch (_: Exception) {
            null
        }
    }

    override fun saveSnapshot(snapshot: PersistedVaultSnapshot) {
        val plaintext = json.encodeToString(snapshot).encodeToByteArray()
        val wrapped = keystore.wrapWithDeviceKey(plaintext)
        tmpFile.writeBytes(wrapped)
        tmpFile.renameTo(file)
    }
}
