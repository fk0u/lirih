package id.biz.litexly.lirih.core

import kotlin.test.Test
import kotlin.test.assertEquals

class ProtocolConstantsTest {
    @Test
    fun exportsProtocolV1AndSuite1() {
        assertEquals(1, ProtocolConstants.PROTOCOL_VERSION)
        assertEquals(1, ProtocolConstants.CRYPTO_SUITE)
    }
}
