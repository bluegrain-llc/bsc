package com.santacruz.modern.security

import com.santacruz.modern.R
import com.santacruz.modern.i18n.*
import android.content.Context
import android.content.ContextWrapper
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import android.security.keystore.KeyPermanentlyInvalidatedException
import javax.crypto.Cipher

interface SavedLogin {
    fun available(): Boolean
    fun hasSavedCredentials(): Boolean
    fun savedUsername(): String? = null
    fun save(credentials: BankCredentials, onSaved: () -> Unit, onError: (CharSequence) -> Unit)
    fun unlock(onCredentials: (BankCredentials) -> Unit, onError: (CharSequence) -> Unit)
    fun forget()
    fun cancel()
}

class BiometricLogin(private val context: Context) : SavedLogin {
    private val activity = context.fragmentActivity()
    private val store = BiometricCredentialStore(context)
    private var prompt: BiometricPrompt? = null
    private var approvedAction: ((Cipher) -> Unit)? = null
    private var generation = 0

    override fun available(): Boolean = activity != null && BiometricManager.from(context)
        .canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG) == BiometricManager.BIOMETRIC_SUCCESS

    override fun hasSavedCredentials(): Boolean = store.hasSavedCredentials()
    override fun savedUsername(): String? = store.savedUsername()

    override fun save(credentials: BankCredentials, onSaved: () -> Unit, onError: (CharSequence) -> Unit) {
        authenticate(message(R.string.msg_save_access_with_fingerprint), { store.encryptionCipher() }, onError) { cipher ->
            store.save(cipher, credentials)
            onSaved()
        }
    }

    override fun unlock(onCredentials: (BankCredentials) -> Unit, onError: (CharSequence) -> Unit) {
        authenticate(message(R.string.msg_access_with_fingerprint), { store.decryptionCipher() }, onError) { cipher ->
            onCredentials(store.unlock(cipher))
        }
    }

    private fun authenticate(title: CharSequence, cipherFactory: () -> Cipher, onError: (CharSequence) -> Unit, onAuthenticated: (Cipher) -> Unit) {
        cancel()
        if (!available()) {
            onError(message(R.string.msg_set_up_a_secure_fingerprint_or_biometric_in_settings))
            return
        }
        val host = activity!!
        val current = generation
        try {
            val cipher = cipherFactory()
            approvedAction = onAuthenticated
            val authentication = BiometricPrompt(host, ContextCompat.getMainExecutor(context),
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                        if (current != generation) return
                        val action = approvedAction
                        approvedAction = null
                        prompt = null
                        generation++
                        if (!host.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                            onError(message(R.string.msg_access_canceled_try_again_with_your_print))
                            return
                        }
                        try { action?.invoke(result.cryptoObject?.cipher ?: error("No authenticated cipher")) }
                        catch (_: Exception) {
                            runCatching { store.forget() }
                            onError(message(R.string.msg_could_not_use_saved_access_write_your_data_and))
                        }
                    }

                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                        if (current != generation) return
                        approvedAction = null
                        prompt = null
                        generation++
                        onError(message(R.string.msg_biometrics_canceled_or_unavailable_you_can_use_your_password))
                    }
                })
            prompt = authentication
            authentication.authenticate(BiometricPrompt.PromptInfo.Builder()
                .setTitle(title.resolve(context))
                .setSubtitle(message(R.string.msg_unlock_your_banco_santa_cruz_username_and_password).resolve(context))
                .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
                .setNegativeButtonText(message(R.string.msg_use_password).resolve(context))
                .build(), BiometricPrompt.CryptoObject(cipher))
        } catch (_: KeyPermanentlyInvalidatedException) {
            approvedAction = null
            runCatching { store.forget() }
            onError(message(R.string.msg_the_device_biometrics_changed_write_your_data_and_save))
        } catch (_: Exception) {
            approvedAction = null
            runCatching { store.forget() }
            onError(message(R.string.msg_could_not_open_saved_access_write_your_data_and))
        }
    }

    override fun forget() {
        cancel()
        store.forget()
    }

    override fun cancel() {
        generation++
        approvedAction = null
        val previous = prompt
        prompt = null
        previous?.cancelAuthentication()
    }
}

private tailrec fun Context.fragmentActivity(): FragmentActivity? = when (this) {
    is FragmentActivity -> this
    is ContextWrapper -> if (baseContext !== this) baseContext.fragmentActivity() else null
    else -> null
}
