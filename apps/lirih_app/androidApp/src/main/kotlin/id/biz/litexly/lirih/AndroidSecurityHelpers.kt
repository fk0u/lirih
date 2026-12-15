package id.biz.litexly.lirih

import android.app.Activity
import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import android.os.PersistableBundle
import android.view.WindowManager
import id.biz.litexly.lirih.app.platform.ExifStripper
import id.biz.litexly.lirih.app.platform.ScreenProtectionController
import id.biz.litexly.lirih.app.platform.SensitiveClipboard
import java.io.ByteArrayOutputStream

/** Android security helpers implementing I-16 (EXIF strip) and I-17 (FLAG_SECURE, EXTRA_IS_SENSITIVE). */
class AndroidSecurityHelpers(
    private val activity: Activity,
) : SensitiveClipboard,
    ScreenProtectionController,
    ExifStripper {
    override fun setScreenshotProtectionEnabled(enabled: Boolean) {
        if (enabled) {
            activity.window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            activity.window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    override fun copySensitive(
        text: String,
        autoClearEnabled: Boolean,
    ) {
        val cm = activity.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        val clip = ClipData.newPlainText("Lirih note", text)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            // I-17: mark clipboard item sensitive so OS hides preview & auto-clears
            clip.description.extras =
                PersistableBundle().apply {
                    putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
                }
        }
        cm.setPrimaryClip(clip)
    }

    override fun stripExif(imageBytes: ByteArray): ByteArray {
        // I-16: decode and re-encode JPEG without any EXIF/GPS/camera metadata
        val bitmap = BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.size) ?: return imageBytes
        return try {
            val out = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)
            out.toByteArray()
        } finally {
            bitmap.recycle()
        }
    }
}
