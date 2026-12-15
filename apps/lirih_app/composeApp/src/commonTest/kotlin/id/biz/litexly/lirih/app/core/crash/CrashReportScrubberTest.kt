package id.biz.litexly.lirih.app.core.crash

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class CrashReportScrubberTest {
    @Test
    fun stripsExceptionMessagesSecretsAndUuidsKeepingOnlyAllowlistedFrames() {
        val raw =
            listOf(
                "java.lang.IllegalStateException: vault=550e8400-e29b-41d4-a716-446655440000 pin=123456 note=secret text",
                "\tat id.biz.litexly.lirih.core.sync.SyncEngine.pullAndVerifyOps(SyncEngine.kt:241)",
                "\tat id.biz.litexly.lirih.app.LirihAppKt.LirihApp(LirihApp.kt:88)",
                "Caused by: SecretKey=deadbeefcafebabe",
            )

        val scrubbed =
            CrashReportScrubber.scrub(
                exceptionClass = "java.lang.IllegalStateException: pin=123456",
                rawStackTraceLines = raw,
                appVersion = "0.1.0",
                osName = "Android 15",
                deviceModel = "Pixel 9",
                protocolV = 1,
                cryptoSuite = 1,
            )

        assertEquals("java.lang.IllegalStateException", scrubbed.exceptionClass)
        assertEquals(2, scrubbed.stackFrames.size)
        val serialized = scrubbed.toString()
        assertFalse(serialized.contains("550e8400"))
        assertFalse(serialized.contains("123456"))
        assertFalse(serialized.contains("secret text"))
        assertFalse(serialized.contains("deadbeef"))
    }
}
