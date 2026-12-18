package id.biz.litexly.lirih.app.core.storage

import kotlin.test.Test
import kotlin.test.assertEquals

class PersistedSnapshotTest {
    @Test
    fun roundTripsNoteBubbleToPersistedAndBack() {
        val persisted = PersistedNote(id = "n1", body = "hello", createdAtMs = 42L, synced = true, hasPhoto = false)
        val bubble = persisted.toBubble()
        assertEquals(persisted, bubble.toPersisted())
    }
}
