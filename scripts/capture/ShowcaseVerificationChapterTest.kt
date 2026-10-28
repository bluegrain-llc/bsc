package com.santacruz.modern

import android.content.res.Configuration
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.autofill.AutofillTree
import androidx.compose.ui.platform.LocalAutofillTree
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.santacruz.modern.i18n.LocalAppLocale
import com.santacruz.modern.network.*
import com.santacruz.modern.security.BankCredentials
import com.santacruz.modern.security.SavedLogin
import com.santacruz.modern.security.TokenRecord
import com.santacruz.modern.security.TokenStore
import com.santacruz.modern.ui.LiveBankScreen
import com.santacruz.modern.ui.SantaCruzTheme
import com.santacruz.modern.ui.SmsAccessSettings
import kotlinx.serialization.json.*
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.util.Locale

/** Capture-only native verification journeys. Every bank response and identity is fictional. */
@OptIn(ExperimentalComposeUiApi::class)
class ShowcaseVerificationChapterTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private lateinit var autofillTree: AutofillTree
    private val settings get() = SmsAccessSettings(InstrumentationRegistry.getInstrumentation().targetContext)

    @After fun restoreSmsForCapture() {
        settings.setPreferredMedium("SMS")
        settings.setAssistanceEnabled(true)
    }

    @Composable
    private fun VerificationSpanishFixture(content: @Composable () -> Unit) {
        autofillTree = LocalAutofillTree.current
        val host = LocalContext.current
        val locale = remember { Locale.forLanguageTag("es") }
        val configuration = remember(host) { Configuration(host.resources.configuration).apply { setLocale(locale) } }
        val context = remember(host) { host.createConfigurationContext(configuration) }
        CompositionLocalProvider(
            LocalContext provides context,
            LocalConfiguration provides configuration,
            LocalAppLocale provides locale,
        ) { SantaCruzTheme(content = content) }
    }

    private class VerificationTokenStore : TokenStore {
        override fun read(): TokenRecord? = null
        override fun write(record: TokenRecord) = error("Verification capture cannot enroll a token")
        override fun clear() = Unit
    }

    private class VerificationSavedAccess(private val saved: Boolean) : SavedLogin {
        var unlockRequests = 0
        var pendingUnlock: ((BankCredentials) -> Unit)? = null
        override fun available() = saved
        override fun hasSavedCredentials() = saved
        override fun savedUsername(): String? = if (saved) "ana.verificacion" else null
        override fun save(credentials: BankCredentials, onSaved: () -> Unit, onError: (CharSequence) -> Unit) =
            error("Verification capture does not save credentials")
        override fun unlock(onCredentials: (BankCredentials) -> Unit, onError: (CharSequence) -> Unit) {
            check(saved)
            unlockRequests++
            pendingUnlock = onCredentials
        }
        override fun forget() = error("Verification capture does not remove saved access")
        override fun cancel() { pendingUnlock = null }
    }

    private class VerificationBank(private val combined: Boolean) : BankTransport {
        val paths = mutableListOf<String>()
        var loginRequests = 0
        var enrollmentRequests = 0
        var deliveries = 0
        var accountReads = 0
        var registered = false
        var answeredChallenge: JsonObject? = null
        private fun ok(body: String) = BankHttpResponse(200, body)

        override suspend fun execute(request: BankRequest): BankHttpResponse {
            val path = java.net.URI(request.url).path
            paths += path
            return when {
                path == "/auth/api/auth/initAnonymous" ->
                    ok("""{"Code":"0000","Data":{"Token":"fictional-anonymous","SessionTimeout":30}}""")
                path == "/auth/api/auth/init/" -> {
                    loginRequests++
                    val body = BankProtocol.json.parseToJsonElement(requireNotNull(request.body)).jsonObject
                    answeredChallenge = body["challenge"]?.jsonObject
                    if (combined && answeredChallenge == null) {
                        ok("""{"Code":"SEC-0001","Data":{"Token":"fictional-pending","__type":"CHALLENGE-QUESTIONS-PLUS-TOKEN","__challengeId":"fictional-question","__challengeIdExt":"fictional-token","__challengeContent":"<p>¿Cuál es tu color?</p>","__challengeContentExt":"Código de verificación ficticio","ShowTokenMediaOption":true,"isDeviceSecure":false}}""")
                    } else {
                        ok("""{"Code":"0000","Data":{"Token":"fictional-private","isDeviceSecure":${combined || registered},"SessionTimeout":30,"customerId":"fictional-verification-customer"}}""")
                    }
                }
                path.endsWith("/customer/GetCustomerAllowedMedias") ->
                    ok("""{"Medias":[{"ShortName":"SMS","Label":"SMS registrado","ContactInfos":[]}]}""")
                path.endsWith("/device/askToken") -> {
                    deliveries++
                    ok("""{"__challengeId":"fictional-question","__challengeIdExt":"fictional-delivered-token"}""")
                }
                path.endsWith("/device/enrollment") -> {
                    check(!combined && enrollmentRequests == 0)
                    enrollmentRequests++
                    registered = true
                    ok("""{"availableOnline":true}""")
                }
                path.endsWith("/home/signOut") -> ok("null")
                path.endsWith("/summary/summary/accounts") -> {
                    check(combined || registered)
                    accountReads++
                    ok("""[{"accountNumber":"00123456","alias":"Cuenta ficticia de Ana","accountCurrency":"DOP","availableBalance":1500.25}]""")
                }
                path.endsWith("/payee/getMyAccountsPayees") ||
                    path.endsWith("/payee/getAccountsThirdPartyPayees") ||
                    path.endsWith("/payee/getInterbankingPayees") ->
                    ok("""{"Accounts":[{"number":"00123456","currency":"DOP","alias":"Cuenta ficticia de Ana","typeShortName":"SAVINGS"}],"Payees":[]}""")
                path.endsWith("/cab/creditcardsforactivateblock") -> ok("""{"CreditCards":[]}""")
                path.endsWith("/cab/getVisaCreditCards") -> ok("[]")
                path.endsWith("/digitalWallet/getCardListNonUI") -> ok("""{"Code":"0000","Data":[]}""")
                else -> error("Unexpected verification capture route: $path")
            }
        }
    }

    private fun launch(bank: VerificationBank, saved: VerificationSavedAccess, onExit: () -> Unit = {}) {
        settings.setPreferredMedium("SMS")
        settings.setAssistanceEnabled(true)
        val client = MobileBankClient(
            ClientSigningConfiguration("fictional-verification-app", "fictional-verification-key"),
            DeviceIdentity("fictional-verification-device", "Pixel", "Google", "Android", "15"), bank,
        )
        val tokenStore = VerificationTokenStore()
        compose.setContent { VerificationSpanishFixture {
            LiveBankScreen(onExit = onExit, clientFactory = { client }, savedLoginFactory = { saved },
                tokenStoreFactory = { tokenStore })
        } }
    }

    private fun waitForTag(tag: String) = compose.waitUntil(10_000) {
        compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    }

    private fun waitForAccounts() {
        compose.waitUntil(10_000) {
            compose.onAllNodesWithText("Cuenta ficticia de Ana", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("live-accounts").assertIsDisplayed()
        compose.onNodeWithText("Cuenta ficticia de Ana", substring = true)
            .showcaseScrollTo().assertIsDisplayed()
    }

    private fun approveFictionalBiometrics(saved: VerificationSavedAccess) {
        ShowcasePacing.log(JSONObject().put("type", "fixture-callback")
            .put("method", "simulated saved-access biometric approval"))
        compose.runOnIdle {
            val approval = checkNotNull(saved.pendingUnlock)
            saved.pendingUnlock = null
            approval(BankCredentials("ana.verificacion", "fictional-password"))
        }
    }

    @Test fun combinedQuestionSmsAutofillWaitsForExplicitVerify() {
        val bank = VerificationBank(combined = true)
        launch(bank, VerificationSavedAccess(saved = false))
        // Hidden setup ends at the combined challenge, before the first storyboard event.
        compose.onNodeWithTag("live-login-entry").showcaseScrollTo().showcaseClick()
        compose.onNodeWithTag("live-username").showcaseTextInput("ana.verificacion")
        compose.onNodeWithTag("live-password").showcaseTextInput("fictional-password")
        compose.onNodeWithTag("live-login").showcaseScrollTo().showcaseClick()
        waitForTag("live-challenge-token")
        compose.waitUntil(10_000) { bank.deliveries == 1 && autofillTree.children.size == 1 }
        compose.onNodeWithText("¿Cuál es tu color?", substring = false).showcaseScrollTo().assertIsDisplayed()
        showcaseBeat("question", 8000)
        compose.onNodeWithTag("live-challenge-answer").showcaseScrollTo().showcaseTextInput("azul")
        // Longer translated guidance leaves less room above the keyboard. Close
        // it explicitly before recording the separate empty/filled SMS field.
        showcaseHideKeyboard()
        // Check enablement without moving away from the code before its empty/filled holds.
        compose.onNodeWithTag("live-challenge-submit").assertIsNotEnabled()
        compose.onNodeWithTag("live-challenge-token").showcaseScrollTo().assertIsDisplayed()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString("")))
        showcaseBeforeSms()
        compose.runOnIdle { autofillTree.children.values.single().onFill!!("042719") }
        compose.waitForIdle()
        showcaseAfterSms()
        compose.runOnIdle {
            assertEquals(1, bank.loginRequests)
            assertEquals(0, bank.accountReads)
            assertNull(bank.answeredChallenge)
        }
        // Compare displayed characters independently of Compose's formatting annotations.
        assertEquals("••••", compose.onNodeWithTag("live-challenge-answer")
            .fetchSemanticsNode().config[SemanticsProperties.EditableText].text)
        assertEquals("••••••", compose.onNodeWithTag("live-challenge-token")
            .fetchSemanticsNode().config[SemanticsProperties.EditableText].text)
        compose.onNodeWithTag("live-challenge-submit").showcaseScrollTo().assertIsEnabled().showcaseClick()
        waitForAccounts()
        compose.runOnIdle {
            assertEquals(2, bank.loginRequests)
            assertEquals(1, bank.deliveries)
            assertEquals("azul", bank.answeredChallenge!!["__answerChallengeId"]!!.jsonPrimitive.content)
            assertEquals("042719", bank.answeredChallenge!!["__answerChallengeIdExt"]!!.jsonPrimitive.content)
            assertEquals(0, bank.enrollmentRequests)
        }
        showcaseBeat("receipt", 8000)
    }

    @Test fun registrationReturnsToLoginBeforeExplicitSavedAccess() {
        val bank = VerificationBank(combined = false)
        val saved = VerificationSavedAccess(saved = true)
        var exits = 0
        launch(bank, saved) { exits++ }
        // Initial login is hidden; the exported scene begins at device validation.
        compose.runOnIdle { assertEquals(0, saved.unlockRequests); assertEquals(0, bank.loginRequests) }
        compose.onNodeWithTag("live-login-entry").showcaseScrollTo().showcaseClick()
        compose.waitUntil(5_000) { saved.pendingUnlock != null }
        approveFictionalBiometrics(saved)
        waitForTag("live-enroll")
        compose.onNodeWithText("El banco requiere registrar este dispositivo antes de acceder a tus cuentas.")
            .showcaseScrollTo().assertIsDisplayed()
        showcaseBeat("device-validation", 8000)
        compose.runOnIdle { assertEquals(0, bank.enrollmentRequests); assertEquals(0, bank.accountReads) }
        compose.onNodeWithTag("live-enroll").showcaseScrollTo().showcaseClick()
        compose.onNodeWithText("El banco verificará este dispositivo antes de habilitar tus cuentas. La validación puede tener un plazo de espera.")
            .assertIsDisplayed()
        showcaseBeat("consent", 10000)
        compose.runOnIdle { assertEquals(0, bank.enrollmentRequests) }
        compose.onNodeWithText("Solicitar registro", substring = false).showcaseClick()
        waitForTag("live-login-entry")
        compose.onNodeWithTag("live-login-entry").showcaseScrollTo().assertIsDisplayed()
        showcaseBeat("fresh-login-required", 8000)
        compose.runOnIdle {
            assertEquals(1, bank.enrollmentRequests)
            assertEquals(1, bank.loginRequests)
            assertEquals(1, saved.unlockRequests)
            assertNull(saved.pendingUnlock)
            assertEquals(0, bank.accountReads)
            assertEquals(0, exits)
        }
        compose.onNodeWithTag("live-login-entry").showcaseClick()
        compose.waitUntil(5_000) { saved.unlockRequests == 2 && saved.pendingUnlock != null }
        showcaseBeat("simulated-biometric-approval-pending", 6000)
        compose.runOnIdle { assertEquals(1, bank.loginRequests); assertEquals(0, bank.accountReads) }
        approveFictionalBiometrics(saved)
        waitForAccounts()
        compose.runOnIdle {
            assertEquals(2, bank.loginRequests)
            assertEquals(1, bank.enrollmentRequests)
            assertEquals(1, bank.accountReads)
            assertEquals(0, exits)
            assertFalse(compose.activity.isFinishing)
        }
        showcaseBeat("receipt", 8000)
    }
}
