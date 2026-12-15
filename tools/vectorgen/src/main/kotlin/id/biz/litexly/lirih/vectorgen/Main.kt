package id.biz.litexly.lirih.vectorgen

import id.biz.litexly.lirih.core.ProtocolConstants

/**
 * Deterministic golden test vector generator for Lirih.
 *
 * Uses a test-only seeded RNG seam (I-1) and is never linked into production
 * app builds. Vector generation logic is added in Phase 1.
 */
fun targetProtocolVersion(): Int = ProtocolConstants.PROTOCOL_VERSION

fun main() {
    println("lirih vectorgen ready (target v${targetProtocolVersion()})")
}
