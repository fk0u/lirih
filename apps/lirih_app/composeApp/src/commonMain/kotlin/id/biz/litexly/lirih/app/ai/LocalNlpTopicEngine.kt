package id.biz.litexly.lirih.app.ai

import id.biz.litexly.lirih.app.feature.importwa.domain.LocalNoteClassifier
import id.biz.litexly.lirih.app.feature.notes.presentation.NoteBubbleItem

/** Result of a full off-main-thread vault auto-organization pass. */
data class AutoOrganizeResult(
    val updatedNotes: List<NoteBubbleItem>,
    val folderCounts: Map<String, Int>,
    val topTopics: List<String>,
    val changedCount: Int,
)

/**
 * Pure-Kotlin bilingual (Indonesian + English) NLP tokenizer, keyword topic extractor,
 * and smart-folder batch organizer. Runs 100% locally (I-16).
 */
object LocalNlpTopicEngine {
    private val STOPWORDS =
        setOf(
            "yang",
            "dan",
            "di",
            "ke",
            "dari",
            "ini",
            "itu",
            "untuk",
            "dengan",
            "pada",
            "adalah",
            "tidak",
            "bisa",
            "ada",
            "akan",
            "sudah",
            "belum",
            "juga",
            "atau",
            "karena",
            "jika",
            "kalau",
            "saya",
            "aku",
            "kamu",
            "kita",
            "kami",
            "nya",
            "aja",
            "yah",
            "yg",
            "dg",
            "ga",
            "gak",
            "the",
            "and",
            "for",
            "with",
            "that",
            "this",
            "from",
            "are",
            "was",
            "were",
            "have",
            "has",
            "had",
            "not",
            "but",
            "you",
            "your",
            "can",
            "will",
            "just",
            "all",
            "http",
            "https",
            "www",
            "com",
            "media",
            "omitted",
            "tidak",
            "disertakan",
        )

    private val TOKEN_REGEX = Regex("""[a-zA-Z0-9]{3,}""")

    /** Extracts the top [limit] recurring topic keywords across [bodies]. */
    fun extractTopTopics(
        bodies: List<String>,
        limit: Int = 8,
    ): List<String> {
        val freq = HashMap<String, Int>()
        for (body in bodies) {
            val seenInNote = HashSet<String>()
            for (match in TOKEN_REGEX.findAll(body.lowercase())) {
                val tok = match.value
                if (tok in STOPWORDS) continue
                if (tok.all { it.isDigit() }) continue
                // Count document frequency (once per note) so one huge note doesn't dominate
                if (seenInNote.add(tok)) {
                    freq[tok] = (freq[tok] ?: 0) + 1
                }
            }
        }
        return freq.entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .take(limit)
            .map { it.key }
    }

    /** Re-classifies every note in [notes] into smart folders and extracts trending topics. */
    fun autoOrganizeAll(notes: List<NoteBubbleItem>): AutoOrganizeResult {
        var changed = 0
        val counts = LinkedHashMap<String, Int>()
        val updated =
            notes.map { note ->
                val targetFolder = LocalNoteClassifier.classify(note.body)
                counts[targetFolder] = (counts[targetFolder] ?: 0) + 1
                if (note.folder != targetFolder) {
                    changed++
                    note.copy(folder = targetFolder)
                } else {
                    note
                }
            }
        val sortedCounts = counts.entries.sortedByDescending { it.value }.associate { it.key to it.value }
        val topics = extractTopTopics(notes.map { it.body }, limit = 8)
        return AutoOrganizeResult(
            updatedNotes = updated,
            folderCounts = sortedCounts,
            topTopics = topics,
            changedCount = changed,
        )
    }
}
