package id.biz.litexly.lirih.core.importwa

import id.biz.litexly.lirih.core.crypto.JvmSodiumCrypto
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

/**
 * Tests WhatsApp text export parsing using synthetic anonymized fixtures only
 * (never real user exports, I-14).
 */
class WhatsAppImporterTest {
    private val sodium = JvmSodiumCrypto()

    @Test
    fun parsesIosExportWithUnicodeMarksContinuationsSystemAndMediaOmitted() {
        val fixture =
            """
            |${'\u200E'}[29.01.26, 23:33:00] Messages and calls are end-to-end encrypted.
            |${'\u200E'}[29.01.26, 23:34:10] Self: Buy groceries
            |milk and bread
            |coffee beans
            |[29.01.26, 23:35:00] Self: <Media omitted>
            |[30.01.26, 08:15:45] Self: https://lirih.dev
            """.trimMargin()

        val result = assertIs<WhatsAppParseResult.Parsed>(WhatsAppImporter.parse(sodium, fixture))
        assertEquals(DateOrder.DMY, result.dateOrderUsed)
        assertEquals(1, result.skippedSystemMessages)
        assertEquals(1, result.omittedMediaCount)
        assertEquals(2, result.messages.size)
        assertEquals("2026-01-29T23:34:10", result.messages[0].timestampIso)
        assertEquals("Buy groceries\nmilk and bread\ncoffee beans", result.messages[0].body)
        assertEquals("2026-01-30T08:15:45", result.messages[1].timestampIso)

        // Idempotent re-import: passing existing dedup keys imports 0 duplicates
        val existingKeys = result.messages.map { it.dedupKeyHex }.toSet()
        val reimport =
            assertIs<WhatsAppParseResult.Parsed>(
                WhatsAppImporter.parse(sodium, fixture, existingDedupKeys = existingKeys),
            )
        assertEquals(0, reimport.messages.size)
    }

    @Test
    fun parsesAndroidExportAndDetectsMdyDates() {
        val fixture =
            """
            |01/29/26, 9:15 PM - Messages and calls are end-to-end encrypted.
            |01/29/26, 9:16 PM - Me: First Android note
            |01/30/26, 10:00 AM - Me: <Media tidak disertakan>
            |01/31/26, 10:05 AM - Me: Second Android note
            """.trimMargin()

        val result = assertIs<WhatsAppParseResult.Parsed>(WhatsAppImporter.parse(sodium, fixture))
        assertEquals(DateOrder.MDY, result.dateOrderUsed)
        assertEquals(1, result.skippedSystemMessages)
        assertEquals(1, result.omittedMediaCount)
        assertEquals(2, result.messages.size)
        assertEquals("2026-01-29T9:16 PM", result.messages[0].timestampIso)
        assertEquals("First Android note", result.messages[0].body)
    }

    @Test
    fun requestsThreeMessagePreviewWhenDateOrderIsAmbiguous() {
        val ambiguous =
            """
            |03/04/26, 09:00 - Me: Note one
            |04/05/26, 10:00 - Me: Note two
            |05/06/26, 11:00 - Me: Note three
            |06/07/26, 12:00 - Me: Note four
            """.trimMargin()

        val needsChoice =
            assertIs<WhatsAppParseResult.NeedsDateDisambiguation>(
                WhatsAppImporter.parse(sodium, ambiguous),
            )
        assertEquals(3, needsChoice.previewLines.size)

        val resolved =
            assertIs<WhatsAppParseResult.Parsed>(
                WhatsAppImporter.parse(sodium, ambiguous, forcedDateOrder = DateOrder.DMY),
            )
        assertEquals(DateOrder.DMY, resolved.dateOrderUsed)
        assertEquals(4, resolved.messages.size)
        assertEquals("2026-04-03T09:00", resolved.messages[0].timestampIso)
    }
}
