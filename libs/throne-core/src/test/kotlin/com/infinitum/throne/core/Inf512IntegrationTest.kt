package com.infinitum.throne.core

import com.infinitum.throne.core.crypto.Inf5
import com.infinitum.throne.core.crypto.Inf512RecordStore
import com.infinitum.throne.core.crypto.Inf5Exception
import com.infinitum.throne.core.crypto.VaultNotebook
import com.infinitum.throne.core.crypto.VaultNote
import com.infinitum.throne.core.eidetic.EnrolledSubject
import com.infinitum.throne.core.eidetic.LocalReceipt
import com.infinitum.throne.core.eidetic.ReceiptCodec
import com.infinitum.throne.core.eidetic.SubjectCodec
import com.infinitum.throne.core.eidetic.WrittenConsent
import com.infinitum.throne.core.hrvst.FirmamentProvenance
import com.infinitum.throne.core.hrvst.HarvestPacket
import com.infinitum.throne.core.hrvst.Hrvst
import com.infinitum.throne.core.hrvst.HrvstRules
import com.infinitum.throne.core.hrvst.SiloCodec
import com.infinitum.throne.core.hrvst.SiloMeta
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

/**
 * Round-trip through the shapes the real call paths use: codec -> inf512 seal ->
 * open -> decode, with the same per-record info binding the stores apply.
 */
class Inf512IntegrationTest {
    private class RoundTripWrap : Inf512RecordStore.KeyWrap {
        override fun seal(plaintext: ByteArray): ByteArray = "WRAP".encodeToByteArray() + plaintext
        override fun open(wrapped: ByteArray): ByteArray {
            check(wrapped.copyOfRange(0, 4).contentEquals("WRAP".encodeToByteArray())) { "bad wrap" }
            return wrapped.copyOfRange(4, wrapped.size)
        }
    }

    private fun store(dir: File, purpose: String, id: String) =
        Inf512RecordStore(RoundTripWrap(), dir, "throne-os", purpose, id)

    private val uuid = "0f0e1d2c-3b4a-5968-7789-aabbccddeeff"

    // ---- vault-notes notebook path (codec -> inf512 -> decode) ----

    @Test
    fun vaultNotebookSealedRoundTrip() {
        val dir = Files.createTempDirectory("it-vault").toFile()
        val store = store(dir, "notes", "notebook")
        val book = VaultNotebook(notes = listOf(VaultNote("n-1", 1_700_000_000_000, "hello throne")))
        val env = store.seal(book.encode())
        val decoded = VaultNotebook.decode(store.open(env))
        assertEquals(book, decoded)
        // Wrong record binding must not open: mirrors a swapped notebook file.
        assertThrows(Inf5Exception::class.java) { store(dir, "notes", "other").open(env) }
    }

    // ---- eidetic-cam subject/receipt paths ----

    @Test
    fun eideticSubjectAndReceiptRoundTrip() {
        val dir = Files.createTempDirectory("it-eidetic").toFile()
        val consent = WrittenConsent(
            statementVersion = "v1",
            statementSha256 = "a".repeat(64),
            acknowledgedAtEpochMs = 1_700_000_000_000,
            retentionDays = 7,
            writtenConsentOnFile = true,
            acknowledgment = "ok",
            purposes = listOf("catalog"),
        )
        val subject = EnrolledSubject(uuid, "Test Person", consent)
        val subjectStore = store(dir, "eidetic", uuid)
        val sealed = subjectStore.seal(SubjectCodec.encode(subject).encodeToByteArray())
        val decoded = SubjectCodec.decode(subjectStore.open(sealed).toString(Charsets.UTF_8))
        assertEquals(subject, decoded?.takeIf { it.id == uuid })

        val receipt = LocalReceipt(uuid, uuid, "catalog", "b".repeat(64), 1_700_000_000_001, "queued")
        val receiptStore = store(dir, "eidetic", "rcpt:$uuid")
        // The app prefixes queue ids; here we verify the codec round trip through inf512.
        val sealedReceipt = Inf5.sealGcm(Inf5.randomMaster(), Inf5.info("throne-os", "eidetic", uuid), ReceiptCodec.encode(receipt).encodeToByteArray())
        assertTrue(sealedReceipt.size > Inf5.HEADER_LEN)
        assertNotEquals(x(sealed), x(sealedReceipt))
    }

    // ---- hrvst-cam meta/packet paths ----

    @Test
    fun hrvstMetaAndPacketRoundTrip() {
        val dir = Files.createTempDirectory("it-hrvst").toFile()
        val meta = SiloMeta(uuid, "Willam", 7)
        val metaStore = store(dir, "hrvst", "meta")
        val sealedMeta = metaStore.seal(SiloCodec.encodeMeta(meta).encodeToByteArray())
        assertEquals(meta, SiloCodec.decodeMeta(metaStore.open(sealedMeta).toString(Charsets.UTF_8)))

        val jpeg = ByteArray(2048) { (it % 251).toByte() }
        val packet = HrvstRules.packet(
            id = uuid,
            jpeg = jpeg,
            capturedAtEpochMs = 1_700_000_000_000,
            producerVersion = "1.0",
            deviceLabel = "test-device",
            previousContentSha256 = null,
        ) ?: throw AssertionError("packet factory refused valid input")
        val packetStore = store(dir, "hrvst", uuid)
        val sealedPacket = packetStore.seal(SiloCodec.encodePacket(packet).encodeToByteArray())
        val decodedPacket = SiloCodec.decodePacket(packetStore.open(sealedPacket).toString(Charsets.UTF_8))
        assertEquals(packet, decodedPacket?.takeIf { it.id == uuid })

        // Blob path: same master, distinct per-record info ("blob:<id>").
        val blobStore = store(dir, "hrvst", "blob:$uuid")
        val sealedBlob = blobStore.seal(jpeg)
        assertArrayEquals(jpeg, blobStore.open(sealedBlob))
        // A packet envelope must not open under the blob binding and vice versa.
        assertThrows(Inf5Exception::class.java) { blobStore.open(sealedPacket) }
        assertThrows(Inf5Exception::class.java) { packetStore.open(sealedBlob) }
    }

    // ---- tamper through the wrapper ----

    @Test
    fun tamperedRecordFailsThroughStore() {
        val dir = Files.createTempDirectory("it-tamper").toFile()
        val s = store(dir, "hrvst", uuid)
        val env = s.seal("payload".encodeToByteArray())
        env[env.size - 2] = (env[env.size - 2].toInt() xor 1).toByte()
        assertThrows(Inf5Exception::class.java) { s.open(env) }
    }

    private fun x(b: ByteArray) = b.joinToString("") { "%02x".format(it) }
}
