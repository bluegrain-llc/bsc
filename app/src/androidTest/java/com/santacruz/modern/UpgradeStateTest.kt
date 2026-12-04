package com.santacruz.modern

import android.app.LocaleManager
import android.os.Build
import android.os.LocaleList
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.test.platform.app.InstrumentationRegistry
import com.santacruz.modern.network.PersistentSubmissionGuard
import com.santacruz.modern.security.*
import com.santacruz.modern.ui.SmsAccessSettings
import com.santacruz.modern.ui.TermsAcceptanceStore
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Two invocations separated by a real APK update. Never starts an Activity or bank client. */
class UpgradeStateTest {
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val fixture get() = context.getSharedPreferences("upgrade_fixture", 0)
    private val scopes = listOf("money", "beneficiaries", "cards")
    private val stores = listOf("santacruz_terms", "santacruz_sms_settings", "santacruz_submission_safety", "santacruz_native_token", "santacruz_biometric_login")
    private val seed = "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ"

    @Test fun persistedStateSurvivesApkReplacement() {
        val args = InstrumentationRegistry.getArguments()
        val phase = args.getString("upgradePhase")
        assertTrue("Only the explicit emulator upgrade harness may seed this fixture", phase in setOf("seed", "verify") && Build.HARDWARE in setOf("ranchu", "goldfish"))
        val tokenPhase = TokenPhase.valueOf(args.getString("upgradeTokenPhase") ?: "PROOF")
        if (phase == "seed") seed(tokenPhase) else verify(tokenPhase)
    }

    private fun seed(tokenPhase: TokenPhase) {
        assertTrue(TermsAcceptanceStore(context).accept())
        SmsAccessSettings(context).setPreferredMedium("EMAIL")
        scopes.forEach { scope -> PersistentSubmissionGuard(context, scope).apply { acknowledgeReconciled(); begin() } }
        EncryptedTokenStore(context).write(TokenRecord(TokenAccount("upgrade-user", "upgrade-customer", "upgrade-device"), tokenPhase, TotpParameters(seed)))
        // A test-only Keystore key exercises ciphertext persistence without a biometric prompt.
        val key = KeyGenerator.getInstance("AES", "AndroidKeyStore").apply {
            init(KeyGenParameterSpec.Builder("bsc_upgrade_fixture", KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
        }.generateKey()
        BiometricCredentialStore(context).save(Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, key) },
            BankCredentials("upgrade-user", "upgrade-password"))
        if (Build.VERSION.SDK_INT < 33) context.openFileOutput("androidx.appcompat.app.AppCompatDelegate.application_locales_record_file", 0).use {
            it.write("<?xml version=\"1.0\" encoding=\"UTF-8\"?><locales application_locales=\"uk\" />".toByteArray())
        }
        if (Build.VERSION.SDK_INT >= 33) context.getSystemService(LocaleManager::class.java).applicationLocales = LocaleList.forLanguageTags("uk")
        val editor = fixture.edit().putInt("uid", context.applicationInfo.uid).putString("package", context.packageName)
        if (Build.VERSION.SDK_INT < 33) editor.putString("locales", context.openFileInput("androidx.appcompat.app.AppCompatDelegate.application_locales_record_file").bufferedReader().use { it.readText() })
        stores.forEach { name ->
            val preferences = context.getSharedPreferences(name, 0)
            // Seeding may use apply(); finish its disk writes before instrumentation exits.
            assertTrue("Fixture store was not persisted: $name", preferences.edit().commit())
            editor.putString(name, JSONObject(preferences.all).toString())
        }
        assertTrue(editor.commit())
    }

    private fun verify(tokenPhase: TokenPhase) {
        assertTrue("Upgrade fixture must have been seeded before replacement", fixture.contains("uid"))
        assertEquals(fixture.getInt("uid", -1), context.applicationInfo.uid)
        assertEquals(fixture.getString("package", null), context.packageName)
        if (Build.VERSION.SDK_INT < 33) assertEquals(fixture.getString("locales", null), context.openFileInput("androidx.appcompat.app.AppCompatDelegate.application_locales_record_file").bufferedReader().use { it.readText() })
        stores.forEach { name ->
            val before = JSONObject(fixture.getString(name, null)!!)
            val after = JSONObject(context.getSharedPreferences(name, 0).all)
            assertEquals("Persisted store changed: $name", before.keys().asSequence().toSet(), after.keys().asSequence().toSet())
            before.keys().forEach { key -> assertEquals("Persisted entry changed: $name/$key", before.get(key), after.get(key)) }
        }
        assertEquals("EMAIL", SmsAccessSettings(context).preferredMedium())
        scopes.forEach { assertTrue(PersistentSubmissionGuard(context, it).isOutstanding()) }
        val token = EncryptedTokenStore(context).read()!!
        assertEquals(tokenPhase, token.phase)
        assertEquals("287082", token.parameters!!.code(59))
        assertTrue(token.account.matches(TokenAccount("upgrade-user", "upgrade-customer", "upgrade-device")))
        assertEquals(seed, token.parameters!!.secretB32)
        val store = BiometricCredentialStore(context)
        assertTrue(store.hasSavedCredentials())
        assertEquals("upgrade-user", store.savedUsername())
        val blob = JSONObject(context.getSharedPreferences("santacruz_biometric_login", 0).getString(BiometricCredentialStore.BLOB, null)!!)
        val key = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }.getKey("bsc_upgrade_fixture", null) as SecretKey
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, Base64.decode(blob.getString("iv"), Base64.NO_WRAP)))
        }
        assertEquals("upgrade-password", store.unlock(cipher).password)
        if (Build.VERSION.SDK_INT >= 33) assertEquals("uk", context.getSystemService(LocaleManager::class.java).applicationLocales.toLanguageTags())
    }
}
