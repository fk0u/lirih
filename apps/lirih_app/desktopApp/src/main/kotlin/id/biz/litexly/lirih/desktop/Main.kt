package id.biz.litexly.lirih.desktop

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import id.biz.litexly.lirih.app.LirihApp
import id.biz.litexly.lirih.app.ai.FileBackedLocalAiModelManager
import id.biz.litexly.lirih.app.feature.importwa.presentation.DesktopWhatsAppImportParser
import id.biz.litexly.lirih.app.feature.importwa.presentation.WhatsAppFilePicker
import id.biz.litexly.lirih.app.feature.importwa.presentation.ZipChatExtractor
import id.biz.litexly.lirih.app.feature.pairing.presentation.ZxingQrMatrixEncoder
import id.biz.litexly.lirih.app.platform.DesktopVaultPlatformCrypto
import java.awt.FileDialog
import java.awt.Frame
import java.io.File

fun main() =
    application {
        val security = DesktopSecurityHelpers()
        val storage = DesktopEncryptedVaultStorage(DesktopHardwareKeystore())
        val whatsAppParser = DesktopWhatsAppImportParser()
        val modelManager = FileBackedLocalAiModelManager(File(System.getProperty("user.home"), ".lirih/ai_models"))
        val whatsAppFilePicker =
            WhatsAppFilePicker { onLoaded, onError ->
                try {
                    val dialog = FileDialog(null as Frame?, "Select WhatsApp .zip or .txt Export", FileDialog.LOAD)
                    dialog.isVisible = true
                    val dir = dialog.directory
                    val name = dialog.file
                    if (dir != null && name != null) {
                        val file = File(dir, name)
                        val text =
                            file.inputStream().use { stream ->
                                if (name.lowercase().endsWith(".zip")) {
                                    ZipChatExtractor.extractFromZipStream(stream)
                                } else {
                                    ZipChatExtractor.readBoundedUtf8(stream)
                                }
                            }
                        if (text.isNullOrBlank()) {
                            onError("No readable WhatsApp .txt chat found inside $name.")
                        } else {
                            onLoaded(name, text)
                        }
                    }
                } catch (e: Exception) {
                    onError("Could not read file (${e::class.simpleName ?: "IOError"}).")
                }
            }
        Window(
            onCloseRequest = ::exitApplication,
            title = "Lirih",
            onPreviewKeyEvent = { event ->
                // Quick-capture shortcut: Ctrl+Shift+L (Windows/Linux) or Cmd+Shift+L (macOS)
                val isCaptureShortcut =
                    event.type == KeyEventType.KeyDown &&
                        event.key == Key.L &&
                        event.isShiftPressed &&
                        (event.isCtrlPressed || event.isMetaPressed)
                isCaptureShortcut
            },
        ) {
            LirihApp(
                clipboard = security,
                storage = storage,
                qrEncoder = ZxingQrMatrixEncoder,
                whatsAppParser = whatsAppParser,
                whatsAppFilePicker = whatsAppFilePicker,
                modelManager = modelManager,
                platformCrypto = DesktopVaultPlatformCrypto,
                nowMsProvider = System::currentTimeMillis,
            )
        }
    }
