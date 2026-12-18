package id.biz.litexly.lirih

import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.fragment.app.FragmentActivity
import id.biz.litexly.lirih.app.LirihApp
import id.biz.litexly.lirih.app.feature.pairing.presentation.ZxingQrMatrixEncoder

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // I-17: FLAG_SECURE enabled by default (user-toggleable in Settings)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        val security = AndroidSecurityHelpers(this)
        val keystore = AndroidHardwareKeystore(this)
        val storage = AndroidEncryptedVaultStorage(this, keystore)
        val biometric = AndroidBiometricAuthenticator(this)
        val sharedText = extractSafeSharedText(intent)
        setContent {
            LirihApp(
                sharedInitialText = sharedText,
                clipboard = security,
                screenProtection = security,
                storage = storage,
                biometric = biometric,
                qrEncoder = ZxingQrMatrixEncoder,
                nowMsProvider = System::currentTimeMillis,
                bootCountProvider = keystore::currentBootCount,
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
