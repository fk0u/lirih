package id.biz.litexly.lirih.app.feature.importwa.presentation

import id.biz.litexly.lirih.core.importwa.DateOrder
import id.biz.litexly.lirih.core.importwa.WhatsAppImporter
import id.biz.litexly.lirih.core.importwa.WhatsAppParseResult
import java.security.MessageDigest

/**
 * Local-only Android WhatsApp export parser backed by [WhatsAppImporter.parseWithHasher]
 * using SHA-256 for local deduplication keys (no network, no plaintext upload).
 */
class AndroidWhatsAppImportParser : WhatsAppImportParser {
    override fun parse(
        rawText: String,
        preferDayFirst: Boolean?,
    ): ImportWaParseOutcome {
        val forcedOrder = preferDayFirst?.let { if (it) DateOrder.DMY else DateOrder.MDY }
        val result =
            WhatsAppImporter.parseWithHasher(
                hash32 = { data -> MessageDigest.getInstance("SHA-256").digest(data) },
                rawText = rawText,
                forcedDateOrder = forcedOrder,
            )
        return when (result) {
            is WhatsAppParseResult.NeedsDateDisambiguation -> {
                ImportWaParseOutcome.AmbiguousDate(result.previewLines)
            }

            is WhatsAppParseResult.Parsed -> {
                ImportWaParseOutcome.Ready(
                    bodies = result.messages.map { it.body },
                    omittedMediaCount = result.omittedMediaCount,
                    skippedSystemMessages = result.skippedSystemMessages,
                )
            }
        }
    }
}
