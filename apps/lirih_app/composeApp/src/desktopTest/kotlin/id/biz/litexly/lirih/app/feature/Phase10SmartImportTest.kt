package id.biz.litexly.lirih.app.feature

import id.biz.litexly.lirih.app.feature.importwa.domain.LocalNoteClassifier
import id.biz.litexly.lirih.app.feature.importwa.presentation.ZipChatExtractor
import id.biz.litexly.lirih.core.importwa.WhatsAppImporter
import id.biz.litexly.lirih.core.importwa.WhatsAppParseResult
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class Phase10SmartImportTest {
    @Test
    fun classifierOrganizesIndonesianAndEnglishNotesIntoSmartFolders() {
        assertEquals("Tasks", LocalNoteClassifier.classify("[ ] Beli susu dan bayar listrik besok"))
        assertEquals("Links", LocalNoteClassifier.classify("Referensi bagus: https://github.com/fk0u/lirih"))
        assertEquals("Finance", LocalNoteClassifier.classify("Transfer tagihan invoice Rp 250000 ke rekening BCA"))
        assertEquals("Work", LocalNoteClassifier.classify("Sprint meeting review bug API server jam 10"))
        assertEquals("Ideas", LocalNoteClassifier.classify("Ide fitur desain konsep baru untuk aplikasi"))
        assertEquals("Personal", LocalNoteClassifier.classify("Liburan keluarga ke pantai dan cek dokter"))
        assertEquals("General", LocalNoteClassifier.classify("Halo dunia"))

        val breakdown =
            LocalNoteClassifier.breakdown(
                listOf(
                    "[ ] Todo 1",
                    "[ ] Todo 2",
                    "https://example.com",
                    "Transfer Rp 50000",
                ),
            )
        assertEquals(2, breakdown["Tasks"])
        assertEquals(1, breakdown["Links"])
        assertEquals(1, breakdown["Finance"])
    }

    @Test
    fun zipChatExtractorPrefersUnderscoreChatTxtInMemory() {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            zos.putNextEntry(ZipEntry("notes.txt"))
            zos.write("wrong file".toByteArray())
            zos.closeEntry()

            zos.putNextEntry(ZipEntry("WhatsApp Chat/_chat.txt"))
            zos.write("[01/02/26, 09:00:00] Me: Beli kopi besok".toByteArray())
            zos.closeEntry()
        }

        val extracted = ZipChatExtractor.extractFromZipStream(ByteArrayInputStream(baos.toByteArray()))
        assertTrue(extracted != null && extracted.contains("Beli kopi besok"))
    }

    @Test
    fun parsesIndonesianAndroidFormatWithoutCommaAndWithDotTime() {
        val synthetic =
            """
            13/05/25 20.41 - Pesan dan panggilan terenkripsi secara end-to-end.
            15/05/25 20.58 - User: Beli kebutuhan rumah besok
            15/05/25 22.19 - User: Transfer tagihan Rp 100000 ke BCA
            """.trimIndent()
        val parsed =
            assertIs<WhatsAppParseResult.Parsed>(
                WhatsAppImporter.parseWithHasher(
                    hash32 = { MessageDigest.getInstance("SHA-256").digest(it) },
                    rawText = synthetic,
                ),
            )
        assertEquals(2, parsed.messages.size)
        assertEquals(1, parsed.skippedSystemMessages)
        assertEquals("2025-05-15T20:58", parsed.messages[0].timestampIso)
        assertEquals("Tasks", LocalNoteClassifier.classify(parsed.messages[0].body))
        assertEquals("Finance", LocalNoteClassifier.classify(parsed.messages[1].body))
    }
}
