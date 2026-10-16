package com.santacruz.modern

import android.security.keystore.KeyInfo
import androidx.biometric.BiometricManager
import androidx.test.platform.app.InstrumentationRegistry
import com.santacruz.modern.security.BankCredentials
import com.santacruz.modern.security.BiometricCredentialStore
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec

class BiometricCredentialStoreTest {
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    @Test fun persistedBlobContainsNoPlaintextAndSurvivesStoreRecreation() {
        val store = BiometricCredentialStore(context)
        store.forget()
        // Test payload serialization with a test-only cipher. Production obtains its cipher
        // exclusively from the biometric-bound Android Keystore path tested below.
        val key = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, key) }
        try {
            store.save(cipher, BankCredentials("fake-biometric-user", "fake-biometric-password"))
            val persisted = context.getSharedPreferences("santacruz_biometric_login", 0).all.toString()
            assertFalse(persisted.contains("fake-biometric-user"))
            assertFalse(persisted.contains("fake-biometric-password"))
            val reopened = BiometricCredentialStore(context)
            assertTrue(reopened.hasSavedCredentials())
            assertEquals("fake-biometric-user", reopened.savedUsername())
            // Preview authentication binds it to this exact credential blob.
            val preferences = context.getSharedPreferences("santacruz_biometric_login", 0)
            preferences.edit().putString(BiometricCredentialStore.BLOB,
                preferences.getString(BiometricCredentialStore.BLOB, null) + " ").commit()
            assertNull(reopened.savedUsername())
            assertTrue(reopened.hasSavedCredentials())
            val decryption = Cipher.getInstance("AES/GCM/NoPadding").apply {
                init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, cipher.iv))
            }
            val unlocked = reopened.unlock(decryption)
            assertEquals("fake-biometric-user", unlocked.username)
            assertEquals("fake-biometric-password", unlocked.password)
            // Old installations acquire a preview only after authorized decryption.
            assertEquals("fake-biometric-user", reopened.savedUsername())
            assertFalse(unlocked.toString().contains("fake-biometric"))
            reopened.forget()
            assertFalse(BiometricCredentialStore(context).hasSavedCredentials())
            assertNull(BiometricCredentialStore(context).savedUsername())
        } finally { store.forget() }
    }

    @Test fun keystoreRejectsUseWithoutBiometricAuthentication() {
        assumeTrue("Requires an enrolled strong biometric", BiometricManager.from(context)
            .canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG) == BiometricManager.BIOMETRIC_SUCCESS)
        val store = BiometricCredentialStore(context)
        store.forget()
        try {
            val cipher = store.encryptionCipher()
            val keys = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            val key = keys.getKey("santacruz_biometric_login_v1", null) as SecretKey
            val info = SecretKeyFactory.getInstance("AES", "AndroidKeyStore").getKeySpec(key, KeyInfo::class.java) as KeyInfo
            assertTrue(info.isUserAuthenticationRequired)
            assertTrue(info.userAuthenticationValidityDurationSeconds <= 0)
            assertTrue(info.isInvalidatedByBiometricEnrollment)
            try {
                store.save(cipher, BankCredentials("fake-user", "fake-password"))
                fail("Keystore allowed encryption without biometric authentication")
            } catch (_: java.security.GeneralSecurityException) { }
            assertFalse(store.hasSavedCredentials())
        } finally { store.forget() }
    }
}
