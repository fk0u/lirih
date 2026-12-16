package id.biz.litexly.lirih.app.core.crash

/**
 * Allowlist-scrubbed crash report payload (I-14, I-18).
 *
 * Only structural metadata and sanitized stack frames (class + method + line,
 * NEVER exception messages, variable values, note text, keys, PINs, or UUIDs)
 * are allowed. Reports are stored locally first and require explicit user
 * confirmation (View / Send / Don't) before transmission to self-hosted GlitchTip.
 */
data class ScrubbedCrashReport(
    val exceptionClass: String,
    val stackFrames: List<String>,
    val appVersion: String,
    val osName: String,
    val deviceModel: String,
    val protocolV: Int,
    val cryptoSuite: Int,
)

enum class CrashReviewAction {
    VIEW,
    SEND,
    DISCARD,
}

object CrashReportScrubber {
    private val FRAME_PATTERN = Regex("""^\s*at\s+([A-Za-z0-9_$.<>]+)\(([^:()]+:\d+|Unknown Source|Native Method)\)\s*$""")

    fun scrub(
        exceptionClass: String,
        rawStackTraceLines: List<String>,
        appVersion: String,
        osName: String,
        deviceModel: String,
        protocolV: Int,
        cryptoSuite: Int,
    ): ScrubbedCrashReport {
        // I-18: strict allowlist — drop exception message and keep only matching stack frames
        val safeFrames =
            rawStackTraceLines
                .mapNotNull { line ->
                    val m = FRAME_PATTERN.matchEntire(line) ?: return@mapNotNull null
                    "at ${m.groupValues[1]}(${m.groupValues[2]})"
                }.take(50)

        val safeClass = exceptionClass.substringBefore(':').filter { it.isLetterOrDigit() || it == '.' || it == '$' }
        return ScrubbedCrashReport(
            exceptionClass = safeClass.ifEmpty { "UnknownException" },
            stackFrames = safeFrames,
            appVersion = appVersion.take(32),
            osName = osName.take(32),
            deviceModel = deviceModel.take(64),
            protocolV = protocolV,
            cryptoSuite = cryptoSuite,
        )
    }
}
