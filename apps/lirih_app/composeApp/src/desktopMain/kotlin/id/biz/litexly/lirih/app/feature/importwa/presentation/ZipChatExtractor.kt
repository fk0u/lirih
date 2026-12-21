package id.biz.litexly.lirih.app.feature.importwa.presentation

import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.util.zip.ZipInputStream

/**
 * Extracts UTF-8 chat text from a WhatsApp `.zip` export stream strictly **in memory**
 * (zero plaintext temp files written to disk). Prefers `_chat.txt`, falls back to the
 * first `.txt` entry inside the archive.
 */
object ZipChatExtractor {
    private const val MAX_ENTRY_BYTES: Int = 20 * 1024 * 1024 // 20 MB safety guard (zip-bomb protection)

    fun extractFromZipStream(input: InputStream): String? {
        var fallbackTxt: String? = null
        ZipInputStream(input).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                val name = entry.name.lowercase()
                if (!entry.isDirectory && name.endsWith(".txt")) {
                    val text = readBoundedUtf8(zis)
                    if (name.endsWith("_chat.txt") || name == "chat.txt") {
                        return text
                    }
                    if (fallbackTxt == null) {
                        fallbackTxt = text
                    }
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        return fallbackTxt
    }

    fun readBoundedUtf8(input: InputStream): String {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(8 * 1024)
        var total = 0
        while (true) {
            val read = input.read(buf)
            if (read <= 0) break
            total += read
            if (total > MAX_ENTRY_BYTES) {
                throw IllegalArgumentException("WhatsApp export exceeds 20 MB safety limit.")
            }
            out.write(buf, 0, read)
        }
        return out.toString(Charsets.UTF_8.name())
    }
}
