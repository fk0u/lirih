package id.biz.litexly.lirih.app.feature

import id.biz.litexly.lirih.app.ai.FileBackedLocalAiModelManager
import id.biz.litexly.lirih.app.ai.LocalAiModelCatalog
import id.biz.litexly.lirih.app.ai.LocalNlpTopicEngine
import id.biz.litexly.lirih.app.feature.notes.presentation.NoteBubbleItem
import id.biz.litexly.lirih.app.feature.notes.presentation.NoteSyncStatus
import kotlinx.coroutines.runBlocking
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class Phase11AiAndNlpTest {
    @Test
    fun nlpTopicEngineAutoOrganizesAndExtractsTopics() {
        val notes =
            listOf(
                NoteBubbleItem("1", "[ ] Beli kopi dan susu untuk sprint meeting", 1L, NoteSyncStatus.PENDING_CLOCK),
                NoteBubbleItem("2", "Meeting sprint review API server bersama tim", 2L, NoteSyncStatus.PENDING_CLOCK),
                NoteBubbleItem("3", "Transfer tagihan invoice Rp 250000 ke rekening BCA", 3L, NoteSyncStatus.PENDING_CLOCK),
                NoteBubbleItem("4", "https://github.com/fk0u/lirih referensi sprint", 4L, NoteSyncStatus.PENDING_CLOCK),
            )
        val result = LocalNlpTopicEngine.autoOrganizeAll(notes)
        assertEquals(4, result.changedCount)
        assertEquals("Tasks", result.updatedNotes[0].folder)
        assertEquals("Work", result.updatedNotes[1].folder)
        assertEquals("Finance", result.updatedNotes[2].folder)
        assertEquals("Links", result.updatedNotes[3].folder)
        assertTrue(result.topTopics.contains("sprint"))
    }

    @Test
    fun modelDownloaderRejectsNonHttpsUrls() =
        runBlocking {
            val tmpDir = Files.createTempDirectory("lirih-ai-test").toFile()
            try {
                val mgr = FileBackedLocalAiModelManager(tmpDir)
                val spec = LocalAiModelCatalog.MODELS.first { !it.builtIn }
                val res = mgr.downloadModel(spec, "http://insecure.example.com/model.bin") { _, _ -> }
                assertTrue(res.isFailure)
                assertTrue(mgr.listInstalled().isEmpty())
            } finally {
                tmpDir.deleteRecursively()
            }
        }
}
