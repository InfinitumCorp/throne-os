package com.infinitum.eidetic.cam

import android.content.Context
import com.infinitum.throne.core.crypto.Inf512RecordStore
import com.infinitum.throne.core.crypto.SecretKeyWrap
import com.infinitum.throne.core.eidetic.EideticLimits
import com.infinitum.throne.core.eidetic.EnrollmentBook
import com.infinitum.throne.core.eidetic.EnrolledSubject
import com.infinitum.throne.core.eidetic.LocalReceipt
import com.infinitum.throne.core.eidetic.ReceiptCodec
import com.infinitum.throne.core.eidetic.SubjectCodec
import java.io.File

internal class EideticStore(context: Context) {
    private val root = File(context.noBackupFilesDir, "eidetic")
    private val prefs = context.getSharedPreferences("eidetic-desk", Context.MODE_PRIVATE)
    private val alias = "eidetic_cam_aes"
    private val inf512 = Inf512RecordStore(
        SecretKeyWrap(KeystoreAes.key(alias), MASTER_WRAP_AAD),
        File(root, "inf512"),
        productName = "throne-os",
        purpose = "eidetic",
        recordId = "store",
    )

    init {
        KeystoreAes.key(alias)
        root.mkdirs()
    }

    fun deskUrl(): String = prefs.getString("url", DEFAULT_DESK) ?: DEFAULT_DESK

    fun saveDesk(url: String) {
        prefs.edit().putString("url", url).apply()
    }

    fun load(): Loaded = synchronized(this) {
        val subjects = ArrayList<EnrolledSubject>()
        var unreadable = 0
        for (file in File(root, "subjects").listFiles().orEmpty()) {
            if (!file.isFile || !file.name.endsWith(".bin")) continue
            val id = file.name.removeSuffix(".bin")
            val subject = readSubject(file, id)
            if (subject == null) unreadable++ else subjects += subject
        }
        Loaded(EnrollmentBook(subjects), unreadable)
    }

    fun save(book: EnrollmentBook) = synchronized(this) {
        val dir = File(root, "subjects")
        dir.mkdirs()
        val keep = HashSet<String>()
        for (subject in book.snapshot()) {
            keep += subject.id
            val plain = SubjectCodec.encode(subject).encodeToByteArray()
            try {
                writeAtomic(File(dir, "${subject.id}.bin"), inf512.forRecord(subject.id).seal(plain))
            } finally {
                plain.fill(0)
            }
        }
        for (file in dir.listFiles().orEmpty()) {
            if (file.name.removeSuffix(".bin") !in keep) file.delete()
        }
    }

    fun loadReceipts(): List<LocalReceipt> = synchronized(this) {
        val out = ArrayList<LocalReceipt>()
        for (file in File(root, "receipts").listFiles().orEmpty()) {
            if (!file.isFile || !file.name.endsWith(".bin")) continue
            val id = file.name.removeSuffix(".bin")
            readReceipt(file, id)?.let { out += it }
        }
        out.sortedByDescending { it.submittedAtEpochMs }
    }

    fun saveReceipts(receipts: List<LocalReceipt>) = synchronized(this) {
        val dir = File(root, "receipts")
        dir.mkdirs()
        val keep = HashSet<String>()
        for (receipt in receipts) {
            if (!receipt.queueId.matches(TOKEN)) continue
            keep += receipt.queueId
            val plain = ReceiptCodec.encode(receipt).encodeToByteArray()
            try {
                writeAtomic(File(dir, "${receipt.queueId}.bin"), inf512.forRecord(receipt.queueId).seal(plain))
            } finally {
                plain.fill(0)
            }
        }
        for (file in dir.listFiles().orEmpty()) {
            if (file.name.removeSuffix(".bin") !in keep) file.delete()
        }
    }

    fun wipe() = synchronized(this) {
        root.deleteRecursively()
        root.mkdirs()
    }

    private fun readSubject(file: File, id: String): EnrolledSubject? {
        if (!id.matches(EideticLimits.ID)) return null
        return try {
            val bytes = file.readBytes()
            // inf512-v1 envelope when migrated; legacy keystore-GCM otherwise (migrated on next save).
            val plain = if (inf512.isMigrated(bytes)) {
                inf512.forRecord(id).open(bytes)
            } else {
                KeystoreAes.open(alias, bytes, subjectAad(id))
            }
            try {
                SubjectCodec.decode(plain.toString(Charsets.UTF_8))?.takeIf { it.id == id }
            } finally {
                plain.fill(0)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun readReceipt(file: File, id: String): LocalReceipt? {
        if (!id.matches(TOKEN)) return null
        return try {
            val bytes = file.readBytes()
            val plain = if (inf512.isMigrated(bytes)) {
                inf512.forRecord(id).open(bytes)
            } else {
                KeystoreAes.open(alias, bytes, receiptAad(id))
            }
            try {
                ReceiptCodec.decode(plain.toString(Charsets.UTF_8))?.takeIf { it.queueId == id }
            } finally {
                plain.fill(0)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun subjectAad(id: String) = "THRONE][OS eidetic subject v1:$id".encodeToByteArray()

    private fun receiptAad(id: String) = "THRONE][OS eidetic receipt v1:$id".encodeToByteArray()

    companion object {
        const val DEFAULT_DESK = "http://127.0.0.1:3000"
        private val TOKEN = Regex("^[A-Za-z0-9_-]{1,80}$")
        private val MASTER_WRAP_AAD = "THRONE][OS inf512 master wrap v1".encodeToByteArray()
    }
}

internal data class Loaded(val book: EnrollmentBook, val unreadable: Int)
