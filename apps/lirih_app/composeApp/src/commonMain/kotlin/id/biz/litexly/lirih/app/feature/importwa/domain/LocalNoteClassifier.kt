package id.biz.litexly.lirih.app.feature.importwa.domain

/**
 * 100% on-device note categorizer (I-16: no note text ever leaves the device).
 *
 * Uses deterministic bilingual (Indonesian + English) keyword & structural
 * scoring to organize notes and WhatsApp exports into smart folders:
 * `Tasks`, `Links`, `Finance`, `Work`, `Ideas`, `Personal`, or `General`.
 */
object LocalNoteClassifier {
    val ALL_FOLDERS: List<String> =
        listOf("Tasks", "Links", "Finance", "Work", "Ideas", "Personal", "General")

    private val TASK_KEYWORDS =
        listOf(
            "todo",
            "to-do",
            "task",
            "beli",
            "bayar",
            "cek",
            "ingatkan",
            "reminder",
            "deadline",
            "besok",
            "nanti",
            "follow up",
            "followup",
            "kirim",
            "kerjakan",
            "finish",
            "submit",
            "reply",
        )

    private val FINANCE_KEYWORDS =
        listOf(
            "rp",
            "idr",
            "usd",
            "$",
            "transfer",
            "tagihan",
            "invoice",
            "gaji",
            "bank",
            "bca",
            "mandiri",
            "bni",
            "bri",
            "qris",
            "rekening",
            "budget",
            "utang",
            "cicilan",
            "struk",
            "nota",
        )

    private val WORK_KEYWORDS =
        listOf(
            "meeting",
            "rapat",
            "project",
            "proyek",
            "client",
            "klien",
            "sprint",
            "deploy",
            "release",
            "bug",
            "server",
            "api",
            "github",
            "commit",
            "design",
            "review",
            "tim",
            "team",
            "report",
            "laporan",
        )

    private val IDEA_KEYWORDS =
        listOf(
            "ide",
            "idea",
            "konsep",
            "concept",
            "draft",
            "rencana",
            "plan",
            "fitur",
            "feature",
            "desain",
            "brainstorm",
            "eksperimen",
            "coba",
            "gimana kalau",
            "how about",
        )

    private val PERSONAL_KEYWORDS =
        listOf(
            "rumah",
            "keluarga",
            "istri",
            "suami",
            "anak",
            "ibu",
            "ayah",
            "liburan",
            "sehat",
            "dokter",
            "obat",
            "gym",
            "olahraga",
            "makan",
            "resep",
            "ulang tahun",
            "birthday",
            "journal",
            "jurnal",
            "keluh",
            "syukur",
        )

    private val URL_REGEX = Regex("""https?://\S+|www\.\S+""", RegexOption.IGNORE_CASE)

    fun classify(body: String): String {
        val text = body.trim()
        if (text.isEmpty()) return "General"
        val lower = text.lowercase()

        // Strong structural signals
        val hasChecklist =
            text.lineSequence().any {
                val t = it.trim()
                t.startsWith("[ ] ") || t.startsWith("[x] ", ignoreCase = true) || t.startsWith("- [ ] ")
            }
        val hasUrl = URL_REGEX.containsMatchIn(text)

        val scores = mutableMapOf<String, Int>()
        if (hasChecklist) scores["Tasks"] = (scores["Tasks"] ?: 0) + 5
        if (hasUrl) scores["Links"] = (scores["Links"] ?: 0) + 4

        scoreKeywords(scores, "Tasks", lower, TASK_KEYWORDS)
        scoreKeywords(scores, "Finance", lower, FINANCE_KEYWORDS)
        scoreKeywords(scores, "Work", lower, WORK_KEYWORDS)
        scoreKeywords(scores, "Ideas", lower, IDEA_KEYWORDS)
        scoreKeywords(scores, "Personal", lower, PERSONAL_KEYWORDS)

        val best = scores.maxByOrNull { it.value } ?: return "General"
        return if (best.value > 0) best.key else "General"
    }

    fun breakdown(bodies: List<String>): Map<String, Int> {
        val counts = LinkedHashMap<String, Int>()
        for (body in bodies) {
            val folder = classify(body)
            counts[folder] = (counts[folder] ?: 0) + 1
        }
        return counts.entries.sortedByDescending { it.value }.associate { it.key to it.value }
    }

    private fun scoreKeywords(
        scores: MutableMap<String, Int>,
        folder: String,
        lower: String,
        keywords: List<String>,
    ) {
        var hits = 0
        for (kw in keywords) {
            if (kw == "$") {
                if (lower.contains("$")) hits += 2
            } else if (lower.contains(kw)) {
                hits += 2
            }
        }
        if (hits > 0) {
            scores[folder] = (scores[folder] ?: 0) + hits
        }
    }
}
