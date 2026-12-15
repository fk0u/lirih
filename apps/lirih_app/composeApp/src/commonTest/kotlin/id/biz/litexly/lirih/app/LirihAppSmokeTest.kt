package id.biz.litexly.lirih.app

import id.biz.litexly.lirih.core.ProtocolConstants
import kotlin.test.Test
import kotlin.test.assertEquals

class LirihAppSmokeTest {
    @Test
    fun linksLirihCore() {
        assertEquals(1, ProtocolConstants.PROTOCOL_VERSION)
    }
}
