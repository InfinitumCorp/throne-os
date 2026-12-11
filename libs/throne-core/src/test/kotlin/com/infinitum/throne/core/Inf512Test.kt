package com.infinitum.throne.core

import com.infinitum.throne.core.crypto.Inf5
import com.infinitum.throne.core.crypto.Inf512RecordStore
import com.infinitum.throne.core.crypto.Inf5Exception
import com.infinitum.throne.core.crypto.Xts
import org.json.JSONObject
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

/**
 * inf512-v1 known-answer tests against the shared cross-language vectors
 * (third_party/inf512-v1/vectors/inf512-v1.json), plus round-trip, tamper,
 * wrong-key, wrong-info, migration and record-store behaviour.
 */
class Inf512Test {
    private val vectors = JSONObject(
        File("src/test/resources/inf512/inf512-v1.json").readText(),
    )

    private fun h(s: String) = s.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
    private fun x(b: ByteArray) = b.joinToString("") { "%02x".format(it) }

    // ---- shared-vector KATs ----

    @Test
    fun sha512Vector() {
        val s = vectors.getJSONArray("sha512").getJSONObject(0)
        assertArrayEquals(h(s.getString("digest")), Inf5.sha512(h(s.getString("input"))))
    }

    @Test
    fun hmacSha512Vector() {
        val m = vectors.getJSONArray("hmacSha512").getJSONObject(0)
        assertArrayEquals(h(m.getString("mac")), Inf5.hmacSha512(h(m.getString("key")), h(m.getString("data"))))
    }

    @Test
    fun hkdfSha512Vectors() {
        val cases = vectors.getJSONArray("hkdfSha512")
        for (i in 0 until cases.length()) {
            val k = cases.getJSONObject(i)
            assertArrayEquals(
                h(k.getString("okm")),
                Inf5.hkdfSha512(h(k.getString("master")), h(k.getString("salt")), k.getString("info"), k.getInt("length")),
            )
        }
    }

    @Test
    fun gcmSealMatchesSharedEnvelopeAndTamperFails() {
        val cases = vectors.getJSONArray("gcm")
        for (i in 0 until cases.length()) {
            val k = cases.getJSONObject(i)
            val master = h(k.getString("master"))
            val info = k.getString("info")
            val pt = h(k.getString("plaintext"))
            val env = Inf5.sealGcm(master, info, pt, h(k.getString("salt")), h(k.getString("nonce")))
            assertEquals(k.getString("envelope"), x(env))
            assertArrayEquals(pt, Inf5.openGcm(master, info, env))
            // Flip one ciphertext byte -> must fail.
            val bad = env.copyOf(); bad[env.size - 1] = (bad[env.size - 1].toInt() xor 1).toByte()
            assertThrows(Inf5Exception::class.java) { Inf5.openGcm(master, info, bad) }
        }
    }

    @Test
    fun xtsRawVector() {
        val r = vectors.getJSONArray("xtsRaw").getJSONObject(0)
        assertEquals(
            r.getString("ciphertext"),
            x(Xts.crypt(h(r.getString("key")), h(r.getString("tweak")), h(r.getString("plaintext")), true)),
        )
    }

    @Test
    fun xtsEnvelopeVectorsAndTamper() {
        val cases = vectors.getJSONArray("xtsEnvelope")
        for (i in 0 until cases.length()) {
            val k = cases.getJSONObject(i)
            val master = h(k.getString("master"))
            val info = k.getString("info")
            val pt = h(k.getString("plaintext"))
            val env = Xts.seal(master, info, pt, h(k.getString("tweak")), h(k.getString("salt")))
            assertEquals(k.getString("envelope"), x(env))
            assertArrayEquals(pt, Xts.open(master, info, env))
            val bad = env.copyOf(); bad[60] = (bad[60].toInt() xor 1).toByte()
            assertThrows(Inf5Exception::class.java) { Xts.open(master, info, bad) }
        }
        assertThrows(Inf5Exception::class.java) {
            Xts.crypt(h(vectors.getJSONObject("negative").getString("xtsEqualHalvesKey")), ByteArray(16), ByteArray(32), true)
        }
    }

    // ---- negative / edge cases ----

    @Test
    fun wrongKeyFails() {
        val master = Inf5.randomMaster()
        val other = Inf5.randomMaster()
        val info = Inf5.info("throne-os", "test", "id-1")
        val env = Inf5.sealGcm(master, info, "secret".encodeToByteArray())
        assertThrows(Inf5Exception::class.java) { Inf5.openGcm(other, info, env) }
    }

    @Test
    fun wrongInfoStringFails() {
        val master = Inf5.randomMaster()
        val env = Inf5.sealGcm(master, Inf5.info("throne-os", "notes", "n-1"), "secret".encodeToByteArray())
        // Same master, different purpose/id binding: must not open.
        assertThrows(Inf5Exception::class.java) { Inf5.openGcm(master, Inf5.info("throne-os", "messages", "n-1"), env) }
        assertThrows(Inf5Exception::class.java) { Inf5.openGcm(master, Inf5.info("throne-os", "notes", "n-2"), env) }
        assertThrows(Inf5Exception::class.java) { Inf5.openGcm(master, Inf5.info("other-product", "notes", "n-1"), env) }
    }

    @Test
    fun masterMustBe64Bytes() {
        assertThrows(Inf5Exception::class.java) { Inf5.sealGcm(ByteArray(32), "i", "p".encodeToByteArray()) }
    }

    @Test
    fun gcmRoundTripFreshNoncesDiffer() {
        val master = Inf5.randomMaster()
        val info = Inf5.info("throne-os", "roundtrip", "r-1")
        val a = Inf5.sealGcm(master, info, "payload".encodeToByteArray())
        val b = Inf5.sealGcm(master, info, "payload".encodeToByteArray())
        // Fresh random salt+nonce per envelope: ciphertext differs, both open.
        assertNotEquals(x(a), x(b))
        assertArrayEquals("payload".encodeToByteArray(), Inf5.openGcm(master, info, a))
        assertArrayEquals("payload".encodeToByteArray(), Inf5.openGcm(master, info, b))
    }

    @Test
    fun xtsNeedsAtLeast16Bytes() {
        val master = Inf5.randomMaster()
        val tweak = Xts.tweakFromSector(7)
        assertThrows(Inf5Exception::class.java) { Xts.seal(master, "i", ByteArray(15), tweak) }
        val ok = Xts.seal(master, Inf5.info("throne-os", "file", "sector-7"), ByteArray(16), tweak)
        assertArrayEquals(ByteArray(16), Xts.open(master, Inf5.info("throne-os", "file", "sector-7"), ok))
    }

    // ---- record store (the real call path wrapper) ----

    /** Deterministic in-memory stand-in for the Android keystore wrap. */
    private class FakeWrap : Inf512RecordStore.KeyWrap {
        private val key = ByteArray(32) { it.toByte() }
        override fun seal(plaintext: ByteArray): ByteArray {
            val out = ByteArray(plaintext.size + 4)
            "FAKE".encodeToByteArray().copyInto(out)
            plaintext.copyInto(out, 4)
            return out
        }
        override fun open(wrapped: ByteArray): ByteArray {
            check(wrapped.size >= 4 && wrapped.copyOfRange(0, 4).contentEquals("FAKE".encodeToByteArray())) { "bad wrap" }
            return wrapped.copyOfRange(4, wrapped.size)
        }
    }

    private fun newStore(dir: File, id: String = "rec-1") =
        Inf512RecordStore(FakeWrap(), dir, productName = "throne-os", purpose = "unittest", recordId = id)

    @Test
    fun recordStoreRoundTripThroughRealCallPath() {
        val dir = Files.createTempDirectory("inf512rec").toFile()
        val store = newStore(dir)
        val env = store.seal("note body".encodeToByteArray())
        assertTrue(store.isMigrated(env))
        assertArrayEquals("note body".encodeToByteArray(), store.open(env))
        // The master file exists after first use and reloads in a fresh instance.
        assertTrue(File(dir, "inf512.master").isFile)
        val reopened = newStore(dir)
        assertArrayEquals("note body".encodeToByteArray(), reopened.open(env))
    }

    @Test
    fun recordStoreBindsRecordIdIntoInfo() {
        val dir = Files.createTempDirectory("inf512rec").toFile()
        val one = newStore(dir, id = "record-a").seal("body".encodeToByteArray())
        // Same master file, different record id: the envelope must not open under the other id.
        val other = newStore(dir, id = "record-b")
        assertThrows(Inf5Exception::class.java) { other.open(one) }
    }

    @Test
    fun recordStoreTamperedEnvelopeFails() {
        val dir = Files.createTempDirectory("inf512rec").toFile()
        val store = newStore(dir)
        val env = store.seal("body".encodeToByteArray())
        env[env.size - 3] = (env[env.size - 3].toInt() xor 1).toByte()
        assertThrows(Inf5Exception::class.java) { store.open(env) }
    }

    @Test
    fun migrationSealsLegacyPlaintextAndSkipsAlreadyMigrated() {
        val dir = Files.createTempDirectory("inf512rec").toFile()
        val store = newStore(dir)
        val legacy = "old plain note".encodeToByteArray()
        assertFalse(store.isMigrated(legacy))
        val migrated = store.migrate(legacy)
        assertTrue(store.isMigrated(migrated))
        assertArrayEquals(legacy, store.open(migrated))
        // Calling migrate again on an already-INF5 payload returns it untouched.
        assertEquals(x(migrated), x(store.migrate(migrated)))
    }

    @Test
    fun unwrapFailureLeavesMasterUnavailableAndSealRefuses() {
        val dir = Files.createTempDirectory("inf512rec").toFile()
        val breaking = object : Inf512RecordStore.KeyWrap by FakeWrap() {
            override fun open(wrapped: ByteArray): ByteArray = throw IllegalStateException("keystore lost")
        }
        File(dir, "inf512.master").writeBytes(byteArrayOf(0x54, 0x56, 0x4d, 0x31) + ByteArray(4) + ByteArray(10))
        val store = Inf512RecordStore(breaking, dir, "throne-os", "unittest", "rec-1")
        // No silent plaintext fallback: seal refuses when the master cannot be unwrapped.
        assertThrows(Inf512RecordStore.MasterUnavailableException::class.java) { store.seal("x".encodeToByteArray()) }
        assertFalse(store.isMigrated("plain".encodeToByteArray()))
    }
}
