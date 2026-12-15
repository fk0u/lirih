package id.biz.litexly.lirih.vectorgen

import kotlin.test.Test
import kotlin.test.assertEquals

class VectorgenSmokeTest {
    @Test
    fun targetsProtocolV1() {
        assertEquals(1, targetProtocolVersion())
    }
}
