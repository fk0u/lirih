package id.biz.litexly.lirih

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.fragment.app.FragmentActivity
import id.biz.litexly.lirih.app.LirihApp
import id.biz.litexly.lirih.app.ai.FileBackedLocalAiModelManager
import id.biz.litexly.lirih.app.feature.importwa.presentation.AndroidWhatsAppImportParser
import id.biz.litexly.lirih.app.feature.importwa.presentation.WhatsAppFilePicker
import id.biz.litexly.lirih.app.feature.importwa.presentation.ZipChatExtractor
import id.biz.litexly.lirih.app.feature.pairing.presentation.ZxingQrMatrixEncoder
import id.biz.litexly.lirih.app.platform.AndroidVaultPlatformCrypto
import java.io.File

class MainActivity : FragmentActivity() {
    private var appInBackground by mutableStateOf(false)
    private var pendingPickSuccess: ((String, String) -> Unit)? = null
    private var pendingPickError: ((String) -> Unit)? = null

    private val waDocumentLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
            val onLoaded = pendingPickSuccess
            val onError = pendingPickError
            pendingPickSuccess = null
            pendingPickError = null
            if (uri == null) return@registerForActivityResult
            // Offload ZIP/TXT I/O off the main thread to prevent ANR on large exports
            Thread {
                try {
                    val fileName = resolveDisplayName(uri) ?: "whatsapp_export"
                    val isZip =
                        fileName.lowercase().endsWith(".zip") ||
                            contentResolver.getType(uri)?.contains("zip") == true
                    val extracted =
                        contentResolver.openInputStream(uri)?.use { stream ->
                            if (isZip) {
                                ZipChatExtractor.extractFromZipStream(stream)
                            } else {
                                ZipChatExtractor.readBoundedUtf8(stream)
                            }
                        }
                    runOnUiThread {
                        if (extracted.isNullOrBlank()) {
                            onError?.invoke("No readable WhatsApp .txt chat found inside this file.")
                        } else {
                            onLoaded?.invoke(fileName, extracted)
                        }
                    }
                } catch (e: Exception) {
                    runOnUiThread {
                        onError?.invoke("Could not read export (${e::class.simpleName ?: "IOError"}).")
                    }
                }
            }.start()
        }

    private fun resolveDisplayName(uri: Uri): String? =
        contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }

    override fun onStart() {
        super.onStart()
        appInBackground = false
    }

    override fun onStop() {
        super.onStop()
        appInBackground = true
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // I-17: FLAG_SECURE enabled by default (user-toggleable in Settings)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        val security = AndroidSecurityHelpers(this)
        val keystore = AndroidHardwareKeystore(this)
        val storage = AndroidEncryptedVaultStorage(this, keystore)
        val biometric = AndroidBiometricAuthenticator(this)
        val whatsAppParser = AndroidWhatsAppImportParser()
        val modelManager = FileBackedLocalAiModelManager(File(filesDir, "ai_models"))
        val whatsAppFilePicker =
            WhatsAppFilePicker { onLoaded, onError ->
                pendingPickSuccess = onLoaded
                pendingPickError = onError
                waDocumentLauncher.launch(arrayOf("application/zip", "application/x-zip-compressed", "text/plain", "*/*"))
            }
        val sharedText = extractSafeSharedText(intent)
        setContent {
            LirihApp(
                sharedInitialText = sharedText,
                clipboard = security,
                screenProtection = security,
                storage = storage,
                biometric = biometric,
                qrEncoder = ZxingQrMatrixEncoder,
                whatsAppParser = whatsAppParser,
                whatsAppFilePicker = whatsAppFilePicker,
                modelManager = modelManager,
                platformCrypto = AndroidVaultPlatformCrypto,
                nowMsProvider = System::currentTimeMillis,
                bootCountProvider = keystore::currentBootCount,
                appInBackground = appInBackground,
            )
        }
    }

    /**
     * Accepts plain text shared from the Android Share Sheet (`ACTION_SEND`).
     * Explicitly ignores any deep-link/browser URI that tries to trigger pairing (I-11).
     */
    private fun extractSafeSharedText(intent: Intent?): String? {
        if (intent?.action != Intent.ACTION_SEND) return null
        if (intent.type != "text/plain") return null
        return intent.getStringExtra(Intent.EXTRA_TEXT)
    }
}
