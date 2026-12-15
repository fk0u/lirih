package id.biz.litexly.lirih.core.crypto

import id.biz.litexly.lirih.core.codec.hexToBytes
import id.biz.litexly.lirih.core.codec.toHexString
import id.biz.litexly.lirih.core.errors.LirihError
import id.biz.litexly.lirih.core.errors.LirihResult
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class SodiumKnownAnswerTest {
    private val sodium: SodiumCrypto = JvmSodiumCrypto()

    private fun hex(s: String): ByteArray = (s.replace(" ", "").hexToBytes() as LirihResult.Ok).value

    @Test
    fun rfc8032Ed25519TestVector1() {
        // RFC 8032 Section 7.1 TEST 1 (empty message)
        val seed = hex("9d61b19deffd5a60ba844af492ec2cc44449c5697b326919703bac031cae7f60")
        val expectedPk = hex("d75a980182b10ab7d54bfed3c964073a0ee172f3daa62325af021a68f707511a")
        val expectedSig =
            hex(
                "e5564300c360ac729086e2cc806e828a84877f1eb8e5d974d873e06522490155" +
                    "5fb8821590a33bacc61e39701cf9b46bd25bf5f0595bbe24655141438e7a100b",
            )

        val kp = assertIs<LirihResult.Ok<Ed25519Keypair>>(sodium.ed25519KeypairFromSeed(seed)).value
        assertContentEquals(expectedPk, kp.publicKey)

        val sig =
            assertIs<LirihResult.Ok<ByteArray>>(
                sodium.ed25519SignDetached(kp.secretKey, ByteArray(0)),
            ).value
        assertContentEquals(expectedSig, sig)
        assertTrue(sodium.ed25519VerifyDetached(kp.publicKey, ByteArray(0), sig))

        // Flip 1 bit -> must fail
        val badSig = sig.copyOf().also { it[0] = (it[0].toInt() xor 0x01).toByte() }
        assertFalse(sodium.ed25519VerifyDetached(kp.publicKey, ByteArray(0), badSig))
    }

    @Test
    fun rfc7748X25519TestVector() {
        // RFC 7748 Section 6.1
        val aliceSk = hex("77076d0a7318a57d3c16c17251b26645df4c2f87ebc0992ab177fba51db92c2a")
        val alicePkExpected = hex("8520f0098930a754748b7ddcb43ef75a0dbf3a0d26381af4eba4a98eaa9b4e6a")
        val bobSk = hex("5dab087e624a8a4b79e17f8b83800ee66f3bb1292618b6fd1c2f8b27ff88e0eb")
        val bobPkExpected = hex("de9edb7d7b7dc1b4d35b61c2ece435373f8343c85b78674dadfc7e146f882b4f")
        val expectedShared = hex("4a5d9d5ba4ce2de1728e3bf480350f25e07e21c947d19e3376f09b3c1e161742")

        val alicePk = assertIs<LirihResult.Ok<ByteArray>>(sodium.x25519PublicKeyFromSecret(aliceSk)).value
        val bobPk = assertIs<LirihResult.Ok<ByteArray>>(sodium.x25519PublicKeyFromSecret(bobSk)).value
        assertContentEquals(alicePkExpected, alicePk)
        assertContentEquals(bobPkExpected, bobPk)

        val sharedAB = assertIs<LirihResult.Ok<ByteArray>>(sodium.x25519ScalarMult(aliceSk, bobPk)).value
        val sharedBA = assertIs<LirihResult.Ok<ByteArray>>(sodium.x25519ScalarMult(bobSk, alicePk)).value
        assertContentEquals(expectedShared, sharedAB)
        assertContentEquals(expectedShared, sharedBA)

        // All-zero public key (low-order point) must be rejected
        val bad = assertIs<LirihResult.Err>(sodium.x25519ScalarMult(aliceSk, ByteArray(32)))
        assertIs<LirihError.TamperDetected>(bad.error)
    }

    @Test
    fun xchacha20Poly1305IetfDraftTestVector() {
        // draft-irtf-cfrg-xchacha Section A.3.1
        val key = hex("808182838485868788898a8b8c8d8e8f909192939495969798999a9b9c9d9e9f")
        val nonce = hex("404142434445464748494a4b4c4d4e4f5051525354555657")
        val aad = hex("50515253c0c1c2c3c4c5c6c7")
        val pt =
            "Ladies and Gentlemen of the class of '99: If I could offer you only one tip for the future, sunscreen would be it."
                .encodeToByteArray()
        val expectedCt =
            hex(
                "bd6d179d3e83d43b9576579493c0e939572a1700252bfaccbed2902c21396cbb" +
                    "731c7f1b0b4aa6440bf3a82f4eda7e39ae64c6708c54c216cb96b72e1213b452" +
                    "2f8c9ba40db5d945b11b69b982c1bb9e3f3fac2bc369488f76b2383565d3fff9" +
                    "21f9664c97637da9768812f615c68b13b52e" +
                    "c0875924c1c7987947deafd8780acf49",
            )

        val ct = assertIs<LirihResult.Ok<ByteArray>>(sodium.aeadEncrypt(key, nonce, pt, aad)).value
        assertContentEquals(expectedCt, ct)

        val dec = assertIs<LirihResult.Ok<ByteArray>>(sodium.aeadDecrypt(key, nonce, ct, aad)).value
        assertContentEquals(pt, dec)

        // Tampered AAD must fail
        val badAad = aad.copyOf().also { it[0] = (it[0].toInt() xor 0xFF).toByte() }
        val err = assertIs<LirihResult.Err>(sodium.aeadDecrypt(key, nonce, ct, badAad))
        assertIs<LirihError.TamperDetected>(err.error)
    }

    @Test
    fun blake2bAndArgon2idAndPaddingAndSecretstream() {
        // BLAKE2b-256("") known answer
        val b2Empty = assertIs<LirihResult.Ok<ByteArray>>(sodium.blake2b(ByteArray(0))).value
        assertEquals(
            "0e5751c026e543b2e8ab2eb06099daa1d1e5df47778f7787faab45cdf12fe3a8",
            b2Empty.toHexString(),
        )

        // Argon2id deterministic with fixed salt (minimum interactive ops=2, mem=8MiB for fast unit test)
        val salt = ByteArray(16) { (it + 1).toByte() }
        val pw1 =
            assertIs<LirihResult.Ok<ByteArray>>(
                sodium.argon2idHash("123456".encodeToByteArray(), salt, 2L, 8L * 1024L * 1024L),
            ).value
        val pw2 =
            assertIs<LirihResult.Ok<ByteArray>>(
                sodium.argon2idHash("123456".encodeToByteArray(), salt, 2L, 8L * 1024L * 1024L),
            ).value
        assertTrue(sodium.constantTimeEquals(pw1, pw2))

        // sodium_pad / sodium_unpad to 256-byte multiples
        for (len in listOf(0, 1, 255, 256, 257, 512)) {
            val data = ByteArray(len) { it.toByte() }
            val padded = assertIs<LirihResult.Ok<ByteArray>>(sodium.pad(data, 256)).value
            assertEquals(0, padded.size % 256)
            assertTrue(padded.size > data.size)
            val unpadded = assertIs<LirihResult.Ok<ByteArray>>(sodium.unpad(padded, 256)).value
            assertContentEquals(data, unpadded)
        }

        // secretstream: happy path + truncation + reorder + duplicate + trailing chunk
        val key = sodium.randomBytes(32)
        val chunks = listOf("chunk-0".encodeToByteArray(), "chunk-1".encodeToByteArray(), "chunk-2".encodeToByteArray())
        val enc = assertIs<LirihResult.Ok<SecretStreamEncrypted>>(sodium.secretStreamEncryptChunks(key, chunks)).value
        val dec =
            assertIs<LirihResult.Ok<List<ByteArray>>>(
                sodium.secretStreamDecryptChunks(key, enc.header, enc.chunks),
            ).value
        assertEquals(3, dec.size)
        for (i in chunks.indices) assertContentEquals(chunks[i], dec[i])

        // Truncated (missing TAG_FINAL)
        assertIs<LirihResult.Err>(sodium.secretStreamDecryptChunks(key, enc.header, enc.chunks.dropLast(1)))
        // Reordered
        assertIs<LirihResult.Err>(
            sodium.secretStreamDecryptChunks(key, enc.header, listOf(enc.chunks[1], enc.chunks[0], enc.chunks[2])),
        )
        // Duplicated chunk
        assertIs<LirihResult.Err>(
            sodium.secretStreamDecryptChunks(key, enc.header, listOf(enc.chunks[0], enc.chunks[0], enc.chunks[2])),
        )
        // Trailing chunk after TAG_FINAL
        assertIs<LirihResult.Err>(
            sodium.secretStreamDecryptChunks(key, enc.header, enc.chunks + listOf(enc.chunks[0])),
        )
    }
}
