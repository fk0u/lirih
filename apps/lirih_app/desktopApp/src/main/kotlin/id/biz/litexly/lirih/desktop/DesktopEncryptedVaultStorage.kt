package id.biz.litexly.lirih.desktop

import id.biz.litexly.lirih.app.core.storage.LocalVaultStorage
import id.biz.litexly.lirih.app.core.storage.PersistedVaultSnapshot
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * Atomic, OS-keystore-encrypted local vault storage on Desktop (I-4).
 * Stored in user home `~/.lirih/lirih_vault.enc`.
 */
class DesktopEncryptedVaultStorage(
    private val keystore: DesktopHardwareKeystore,
) : LocalVaultStorage {
    private val dir = File(System.getProperty("user.home"), ".lirih").apply { mkdirs() }
    private val file = File(dir, "lirih_vault.enc")
    private val tmpFile = File(dir, "lirih_vault.enc.tmp")
    private val json = Json { ignoreUnknownKeys = true }

    override fun loadSnapshot(): PersistedVaultSnapshot? {
        if (!file.exists()) return null
        return try {
            val raw = file.readBytes()
            val plaintext = keystore.unwrapWithDeviceKey(raw)
            json.decodeFromString<PersistedVaultSnapshot>(plaintext.decodeToString())
        } catch (_: Exception) {
            null
        }
    }

    override fun saveSnapshot(snapshot: PersistedVaultSnapshot) {
        val plaintext = json.encodeToString(snapshot).encodeToByteArray()
        val wrapped = keystore.wrapWithDeviceKey(plaintext)
        tmpFile.writeBytes(wrapped)
        Files.move(tmpFile.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
    }
}
