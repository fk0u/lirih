package id.biz.litexly.lirih.core.sync

import id.biz.litexly.lirih.core.codec.Uuid16
import id.biz.litexly.lirih.core.errors.LirihError
import id.biz.litexly.lirih.core.errors.LirihResult
import id.biz.litexly.lirih.core.hlc.HlcTimestamp
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Encrypted op payload (`schema = 1`) stored inside AEAD ciphertext.
 * Never visible to the server (I-6, I-19).
 */
@Serializable
public data class NoteOpPayload(
    public val schema: Int = SCHEMA_V1,
    public val noteId: String,
    public val hlcPhysicalMs: Long,
    public val hlcLogical: Long,
    public val hlcDeviceIdHex: String,
    public val title: String? = null,
    public val body: String? = null,
    public val deleted: Boolean = false,
) {
    public fun toHlc(): LirihResult<HlcTimestamp> =
        when (val id = Uuid16.fromHex(hlcDeviceIdHex)) {
            is LirihResult.Err -> id
            is LirihResult.Ok -> LirihResult.Ok(HlcTimestamp(hlcPhysicalMs, hlcLogical, id.value))
        }

    public fun encodeToBytes(): ByteArray = JSON.encodeToString(this).encodeToByteArray()

    public companion object {
        public const val SCHEMA_V1: Int = 1
        private val JSON: Json = Json { ignoreUnknownKeys = true }

        public fun decodeFromBytes(bytes: ByteArray): LirihResult<NoteOpPayload> =
            try {
                val decoded = JSON.decodeFromString<NoteOpPayload>(bytes.decodeToString())
                if (decoded.schema > SCHEMA_V1) {
                    LirihResult.Err(LirihError.UnsupportedVersion(1, decoded.schema))
                } else {
                    LirihResult.Ok(decoded)
                }
            } catch (_: Exception) {
                LirihResult.Err(LirihError.InvalidEncoding("Malformed note payload JSON"))
            }
    }
}

/** Materialized note state with per-field HLC timestamps for LWW convergence. */
public data class NoteRecord(
    public val noteId: String,
    public val title: String,
    public val titleHlc: HlcTimestamp,
    public val body: String,
    public val bodyHlc: HlcTimestamp,
    public val deleted: Boolean,
    public val deletedHlc: HlcTimestamp,
)

/**
 * Per-field Last-Write-Wins (LWW) note store ordered by [HlcTimestamp] (§6.3).
 *
 * Commutative, associative, and idempotent: all devices applying the same set
 * of verified ops converge to the exact same state regardless of delivery order.
 */
public class LwwNoteStore {
    private val notes: MutableMap<String, NoteRecord> = LinkedHashMap()

    public fun snapshot(): Map<String, NoteRecord> = notes.toMap()

    public fun activeNotes(): Map<String, NoteRecord> = notes.filterValues { !it.deleted }

    public fun apply(
        payload: NoteOpPayload,
        opHlc: HlcTimestamp,
    ) {
        val existing = notes[payload.noteId]
        val zeroHlc = HlcTimestamp(0L, 0L, Uuid16.ZERO)
        if (existing == null) {
            notes[payload.noteId] =
                NoteRecord(
                    noteId = payload.noteId,
                    title = payload.title ?: "",
                    titleHlc = if (payload.title != null) opHlc else zeroHlc,
                    body = payload.body ?: "",
                    bodyHlc = if (payload.body != null) opHlc else zeroHlc,
                    deleted = payload.deleted,
                    deletedHlc = opHlc,
                )
            return
        }

        var title = existing.title
        var titleHlc = existing.titleHlc
        if (payload.title != null && opHlc > existing.titleHlc) {
            title = payload.title
            titleHlc = opHlc
        }

        var body = existing.body
        var bodyHlc = existing.bodyHlc
        if (payload.body != null && opHlc > existing.bodyHlc) {
            body = payload.body
            bodyHlc = opHlc
        }

        var deleted = existing.deleted
        var deletedHlc = existing.deletedHlc
        if (opHlc > existing.deletedHlc) {
            deleted = payload.deleted
            deletedHlc = opHlc
        }

        notes[payload.noteId] =
            NoteRecord(
                noteId = payload.noteId,
                title = title,
                titleHlc = titleHlc,
                body = body,
                bodyHlc = bodyHlc,
                deleted = deleted,
                deletedHlc = deletedHlc,
            )
    }
}
