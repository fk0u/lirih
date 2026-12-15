package id.biz.litexly.lirih.desktop

import id.biz.litexly.lirih.app.platform.HardwareKeystore
import java.util.Base64

/**
 * OS-native Desktop keystore channel (I-4):
 * - Windows: DPAPI (`ProtectedData` CurrentUser scope via PowerShell)
 * - Linux: `libsecret` (`secret-tool` D-Bus Secret Service)
 * - macOS: Keychain (`security` CLI, Phase 2 portable)
 */
class DesktopHardwareKeystore : HardwareKeystore {
    private val osName: String = System.getProperty("os.name", "").lowercase()

    override fun isStrongBoxBacked(): Boolean = false

    override fun currentBootCount(): Int = 0

    override fun wrapWithDeviceKey(plaintext: ByteArray): ByteArray =
        when {
            osName.contains("win") -> dpapiProtect(plaintext)
            osName.contains("linux") -> libsecretStoreAndReturnRef(plaintext)
            osName.contains("mac") -> macKeychainStoreAndReturnRef(plaintext)
            else -> error("Unsupported desktop OS for hardware keystore")
        }

    override fun unwrapWithDeviceKey(ciphertext: ByteArray): ByteArray =
        when {
            osName.contains("win") -> dpapiUnprotect(ciphertext)
            osName.contains("linux") -> libsecretLookup()
            osName.contains("mac") -> macKeychainLookup()
            else -> error("Unsupported desktop OS for hardware keystore")
        }

    override fun wrapWithBiometricKey(plaintext: ByteArray): ByteArray = wrapWithDeviceKey(plaintext)

    override fun unwrapWithBiometricKey(ciphertext: ByteArray): ByteArray = unwrapWithDeviceKey(ciphertext)

    override fun invalidateBiometricKey() = Unit

    private fun dpapiProtect(plaintext: ByteArray): ByteArray {
        val b64 = Base64.getEncoder().encodeToString(plaintext)
        val script =
            "Add-Type -AssemblyName System.Security; " +
                "\$b=[Convert]::FromBase64String('$b64'); " +
                "\$e=[System.Security.Cryptography.ProtectedData]::Protect(\$b,\$null,'CurrentUser'); " +
                "[Convert]::ToBase64String(\$e)"
        val out = runProcess(listOf("powershell", "-NoProfile", "-Command", script))
        return Base64.getDecoder().decode(out.trim())
    }

    private fun dpapiUnprotect(ciphertext: ByteArray): ByteArray {
        val b64 = Base64.getEncoder().encodeToString(ciphertext)
        val script =
            "Add-Type -AssemblyName System.Security; " +
                "\$b=[Convert]::FromBase64String('$b64'); " +
                "\$d=[System.Security.Cryptography.ProtectedData]::Unprotect(\$b,\$null,'CurrentUser'); " +
                "[Convert]::ToBase64String(\$d)"
        val out = runProcess(listOf("powershell", "-NoProfile", "-Command", script))
        return Base64.getDecoder().decode(out.trim())
    }

    private fun libsecretStoreAndReturnRef(plaintext: ByteArray): ByteArray {
        val b64 = Base64.getEncoder().encodeToString(plaintext)
        val proc =
            ProcessBuilder("secret-tool", "store", "--label=Lirih Vault Key", "service", SERVICE_NAME, "account", ACCOUNT_NAME)
                .start()
        proc.outputStream.use { it.write(b64.encodeToByteArray()) }
        check(proc.waitFor() == 0) { "libsecret store failed" }
        return REF_MARKER.encodeToByteArray()
    }

    private fun libsecretLookup(): ByteArray {
        val out = runProcess(listOf("secret-tool", "lookup", "service", SERVICE_NAME, "account", ACCOUNT_NAME))
        return Base64.getDecoder().decode(out.trim())
    }

    private fun macKeychainStoreAndReturnRef(plaintext: ByteArray): ByteArray {
        val b64 = Base64.getEncoder().encodeToString(plaintext)
        runProcess(listOf("security", "add-generic-password", "-U", "-s", SERVICE_NAME, "-a", ACCOUNT_NAME, "-w", b64))
        return REF_MARKER.encodeToByteArray()
    }

    private fun macKeychainLookup(): ByteArray {
        val out = runProcess(listOf("security", "find-generic-password", "-s", SERVICE_NAME, "-a", ACCOUNT_NAME, "-w"))
        return Base64.getDecoder().decode(out.trim())
    }

    private fun runProcess(cmd: List<String>): String {
        val proc = ProcessBuilder(cmd).redirectErrorStream(true).start()
        val output = proc.inputStream.bufferedReader().readText()
        check(proc.waitFor() == 0) { "Keystore command failed" }
        return output
    }

    private companion object {
        const val SERVICE_NAME: String = "id.biz.litexly.lirih"
        const val ACCOUNT_NAME: String = "dwk-v1"
        const val REF_MARKER: String = "keyring-ref-v1"
    }
}
