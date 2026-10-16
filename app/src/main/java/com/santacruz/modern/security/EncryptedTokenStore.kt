package com.santacruz.modern.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.santacruz.modern.network.BankProtocol
import kotlinx.serialization.encodeToString
import kotlinx.serialization.decodeFromString
import org.json.JSONObject
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Private app storage, excluded from backup; never stores generated codes or bank sessions. */
class EncryptedTokenStore(context: Context) : TokenStore {
    private val preferences = context.applicationContext.getSharedPreferences("santacruz_native_token", Context.MODE_PRIVATE)
    private fun key(create: Boolean): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        if (!store.containsAlias(ALIAS) && create) {
            KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
                init(KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256).build())
                generateKey()
            }
        }
        return store.getKey(ALIAS, null) as? SecretKey ?: error("Token key unavailable")
    }
    override fun read(): TokenRecord? = synchronized(lock) {
        val stored = preferences.getString("record", null) ?: return null
        val envelope = JSONObject(stored)
        check(envelope.getInt("version") == 1)
        val iv = Base64.decode(envelope.getString("iv"), Base64.NO_WRAP)
        check(iv.size == 12)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(Cipher.DECRYPT_MODE, key(false), GCMParameterSpec(128, iv)); updateAAD(AAD)
        }
        val plaintext = cipher.doFinal(Base64.decode(envelope.getString("ciphertext"), Base64.NO_WRAP))
        try { BankProtocol.json.decodeFromString<TokenRecord>(plaintext.toString(Charsets.UTF_8)) }
        finally { plaintext.fill(0) }
    }
    override fun write(record: TokenRecord): Unit = synchronized(lock) {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, key(true)); updateAAD(AAD) }
        val plaintext = BankProtocol.json.encodeToString(record).toByteArray(Charsets.UTF_8)
        val encrypted = try { cipher.doFinal(plaintext) } finally { plaintext.fill(0) }
        val encoded = JSONObject().put("version", 1).put("iv", Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
            .put("ciphertext", Base64.encodeToString(encrypted, Base64.NO_WRAP)).toString()
        check(preferences.edit().putString("record", encoded).commit()) { "Token storage failed" }
    }
    override fun clear(): Unit = synchronized(lock) {
        check(preferences.edit().remove("record").commit()) { "Token removal failed" }
        KeyStore.getInstance("AndroidKeyStore").apply { load(null) }.deleteEntry(ALIAS)
    }
    override fun compareAndSet(expected: TokenRecord?, replacement: TokenRecord?): Boolean = synchronized(lock) {
        super<TokenStore>.compareAndSet(expected, replacement)
    }
    private companion object {
        val lock = Any()
        const val ALIAS = "santacruz_native_token_v1"
        val AAD = "santacruz_native_token_v1".toByteArray(Charsets.UTF_8)
    }
}
