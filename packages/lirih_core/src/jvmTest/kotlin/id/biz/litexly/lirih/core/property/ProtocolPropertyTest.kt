package id.biz.litexly.lirih.core.property

import id.biz.litexly.lirih.core.codec.Uuid16
import id.biz.litexly.lirih.core.errors.LirihResult
import id.biz.litexly.lirih.core.hlc.HlcTimestamp
import id.biz.litexly.lirih.core.ops.OpHeader
import id.biz.litexly.lirih.core.ops.OpKind
import id.biz.litexly.lirih.core.sync.LwwNoteStore
import id.biz.litexly.lirih.core.sync.NoteOpPayload
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * Property-based tests (§9): codec round-trips, HLC strict total order and
 * monotonicity, and LWW store permutation commutativity.
 */
class ProtocolPropertyTest {
    private val prng = Random(20261215)

    private fun randomUuid(): Uuid16 = (Uuid16.fromBytes(prng.nextBytes(16)) as LirihResult.Ok).value

    @Test
    fun opHeaderBinaryRoundTripProperty() {
        repeat(250) {
            val header =
                OpHeader(
                    v = 1,
                    suite = 1,
                    vaultId = randomUuid(),
                    deviceId = randomUuid(),
                    seq = prng.nextLong(1L, Long.MAX_VALUE / 2),
                    prevHash = prng.nextBytes(32),
                    epoch = prng.nextLong(1L, 0xFFFF_FFFFL),
                    kind = OpKind.entries[prng.nextInt(OpKind.entries.size)],
                )
            val encoded = header.encode()
            assertEquals(OpHeader.WIRE_SIZE, encoded.size)
            val decoded = assertIs<LirihResult.Ok<OpHeader>>(OpHeader.decode(encoded)).value
            assertEquals(header, decoded)
        }
    }

    @Test
    fun hlcRoundTripTotalOrderAndMonotonicityProperties() {
        val samples =
            List(200) {
                HlcTimestamp(
                    physicalMs = prng.nextLong(0L, 2_000_000_000_000L),
                    logical = prng.nextLong(0L, 10_000L),
                    deviceId = randomUuid(),
                )
            }

        // Round-trip
        for (h in samples) {
            val encoded = h.encode()
            assertEquals(HlcTimestamp.WIRE_SIZE, encoded.size)
            assertEquals(h, assertIs<LirihResult.Ok<HlcTimestamp>>(HlcTimestamp.decode(encoded)).value)
        }

        // Strict total order: antisymmetry & transitivity
        for (i in 0 until 50) {
            val a = samples[i]
            val b = samples[i + 50]
            val c = samples[i + 100]
            assertEquals(0, a.compareTo(a))
            assertEquals(-a.compareTo(b), b.compareTo(a))
            val sorted = listOf(a, b, c).sorted()
            assertTrue(sorted[0] <= sorted[1] && sorted[1] <= sorted[2] && sorted[0] <= sorted[2])
        }

        // Local tick strictly increases
        var cur = HlcTimestamp(1_000_000L, 0L, randomUuid())
        repeat(100) {
            val now = cur.physicalMs + prng.nextLong(-5_000L, 5_000L)
            val next = HlcTimestamp.tickLocal(cur, now.coerceAtLeast(0L), cur.deviceId)
            assertTrue(next > cur, "Local HLC tick must be strictly monotonic")
            cur = next
        }
    }

    @Test
    fun lwwNoteStoreIsOrderIndependentAcrossRandomPermutations() {
        val devA = randomUuid()
        val devB = randomUuid()
        val ops =
            List(40) { i ->
                val dev = if (i % 2 == 0) devA else devB
                val hlc = HlcTimestamp(1_000_000L + (i * 100L), (i % 5).toLong(), dev)
                val payload =
                    NoteOpPayload(
                        noteId = "note-${i % 5}",
                        hlcPhysicalMs = hlc.physicalMs,
                        hlcLogical = hlc.logical,
                        hlcDeviceIdHex = dev.toHex(),
                        title = if (i % 3 == 0) "Title-$i" else null,
                        body = if (i % 2 == 0) "Body-$i" else null,
                        deleted = i % 11 == 0,
                    )
                payload to hlc
            }

        val baseline = LwwNoteStore()
        for ((p, h) in ops) baseline.apply(p, h)

        repeat(20) {
            val shuffled = ops.shuffled(prng)
            val store = LwwNoteStore()
            for ((p, h) in shuffled) store.apply(p, h)
            assertEquals(baseline.snapshot(), store.snapshot())
        }
    }
}
