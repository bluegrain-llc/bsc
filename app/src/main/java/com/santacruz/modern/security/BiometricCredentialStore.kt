package com.santacruz.modern.security

import android.content.Context
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONObject
import java.security.KeyStore
import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class BankCredentials(val username: String, val password: String) {
    override fun toString(): String = "BankCredentials(redacted)"
}

/** The credential blob requires biometrics. A separately encrypted username preview is display-only. */
class BiometricCredentialStore(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
    private fun keyStore() = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }

    fun hasSavedCredentials(): Boolean = preferences.contains(BLOB)

    fun savedUsername(): String? = runCatching {
        val credentialsBlob = preferences.getString(BLOB, null) ?: return@runCatching null
        val preview = JSONObject(preferences.getString(USERNAME_PREVIEW, null) ?: return@runCatching null)
        check(preview.getInt("version") == 1)
        val cipher = Cipher.getInstance(TRANSFORMATION).apply {
            init(Cipher.DECRYPT_MODE, usernameKey(create = false),
                GCMParameterSpec(128, Base64.decode(preview.getString("iv"), Base64.NO_WRAP)))
            updateAAD(MessageDigest.getInstance("SHA-256").digest(credentialsBlob.toByteArray(Charsets.UTF_8)))
        }
        val plaintext = cipher.doFinal(Base64.decode(preview.getString("ciphertext"), Base64.NO_WRAP))
        try { plaintext.toString(Charsets.UTF_8).takeIf(String::isNotBlank) }
        finally { plaintext.fill(0) }
    }.getOrNull()

    private fun usernameKey(create: Boolean): SecretKey {
        val store = keyStore()
        if (create && !store.containsAlias(USERNAME_KEY_ALIAS)) {
            KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
                init(KeyGenParameterSpec.Builder(USERNAME_KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256).build())
                generateKey()
            }
        }
        return store.getKey(USERNAME_KEY_ALIAS, null) as? SecretKey ?: error("Username preview key missing")
    }

    private fun encryptedUsername(username: String, credentialsBlob: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION).apply {
            init(Cipher.ENCRYPT_MODE, usernameKey(create = true))
            updateAAD(MessageDigest.getInstance("SHA-256").digest(credentialsBlob.toByteArray(Charsets.UTF_8)))
        }
        val plaintext = username.toByteArray(Charsets.UTF_8)
        val encrypted = try { cipher.doFinal(plaintext) } finally { plaintext.fill(0) }
        return JSONObject().put("version", 1).put("iv", Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
            .put("ciphertext", Base64.encodeToString(encrypted, Base64.NO_WRAP)).toString()
    }

    fun encryptionCipher(): Cipher {
        val store = keyStore()
        if (!store.containsAlias(KEY_ALIAS)) {
            val builder = KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setUserAuthenticationRequired(true)
                .setInvalidatedByBiometricEnrollment(true)
            if (Build.VERSION.SDK_INT >= 30) {
                builder.setUserAuthenticationParameters(0, KeyProperties.AUTH_BIOMETRIC_STRONG)
            } else {
                @Suppress("DEPRECATION")
                builder.setUserAuthenticationValidityDurationSeconds(-1)
            }
            KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
                init(builder.build())
                generateKey()
            }
        }
        return Cipher.getInstance(TRANSFORMATION).apply {
            init(Cipher.ENCRYPT_MODE, storeKey())
        }
    }

    fun decryptionCipher(): Cipher {
        val blob = JSONObject(preferences.getString(BLOB, null) ?: error("No saved login"))
        check(blob.getInt("version") == 1)
        val iv = Base64.decode(blob.getString("iv"), Base64.NO_WRAP)
        check(iv.size == 12)
        return Cipher.getInstance(TRANSFORMATION).apply {
            init(Cipher.DECRYPT_MODE, storeKey(), GCMParameterSpec(128, iv))
        }
    }

    fun save(authenticatedCipher: Cipher, credentials: BankCredentials) {
        require(credentials.username.isNotBlank() && credentials.password.isNotEmpty())
        val plaintext = JSONObject().put("username", credentials.username).put("password", credentials.password)
            .toString().toByteArray(Charsets.UTF_8)
        val encrypted = try { authenticatedCipher.doFinal(plaintext) } finally { plaintext.fill(0) }
        val blob = JSONObject().put("version", 1)
            .put("iv", Base64.encodeToString(authenticatedCipher.iv, Base64.NO_WRAP))
            .put("ciphertext", Base64.encodeToString(encrypted, Base64.NO_WRAP)).toString()
        val preview = runCatching { encryptedUsername(credentials.username, blob) }.getOrNull()
        val editor = preferences.edit().putString(BLOB, blob)
        if (preview != null) editor.putString(USERNAME_PREVIEW, preview) else editor.remove(USERNAME_PREVIEW)
        check(editor.commit()) { "Saved login write failed" }
    }

    fun unlock(authenticatedCipher: Cipher): BankCredentials {
        val encodedBlob = preferences.getString(BLOB, null) ?: error("No saved login")
        val blob = JSONObject(encodedBlob)
        val encrypted = Base64.decode(blob.getString("ciphertext"), Base64.NO_WRAP)
        val plaintext = authenticatedCipher.doFinal(encrypted)
        try {
            val credentials = JSONObject(String(plaintext, Charsets.UTF_8))
            val username = credentials.getString("username")
            val password = credentials.getString("password")
            check(username.isNotBlank() && password.isNotEmpty())
            // Migrate existing encrypted logins only after a biometric-authorized unlock.
            if (savedUsername() != username) runCatching {
                val preview = encryptedUsername(username, encodedBlob)
                if (preferences.getString(BLOB, null) == encodedBlob) {
                    check(preferences.edit().putString(USERNAME_PREVIEW, preview).commit())
                }
            }
            return BankCredentials(username, password)
        } finally { plaintext.fill(0) }
    }

    fun forget() {
        check(preferences.edit().remove(BLOB).remove(USERNAME_PREVIEW).commit()) { "Saved login removal failed" }
        keyStore().deleteEntry(KEY_ALIAS)
        keyStore().deleteEntry(USERNAME_KEY_ALIAS)
    }

    private fun storeKey(): SecretKey = keyStore().getKey(KEY_ALIAS, null) as? SecretKey
        ?: error("Saved login key missing")

    companion object {
        internal const val PREFERENCES = "santacruz_biometric_login"
        internal const val BLOB = "encrypted_credentials_v1"
        internal const val KEY_ALIAS = "santacruz_biometric_login_v1"
        internal const val USERNAME_PREVIEW = "encrypted_username_preview_v1"
        internal const val USERNAME_KEY_ALIAS = "santacruz_username_preview_v1"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
    }
}
