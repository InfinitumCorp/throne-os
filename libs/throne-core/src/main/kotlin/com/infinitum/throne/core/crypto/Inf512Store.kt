package com.infinitum.throne.core.crypto

import java.io.File
import java.security.SecureRandom

/**
 * inf512-v1 record sealing for THRONE][OS.
 *
 * A 64-byte master (Inf5.MASTER_LEN) is generated once per device, wrapped by the
 * caller's [KeyWrap] (on Android: the existing AndroidKeyStore AES key through
 * VaultSealer) and stored in [dir]. Records are sealed with Inf5.sealGcm; the info
 * string binds product, purpose and the record id, so envelopes cannot be replayed
 * across purposes. File layout for the master file: "TVM1" | u32 length | wrapped key.
 *
 * If the master cannot be created or unwrapped, [master] returns null; the caller
 * decides the fallback (this product refuses to write rather than store plaintext).
 */
class Inf512RecordStore private constructor(
    private val wrapKey: KeyWrap,
    private val dir: File,
    private val productName: String,
    private val purpose: String,
    private val recordId: String,
    private val sharedCache: MasterCache,
) {
    /** Seals/unseals the 64-byte inf512 master with an already-trusted local key. */
    interface KeyWrap {
        fun seal(plaintext: ByteArray): ByteArray
        fun open(wrapped: ByteArray): ByteArray
    }

    class MasterUnavailableException(msg: String) : Exception(msg)

    /** One per (wrapKey, dir) pair; shared by every [forRecord] view. */
    private class MasterCache {
        @Volatile var master: ByteArray? = null
        val lock = Any()
    }

    constructor(
        wrapKey: KeyWrap,
        dir: File,
        productName: String,
        purpose: String,
        recordId: String,
    ) : this(wrapKey, dir, productName, purpose, recordId, MasterCache())

    /**
     * A view of this store for a different record id: same wrapped master file and
     * cache, its own info string ("inf512-v1|<product>|<purpose>|<id>").
     */
    fun forRecord(id: String) = Inf512RecordStore(wrapKey, dir, productName, purpose, id, sharedCache)

    private val masterFile get() = File(dir, MASTER_FILE_NAME)

    /** Loads or creates the 64-byte master. Null when the keystore path failed. */
    fun master(): ByteArray? {
        sharedCache.master?.let { return it }
        synchronized(sharedCache.lock) {
            sharedCache.master?.let { return it }
            val master = try {
                loadOrCreateMaster()
            } catch (_: Exception) {
                null
            }
            sharedCache.master = master
            return master
        }
    }

    fun info(): String = Inf5.info(productName, purpose, recordId)

    /** Seals a record. Throws MasterUnavailableException when the master is not available. */
    fun seal(plaintext: ByteArray): ByteArray {
        val m = master() ?: throw MasterUnavailableException("inf512 master is unavailable.")
        return Inf5.sealGcm(m, info(), plaintext)
    }

    /** Opens an inf512 envelope. Throws Inf5Exception on tamper/wrong-key/wrong-info. */
    fun open(envelope: ByteArray): ByteArray {
        val m = master() ?: throw MasterUnavailableException("inf512 master is unavailable.")
        return Inf5.openGcm(m, info(), envelope)
    }

    /** True when the bytes carry a valid inf512 header (already migrated). */
    fun isMigrated(bytes: ByteArray): Boolean =
        bytes.size >= Inf5.HEADER_LEN && bytes.copyOfRange(0, 4).contentEquals(MAGIC_INF5)

    /**
     * Migrates known-legacy plaintext: seals it under inf512. Only call this on data
     * you know is legacy — plaintext that happens to begin with an INF5 header is skipped.
     */
    fun migrate(legacyPlaintext: ByteArray): ByteArray =
        if (isMigrated(legacyPlaintext)) legacyPlaintext else seal(legacyPlaintext)

    private fun loadOrCreateMaster(): ByteArray {
        if (masterFile.exists() && masterFile.length() > 0L) {
            val bytes = masterFile.readBytes()
            if (bytes.size < 8 || !bytes.copyOfRange(0, 4).contentEquals(MAGIC_TVM1)) {
                throw MasterUnavailableException("inf512 master file is not readable.")
            }
            // len is the wrapped-key length, which varies with the keystore format;
            // the unwrapped length is checked below.
            val len = ((bytes[4].toInt() and 0xFF) shl 24) or ((bytes[5].toInt() and 0xFF) shl 16) or
                ((bytes[6].toInt() and 0xFF) shl 8) or (bytes[7].toInt() and 0xFF)
            if (len <= 0 || bytes.size < 8 + len) {
                throw MasterUnavailableException("inf512 master file is truncated.")
            }
            val master = wrapKey.open(bytes.copyOfRange(8, 8 + len))
            if (master.size != Inf5.MASTER_LEN) {
                master.fill(0)
                throw MasterUnavailableException("inf512 master has the wrong length.")
            }
            return master
        }
        val created = Inf5.randomMaster()
        try {
            writeMaster(created)
            return created
        } catch (e: Exception) {
            created.fill(0)
            throw e
        }
    }

    private fun writeMaster(master: ByteArray) {
        val wrapped = wrapKey.seal(master)
        val out = MAGIC_TVM1 +
            byteArrayOf(
                (wrapped.size ushr 24).toByte(), (wrapped.size ushr 16).toByte(),
                (wrapped.size ushr 8).toByte(), wrapped.size.toByte(),
            ) + wrapped
        dir.mkdirs()
        val tmp = File(dir, "$MASTER_FILE_NAME.tmp")
        tmp.writeBytes(out)
        if (!tmp.renameTo(masterFile)) {
            masterFile.writeBytes(tmp.readBytes())
            tmp.delete()
        }
    }

    companion object {
        const val MASTER_FILE_NAME = "inf512.master"
        private val MAGIC_INF5 = byteArrayOf(0x49, 0x4e, 0x46, 0x35) // "INF5"
        private val MAGIC_TVM1 = byteArrayOf(0x54, 0x56, 0x4d, 0x31) // "TVM1"
    }
}
