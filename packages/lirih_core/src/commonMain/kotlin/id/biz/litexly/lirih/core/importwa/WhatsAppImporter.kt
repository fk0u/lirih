package id.biz.litexly.lirih.core.importwa

import id.biz.litexly.lirih.core.codec.BinaryWriter
import id.biz.litexly.lirih.core.codec.toHexString
import id.biz.litexly.lirih.core.crypto.DomainCrypto
import id.biz.litexly.lirih.core.crypto.SodiumCrypto
import id.biz.litexly.lirih.core.errors.LirihResult

public enum class DateOrder {
    DMY,
    MDY,
}

public data class ImportedWhatsAppMessage(
    public val dedupKeyHex: String,
    public val timestampIso: String,
    public val sender: String,
    public val body: String,
)

public sealed interface WhatsAppParseResult {
    public data class NeedsDateDisambiguation(
        public val previewLines: List<String>,
    ) : WhatsAppParseResult

    public data class Parsed(
        public val dateOrderUsed: DateOrder,
        public val messages: List<ImportedWhatsAppMessage>,
        public val skippedSystemMessages: Int,
        public val omittedMediaCount: Int,
    ) : WhatsAppParseResult
}

/**
 * Local-only WhatsApp "chat to self" text export parser (`docs/Lirih-Plan.pdf` §09).
 *
 * - Supports iOS (`[dd.MM.yy, HH:mm:ss] Name: msg`) and Android (`dd.MM.yy, HH:mm - Name: msg`).
 * - Strips U+200E / U+200F / U+FEFF control characters.
 * - Joins multi-line continuation lines onto the preceding message.
 * - Skips system messages and counts omitted media placeholders.
 * - Detects ambiguous DMY vs MDY dates and returns a 3-message preview when unresolved.
 * - Computes deterministic BLAKE2b dedup keys (`timestamp + body`) for idempotent re-imports.
 */
public object WhatsAppImporter {
    private const val LABEL_WA_DEDUP: String = "lirih/v1/wa-dedup"

    // Matches iOS: [29.01.18, 23:33:00] ... or [13/05/25 20.41.00] ...
    private val IOS_LINE =
        Regex("""^\[(\d{1,2})[./-](\d{1,2})[./-](\d{2,4})(?:,\s*|\s+)(\d{1,2}[:.]\d{2}(?:[:.]\d{2})?(?:\s*[APap][Mm])?)]\s*(.*)$""")

    // Matches Android: 29.01.18, 23:33 - ... or Indonesian: 13/05/25 20.41 - ...
    private val ANDROID_LINE =
        Regex("""^(\d{1,2})[./-](\d{1,2})[./-](\d{2,4})(?:,\s*|\s+)(\d{1,2}[:.]\d{2}(?:[:.]\d{2})?(?:\s*[APap][Mm])?)\s*-\s*(.*)$""")

    private val MEDIA_OMITTED_MARKERS =
        setOf(
            "<media omitted>",
            "image omitted",
            "video omitted",
            "audio omitted",
            "sticker omitted",
            "document omitted",
            "<media tidak disertakan>",
        )

    private data class RawEntry(
        val firstNum: Int,
        val secondNum: Int,
        val year: Int,
        val timeStr: String,
        val rest: StringBuilder,
    )

    public fun parse(
        sodium: SodiumCrypto,
        rawText: String,
        forcedDateOrder: DateOrder? = null,
        existingDedupKeys: Set<String> = emptySet(),
    ): WhatsAppParseResult =
        parseWithHasher(
            hash32 = { data -> (DomainCrypto.hash(sodium, LABEL_WA_DEDUP, data) as LirihResult.Ok).value },
            rawText = rawText,
            forcedDateOrder = forcedDateOrder,
            existingDedupKeys = existingDedupKeys,
        )

    /**
     * Platform-neutral overload accepting a 32-byte hash function for local dedup keys
     * (used on Android before native `lazysodium-android` is bundled).
     */
    public fun parseWithHasher(
        hash32: (ByteArray) -> ByteArray,
        rawText: String,
        forcedDateOrder: DateOrder? = null,
        existingDedupKeys: Set<String> = emptySet(),
    ): WhatsAppParseResult {
        val cleaned = rawText.replace("\u200E", "").replace("\u200F", "").replace("\uFEFF", "")
        val lines = cleaned.split("\r\n", "\n")

        val entries = ArrayList<RawEntry>()
        for (line in lines) {
            val match = IOS_LINE.matchEntire(line) ?: ANDROID_LINE.matchEntire(line)
            if (match != null) {
                val n1 = match.groupValues[1].toInt()
                val n2 = match.groupValues[2].toInt()
                val yrRaw = match.groupValues[3].toInt()
                val year = if (yrRaw < 100) 2000 + yrRaw else yrRaw
                val time = match.groupValues[4].trim()
                val rest = match.groupValues[5]
                entries.add(RawEntry(n1, n2, year, time, StringBuilder(rest)))
            } else if (entries.isNotEmpty()) {
                // Continuation line belongs to previous message
                entries
                    .last()
                    .rest
                    .append('\n')
                    .append(line)
            }
        }

        // Determine date order (DMY vs MDY)
        val detectedOrder = forcedDateOrder ?: detectDateOrder(entries)
        if (detectedOrder == null && entries.isNotEmpty()) {
            val preview =
                entries.take(3).map { e ->
                    "${e.firstNum}/${e.secondNum}/${e.year} ${e.timeStr} — ${e.rest.toString().lineSequence().first()}"
                }
            return WhatsAppParseResult.NeedsDateDisambiguation(preview)
        }
        val order = detectedOrder ?: DateOrder.DMY

        var skippedSystem = 0
        var omittedMedia = 0
        val seenKeys = HashSet(existingDedupKeys)
        val messages = ArrayList<ImportedWhatsAppMessage>()

        for (e in entries) {
            val text = e.rest.toString()
            val colonIdx = text.indexOf(": ")
            if (colonIdx <= 0) {
                // System message (no "Sender: " prefix)
                skippedSystem++
                continue
            }
            val sender = text.substring(0, colonIdx).trim()
            val body = text.substring(colonIdx + 2).trim()
            if (body.lowercase() in MEDIA_OMITTED_MARKERS) {
                omittedMedia++
                continue
            }

            val day = if (order == DateOrder.DMY) e.firstNum else e.secondNum
            val month = if (order == DateOrder.DMY) e.secondNum else e.firstNum
            val tsIso = formatIso(e.year, month, day, e.timeStr)
            val dedupKey = computeDedupKey(hash32, tsIso, body)
            if (seenKeys.add(dedupKey)) {
                messages.add(
                    ImportedWhatsAppMessage(
                        dedupKeyHex = dedupKey,
                        timestampIso = tsIso,
                        sender = sender,
                        body = body,
                    ),
                )
            }
        }

        return WhatsAppParseResult.Parsed(
            dateOrderUsed = order,
            messages = messages,
            skippedSystemMessages = skippedSystem,
            omittedMediaCount = omittedMedia,
        )
    }

    private fun detectDateOrder(entries: List<RawEntry>): DateOrder? {
        var sawFirstGt12 = false
        var sawSecondGt12 = false
        for (e in entries) {
            if (e.firstNum > 12) sawFirstGt12 = true
            if (e.secondNum > 12) sawSecondGt12 = true
        }
        return when {
            sawFirstGt12 && !sawSecondGt12 -> DateOrder.DMY
            sawSecondGt12 && !sawFirstGt12 -> DateOrder.MDY
            else -> null
        }
    }

    private fun formatIso(
        year: Int,
        month: Int,
        day: Int,
        timeStr: String,
    ): String {
        val m = month.toString().padStart(2, '0')
        val d = day.toString().padStart(2, '0')
        val normalizedTime = timeStr.replace('.', ':')
        return "$year-$m-${d}T$normalizedTime"
    }

    private fun computeDedupKey(
        hash32: (ByteArray) -> ByteArray,
        timestampIso: String,
        body: String,
    ): String {
        val tsBytes = timestampIso.encodeToByteArray()
        val bodyBytes = body.encodeToByteArray()
        val w = BinaryWriter(tsBytes.size + 1 + bodyBytes.size)
        w.writeBytes(tsBytes)
        w.writeU8(0)
        w.writeBytes(bodyBytes)
        return hash32(w.toByteArray()).toHexString()
    }
}
