package com.santacruz.modern

import androidx.activity.ComponentActivity
import androidx.compose.runtime.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.santacruz.modern.network.BankTokenMedium
import com.santacruz.modern.network.VerificationPurpose
import com.santacruz.modern.ui.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class AutomaticBankCodeTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val sms = BankTokenMedium("SMS", "SMS")
    private val email = BankTokenMedium("EMAIL", "Email")
    @Test fun savedChannelRequestsDeliveryOnceAndAlwaysKeepsManualEntry() {
        SmsAccessSettings(compose.activity).setPreferredMedium("SMS")
        val sent = mutableListOf<String>()
        var state: BankCodeVerification? = null
        compose.setContent { SantaCruzTheme {
            state = rememberAutomaticBankCode("first", true, listOf(sms, email), true,
                onSend = { medium, done -> sent += medium.shortName; done(true) })
        } }
        compose.waitUntil(5000) { sent.size == 1 }
        compose.runOnIdle { assertTrue(state!!.manualEntry); assertEquals(listOf("SMS"), sent) }
    }
    @Test fun absentOrUnsupportedChannelsNeverInventDelivery() {
        SmsAccessSettings(compose.activity).setPreferredMedium("SMS")
        var state: BankCodeVerification? = null
        val media = mutableStateOf(emptyList<BankTokenMedium>())
        compose.setContent { SantaCruzTheme {
            state = rememberAutomaticBankCode("first", true, media.value, true,
                onSend = { _, _ -> fail("Unsupported delivery") })
        } }
        compose.runOnIdle { assertTrue(state!!.manualEntry); media.value = listOf(sms.copy(supported = false)) }
        compose.runOnIdle { state!!.select(sms.copy(supported = false)); assertNull(state!!.selected) }
    }
    @Test fun switchingChallengeDiscardsOldDeliveryCompletion() {
        SmsAccessSettings(compose.activity).setPreferredMedium("SMS")
        val key = mutableStateOf("first")
        val callbacks = mutableListOf<(Boolean) -> Unit>()
        var state: BankCodeVerification? = null
        compose.setContent { SantaCruzTheme {
            state = rememberAutomaticBankCode(key.value, true, listOf(sms), true,
                onSend = { _, done -> callbacks += done })
        } }
        compose.waitUntil(5000) { callbacks.size == 1 }
        compose.runOnIdle { key.value = "second" }
        compose.waitUntil(5000) { callbacks.size == 2 }
        compose.runOnIdle { callbacks[0](false); assertTrue(state!!.sending); assertNull(state!!.message); callbacks[1](true) }
        compose.runOnIdle { assertFalse(state!!.sending); assertTrue(state!!.manualEntry) }
    }
    @Test fun directSmsHasEditableEntryWithoutSendingOrReadingSms() {
        SmsAccessSettings(compose.activity).setPreferredMedium(null)
        var state: BankCodeVerification? = null
        compose.setContent { SantaCruzTheme {
            state = rememberAutomaticBankCode("first", true, emptyList(), true, directSms = true,
                onSend = { _, _ -> fail("Unproven SMS send") })
        } }
        compose.runOnIdle { assertTrue(state!!.manualEntry); assertEquals("SMS", state!!.selected?.shortName) }
    }
    @Test fun activationDefaultsToSmsAndExplicitAlternativeOverridesOnlyThisAttempt() {
        SmsAccessSettings(compose.activity).setPreferredMedium("EMAIL")
        val sent = mutableListOf<String>()
        var state: BankCodeVerification? = null
        var key by mutableStateOf("first")
        compose.setContent { SantaCruzTheme {
            state = rememberAutomaticBankCode(key, true, listOf(sms, email, BankTokenMedium("TOKEN", "Token")), true,
                purpose = VerificationPurpose.TOKEN_ACTIVATION,
                onSend = { medium, done -> sent += medium.shortName; done(true) })
        } }
        compose.waitUntil(5000) { sent.size == 1 }
        compose.runOnIdle { assertEquals(listOf("SMS"), sent); state!!.select(email) }
        compose.waitUntil(5000) { sent.size == 2 }
        compose.runOnIdle { assertEquals(listOf("SMS", "EMAIL"), sent); key = "second" }
        compose.waitUntil(5000) { sent.size == 3 }
        compose.runOnIdle { assertEquals(listOf("SMS", "EMAIL", "SMS"), sent) }
    }
    @Test fun directSmsDoesNotDuplicateDeliveryEvenWhenBankOffersMethods() {
        compose.setContent { SantaCruzTheme {
            rememberAutomaticBankCode("direct", true, listOf(sms, email), true, directSms = true,
                purpose = VerificationPurpose.LOGIN, onSend = { _, _ -> fail("Already delivered") })
        } }
        compose.waitForIdle()
    }
    @Test fun directSmsAssistanceDoesNotDependOnTheOptionalAlternativesRead() {
        var state: BankCodeVerification? = null
        compose.setContent { SantaCruzTheme {
            state = rememberAutomaticBankCode("direct", true, emptyList(), false, directSms = true, mediaFailed = true,
                purpose = VerificationPurpose.LOGIN, onSend = { _, _ -> fail("Already delivered") })
        } }
        compose.runOnIdle { assertEquals("SMS", state!!.selected?.shortName); assertTrue(state!!.manualEntry) }
    }
    @Test fun resendAdvancesAttemptAndIgnoresOldCompletionWithoutReplacingChallenge() {
        val callbacks = mutableListOf<(Boolean) -> Unit>()
        var state: BankCodeVerification? = null
        compose.setContent { SantaCruzTheme {
            state = rememberAutomaticBankCode("logical", true, listOf(sms), true,
                purpose = VerificationPurpose.TOKEN_ACTIVATION,
                onSend = { _, done -> callbacks += done })
        } }
        compose.waitUntil(5000) { callbacks.size == 1 }
        var old: VerificationAttempt? = null
        compose.runOnIdle { old = state!!.attempt; callbacks[0](true); state!!.select(sms) }
        compose.waitUntil(5000) { callbacks.size == 2 }
        compose.runOnIdle {
            assertEquals(old!!.challenge, state!!.attempt.challenge)
            assertNotEquals(old!!.generation, state!!.attempt.generation)
            callbacks[0](false); assertTrue(state!!.sending); assertNull(state!!.message)
            callbacks[1](true)
        }
    }
}
