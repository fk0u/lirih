package id.biz.litexly.lirih.app.feature.importwa.presentation

import id.biz.litexly.lirih.core.crypto.JvmSodiumCrypto
import id.biz.litexly.lirih.core.importwa.DateOrder
import id.biz.litexly.lirih.core.importwa.WhatsAppImporter
import id.biz.litexly.lirih.core.importwa.WhatsAppParseResult

/**
 * Local-only Desktop WhatsApp export parser backed by [WhatsAppImporter] and [JvmSodiumCrypto].
 * Initializes libsodium lazily so app startup stays fast and never blocks UI rendering.
 */
class DesktopWhatsAppImportParser : WhatsAppImportParser {
    private val sodium: JvmSodiumCrypto by lazy { JvmSodiumCrypto() }

    override fun parse(
        rawText: String,
        preferDayFirst: Boolean?,
    ): ImportWaParseOutcome {
        val forcedOrder = preferDayFirst?.let { if (it) DateOrder.DMY else DateOrder.MDY }
        return when (val result = WhatsAppImporter.parse(sodium, rawText, forcedDateOrder = forcedOrder)) {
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
