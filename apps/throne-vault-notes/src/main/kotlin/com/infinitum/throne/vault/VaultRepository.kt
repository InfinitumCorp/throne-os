package com.infinitum.throne.vault

import android.content.Context
import com.infinitum.throne.core.crypto.Inf512RecordStore
import com.infinitum.throne.core.crypto.SecretKeyWrap
import com.infinitum.throne.core.crypto.VaultMessages
import com.infinitum.throne.core.crypto.VaultNotebook
import com.infinitum.throne.core.crypto.VaultSealer
import java.io.File
import java.security.PrivateKey

class VaultRepository(context: Context) {
    private val directory = context.filesDir
    private val aes = DeviceKeys.aesKey()
    private val inf512 = Inf512RecordStore(
        SecretKeyWrap(aes, MASTER_WRAP_AAD),
        File(directory, "inf512"),
        productName = "throne-os",
        purpose = "notes",
        recordId = "notebook",
    )
    val identity: LoadedIdentity?
    val identityError: String?
    val publicPayload: String?
    val safetyNumber: String?

    init {
        val loaded = try {
            DeviceKeys.loadOrCreateIdentity(directory, aes)
        } catch (_: Exception) {
            null
        }
        if (loaded != null && DeviceKeys.selfTest(loaded)) {
            identity = loaded
            identityError = null
        } else if (loaded != null) {
            identity = null
            identityError = "The identity key failed a local round trip. Nothing was deleted. Passphrase messages still work."
        } else {
            identity = null
            identityError = "The identity key could not be opened. Nothing was deleted. Passphrase messages still work."
        }
        publicPayload = identity?.let { VaultMessages.publicPayload(it.rawPublic) }
        safetyNumber = identity?.let { VaultMessages.safetyNumber(it.rawPublic) }
    }

    fun privateKey(): PrivateKey? = identity?.privateKey

    fun loadNotebook(): VaultNotebook {
        val file = File(directory, NOTEBOOK_FILE)
        if (!file.exists() || file.length() == 0L) return VaultNotebook()
        val sealed = file.readBytes()
        // inf512-v1 envelope: open through the 512-bit master.
        if (inf512.isMigrated(sealed)) return VaultNotebook.decode(inf512.open(sealed))
        // Legacy keystore-GCM notebook (or pre-keystore plaintext): migrate on read.
        return try {
            val plain = VaultSealer.open(aes, sealed, DeviceKeys.NOTES_AAD)
            saveNotebook(VaultNotebook.decode(plain))
            VaultNotebook.decode(plain)
        } catch (_: Exception) {
            // Not keystore-GCM either; treat as plaintext legacy and migrate.
            saveNotebook(VaultNotebook.decode(sealed))
            VaultNotebook.decode(sealed)
        }
    }

    fun saveNotebook(book: VaultNotebook) {
        val sealed = inf512.seal(book.encode())
        val tmp = File(directory, "$NOTEBOOK_FILE.tmp")
        tmp.writeBytes(sealed)
        val dest = File(directory, NOTEBOOK_FILE)
        if (!tmp.renameTo(dest)) {
            dest.writeBytes(sealed)
            tmp.delete()
        }
    }

    companion object {
        private const val NOTEBOOK_FILE = "notebook.bin"
        private val MASTER_WRAP_AAD = "THRONE][OS inf512 master wrap v1".encodeToByteArray()
    }
}
