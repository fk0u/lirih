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
import id.biz.litexly.lirih.app.feature.importwa.presentation.DesktopWhatsAppImportParser
import id.biz.litexly.lirih.app.feature.pairing.presentation.ZxingQrMatrixEncoder
import id.biz.litexly.lirih.app.platform.DesktopVaultPlatformCrypto

fun main() =
    application {
        val security = DesktopSecurityHelpers()
        val storage = DesktopEncryptedVaultStorage(DesktopHardwareKeystore())
        val whatsAppParser = DesktopWhatsAppImportParser()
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
                platformCrypto = DesktopVaultPlatformCrypto,
                nowMsProvider = System::currentTimeMillis,
            )
        }
    }
