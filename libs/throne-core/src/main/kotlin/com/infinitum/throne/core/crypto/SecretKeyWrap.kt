package com.infinitum.throne.core.crypto

import javax.crypto.SecretKey

/**
 * Wraps/unwraps the 64-byte inf512 master with an already-trusted platform key
 * (on Android: an AndroidKeyStore AES key through VaultSealer). The AAD binds the
 * master file to its purpose, so a wrapped master cannot be replayed across products.
 */
class SecretKeyWrap(private val key: SecretKey, private val aad: ByteArray) : Inf512RecordStore.KeyWrap {
    override fun seal(plaintext: ByteArray): ByteArray = VaultSealer.seal(key, plaintext, aad)
    override fun open(wrapped: ByteArray): ByteArray = VaultSealer.open(key, wrapped, aad)
}
