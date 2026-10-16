package com.santacruz.modern

import androidx.biometric.BiometricManager
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.santacruz.modern.security.BankCredentials
import com.santacruz.modern.security.BiometricCredentialStore
import com.santacruz.modern.security.BiometricLogin
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

/** Interactive device check: authenticate twice, or use `adb emu finger touch 1` on an enrolled emulator. */
class BiometricPromptTest {
    @get:Rule val compose = createEmptyComposeRule()

    @Test fun fingerprintUnlockRestoresExactCredentials() {
        assumeTrue("Interactive check requires biometricTouchTest=true", InstrumentationRegistry.getArguments()
            .getString("biometricTouchTest") == "true")
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        assumeTrue(BiometricManager.from(context).canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG)
            == BiometricManager.BIOMETRIC_SUCCESS)
        val store = BiometricCredentialStore(context)
        store.forget()
        val saved = AtomicBoolean(false)
        val unlocked = AtomicReference<BankCredentials?>(null)
        val error = AtomicReference<CharSequence?>(null)
        var login: BiometricLogin? = null
        try {
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                scenario.onActivity { activity ->
                    login = BiometricLogin(activity)
                    login!!.save(BankCredentials("fake-prompt-user", "fake-prompt-password"),
                        onSaved = { saved.set(true) }, onError = { error.set(it) })
                }
                compose.waitUntil(40000) { saved.get() || error.get() != null }
                assertNull(error.get())
                assertTrue(store.hasSavedCredentials())
                scenario.onActivity { login!!.unlock(onCredentials = { unlocked.set(it) }, onError = { error.set(it) }) }
                compose.waitUntil(40000) { unlocked.get() != null || error.get() != null }
                assertNull(error.get())
                assertEquals("fake-prompt-user", unlocked.get()!!.username)
                assertEquals("fake-prompt-password", unlocked.get()!!.password)
                scenario.onActivity { login!!.cancel() }
            }
        } finally { store.forget() }
    }
}
