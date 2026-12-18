package id.biz.litexly.lirih.app.feature.pairing.presentation

import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel

/** Standards-compliant ISO/IEC 18004 QR matrix encoder backed by ZXing (`com.google.zxing:core`). */
object ZxingQrMatrixEncoder : QrMatrixEncoder {
    private val hints =
        mapOf(
            EncodeHintType.CHARACTER_SET to "UTF-8",
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
            EncodeHintType.MARGIN to 0,
        )

    override fun encode(content: String): QrMatrix {
        if (content.isEmpty()) return QrMatrix(0, emptyList())
        val bitMatrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, 0, 0, hints)
        val size = bitMatrix.width
        val modules = ArrayList<Boolean>(size * size)
        for (y in 0 until size) {
            for (x in 0 until size) {
                modules.add(bitMatrix.get(x, y))
            }
        }
        return QrMatrix(size = size, modules = modules)
    }
}
