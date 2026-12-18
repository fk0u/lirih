package id.biz.litexly.lirih.app.feature

import com.google.zxing.common.BitMatrix
import com.google.zxing.qrcode.decoder.Decoder
import id.biz.litexly.lirih.app.feature.importwa.presentation.DesktopWhatsAppImportParser
import id.biz.litexly.lirih.app.feature.importwa.presentation.ImportWaParseOutcome
import id.biz.litexly.lirih.app.feature.pairing.presentation.ZxingQrMatrixEncoder
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class Phase8bPlatformTest {
    @Test
    fun zxingQrMatrixEncoderRoundTripsThroughDecoder() {
        val payload = "lirih-v1-pair:session=abc123def456:pk=deadbeefcafebabe"
        val matrix = ZxingQrMatrixEncoder.encode(payload)
        assertTrue(matrix.size >= 21)
        assertEquals(matrix.size * matrix.size, matrix.modules.size)

        val bitMatrix = BitMatrix(matrix.size)
        for (y in 0 until matrix.size) {
            for (x in 0 until matrix.size) {
                if (matrix.get(x, y)) bitMatrix.set(x, y)
            }
        }
        val decoded = Decoder().decode(bitMatrix).text
        assertEquals(payload, decoded)
    }

    @Test
    fun desktopWhatsAppImportParserParsesAndDisambiguates() {
        val parser = DesktopWhatsAppImportParser()
        val sample =
            """
            01/02/2026, 09:15 - Messages and calls are end-to-end encrypted.
            01/02/2026, 09:16 - Me: First synthetic note
            01/02/2026, 09:17 - Me: <Media omitted>
            """.trimIndent()

        val ambiguous = assertIs<ImportWaParseOutcome.AmbiguousDate>(parser.parse(sample, preferDayFirst = null))
        assertTrue(ambiguous.previewLines.isNotEmpty())

        val ready = assertIs<ImportWaParseOutcome.Ready>(parser.parse(sample, preferDayFirst = true))
        assertEquals(listOf("First synthetic note"), ready.bodies)
        assertEquals(1, ready.omittedMediaCount)
        assertEquals(1, ready.skippedSystemMessages)
    }
}
