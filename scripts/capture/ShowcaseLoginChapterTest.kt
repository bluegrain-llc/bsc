package com.santacruz.modern

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.santacruz.modern.network.BankHttpResponse
import com.santacruz.modern.network.BankProtocol
import com.santacruz.modern.network.BankRequest
import com.santacruz.modern.network.BankTransport
import com.santacruz.modern.network.ClientSigningConfiguration
import com.santacruz.modern.network.DeviceIdentity
import com.santacruz.modern.network.MobileBankClient
import com.santacruz.modern.security.BankCredentials
import com.santacruz.modern.security.SavedLogin
import com.santacruz.modern.security.TokenRecord
import com.santacruz.modern.security.TokenStore
import com.santacruz.modern.ui.LiveBankScreen
import com.santacruz.modern.ui.LocalSmsConsent
import com.santacruz.modern.ui.SmsConsentSession
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.net.URI
import java.util.concurrent.CopyOnWriteArrayList

/** Capture-only journeys through production composables and an entirely fictional bank. */
class ShowcaseLoginChapterTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun approvedOneMessageSmsContinuesCurrentLoginOnce() {
        val bank = LoginCaptureBank(smsChallenge = true)
        val saved = LoginCaptureSavedAccess(saved = false)
        // Inject listener/result boundaries; this scene does not display an Android consent dialog.
        val consent = SmsConsentSession(compose.activity, startListener = {}).apply { enabled = true }
        launch(bank, saved, consent)

        // Quiet prelude: the exported scene begins at the bank's empty SMS challenge.
        openFixtureLogin(compose)
        compose.onNodeWithTag("live-username").showcaseTextInput("usuario-ficticio")
        compose.onNodeWithTag("live-password").showcaseTextInput("ClaveFicticia!42")
        hideFixtureKeyboard(compose)
        compose.onNodeWithTag("live-login").performScrollTo().showcaseClick()
        compose.waitUntil(10_000) { consent.target != null }
        compose.onNodeWithTag("live-challenge-submit").performScrollTo().assertIsDisplayed().assertIsNotEnabled()
        compose.onNodeWithTag("live-challenge-answer").assertIsDisplayed()
        assertEquals("", compose.onNodeWithTag("live-challenge-answer")
            .fetchSemanticsNode().config[SemanticsProperties.EditableText].text)
        assertEquals(1, bank.logins.size)
        assertEquals(0, bank.accountReads())
        showcaseBeforeSms()
        showcaseBeat("sms-consent-result-explanation", 4_000)

        ShowcasePacing.log(JSONObject().put("type", "sms-autofill")
            .put("method", "synthetic approved one-message result")
            .put("manualTyping", false).put("systemDialogShown", false))
        compose.runOnIdle {
            consent.pendingTarget = consent.target
            consent.receive("Banco Santa Cruz: código 042719")
        }
        awaitAccounts()
        assertEquals(2, bank.logins.size)
        val answer = bank.logins.last()["challenge"]!!.jsonObject
        assertEquals("042719", answer["__answerChallengeId"]!!.jsonPrimitive.content)
        assertEquals("fictional-login-sms", answer["__challengeId"]!!.jsonPrimitive.content)
        assertEquals(1, bank.accountReads())
        compose.onNodeWithTag("live-challenge-answer").assertDoesNotExist()
        compose.onNodeWithTag("live-challenge-submit").assertDoesNotExist()
        showcaseBeat("accounts-after-approved-sms", 8_000)

        // A duplicate platform callback cannot log in or load accounts again.
        compose.runOnIdle { consent.receive("Banco Santa Cruz: código 042719") }
        compose.waitForIdle()
        assertEquals(2, bank.logins.size)
        assertEquals(1, bank.accountReads())
        assertEquals(0, saved.unlockRequests)
        assertTrue(bank.unexpectedRoutes.isEmpty())
    }

    @Test fun savedAccessStartsOnlyAfterExplicitTapThenBankLogin() {
        val bank = LoginCaptureBank(smsChallenge = false)
        val saved = LoginCaptureSavedAccess(saved = true)
        launch(bank, saved)
        compose.onNodeWithTag("live-login-preview", useUnmergedTree = true)
            .assertTextContains("usuario-ficticio", substring = true)
        compose.onNodeWithTag("live-use-another-account").assertExists()
        compose.onNodeWithTag("live-password").assertDoesNotExist()
        compose.waitForIdle()
        assertEquals(0, saved.unlockRequests)
        assertTrue(bank.routes.isEmpty())
        showcaseBeat("saved-access-requires-tap", 3_500)
        assertEquals(0, saved.unlockRequests)
        assertTrue(bank.routes.isEmpty())

        compose.onNodeWithTag("live-login-entry").performScrollTo().showcaseClick()
        assertEquals(1, saved.unlockRequests)
        assertTrue(bank.routes.isEmpty())
        compose.onNodeWithTag("live-login-dialog").assertDoesNotExist()
        showcaseBeat("simulated-biometric-approval-pending", 6_000)
        ShowcasePacing.log(JSONObject().put("type", "biometric-result")
            .put("method", "synthetic SavedLogin approval callback")
            .put("systemDialogShown", false))
        compose.runOnIdle { saved.approve() }

        awaitAccounts()
        assertEquals(1, saved.unlockRequests)
        assertEquals(1, bank.logins.size)
        assertEquals(1, bank.accountReads())
        assertFalse(bank.logins.single().containsKey("challenge"))
        compose.onNodeWithTag("live-login-entry").assertDoesNotExist()
        compose.onNodeWithTag("live-login-dialog").assertDoesNotExist()
        showcaseBeat("accounts-after-saved-access", 8_000)
        assertTrue(bank.unexpectedRoutes.isEmpty())
    }

    private fun launch(bank: LoginCaptureBank, saved: LoginCaptureSavedAccess, consent: SmsConsentSession? = null) {
        val client = MobileBankClient(
            ClientSigningConfiguration("fictional-login-capture", "fictional-signing-secret"),
            DeviceIdentity("fictional-login-device", "Pixel", "Google", "Android", "15"), bank)
        val fixtureConsent = consent ?: SmsConsentSession(compose.activity, startListener = {}).apply { enabled = true }
        compose.setContent {
            CompositionLocalProvider(LocalSmsConsent provides fixtureConsent) {
                SpanishTestTheme {
                    LiveBankScreen(onExit = {}, clientFactory = { client }, savedLoginFactory = { saved },
                        tokenStoreFactory = { LoginCaptureEmptyTokenStore })
                }
            }
        }
    }

    private fun awaitAccounts() {
        compose.waitUntil(10_000) {
            compose.onAllNodesWithText("Cuenta ficticia de muestra").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("live-accounts").assertIsDisplayed()
        compose.onNodeWithText("Cuenta ficticia de muestra").assertIsDisplayed()
        compose.waitForIdle()
    }

    private class LoginCaptureSavedAccess(private val saved: Boolean) : SavedLogin {
        var unlockRequests = 0
            private set
        private var pending: ((BankCredentials) -> Unit)? = null
        override fun available() = saved
        override fun hasSavedCredentials() = saved
        override fun savedUsername() = if (saved) "usuario-ficticio" else null
        override fun unlock(onCredentials: (BankCredentials) -> Unit, onError: (CharSequence) -> Unit) {
            check(saved && pending == null)
            unlockRequests++
            pending = onCredentials
        }
        fun approve() {
            val callback = checkNotNull(pending)
            pending = null
            callback(BankCredentials("usuario-ficticio", "ClaveFicticia!42"))
        }
        override fun save(credentials: BankCredentials, onSaved: () -> Unit, onError: (CharSequence) -> Unit) {
            error("Credential storage is outside these capture scenes")
        }
        override fun forget() { error("Credential removal is outside these capture scenes") }
        override fun cancel() { pending = null }
    }

    private object LoginCaptureEmptyTokenStore : TokenStore {
        override fun read(): TokenRecord? = null
        override fun write(record: TokenRecord) { error("Login capture cannot enroll a token") }
        override fun clear() { error("Login capture cannot revoke a token") }
    }

    private class LoginCaptureBank(private val smsChallenge: Boolean) : BankTransport {
        val routes = CopyOnWriteArrayList<String>()
        val logins = CopyOnWriteArrayList<JsonObject>()
        val unexpectedRoutes = CopyOnWriteArrayList<String>()
        fun accountReads() = routes.count { it == "GET ${BankProtocol.API}summary/summary/accounts" }

        override suspend fun execute(request: BankRequest): BankHttpResponse {
            val route = "${request.method} ${URI(request.url).path}"
            routes += route
            val body = when (route) {
                "POST /auth/api/auth/initAnonymous" ->
                    """{"Code":"0000","Data":{"Token":"fictional-anonymous","SessionTimeout":30}}"""
                "POST /auth/api/auth/init/" -> {
                    val input = BankProtocol.json.parseToJsonElement(checkNotNull(request.body)).jsonObject
                    logins += input
                    if (smsChallenge && !input.containsKey("challenge")) {
                        """{"Code":"SEC-0001","Message":"Verificación ficticia","Data":{"Token":"fictional-pending","__type":"SMS","__challengeId":"fictional-login-sms","__challengeContent":"Código de verificación","ShowTokenMediaOption":false}}"""
                    } else {
                        if (smsChallenge) {
                            val challenge = input["challenge"]!!.jsonObject
                            check(challenge["__answerChallengeId"]!!.jsonPrimitive.content == "042719")
                            check(challenge["__challengeId"]!!.jsonPrimitive.content == "fictional-login-sms")
                            // A slow fictional response leaves actual native verification progress visible.
                            kotlinx.coroutines.delay(1_800)
                        }
                        """{"Code":"0000","Data":{"Token":"fictional-private","isDeviceSecure":true,"SessionTimeout":30,"customerId":"fictional-login-owner"}}"""
                    }
                }
                "GET ${BankProtocol.API}summary/summary/accounts" -> {
                    check(logins.size == if (smsChallenge) 2 else 1)
                    """[{"accountNumber":"000000123456","alias":"Cuenta ficticia de muestra","accountCurrency":"DOP","availableBalance":1500.25}]"""
                }
                "GET ${BankProtocol.API}payee/getMyAccountsPayees",
                "GET ${BankProtocol.API}payee/getAccountsThirdPartyPayees",
                "GET ${BankProtocol.API}payee/getInterbankingPayees" ->
                    """{"Accounts":[{"number":"000000123456","currency":"DOP","alias":"Cuenta ficticia de muestra","typeShortName":"SAVINGS","availableBalance":"1500.25"}],"Payees":[]}"""
                "POST ${BankProtocol.API}cab/creditcardsforactivateblock" -> """{"CreditCards":[]}"""
                "GET ${BankProtocol.API}cab/getVisaCreditCards" -> "[]"
                "GET ${BankProtocol.API}digitalWallet/getCardListNonUI" -> """{"Code":"0000","Data":[]}"""
                else -> {
                    unexpectedRoutes += route
                    error("Unexpected login capture route: $route")
                }
            }
            return BankHttpResponse(200, body)
        }
    }
}
