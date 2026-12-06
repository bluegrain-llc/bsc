package com.santacruz.modern

import android.Manifest
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.santacruz.modern.network.*
import com.santacruz.modern.ui.LiveBankScreen
import com.santacruz.modern.ui.RecipientScanner
import com.santacruz.modern.ui.SantaCruzTheme
import com.santacruz.modern.security.BankCredentials
import com.santacruz.modern.security.SavedLogin
import com.santacruz.modern.data.BeneficiaryKind
import com.santacruz.modern.data.Currency
import com.santacruz.modern.data.PaymentRecipientCode
import com.santacruz.modern.data.ScannedRecipient
import kotlinx.serialization.json.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.graphics.luminance
import java.io.IOException
import androidx.compose.runtime.State
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.Assume.assumeTrue
import androidx.test.platform.app.InstrumentationRegistry
import com.santacruz.modern.ui.SmsAccessSettings

/** Native live UI under a simulated bank transport. No network access or real credentials. */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class, ExperimentalTestApi::class,
    ExperimentalCoroutinesApi::class)
class LiveScreenTest {
    private lateinit var autofillTree: androidx.compose.ui.autofill.AutofillTree
    @androidx.compose.runtime.Composable
    private fun SpanishFixture(content: @androidx.compose.runtime.Composable () -> Unit) {
        autofillTree = androidx.compose.ui.platform.LocalAutofillTree.current
        val host = androidx.compose.ui.platform.LocalContext.current
        val locale = java.util.Locale.forLanguageTag("es")
        val configuration = android.content.res.Configuration(host.resources.configuration).apply { setLocale(locale) }
        val context = androidx.compose.runtime.remember(host) { host.createConfigurationContext(configuration) }
        androidx.compose.runtime.CompositionLocalProvider(
            androidx.compose.ui.platform.LocalContext provides context,
            androidx.compose.ui.platform.LocalConfiguration provides configuration,
            com.santacruz.modern.i18n.LocalAppLocale provides locale,
        ) { SantaCruzTheme(content = content) }
    }

    private val effectDispatcher = StandardTestDispatcher()
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>(effectContext = effectDispatcher)
    @Before fun queueRecompositionOnMain() {
        // Match the card fixtures: background snapshots may wake Compose 1.7's
        // default unconfined dispatcher on IO. Drain the queued effects on main.
        compose.registerIdlingResource(object : IdlingResource {
            override val isIdleNow: Boolean
                get() { effectDispatcher.scheduler.runCurrent(); return true }
        })
    }
    private enum class UnknownPayer { AVAILABLE, UNAVAILABLE, AMBIGUOUS }
    private class FakeBank(private val question: Boolean = false, private val trusted: Boolean = true,
                           var failAccounts: Boolean = false, private val combined: Boolean = false,
                           private val token: Boolean = false,
                           private val accountRead: CompletableDeferred<Unit>? = null,
                           private val loginGate: CompletableDeferred<Unit>? = null,
                           private val logoutGate: CompletableDeferred<Unit>? = null,
                           private val onLogout: () -> Unit = {},
                           private val logoutFailure: Exception? = null,
                           private val failLogin: Boolean = false, private val offerDelivery: Boolean = false,
                           private val beneficiaryRead: CompletableDeferred<Unit>? = null,
                           private val connectionFailure: Exception? = null,
                           var historyRead: CompletableDeferred<Unit>? = null,
                           var failHistory: Boolean = false, var failFaq: Boolean = false, private val enrollmentCompletes: Boolean = false, private val onMediaLoaded: () -> Unit = {},
                           val unknownPayer: UnknownPayer? = null, private val emptyAccounts: Boolean = false,
                           private val accountsFailureText: String = "Servicio no disponible") : BankTransport {
        val paths = mutableListOf<String>()
        val businessPosts = mutableListOf<String>()
        val historyAccounts = mutableListOf<String>()
        val transferQuotes = mutableListOf<JsonObject>()
        val transferSubmissions = mutableListOf<JsonObject>()
        val reviewedAccount get() = if (unknownPayer == UnknownPayer.UNAVAILABLE) "00777777" else "00876543"
        var registered = false
        var answeredChallenge: JsonObject? = null
        var beneficiaryDeleted = false
        var beneficiaryWrites = 0
        var accountBalance = "1500.25"
        var expireTokenDisable = false
        var customerId: String? = null
        var failMedia = false
        override suspend fun execute(request: BankRequest): BankHttpResponse {
            val path = java.net.URI(request.url).path
            paths += path
            connectionFailure?.let { throw it }
            if (path.endsWith("account/searchTransactions")) {
                historyAccounts += android.net.Uri.parse(request.url).getQueryParameter("accountNumber")!!
                historyRead?.await()
            }
            if (path.endsWith("/auth/api/auth/init/")) loginGate?.await()
            if (path.endsWith("summary/summary/accounts")) accountRead?.await()
            if (path.endsWith("payee/getAccountsThirdPartyPayees")) beneficiaryRead?.await()
            if (request.method == "POST" && !path.endsWith("/auth/api/auth/init/") && !path.endsWith("initAnonymous") && !path.endsWith("cab/creditcardsforactivateblock")) businessPosts += path
            if (path.endsWith("/auth/api/auth/init/") && request.body?.contains("challenge") == true) {
                answeredChallenge = BankProtocol.json.parseToJsonElement(request.body).jsonObject["challenge"]!!.jsonObject
            }
            return when {
                path.endsWith("initAnonymous") -> ok("""{"Code":"0000","Success":false,"Data":{"Token":"fake-anonymous","SessionTimeout":30}}""")
                path.endsWith("/auth/api/auth/init/") && failLogin -> BankHttpResponse(500,
                    """{"Code":"AUTH_UNAVAILABLE","Message":"Acceso temporalmente no disponible"}""")
                path.endsWith("/auth/api/auth/init/") && combined && request.body?.contains("challenge") != true ->
                    ok("""{"Code":"SEC-0001","Message":"Seguridad","Data":{"__type":"CHALLENGE-QUESTIONS-PLUS-TOKEN","__challengeId":"fake-question","__challengeIdExt":"fake-token","__challengeContent":"<p>¿Cuál es tu color?</p>","__challengeContentExt":"Código del token bancario","ShowTokenMediaOption":$offerDelivery,"Token":"fake-pending","isDeviceSecure":false,"Medias":[{"ShortName":"SMS","Label":"SMS registrado","ContactInfos":[]}]}}""")
                path.endsWith("/auth/api/auth/init/") && offerDelivery && request.body?.contains("challenge") != true ->
                    ok("""{"Code":"SEC-0001","Data":{"Token":"fake-provisional","__type":"CHALLENGE-TOKEN","__challengeId":"fake-delivery-original","__challengeContent":"Código bancario","ShowTokenMediaOption":true}}""")
                path.endsWith("customer/GetCustomerAllowedMedias") && failMedia -> BankHttpResponse(500, """{"Code":"MEDIA_UNAVAILABLE","Message":"Fallo ficticio de métodos"}""")
                path.endsWith("customer/GetCustomerAllowedMedias") -> { onMediaLoaded(); ok("""{"Medias":[{"ShortName":"SMS","Label":"SMS registrado","ContactInfos":[]},{"ShortName":"EMAIL","Label":"Correo registrado","ContactInfos":[]}]}""") }
                path.endsWith("device/askToken") -> ok("""{"__challengeId":"fake-delivered-code","__challengeIdExt":null}""")
                path.endsWith("/auth/api/auth/init/") && token && request.body?.contains("challenge") != true ->
                    ok("""{"Code":"SEC-0001","Message":"Seguridad","Data":{"__type":"SMS","__challengeId":"fake-token","__challengeContent":"Código de verificación","ShowTokenMediaOption":false}}""")
                path.endsWith("/auth/api/auth/init/") && question && request.body?.contains("challenge") != true ->
                    ok("""{"Code":"SEC-0001","Message":"Seguridad","Data":{"__type":"QUESTIONS","__challengeId":"fake-question","__challengeIdExt":"fake-ext","__challengeContent":"<p>¿Cuál es tu color?</p>"}}""")
                path.endsWith("/auth/api/auth/init/") -> ok("""{"Code":"0000","Success":false,"Data":{"Token":"fake-private","isDeviceSecure":${trusted || registered},"SessionTimeout":30,"customerId":${customerId?.let(::JsonPrimitive) ?: JsonNull}}}""")
                path.endsWith("device/enrollment") && enrollmentCompletes -> { registered = true; ok("""{"availableOnline":true}""") }
                path.endsWith("summary/summary/accounts") && failAccounts -> BankHttpResponse(500, buildJsonObject { put("Code", "W9914"); put("Message", accountsFailureText) }.toString())
                path.endsWith("summary/summary/accounts") && emptyAccounts -> ok("[]")
                path.endsWith("summary/summary/accounts") && unknownPayer != null -> {
                    val duplicate = if (unknownPayer == UnknownPayer.AMBIGUOUS)
                        """,{"accountNumber":"00876543","alias":"Cuenta duplicada","accountCurrency":"DOP","accountType":"SAVINGS","availableBalance":900.00}""" else ""
                    ok("""[{"accountNumber":"00123456","alias":"Cuenta del simulador","accountCurrency":"DOP","accountType":"SAVINGS","availableBalance":1500.25},{"accountNumber":"00876543","alias":"Cuenta de origen","accountCurrency":"DOP","accountType":"SAVINGS","availableBalance":900.00}$duplicate]""")
                }
                path.endsWith("summary/summary/accounts") -> ok("""[{"accountNumber":"00123456","alias":"Cuenta del simulador","accountCurrency":"DOP","accountType":"SAVINGS","availableBalance":$accountBalance}]""")
                path.endsWith("cab/creditcardsforactivateblock") -> ok("""{"CreditCards":[]}""")
                path.endsWith("cab/getVisaCreditCards") -> ok("[]")
                path.endsWith("digitalWallet/getCardListNonUI") -> ok("""{"Code":"0000","Data":[]}""")
                path.endsWith("account/searchTransactions") && failHistory -> BankHttpResponse(500, """{"Code":"FIXTURE_HISTORY_FAILED","Message":"Historial ficticio no disponible"}""")
                path.endsWith("account/searchTransactions") -> ok("""{"maxResults":1,"transactions":[{"postedDate":"2026-10-14T00:00:00Z","description":"Compra del simulador","type":"DEBIT","amount":25.75,"referenceNumber":"FAKE-01"}]}""")
                path.endsWith("payee/getBankPayeesList") -> ok(if (beneficiaryDeleted) "[]" else """[{"number":17,"payeeType":"BANK","alias":"Rosa del simulador","customerName":"Rosa","currency":"DOP","maskedNumber":"•••• 8899"}]""")
                path.endsWith("payee/getInterbankingPayees/list") -> ok("[]")
                path.endsWith("payments/getBankList") -> ok("""[{"bankID":"001","name":"Otro banco dominicano"}]""")
                path.endsWith("payments/getAccountTypeListTransfers") -> ok("""[{"value":"SAVINGS","name":"Ahorros"}]""")
                path.endsWith("payee/getCompanyServices") -> ok("""{"CompaniesServices":[]}""")
                path.endsWith("payments/getCurrencyList") -> ok("""[{"shortName":"DOP","label":"Pesos"},{"shortName":"USD","label":"Dólares"}]""")
                unknownPayer != null && (path.endsWith("payee/getMyAccountsPayees") || path.endsWith("payee/getAccountsThirdPartyPayees") || path.endsWith("payee/getInterbankingPayees")) ->
                    ok("""{"Accounts":[{"number":"00123456","currency":"DOP","alias":"Otra cuenta disponible","typeShortName":"SAVINGS"},{"number":"$reviewedAccount","currency":"DOP","alias":"Origen revisado","typeShortName":"SAVINGS"}],"Payees":[{"number":"00999999","currency":"DOP","alias":"Destino de la prueba","payeeType":"ACCOUNT"}]}""")
                path.endsWith("payments/checkTransaction") && unknownPayer != null -> {
                    val input = BankProtocol.json.parseToJsonElement(request.body!!).jsonObject
                    transferQuotes += input
                    ok(JsonObject(input + buildJsonObject {
                        put("currencyFrom", "DOP"); put("currencyTo", "DOP")
                        put("taxAmountFrom", 0); put("taxAmountTo", 0); put("commissionAmount", 0)
                        put("electronicTaxAmount", 0); put("electronicTaxPercent", 0); put("exchangeRate", 1)
                    }).toString())
                }
                path.endsWith("payments/submitTransaction") && unknownPayer != null -> {
                    transferSubmissions += BankProtocol.json.parseToJsonElement(request.body!!).jsonObject
                    throw IOException("Fictional uncertain transfer response")
                }
                path.endsWith("payee/getMyAccountsPayees") -> ok("""{"Accounts":[{"number":"99887766","currency":"DOP","alias":"Otra cuenta"},{"number":"00123456","currency":"DOP","alias":"Origen del simulador"}],"Payees":[]}""")
                path.endsWith("payee/getAccountsThirdPartyPayees") || path.endsWith("payee/getInterbankingPayees") -> ok("""{"Accounts":[{"number":"00123456","currency":"DOP","alias":"Origen del simulador","typeShortName":"SAVINGS","availableBalance":"1500.25"}],"Payees":[{"number":"0099887766","currency":"DOP","customerName":"María Pérez","alias":"Alquiler","bankName":"Banco Santa Cruz","payeeType":"BANK"},{"number":"1234567890","currency":"USD","customerName":"Luis Gómez","payeeType":"BANK"}]}""")
                path.endsWith("payee/deletePayee") -> { beneficiaryDeleted = true; beneficiaryWrites++; ok("{}") }
                path.endsWith("TOTPDisable") && expireTokenDisable -> BankHttpResponse(401, "{}")
                path.endsWith("TOTPDisable") -> ok("""{"Code":"0000","Data":{}}""")
                path.endsWith("getTemplateContractFilled") -> ok("""{"Contract":"<p>Contrato bancario ficticio</p>"}""")
                path.endsWith("home/getFAQ") && failFaq -> BankHttpResponse(500, """{"Code":"FIXTURE_FAQ_FAILED","Message":"Preguntas ficticias no disponibles"}""")
                path.endsWith("home/getFAQ") -> ok("""{"groups":[{"description":"APP","groupName":"APP"}],"faqs":[{"question":"Consulta del simulador","answer":"<p>Respuesta pública de prueba</p>","groupName":"APP"}]}""")
                path.endsWith("home/signOut") -> {
                    onLogout()
                    logoutGate?.await()
                    logoutFailure?.let { throw it }
                    ok("null")
                }
                else -> error("Unexpected simulated request $path")
            }
        }
        private fun ok(body: String) = BankHttpResponse(200, body)
    }
    private fun launch(bank: FakeBank, savedLogin: SavedLogin? = null, onExit: () -> Unit = {}, generation: State<Int>? = null, smsConsent: com.santacruz.modern.ui.SmsConsentSession? = null, openLogin: Boolean = true, tokenStore: com.santacruz.modern.security.TokenStore = NativeTokenScreenTest.Store(), monotonicMillis: () -> Long = { System.nanoTime() / 1_000_000L }, elapsedRealtimeMillis: () -> Long = android.os.SystemClock::elapsedRealtime, revocationDispatcher: kotlinx.coroutines.CoroutineDispatcher = Dispatchers.Main.immediate) {
        val client = MobileBankClient(ClientSigningConfiguration("test-app", "test-secret"),
            DeviceIdentity("fake-device", "Pixel", "Google", "Android", "15"), bank, monotonicMillis = monotonicMillis)
        compose.setContent { androidx.compose.runtime.CompositionLocalProvider(com.santacruz.modern.ui.LocalSmsConsent provides smsConsent) { SpanishFixture {
            key(generation?.value) {
            if (savedLogin == null) LiveBankScreen(onExit = onExit, clientFactory = { client }, scannerFactory = { RecipientScanner { _, cancel, _ -> cancel() } }, tokenStoreFactory = { tokenStore }, revocationDispatcher = revocationDispatcher, elapsedRealtimeMillis = elapsedRealtimeMillis)
            else LiveBankScreen(onExit = onExit, clientFactory = { client }, savedLoginFactory = { savedLogin }, scannerFactory = { RecipientScanner { _, cancel, _ -> cancel() } }, tokenStoreFactory = { tokenStore }, revocationDispatcher = revocationDispatcher, elapsedRealtimeMillis = elapsedRealtimeMillis)
            }
        } } }
        compose.waitForIdle()
        if (openLogin) {
            if (savedLogin?.hasSavedCredentials() == true) compose.onNodeWithTag("live-login-entry").performScrollTo().performClick()
            else openFixtureLogin(compose)
        }
    }
    private fun waitForText(text: String) = compose.waitUntil(10_000) {
        compose.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
    }
    private fun submitChallenge() {
        hideFixtureKeyboard(compose)
        compose.onNodeWithTag("live-challenge-submit").performScrollTo().assertIsDisplayed().assertIsEnabled().performClick()
    }
    @Test fun signedOutTokenSettingsOfferLoginAndReturnToActivationAfterTrustedLogin() {
        val bank = FakeBank().apply { customerId = "fake-customer" }
        launch(bank, FakeSavedLogin(saved = false, biometricsAvailable = false), openLogin = false)
        compose.onNodeWithTag("token-bsc-notice").assertDoesNotExist()
        compose.onNodeWithTag("token-bsc-help").assertDoesNotExist()
        openFixtureBankMenu(compose)
        compose.onNodeWithTag("live-settings").performClick()
        compose.waitUntil(5000) { compose.onAllNodesWithTag("token-bsc-help").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("token-bsc-help").performScrollTo().performClick()
        compose.onNodeWithTag("native-token-enroll").assertDoesNotExist()
        compose.onNodeWithTag("live-username").performTextInput("fake-user")
        compose.onNodeWithTag("live-password").performTextInput("fake-password")
        hideFixtureKeyboard(compose)
        compose.onNodeWithTag("live-login").performScrollTo().performClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("native-token-enroll").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("native-token-contract-text").assertExists()
        compose.onNodeWithTag("native-token-enroll").assertIsEnabled()
        assertFalse(bank.paths.any { it.endsWith("TOTPEnroll") })
        assertEquals(1, bank.paths.count { it.endsWith("/auth/api/auth/init/") })
    }
    @Test fun cancellingTokenLoginDoesNotReopenManagementOnALaterLogin() {
        val bank = FakeBank().apply { customerId = "fake-customer" }
        launch(bank, FakeSavedLogin(saved = false, biometricsAvailable = false), openLogin = false)
        compose.onNodeWithTag("token-bsc-notice").assertDoesNotExist()
        compose.onNodeWithTag("token-bsc-help").assertDoesNotExist()
        openFixtureBankMenu(compose)
        compose.onNodeWithTag("live-settings").performClick()
        compose.waitUntil(5000) { compose.onAllNodesWithTag("token-bsc-help").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("token-bsc-help").performScrollTo().performClick()
        compose.onNodeWithTag("live-login-close").performClick()
        compose.onNodeWithTag("live-login-entry").performScrollTo().performClick()
        compose.onNodeWithTag("live-username").performTextInput("fake-user")
        compose.onNodeWithTag("live-password").performTextInput("fake-password")
        hideFixtureKeyboard(compose)
        compose.onNodeWithTag("live-login").performScrollTo().performClick()
        openFixtureHome(compose); waitForText("Cuenta del simulador")
        compose.onNodeWithTag("native-token-enroll").assertDoesNotExist()
        compose.onNodeWithTag("native-token-signin").assertDoesNotExist()
        assertFalse(bank.paths.any { it.endsWith("TOTPEnroll") })
    }
    @Test fun tokenSavedLoginWaitsForBiometricsBeforeReturningToActivation() {
        val bank = FakeBank().apply { customerId = "fake-customer" }
        val saved = FakeSavedLogin(saved = true)
        launch(bank, saved, openLogin = false)
        compose.onNodeWithTag("token-bsc-notice").assertDoesNotExist()
        compose.onNodeWithTag("token-bsc-help").assertDoesNotExist()
        openFixtureBankMenu(compose)
        compose.onNodeWithTag("live-settings").performClick()
        compose.waitUntil(5000) { compose.onAllNodesWithTag("token-bsc-help").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("token-bsc-help").performScrollTo().performClick()
        compose.runOnIdle {
            assertEquals(1, saved.unlockRequests)
            assertTrue(bank.paths.isEmpty())
            saved.pendingUnlock!!.invoke(BankCredentials("fake-user", "fake-password"))
        }
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("native-token-enroll").fetchSemanticsNodes().isNotEmpty() }
        assertEquals(1, bank.paths.count { it.endsWith("/auth/api/auth/init/") })
        assertFalse(bank.paths.any { it.endsWith("TOTPEnroll") })
    }
    @Test fun tokenLoginPreservesPendingBankChallengeUntilItIsVerified() {
        val bank = FakeBank(token = true).apply { customerId = "fake-customer" }
        launch(bank, FakeSavedLogin(saved = false, biometricsAvailable = false), openLogin = false)
        compose.onNodeWithTag("token-bsc-notice").assertDoesNotExist()
        compose.onNodeWithTag("token-bsc-help").assertDoesNotExist()
        openFixtureBankMenu(compose)
        compose.onNodeWithTag("live-settings").performClick()
        compose.waitUntil(5000) { compose.onAllNodesWithTag("token-bsc-help").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("token-bsc-help").performScrollTo().performClick()
        compose.onNodeWithTag("live-username").performTextInput("fake-user")
        compose.onNodeWithTag("live-password").performTextInput("fake-password")
        hideFixtureKeyboard(compose)
        compose.onNodeWithTag("live-login").performScrollTo().performClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("live-challenge-answer").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("native-token-enroll").assertDoesNotExist()
        compose.waitUntil(5000) { compose.onAllNodesWithTag("token-bsc-help").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("token-bsc-help").performScrollTo().performClick()
        assertEquals(1, bank.paths.count { it.endsWith("/auth/api/auth/init/") })
        compose.onNodeWithTag("live-challenge-answer").performScrollTo().performTextInput("042719")
        submitChallenge()
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("native-token-enroll").fetchSemanticsNodes().isNotEmpty() }
        assertEquals(2, bank.paths.count { it.endsWith("/auth/api/auth/init/") })
        assertEquals("042719", bank.answeredChallenge!!["__answerChallengeId"]!!.jsonPrimitive.content)
        assertFalse(bank.paths.any { it.endsWith("TOTPEnroll") })
    }
    @Test fun normalLoginKeepsTokenRecoveryNoticeOnAccountsWithoutOpeningManagement() {
        val bank = FakeBank().apply { customerId = "fake-customer" }
        val store = NativeTokenScreenTest.Store().apply { value = com.santacruz.modern.security.TokenRecord(
            com.santacruz.modern.security.TokenAccount("fake-user", "fake-customer", "fake-device"),
            com.santacruz.modern.security.TokenPhase.CONFIRMING,
            com.santacruz.modern.security.TotpParameters("GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ"), JsonPrimitive("fake-id")) }
        val record = store.value
        launch(bank, FakeSavedLogin(saved = false, biometricsAvailable = false), openLogin = false, tokenStore = store)
        compose.onNodeWithTag("token-bsc-notice").assertDoesNotExist()
        compose.onNodeWithTag("token-bsc-help").assertDoesNotExist()
        assertTrue(bank.paths.isEmpty())
        compose.onNodeWithTag("live-login-entry").performScrollTo().performClick()
        signIn()
        openFixtureHome(compose); waitForText("Cuenta del simulador")
        compose.onNodeWithTag("bank-tab-more").performClick()
        compose.onNodeWithTag("token-bsc-notice").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("native-token-unknown").assertDoesNotExist()
        compose.onNodeWithTag("native-token-enroll").assertDoesNotExist()
        compose.onNodeWithTag("token-bsc-help").performScrollTo().performClick()
        compose.onNodeWithTag("native-token-unknown").assertIsDisplayed()
        compose.onAllNodesWithText("Configura Token BSC", substring = true).assertCountEquals(0)
        compose.onAllNodesWithText("Eliminar registro local").assertCountEquals(0)
        assertSame(record, store.value)
        assertEquals(1, bank.paths.count { it.endsWith("/auth/api/auth/init/") })
        assertFalse(bank.paths.any { it.contains("TOTP") })
    }
    @Test fun activeTokenIsHiddenOnHomeAndOnlySettingsCanRevokeIt() {
        val bank = FakeBank().apply { customerId = "fake-customer" }
        val store = NativeTokenScreenTest.Store().apply { value = com.santacruz.modern.security.TokenRecord(
            com.santacruz.modern.security.TokenAccount("fake-user", "fake-customer", "fake-device"),
            com.santacruz.modern.security.TokenPhase.ACTIVE,
            com.santacruz.modern.security.TotpParameters("GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ")) }
        launch(bank, FakeSavedLogin(saved = false, biometricsAvailable = false), openLogin = false, tokenStore = store)
        fun openSettings() {
            openFixtureBankMenu(compose)
            compose.onNodeWithTag("token-settings-active").assertDoesNotExist()
            compose.onNodeWithTag("token-settings-revoke").assertDoesNotExist()
            compose.onNodeWithTag("live-settings").performClick()
            compose.waitUntil(5000) { compose.onAllNodesWithTag("token-settings-active").fetchSemanticsNodes().isNotEmpty() }
        }
        openSettings()
        compose.onNodeWithTag("token-settings-revoke").assertIsEnabled()
        compose.onNodeWithTag("token-bsc-notice").assertDoesNotExist()
        compose.onNodeWithTag("token-bsc-help").assertDoesNotExist()
        compose.onNode(hasText("Volver") or hasContentDescription("Volver")).performClick()
        compose.onAllNodesWithText("Token BSC", substring = true).assertCountEquals(0)
        assertTrue(bank.paths.isEmpty())
        openFixtureLogin(compose)
        signIn()
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("bank-home").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("token-bsc-notice").assertDoesNotExist()
        compose.onNodeWithTag("token-settings-active").assertDoesNotExist()
        compose.onNodeWithTag("token-settings-revoke").assertDoesNotExist()
        openFixtureHome(compose); waitForText("Cuenta del simulador")
        compose.onAllNodesWithText("Token BSC", substring = true).assertCountEquals(0)
        openSettings()
        compose.onNodeWithTag("token-settings-revoke").performScrollTo().performClick()
        compose.waitUntil(5000) { compose.onAllNodesWithTag("native-token-disable-confirm").fetchSemanticsNodes().isNotEmpty() }
        assertFalse(bank.paths.any { it.endsWith("TOTPDisable") })
        compose.onNodeWithText("Cancelar").performClick()
        compose.onNodeWithTag("native-token-active").assertExists()
        compose.onNodeWithTag("native-token-code").assertDoesNotExist()
        compose.onNodeWithTag("native-token-disable").performScrollTo().performClick()
        compose.onNodeWithTag("native-token-disable-confirm").performClick()
        compose.waitUntil(5000) { compose.onAllNodesWithTag("native-token-revoked").fetchSemanticsNodes().isNotEmpty() }
        assertNull(store.value)
        compose.onNodeWithTag("native-token-done").performScrollTo().performClick()
        compose.waitUntil(5000) { compose.onAllNodesWithTag("token-settings-inactive").fetchSemanticsNodes().isNotEmpty() }
        assertEquals(1, bank.paths.count { it.endsWith("TOTPDisable") })
        assertFalse(bank.paths.any { it.endsWith("TOTPEnroll") })
        compose.onNode(hasText("Volver") or hasContentDescription("Volver")).performClick()
        compose.waitUntil(5000) { compose.onAllNodesWithTag("token-bsc-help").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("token-bsc-notice").assertExists()
    }

    @Test fun signedOutSettingsRevocationReturnsToSettingsAfterLoginWithoutRevokingOnCancel() {
        val bank = FakeBank().apply { customerId = "fake-customer" }
        val store = NativeTokenScreenTest.Store().apply { value = com.santacruz.modern.security.TokenRecord(
            com.santacruz.modern.security.TokenAccount("fake-user", "fake-customer", "fake-device"),
            com.santacruz.modern.security.TokenPhase.ACTIVE,
            com.santacruz.modern.security.TotpParameters("GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ")) }
        launch(bank, FakeSavedLogin(saved = false, biometricsAvailable = false), openLogin = false, tokenStore = store)
        openFixtureBankMenu(compose)
        compose.onNodeWithTag("live-settings").performClick()
        compose.waitUntil(5000) { compose.onAllNodesWithTag("token-settings-active").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("token-settings-revoke").performScrollTo().performClick()
        compose.waitUntil(5000) { compose.onAllNodesWithTag("native-token-signin").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("native-token-signin").performScrollTo().performClick()
        signIn()
        compose.waitUntil(5000) { compose.onAllNodesWithTag("native-token-disable-confirm").fetchSemanticsNodes().isNotEmpty() }
        assertFalse(bank.paths.any { it.endsWith("TOTPDisable") })
        compose.onNodeWithText("Cancelar").performClick()
        compose.onNode(hasContentDescription("Volver") and hasAnyAncestor(isDialog())).assertIsDisplayed().performClick()
        compose.waitUntil(5000) { compose.onAllNodesWithTag("token-settings-active").fetchSemanticsNodes().isNotEmpty() }
        assertEquals(com.santacruz.modern.security.TokenPhase.ACTIVE, store.value!!.phase)
        assertFalse(bank.paths.any { it.endsWith("TOTPDisable") })
    }

    private fun scrollTo(matcher: SemanticsMatcher) {
        if (compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty()) compose.onNode(matcher).performScrollTo()
        else compose.onNode(hasScrollToIndexAction()).performScrollToNode(matcher)
    }
    private fun signIn() {
        openFixtureLogin(compose)
        compose.onNodeWithTag("live-username").performTextClearance()
        compose.onNodeWithTag("live-username").performTextInput("fake-user")
        compose.onNodeWithTag("live-password").performTextInput("fake-password")
        hideFixtureKeyboard(compose)
        scrollTo(hasTestTag("live-login"))
        compose.onNodeWithTag("live-login").performScrollTo().performClick()
    }

    private fun assertReadableText(text: String, parentTag: String? = null) {
        val target = if (parentTag == null) compose.onNodeWithText(text, useUnmergedTree = true)
            else compose.onNode(hasText(text) and hasAnyAncestor(hasTestTag(parentTag)), useUnmergedTree = true)
        val pixels = if (Build.VERSION.SDK_INT < 28 && compose.onAllNodesWithTag("live-login-dialog").fetchSemanticsNodes().isNotEmpty())
            captureFictionalLoginDialog(compose, target).asImageBitmap().toPixelMap()
        else if (Build.VERSION.SDK_INT < 28 && compose.onAllNodesWithTag("recipient-share-account").fetchSemanticsNodes().isNotEmpty())
            captureFictionalModalWindow(compose, target).asImageBitmap().toPixelMap()
        else target.captureToImage().toPixelMap()
        var low = 1f; var high = 0f
        for (y in 0 until pixels.height) for (x in 0 until pixels.width) {
            val luminance = pixels[x, y].luminance()
            low = minOf(low, luminance); high = maxOf(high, luminance)
        }
        assertTrue("Text contrast for '$text': ${(high + .05f) / (low + .05f)}", (high + .05f) / (low + .05f) >= 4.5f)
    }

    @Test fun emptyManualLoginLabelsHaveReadableContrast() {
        launch(FakeBank())
        assertReadableText("Usuario")
        assertReadableText("Contraseña")
    }

    @Test fun emptyCatalogueKeepsExplanationAndShortcutLabelsReadable() {
        launch(FakeBank(emptyAccounts = true)); signIn()
        val empty = "El banco no devolvió cuentas disponibles para esta sesión."
        waitForText(empty)
        assertReadableText(empty)
        for (text in listOf("Transferir", "Pagar", "Movimientos")) assertReadableText(text)
        compose.onNodeWithTag("bank-tab-more").performClick()
        compose.onNodeWithTag("live-beneficiaries-entry").performScrollTo()
        assertReadableText("Beneficiarios")
    }

    @Test fun longAccountReadFailureKeepsTheDisplacedHeadingReadable() {
        launch(FakeBank(failAccounts = true, accountsFailureText = "Fallo ficticio del servicio de cuentas. ".repeat(40)))
        signIn()
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("live-read-error").fetchSemanticsNodes().isNotEmpty() }
        openFixtureHome(compose)
        val heading = hasText("Inicio") and hasAnyAncestor(hasTestTag("bank-home"))
        scrollTo(heading)
        compose.onNode(heading).assertIsDisplayed()
        assertReadableText("Inicio", parentTag = "bank-home")
    }

    @Test fun fullScreenBeneficiaryBackClearsStatusInsets() {
        compose.runOnUiThread { compose.activity.enableEdgeToEdge() }
        launch(FakeBank()); signIn(); openFixtureHome(compose); waitForText("Cuenta del simulador")
        compose.onNodeWithTag("bank-tab-more").performClick()
        compose.onNodeWithTag("live-beneficiaries-entry").performScrollTo().performClick()
        compose.waitUntil(10_000) { compose.onAllNodes(hasText("Volver") or hasContentDescription("Volver")).fetchSemanticsNodes().isNotEmpty() }
        val top = androidx.core.view.ViewCompat.getRootWindowInsets(compose.activity.window.decorView)!!
            .getInsets(androidx.core.view.WindowInsetsCompat.Type.statusBars()).top
        assertTrue(compose.onNode(hasText("Volver") or hasContentDescription("Volver")).fetchSemanticsNode().boundsInRoot.top >= top)
    }

    @Test fun liveQrShareKeepsAccountAndRequestLabelsReadable() {
        compose.runOnUiThread {
            compose.activity.enableEdgeToEdge()
            compose.activity.window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
        }
        launch(FakeBank()); signIn(); openFixtureHome(compose); waitForText("Cuenta del simulador")
        selectFixtureHomeAccount(compose, "Cuenta del simulador")
        compose.onNodeWithTag("live-account-share-qr").performScrollTo().performClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("recipient-share-account").fetchSemanticsNodes().isNotEmpty() }
        assertReadableText("Banco Santa Cruz · DOP")
        compose.onNodeWithTag("recipient-share-payment-mode").assertDoesNotExist()
        listOf("share", "print", "save", "open").forEach {
            compose.onNodeWithTag("recipient-share-$it").performScrollTo().assertIsDisplayed()
        }
    }

    @Test fun moneyReconciliationNeedsLoadedHistoryAndFreshCheckedConfirmation() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val guard = PersistentSubmissionGuard(context)
        val gate = CompletableDeferred<Unit>()
        guard.acknowledgeReconciled()
        guard.begin()
        try {
            val bank = FakeBank(historyRead = gate)
            launch(bank); signIn(); openFixtureHome(compose); waitForText("Cuenta del simulador")
            compose.onNodeWithTag("live-history-reconcile").assertDoesNotExist()
            selectFixtureHomeAccount(compose, "Cuenta del simulador")
            compose.onNodeWithTag("live-history-reconcile").assertDoesNotExist()
            compose.onNodeWithTag("home-receipts").performScrollTo().performClick()
            compose.waitUntil(10_000) { bank.paths.any { it.endsWith("account/searchTransactions") } }
            compose.onNodeWithTag("live-history-reconcile").assertDoesNotExist()
            assertTrue(guard.isOutstanding())
            compose.runOnIdle { gate.complete(Unit) }
            compose.waitUntil(10_000) { compose.onAllNodesWithTag("live-history-reconcile").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithTag("live-history-reconcile").performScrollTo().performClick()
            compose.onNodeWithTag("live-history-reconcile-confirm").assertIsNotEnabled()
            compose.onNodeWithTag("live-history-reconcile-checked").performClick()
            compose.onNodeWithTag("live-history-reconcile-confirm").assertIsEnabled()
            assertTrue(guard.isOutstanding())
            compose.onNodeWithText("Seguir revisando").performClick()
            assertTrue(guard.isOutstanding())
            compose.onNodeWithTag("live-history-reconcile").performScrollTo().performClick()
            compose.onNodeWithTag("live-history-reconcile-checked").assertIsOff()
            compose.onNodeWithTag("live-history-reconcile-confirm").assertIsNotEnabled()
            compose.onNodeWithTag("live-history-reconcile-checked").performClick()
            compose.onNodeWithTag("live-history-reconcile-confirm").performClick()
            compose.waitForIdle()
            assertFalse(PersistentSubmissionGuard(context).isOutstanding())
            assertTrue(bank.businessPosts.none { it.endsWith("submitTransaction") })
            assertEquals(1, bank.paths.count { it.endsWith("account/searchTransactions") })
        } finally { gate.complete(Unit); guard.acknowledgeReconciled() }
    }

    @Test fun failedHistoryReadCannotEnableMoneyReconciliation() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val guard = PersistentSubmissionGuard(context)
        guard.acknowledgeReconciled(); guard.begin()
        try {
            val bank = FakeBank(failHistory = true)
            launch(bank); signIn(); openFixtureHome(compose); waitForText("Cuenta del simulador")
            selectFixtureHomeAccount(compose, "Cuenta del simulador")
            compose.onNodeWithTag("home-receipts").performScrollTo().performClick()
            waitForText("FIXTURE_HISTORY_FAILED")
            compose.onNodeWithTag("live-read-error").assertExists()
            compose.onNodeWithText("Entendido").assertDoesNotExist()
            compose.onNodeWithTag("live-history-reconcile").assertDoesNotExist()
            assertTrue(PersistentSubmissionGuard(context).isOutstanding())
            assertTrue(bank.businessPosts.none { it.endsWith("submitTransaction") })
        } finally { guard.acknowledgeReconciled() }
    }

    /** Android accessibility bridge used by screen readers; no financial submission. */
    @Test fun accessibilityActionsExposeLabelsAndFocusAcrossLoginAccountsHistoryAndTransfer() {
        val bank = FakeBank()
        launch(bank)
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        fun accessibleAction(label: String, click: Boolean = false) {
            compose.waitForIdle()
            var target: android.view.accessibility.AccessibilityNodeInfo? = null
            fun labels(node: android.view.accessibility.AccessibilityNodeInfo): List<String> =
                listOfNotNull(node.text?.toString(), node.contentDescription?.toString()) +
                    (0 until node.childCount).flatMap { index -> node.getChild(index)?.let { labels(it) }.orEmpty() }
            try { compose.waitUntil(5000) {
                fun find(node: android.view.accessibility.AccessibilityNodeInfo?): android.view.accessibility.AccessibilityNodeInfo? {
                    if (node == null) return null
                    for (index in 0 until node.childCount) find(node.getChild(index))?.let { return it }
                    if (node.isVisibleToUser && node.isEnabled && node.isClickable &&
                        label in labels(node)) return node
                    return null
                }
                if (Build.VERSION.SDK_INT >= 33) automation.clearCache()
                // Older Android versions can retain a removed modal as the active
                // root. Resolve the current focused window through the window list too.
                target = find(automation.rootInActiveWindow) ?: automation.windows
                    .filter { it.isActive || it.isFocused }.firstNotNullOfOrNull { find(it.root) }
                target != null
            } } catch (failure: androidx.compose.ui.test.ComposeTimeoutException) {
                throw AssertionError("Missing accessible action '$label'; labels=${automation.rootInActiveWindow?.let { labels(it) }}; windows=${automation.windows}", failure)
            }
            val node = target!!
            node.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLEAR_ACCESSIBILITY_FOCUS)
            assertTrue("Cannot focus labeled action: $label; node=$node; touchExploration=${compose.activity.getSystemService(android.view.accessibility.AccessibilityManager::class.java).isTouchExplorationEnabled}",
                node.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS))
            compose.waitUntil(5000) { node.refresh() && node.isAccessibilityFocused }
            assertTrue(label in labels(node))
            if (click) assertTrue(node.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK))
        }
        compose.onNodeWithTag("live-username").performTextInput("fake-user")
        compose.onNodeWithTag("live-password").performTextInput("fake-password")
        hideFixtureKeyboard(compose)
        compose.onNodeWithTag("live-login").performScrollTo().assertIsDisplayed()
        val originalFlags = automation.serviceInfo.flags
        automation.serviceInfo = automation.serviceInfo.apply {
            flags = flags or android.accessibilityservice.AccessibilityServiceInfo.FLAG_REQUEST_TOUCH_EXPLORATION_MODE or
                android.accessibilityservice.AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
        }
        try {
            compose.waitUntil(5000) { compose.activity.getSystemService(android.view.accessibility.AccessibilityManager::class.java).isTouchExplorationEnabled }
            // Enabling touch exploration can relayout the keyboard-inset viewport.
            hideFixtureKeyboard(compose)
            compose.onNodeWithTag("live-login").performScrollTo().assertIsDisplayed()
            accessibleAction("Entrar", click = true)
            openFixtureHome(compose); waitForText("Cuenta del simulador")
            accessibleAction("Cuenta del simulador", click = true)
            compose.onNodeWithTag("home-account-00123456-DOP").performScrollTo().assertIsDisplayed()
            accessibleAction("Cuenta del simulador", click = true)
            compose.waitUntil(5000) { compose.onAllNodesWithTag("home-catalogue").fetchSemanticsNodes().isEmpty() }
            compose.onNodeWithTag("home-receipts").performScrollTo()
            accessibleAction("Movimientos", click = true)
            waitForText("1 visible · 1 cargado")
            accessibleAction("Volver", click = true)
            compose.onNodeWithTag("live-home-transfer").performScrollTo()
            accessibleAction("Transferir", click = true)
            compose.waitUntil(10_000) { compose.onAllNodesWithTag("live-transfer-destination").fetchSemanticsNodes().isNotEmpty() }
            accessibleAction("Volver", click = true)
            compose.onNodeWithTag("home-account-details").assertExists()
            assertTrue(bank.businessPosts.none { it.endsWith("submitTransaction") })
        } finally {
            automation.serviceInfo = automation.serviceInfo.apply { flags = originalFlags }
        }
    }

    @Test fun retainFictionalStoreScreenshots() {
        val bank = FakeBank()
        launch(bank)
        val directory = java.io.File(compose.activity.getExternalFilesDir(null), "publishing-assets").apply { mkdirs() }
        fun capture(name: String) {
            val bitmap = if (compose.onAllNodesWithTag("live-login-dialog").fetchSemanticsNodes().isNotEmpty())
                captureFictionalLoginDialog(compose) else compose.onRoot().captureToImage().asAndroidBitmap()
            val crop = android.graphics.Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, minOf(bitmap.height, bitmap.width * 2))
            java.io.File(directory, name).outputStream().use { crop.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        }
        capture("login-es.png")
        signIn(); openFixtureHome(compose); waitForText("Cuenta del simulador")
        capture("accounts-es.png")
        assertTrue(bank.businessPosts.none { it.endsWith("submitTransaction") })
    }

    @Test fun expiredBankCertificateExplainsBlockedLoginWithoutRetryOrOtpDelivery() {
        val failure = javax.net.ssl.SSLHandshakeException("fictitious private diagnostic").apply {
            initCause(java.security.cert.CertificateExpiredException())
        }
        val bank = FakeBank(connectionFailure = failure)
        launch(bank)
        signIn()
        waitForText("TLS_CERTIFICATE_EXPIRED")
        compose.onNodeWithText("banco lo renueve", substring = true).assertIsDisplayed()
        compose.onAllNodesWithText("Comprueba tu conexión", substring = true).assertCountEquals(0)
        compose.onAllNodesWithText("fictitious private diagnostic", substring = true).assertCountEquals(0)
        compose.waitForIdle()
        assertEquals(listOf("/auth/api/auth/initAnonymous"), bank.paths)
        assertTrue(bank.businessPosts.isEmpty())
    }

    private fun fillSystemCode(code: String = "042719") {
        compose.waitUntil(5000) { autofillTree.children.isNotEmpty() }
        compose.runOnIdle { autofillTree.children.values.single().onFill!!(code) }
    }
    @Test fun successfulCodeLoginDiscardsTheEarlierDeliveryMethodError() {
        val bank = FakeBank(offerDelivery = true).apply { failMedia = true }
        launch(bank); signIn()
        waitForText("Entendido")
        assertEquals(1, bank.paths.count { it.endsWith("customer/GetCustomerAllowedMedias") })
        compose.onNodeWithText("Entendido").performClick()
        compose.onNodeWithTag("live-challenge-answer").performTextInput("654321")
        submitChallenge()
        openFixtureHome(compose); waitForText("Cuenta del simulador")
        compose.onNodeWithText("Entendido").assertDoesNotExist()
        compose.onNodeWithTag("live-refresh").performClick()
        compose.waitUntil(10_000) { bank.paths.count { it.endsWith("summary/summary/accounts") } == 2 }
        compose.waitForIdle()
        compose.onNodeWithText("Entendido").assertDoesNotExist()
        assertEquals(2, bank.paths.count { it.endsWith("/auth/api/auth/init/") })
        assertFalse(bank.paths.any { it.endsWith("device/askToken") })
    }

    @Test fun systemSmsAutofillRequiresExplicitLoginVerification() {
        SmsAccessSettings(InstrumentationRegistry.getInstrumentation().targetContext).setAssistanceEnabled(true)
        val bank = FakeBank(token = true)
        launch(bank); signIn()
        compose.waitUntil(10000) { compose.onAllNodesWithTag("live-challenge-answer").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("live-challenge-submit").assertExists()
        fillSystemCode()
        compose.runOnIdle { assertEquals(1, bank.paths.count { it.endsWith("/auth/api/auth/init/") }) }
        submitChallenge()
        openFixtureHome(compose); waitForText("Cuenta del simulador")
        assertEquals("042719", bank.answeredChallenge!!["__answerChallengeId"]!!.jsonPrimitive.content)
    }
    @Test fun systemSmsAutofillKeepsCombinedQuestionAndWaitsForVerify() {
        SmsAccessSettings(InstrumentationRegistry.getInstrumentation().targetContext).setPreferredMedium("SMS")
        val bank = FakeBank(combined = true, offerDelivery = true)
        launch(bank); signIn(); waitForText("¿Cuál es tu color?")
        compose.onNodeWithTag("live-challenge-answer").performTextInput("azul")
        compose.onNodeWithTag("live-challenge-token").assertExists()
        fillSystemCode()
        compose.runOnIdle { assertEquals(1, bank.paths.count { it.endsWith("/auth/api/auth/init/") }) }
        submitChallenge()
        openFixtureHome(compose); waitForText("Cuenta del simulador")
        assertEquals("azul", bank.answeredChallenge!!["__answerChallengeId"]!!.jsonPrimitive.content)
        assertEquals("042719", bank.answeredChallenge!!["__answerChallengeIdExt"]!!.jsonPrimitive.content)
    }
    @Test fun rememberedSmsChannelRequestsDeliveryThenWaitsForExplicitVerification() {
        SmsAccessSettings(InstrumentationRegistry.getInstrumentation().targetContext).setPreferredMedium("SMS")
        val bank = FakeBank(offerDelivery = true)
        launch(bank); signIn()
        compose.waitUntil(10000) { bank.paths.any { it.endsWith("device/askToken") } }
        fillSystemCode()
        compose.runOnIdle { assertEquals(1, bank.paths.count { it.endsWith("/auth/api/auth/init/") }) }
        submitChallenge()
        openFixtureHome(compose); waitForText("Cuenta del simulador")
        assertEquals("fake-delivered-code", bank.answeredChallenge!!["__challengeId"]!!.jsonPrimitive.content)
        assertEquals(1, bank.paths.count { it.endsWith("device/askToken") })
    }
    @Test fun manualFallbackNeverOverwritesOrAutomaticallySubmitsEnteredCode() {
        val bank = FakeBank(token = true)
        launch(bank); signIn()
        compose.waitUntil(10000) { compose.onAllNodesWithTag("live-challenge-answer").fetchSemanticsNodes().isNotEmpty() }
        try {
            compose.onNodeWithTag("live-challenge-answer").performTextInput("654321")
            fillSystemCode()
            // Password semantics expose only the masked length; the posted answer is checked below.
            compose.onNodeWithTag("live-challenge-answer").assert(SemanticsMatcher.expectValue(
                SemanticsProperties.EditableText, androidx.compose.ui.text.AnnotatedString("••••••")))
            compose.runOnIdle { assertEquals(1, bank.paths.count { it.endsWith("/auth/api/auth/init/") }) }
            submitChallenge()
            openFixtureHome(compose); waitForText("Cuenta del simulador")
            assertEquals("654321", bank.answeredChallenge!!["__answerChallengeId"]!!.jsonPrimitive.content)
        } catch (failure: Throwable) {
            // Only fictional fixture data; retain the failed state before Activity teardown.
            runCatching {
                val diagnostics = buildString {
                    appendLine("Bank paths: ${bank.paths.toList()}")
                    appendLine("Answered challenge: ${bank.answeredChallenge}")
                    val roots = compose.onAllNodes(isRoot(), useUnmergedTree = true)
                    runCatching { roots.fetchSemanticsNodes().size }.onSuccess { count ->
                        appendLine("Compose roots: $count")
                        repeat(count) { index ->
                            appendLine("Root $index:")
                            appendLine(runCatching { roots[index].printToString() }.getOrElse { "Tree capture failed: $it" })
                        }
                    }.onFailure { appendLine("Roots unavailable: $it") }
                }
                android.util.Log.e("LoginFixtureDiagnostics", diagnostics)
                val directory = java.io.File(compose.activity.getExternalFilesDir(null), "login-diagnostics").apply { mkdirs() }
                java.io.File(directory, "manual-fallback.txt").writeText(diagnostics)
            }.onFailure { diagnosticFailure ->
                runCatching { android.util.Log.e("LoginFixtureDiagnostics", "Failure diagnostics unavailable", diagnosticFailure) }
            }
            throw failure
        }
    }
    private class FakeSavedLogin(var saved: Boolean, private val biometricsAvailable: Boolean = true) : SavedLogin {
        var username: String? = if (saved) "fake-user" else null
        var unlockRequests = 0
        var pendingUnlock: ((BankCredentials) -> Unit)? = null
        var pendingError: ((CharSequence) -> Unit)? = null
        var pendingSave: (() -> Unit)? = null
        var credentialsToSave: BankCredentials? = null
        override fun available() = biometricsAvailable
        override fun hasSavedCredentials() = saved
        override fun savedUsername() = username
        override fun unlock(onCredentials: (BankCredentials) -> Unit, onError: (CharSequence) -> Unit) {
            unlockRequests++
            pendingUnlock = onCredentials
            pendingError = onError
        }
        override fun save(credentials: BankCredentials, onSaved: () -> Unit, onError: (CharSequence) -> Unit) {
            credentialsToSave = credentials
            pendingSave = { saved = true; username = credentials.username; onSaved() }
            pendingError = onError
        }
        override fun forget() { saved = false; username = null; cancel() }
        override fun cancel() { pendingUnlock = null; pendingSave = null; credentialsToSave = null; pendingError = null }
    }

    @Test fun homeLoginOpensCredentialModalAndCancelDiscardsManualSecrets() {
        val bank = FakeBank()
        val saved = FakeSavedLogin(saved = false)
        launch(bank, saved, openLogin = false)
        compose.onNodeWithTag("live-login-entry").assertExists()
        compose.onNodeWithTag("live-login-preview", useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithTag("live-username").assertDoesNotExist()
        compose.onNodeWithText("Conexión directa al banco").assertDoesNotExist()
        compose.onNodeWithText("Tu banco,\nmás cerca.").assertDoesNotExist()
        assertEquals(0, saved.unlockRequests)
        assertTrue(bank.paths.isEmpty())
        openFixtureLogin(compose)
        compose.onNode(hasTestTag("live-username") and hasAnyAncestor(isDialog())).assertExists()
        androidx.test.espresso.Espresso.onView(androidx.test.espresso.matcher.ViewMatchers.isRoot())
            .inRoot(androidx.test.espresso.matcher.RootMatchers.isDialog()).check { root, failure ->
                if (failure != null) throw failure
                val flags = (root.layoutParams as android.view.WindowManager.LayoutParams).flags
                assertTrue(flags and android.view.WindowManager.LayoutParams.FLAG_SECURE != 0)
                fun excludesAutofill(view: android.view.View): Boolean =
                    view.importantForAutofill == android.view.View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS ||
                        (view is android.view.ViewGroup && (0 until view.childCount).any { excludesAutofill(view.getChildAt(it)) })
                assertTrue("Credential dialog must exclude autofill saving", excludesAutofill(root))
            }
        val security = compose.onNodeWithTag("login-security-details")
        val strings = compose.activity.createConfigurationContext(android.content.res.Configuration(compose.activity.resources.configuration).apply { setLocale(java.util.Locale.forLanguageTag("es")) })
        security.performScrollTo().assertIsDisplayed().assert(SemanticsMatcher.expectValue(androidx.compose.ui.semantics.SemanticsProperties.StateDescription, strings.getString(R.string.ux_collapsed)))
            .performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick) { it() }
        security.performScrollTo().assertIsDisplayed().assert(SemanticsMatcher.expectValue(androidx.compose.ui.semantics.SemanticsProperties.StateDescription, strings.getString(R.string.ux_expanded)))
            .performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick) { it() }
        security.assert(SemanticsMatcher.expectValue(androidx.compose.ui.semantics.SemanticsProperties.StateDescription, strings.getString(R.string.ux_collapsed)))
        compose.onNodeWithTag("live-remember-access").assertIsOn()
        compose.onNodeWithTag("live-username").performScrollTo().performTextInput("discarded-fictional-user")
        compose.onNodeWithTag("live-password").performScrollTo().performTextInput("discarded-fictional-password")
        hideFixtureKeyboard(compose)
        compose.onNodeWithTag("live-login-close").performScrollTo().performClick()
        compose.onNodeWithTag("live-password").assertDoesNotExist()
        compose.onNodeWithTag("live-login-preview", useUnmergedTree = true).assertDoesNotExist()
        assertTrue(bank.paths.isEmpty())
        openFixtureLogin(compose)
        assertEquals("", compose.onNodeWithTag("live-username").fetchSemanticsNode().config[SemanticsProperties.EditableText].text)
        assertEquals("", compose.onNodeWithTag("live-password").fetchSemanticsNode().config[SemanticsProperties.EditableText].text)
    }

    @Test fun homeSavedUsernameWaitsForDialogAndExplicitBiometricLogin() {
        val bank = FakeBank()
        val saved = FakeSavedLogin(saved = true)
        launch(bank, saved, openLogin = false)
        compose.onNodeWithTag("live-login-preview", useUnmergedTree = true).assertTextContains("fake-user", substring = true)
        compose.onNodeWithTag("live-password").assertDoesNotExist()
        assertEquals(0, saved.unlockRequests)
        assertTrue(bank.paths.isEmpty())
        compose.onNodeWithTag("live-login-entry").performScrollTo().performClick()
        assertEquals(1, saved.unlockRequests)
        compose.onNodeWithTag("live-login-dialog").assertDoesNotExist()
        assertTrue(bank.paths.isEmpty())
        compose.runOnIdle { saved.pendingUnlock!!.invoke(BankCredentials("fake-user", "fake-password")) }
        openFixtureHome(compose); waitForText("Cuenta del simulador")
        compose.onNodeWithTag("live-login-dialog").assertDoesNotExist()
    }

    @Test fun useAnotherAccountOpensEditableManualLoginWithoutBiometrics() {
        val bank = FakeBank()
        val saved = FakeSavedLogin(saved = true)
        launch(bank, saved, openLogin = false)
        compose.onNodeWithTag("live-use-another-account").performScrollTo().performClick()
        assertEquals("", compose.onNodeWithTag("live-username").fetchSemanticsNode().config[SemanticsProperties.EditableText].text)
        assertEquals("", compose.onNodeWithTag("live-password").fetchSemanticsNode().config[SemanticsProperties.EditableText].text)
        compose.onNodeWithTag("live-biometric-login").assertDoesNotExist()
        compose.onNodeWithTag("live-remember-access").assertIsOff()
        assertEquals(0, saved.unlockRequests)
        assertTrue(bank.paths.isEmpty())
        signIn()
        openFixtureHome(compose); waitForText("Cuenta del simulador")
        assertEquals(0, saved.unlockRequests)
        assertEquals(1, bank.paths.count { it.endsWith("/auth/api/auth/init/") })
    }

    @Test fun savedLoginWaitsForBiometricsThenSubmitsAutomatically() {
        val bank = FakeBank()
        val savedLogin = FakeSavedLogin(saved = true)
        launch(bank, savedLogin)
        compose.waitForIdle()
        assertEquals(1, savedLogin.unlockRequests)
        assertTrue(bank.paths.isEmpty())
        compose.runOnIdle { savedLogin.pendingUnlock!!.invoke(BankCredentials("fake-user", "fake-password")) }
        openFixtureHome(compose); waitForText("Cuenta del simulador")
        assertEquals(1, savedLogin.unlockRequests)
        assertEquals(1, bank.paths.count { it.endsWith("/auth/api/auth/init/") })
    }

    @Test fun smsAssistanceToggleRebindsOnlyAnEmptyCurrentField() {
        val bank = FakeBank(token = true)
        val session = com.santacruz.modern.ui.SmsConsentSession(compose.activity).apply { enabled = true; listening = true }
        launch(bank, smsConsent = session); signIn()
        compose.waitUntil(10_000) { session.target != null }
        compose.runOnIdle { session.enabled = false }
        compose.waitUntil(10_000) { session.target == null }
        compose.runOnIdle { session.enabled = true }
        compose.waitUntil(10_000) { session.target != null }
        compose.onNodeWithTag("live-challenge-answer").performTextInput("123456")
        compose.waitUntil(10_000) { session.target == null }
        compose.onNodeWithTag("live-challenge-submit").assertIsEnabled()
        assertNull(bank.answeredChallenge)
    }

    @Test fun earlySmsConsentWaitsForItsFieldAndCannotAuthorizeBeforeApproval() {
        val session = com.santacruz.modern.ui.SmsConsentSession(compose.activity).apply { enabled = true }
        val intent = android.content.Intent("fictional-consent")
        var fills = 0
        compose.runOnUiThread {
            session.queueConsent(intent, 1000)
            assertNull(session.takePendingConsent(1200))
            session.target = Any(); session.fill = { fills++ }
            assertSame(intent, session.takePendingConsent(1500))
            assertEquals(0, fills)
            session.receive(null)
            assertEquals(0, fills)
            assertNull(session.takePendingConsent(1600))
        }
    }

    @Test fun expiredOrReplacedSmsConsentCannotMoveToAnotherChallenge() {
        val session = com.santacruz.modern.ui.SmsConsentSession(compose.activity).apply { enabled = true }
        compose.runOnUiThread {
            session.target = Any()
            session.queueConsent(android.content.Intent("fictional-consent"), 1000)
            session.clear(); session.target = Any()
            assertNull(session.takePendingConsent(1500))
            session.queueConsent(android.content.Intent("fictional-consent"), 2000)
            assertNull(session.takePendingConsent(32_001))
            session.queueConsent(android.content.Intent("fictional-consent"), 20_000)
            session.close(); session.target = Any()
            assertNull(session.takePendingConsent(20_100))
            session.queueConsent(android.content.Intent("fictional-consent"), 40_000)
            session.listening = true
            kotlinx.coroutines.runBlocking { session.prepare(newRequest = true) }
            assertNull(session.takePendingConsent(40_100))
        }
    }

    @Test fun delayedSmsListenerDoesNotCancelTheSingleBankDelivery() {
        val gate = CompletableDeferred<Unit>()
        var starts = 0
        val consent = com.santacruz.modern.ui.SmsConsentSession(compose.activity) {
            starts++
            if (starts > 1) gate.await()
        }.apply { enabled = true }
        val bank = FakeBank(offerDelivery = true, onMediaLoaded = { consent.listening = false })
        SmsAccessSettings(InstrumentationRegistry.getInstrumentation().targetContext).setPreferredMedium("SMS")
        launch(bank, smsConsent = consent); signIn()
        compose.waitUntil(10_000) { starts == 2 }
        assertFalse(bank.paths.any { it.endsWith("device/askToken") })
        compose.runOnIdle { gate.complete(Unit) }
        compose.waitUntil(10_000) { bank.paths.any { it.endsWith("device/askToken") } }
        compose.waitForIdle()
        assertEquals(1, bank.paths.count { it.endsWith("device/askToken") })
        assertNull(bank.answeredChallenge)
        compose.onNodeWithTag("live-challenge-submit").assertExists()
    }

    @Test fun approvedSmsMessageCompletesOnlyTheCurrentSmsLoginWithoutAnExtraVerifyTap() {
        val bank = FakeBank(token = true)
        val consent = com.santacruz.modern.ui.SmsConsentSession(compose.activity).apply { enabled = true; listening = true }
        launch(bank, smsConsent = consent)
        signIn()
        compose.waitUntil(10_000) { consent.target != null }
        assertNull(bank.answeredChallenge)
        compose.runOnIdle { receiveApprovedLoginSms(consent) }
        openFixtureHome(compose); waitForText("Cuenta del simulador")
        assertNotNull(bank.answeredChallenge)
        assertEquals(2, bank.paths.count { it.endsWith("/auth/api/auth/init/") })
        compose.runOnIdle { consent.receive("Banco Santa Cruz: código 042719") }
        assertEquals(2, bank.paths.count { it.endsWith("/auth/api/auth/init/") })
    }

    private fun receiveApprovedLoginSms(consent: com.santacruz.modern.ui.SmsConsentSession) {
        consent.pendingTarget = consent.target
        consent.receive("Banco Santa Cruz: código 042719")
    }

    @Test fun staleOrDeclinedSmsConsentCannotSubmitALogin() {
        val bank = FakeBank(token = true)
        val consent = com.santacruz.modern.ui.SmsConsentSession(compose.activity).apply { enabled = true; listening = true }
        launch(bank, smsConsent = consent); signIn()
        compose.waitUntil(10_000) { consent.target != null }
        compose.runOnIdle {
            consent.pendingTarget = Any()
            consent.receive("Banco Santa Cruz: código 042719")
            consent.pendingTarget = consent.target
            consent.receive(null)
        }
        compose.waitForIdle()
        assertNull(bank.answeredChallenge)
        compose.onNodeWithTag("live-challenge-answer").performTextInput("123456")
        compose.runOnIdle { receiveApprovedLoginSms(consent) }
        compose.waitForIdle()
        assertNull(bank.answeredChallenge)
        assertEquals(1, bank.paths.count { it.endsWith("/auth/api/auth/init/") })
    }

    @Test fun registrationReturnsToExplicitBiometricLoginWithoutReusingPassword() {
        val bank = FakeBank(trusted = false, enrollmentCompletes = true)
        val saved = FakeSavedLogin(saved = true)
        var exits = 0
        launch(bank, saved, onExit = { exits++ })
        compose.runOnIdle { saved.pendingUnlock!!.invoke(BankCredentials("fake-user", "fake-password")) }
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("live-enroll").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("live-enroll").performScrollTo().performClick()
        compose.onNodeWithText("Solicitar registro").performClick()
        assertEquals(1, saved.unlockRequests)
        compose.onNodeWithTag("live-login-entry").performScrollTo().performClick()
        compose.waitUntil(10_000) { saved.unlockRequests == 2 }
        assertEquals(0, exits)
        assertFalse(bank.paths.any { it.endsWith("summary/summary/accounts") })
        assertEquals(1, bank.paths.count { it.endsWith("/auth/api/auth/init/") })
        compose.runOnIdle { saved.pendingUnlock!!.invoke(BankCredentials("fake-user", "fake-password")) }
        openFixtureHome(compose); waitForText("Cuenta del simulador")
        assertEquals(0, exits)
        assertEquals(2, bank.paths.count { it.endsWith("/auth/api/auth/init/") })
    }

    @Test fun absentIntegrationConfigurationPreventsLoginAndBiometricUnlock() {
        // Exercise the real asset loader only when it cannot create a network client.
        val assets = compose.activity.assets.list("").orEmpty().toSet()
        assumeTrue("This fixture requires an unconfigured build", "bank-integration.json" !in assets)
        assertFalse("Legacy extracted credentials must never be packaged", "client-config.json" in assets)
        val savedLogin = FakeSavedLogin(saved = true)
        compose.setContent { SpanishFixture {
            LiveBankScreen(onExit = {}, savedLoginFactory = { savedLogin })
        } }
        compose.waitForIdle()
        compose.onNodeWithTag("live-login").assertDoesNotExist()
        compose.onNodeWithTag("live-password").assertDoesNotExist()
        assertEquals(0, savedLogin.unlockRequests)
        assertNull(savedLogin.credentialsToSave)
        val spanish = android.content.res.Configuration(compose.activity.resources.configuration).apply {
            setLocale(java.util.Locale.forLanguageTag("es"))
        }
        val message = compose.activity.createConfigurationContext(spanish)
            .getString(R.string.msg_bank_configuration_missing)
        compose.onNodeWithText(message).assertExists()
    }

    @Test fun cancelledBiometricsLeaveManualLoginAvailable() {
        val bank = FakeBank()
        val savedLogin = FakeSavedLogin(saved = true)
        launch(bank, savedLogin)
        compose.runOnIdle { savedLogin.pendingError!!.invoke("Biometría cancelada.") }
        assertTrue(bank.paths.isEmpty())
        compose.onNodeWithText("Entendido").performClick()
        compose.onNodeWithTag("live-remember-access").assertIsOff()
        signIn()
        openFixtureHome(compose); waitForText("Cuenta del simulador")
        assertEquals(1, savedLogin.unlockRequests)
    }

    @Test fun rememberingCredentialsDefaultsOnAndRequiresBiometricSaveBeforeLogin() {
        val bank = FakeBank()
        val savedLogin = FakeSavedLogin(saved = false)
        launch(bank, savedLogin)
        compose.onNodeWithTag("live-remember-access").assertIsOn()
        signIn()
        assertTrue(bank.paths.isEmpty())
        assertFalse(savedLogin.saved)
        assertEquals("fake-user", savedLogin.credentialsToSave!!.username)
        assertEquals("fake-password", savedLogin.credentialsToSave!!.password)
        compose.runOnIdle { savedLogin.pendingSave!!.invoke() }
        openFixtureHome(compose); waitForText("Cuenta del simulador")
        assertTrue(savedLogin.saved)
    }

    @Test fun disablingRememberingLeavesManualLoginWithoutSavingCredentials() {
        val bank = FakeBank()
        val savedLogin = FakeSavedLogin(saved = false)
        launch(bank, savedLogin)
        compose.onNodeWithTag("live-remember-access").performScrollTo().performClick()
        compose.onNodeWithTag("live-remember-access").assertIsOff()
        signIn()
        openFixtureHome(compose); waitForText("Cuenta del simulador")
        assertFalse(savedLogin.saved)
        assertNull(savedLogin.credentialsToSave)
        assertNull(savedLogin.pendingSave)
    }

    @Test fun unavailableBiometricsLeaveRememberingOffAndManualLoginAvailable() {
        val bank = FakeBank()
        val savedLogin = FakeSavedLogin(saved = false, biometricsAvailable = false)
        launch(bank, savedLogin)
        compose.onNodeWithTag("live-remember-access").assertIsOff().assertIsNotEnabled()
        signIn()
        openFixtureHome(compose); waitForText("Cuenta del simulador")
        assertFalse(savedLogin.saved)
        assertNull(savedLogin.credentialsToSave)
    }

    @Test fun forgettingSavedAccessDoesNotSubmitLogin() {
        val bank = FakeBank()
        val savedLogin = FakeSavedLogin(saved = true)
        launch(bank, savedLogin)
        compose.runOnIdle { savedLogin.pendingError!!.invoke("Biometría cancelada.") }
        compose.onNodeWithText("Entendido").performClick()
        compose.onNodeWithTag("live-forget-access").performScrollTo().performClick()
        compose.onNodeWithTag("live-biometric-login").assertDoesNotExist()
        compose.onNodeWithTag("live-login-preview", useUnmergedTree = true).assertDoesNotExist()
        assertFalse(savedLogin.saved)
        assertTrue(bank.paths.isEmpty())
    }
    @Test fun bankQuestionIsDisplayedBeforeAnswerAndNativeHistoryUsesBankData() {
        val bank = FakeBank(question = true)
        launch(bank); signIn()
        waitForText("¿Cuál es tu color?")
        assertFalse(bank.paths.any { it.endsWith("summary/summary/accounts") })
        compose.onNodeWithTag("live-challenge-answer").performTextInput("azul")
        submitChallenge()
        openFixtureHome(compose); waitForText("Cuenta del simulador")
        compose.onNodeWithText("Modo de prueba").assertDoesNotExist()
        selectFixtureHomeAccount(compose, "Cuenta del simulador")
        compose.onNodeWithTag("home-receipts").performScrollTo().performClick()
        waitForText("1 visible · 1 cargado")
        scrollTo(hasText("Compra del simulador"))
        compose.onNodeWithText("Compra del simulador").assertIsDisplayed()
        assertTrue(bank.paths.any { it.endsWith("account/searchTransactions") })
    }
    @Test fun untrustedDeviceCannotFetchAccountsOrEnrollSilently() {
        val bank = FakeBank(trusted = false)
        launch(bank); signIn()
        waitForText("Registrar este dispositivo")
        assertFalse(bank.paths.any { it.endsWith("summary/summary/accounts") })
        assertFalse(bank.paths.any { it.endsWith("device/enrollment") })
        compose.onNodeWithText("Cuenta del simulador").assertDoesNotExist()
        compose.onNodeWithText("Ahorro en pesos").assertDoesNotExist()
    }
    @Test fun failedLiveReadShowsBankErrorWithoutDemoBalances() {
        val bank = FakeBank(failAccounts = true)
        launch(bank); signIn()
        waitForText("Servicio no disponible (W9914)")
        compose.onNode(hasText("Servicio no disponible (W9914)") and hasAnyAncestor(hasTestTag("live-read-error"))).assertIsDisplayed()
        compose.onNodeWithText("Entendido").assertDoesNotExist()
        assertEquals(1, bank.paths.count { it.endsWith("summary/summary/accounts") })
        compose.runOnIdle { bank.failAccounts = false }
        compose.onNodeWithTag("live-read-retry").performClick()
        openFixtureHome(compose); waitForText("Cuenta del simulador")
        compose.onNodeWithTag("live-read-error").assertDoesNotExist()
        assertEquals(2, bank.paths.count { it.endsWith("summary/summary/accounts") })
        compose.onNodeWithText("Ahorro en pesos").assertDoesNotExist()
        compose.onNodeWithText("Modo de prueba").assertDoesNotExist()
        compose.onNodeWithText("184,250.75", substring = true).assertDoesNotExist()
    }

    @Test fun accountRefreshRetryReplacesTheSelectedAccountWithItsFreshBankBalance() {
        val bank = FakeBank().apply { accountBalance = "10.25" }
        val oldBalance = hasText("RD$ 10.25") or hasText("RD$ 10,25")
        launch(bank); signIn(); openFixtureHome(compose); waitForText("Cuenta del simulador")
        selectFixtureHomeAccount(compose, "Cuenta del simulador")
        compose.onNodeWithTag("home-account-details").assertExists()
        compose.onNode(oldBalance).assertExists()
        compose.runOnIdle { bank.failAccounts = true }
        compose.onNodeWithTag("live-refresh").performClick()
        waitForText("Servicio no disponible (W9914)")
        assertEquals(2, bank.paths.count { it.endsWith("summary/summary/accounts") })
        compose.runOnIdle { bank.failAccounts = false; bank.accountBalance = "26.75" }
        compose.onNodeWithTag("live-read-retry").performScrollTo().performClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("live-read-error").fetchSemanticsNodes().isEmpty() }
        assertEquals(3, bank.paths.count { it.endsWith("summary/summary/accounts") })
        compose.onNodeWithTag("home-account-details").assertExists()
        compose.onNode(hasText("RD$ 26.75") or hasText("RD$ 26,75")).assertExists()
        compose.onNode(oldBalance).assertDoesNotExist()
        compose.onNodeWithTag("live-account-number").assertTextContains("•••• 3456")
        assertTrue(bank.businessPosts.isEmpty())
        assertTrue(bank.transferQuotes.isEmpty())
        assertTrue(bank.transferSubmissions.isEmpty())
    }

    @Test fun identicalTokenSessionFailuresClosePrivateUiAfterEachLogin() {
        val bank = FakeBank().apply { customerId = "fake-customer"; expireTokenDisable = true }
        val active = com.santacruz.modern.security.TokenRecord(
            com.santacruz.modern.security.TokenAccount("fake-user", "fake-customer", "fake-device"),
            com.santacruz.modern.security.TokenPhase.ACTIVE,
            com.santacruz.modern.security.TotpParameters("GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ"))
        val store = NativeTokenScreenTest.Store().apply { value = active }
        launch(bank, FakeSavedLogin(saved = false, biometricsAvailable = false), openLogin = false, tokenStore = store)
        repeat(2) {
            // Fixture bank independently reports the same active enrollment before each fresh login.
            compose.runOnIdle { store.value = active }
            if (it > 0) {
                compose.activityRule.scenario.moveToState(androidx.lifecycle.Lifecycle.State.CREATED)
                compose.activityRule.scenario.moveToState(androidx.lifecycle.Lifecycle.State.RESUMED)
            }
            signIn()
            openFixtureHome(compose); waitForText("Cuenta del simulador")
            openFixtureBankMenu(compose)
            compose.onNodeWithTag("live-settings").performClick()
            compose.waitUntil(30_000) { compose.onAllNodesWithTag("token-settings-revoke").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithTag("token-settings-revoke").performScrollTo().performClick()
            compose.waitUntil(30_000) { compose.onAllNodesWithTag("native-token-disable-confirm").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithTag("native-token-disable-confirm").performClick()
            compose.waitUntil(30_000) { compose.onAllNodesWithTag("bank-home").fetchSemanticsNodes().isEmpty() }
            compose.onNodeWithText("Cuenta del simulador").assertDoesNotExist()
            waitForText("La sesión del banco expiró. Vuelve a iniciar sesión.")
            compose.onNodeWithText("Entendido").performClick()
        }
        assertEquals(2, bank.paths.count { it.endsWith("TOTPDisable") })
    }

    @Test fun resumeAfterDeepSleepClosesIdlePrivateUiBeforeAnyTouch() {
        val now = java.util.concurrent.atomic.AtomicLong(0L)
        val bank = FakeBank()
        launch(bank, elapsedRealtimeMillis = now::get)
        signIn(); openFixtureHome(compose); waitForText("Cuenta del simulador")
        compose.activityRule.scenario.moveToState(androidx.lifecycle.Lifecycle.State.CREATED)
        // Only elapsed realtime advances: the Handler/coroutine delay has not run.
        now.set(31 * 60_000L)
        compose.activityRule.scenario.moveToState(androidx.lifecycle.Lifecycle.State.RESUMED)
        waitForText("Tu sesión se cerró por inactividad. Vuelve a acceder.")
        compose.onNodeWithTag("bank-home").assertDoesNotExist()
        compose.onNodeWithText("Cuenta del simulador").assertDoesNotExist()
        assertEquals(1, bank.paths.count { it.endsWith("summary/summary/accounts") })
        assertEquals(1, bank.paths.count { it.endsWith("home/signOut") })
    }

    @Test fun firstTouchCannotRenewAnAlreadyExpiredIdleDeadline() {
        val now = java.util.concurrent.atomic.AtomicLong(0L)
        val bank = FakeBank()
        launch(bank, elapsedRealtimeMillis = now::get)
        signIn(); openFixtureHome(compose); waitForText("Cuenta del simulador")
        compose.runOnIdle { now.set(31 * 60_000L) }
        compose.onNodeWithText("Cuenta del simulador").performTouchInput { click() }
        waitForText("Tu sesión se cerró por inactividad. Vuelve a acceder.")
        compose.onNodeWithTag("bank-home").assertDoesNotExist()
        compose.onNodeWithTag("home-account-details").assertDoesNotExist()
        assertTrue(bank.transferQuotes.isEmpty())
        assertTrue(bank.transferSubmissions.isEmpty())
    }

    @Test fun expiredBankSessionDuringHomeTokenStatusClosesPrivateUiAndKeepsMoneyGuard() {
        val guard = PersistentSubmissionGuard(InstrumentationRegistry.getInstrumentation().targetContext)
        guard.acknowledgeReconciled(); guard.begin()
        try {
            var now = 0L
            val expiredClockReads = java.util.concurrent.atomic.AtomicInteger()
            val bank = FakeBank()
            launch(bank, monotonicMillis = { if (now > 0L) expiredClockReads.incrementAndGet(); now })
            signIn(); openFixtureHome(compose); waitForText("Cuenta del simulador")
            selectFixtureHomeAccount(compose, "Cuenta del simulador")
            compose.onNodeWithTag("home-account-details").assertExists()
            val requestsBeforeExpiry = bank.paths.toList()
            compose.runOnIdle { now = 30 * 60_000L }
            backFixtureToHome(compose)
            compose.onNodeWithTag("bank-tab-more").performClick()
            compose.waitUntil(10_000) { expiredClockReads.get() > 0 }
            assertEquals(requestsBeforeExpiry, bank.paths)
            compose.waitUntil(10_000) { compose.onAllNodesWithTag("bank-home").fetchSemanticsNodes().isEmpty() }
            compose.onNodeWithText("Cuenta del simulador").assertDoesNotExist()
            waitForText("La sesión del banco expiró. Vuelve a iniciar sesión.")
            compose.onNodeWithText("La sesión del banco expiró. Vuelve a iniciar sesión.", substring = true).assertExists()
            assertTrue(guard.isOutstanding())
            assertTrue(bank.businessPosts.isEmpty())
            assertTrue(bank.transferQuotes.isEmpty())
            assertTrue(bank.transferSubmissions.isEmpty())
        } finally { guard.acknowledgeReconciled() }
    }
    @Test fun accountReadShowsBlockingProgressAndRepeatedErrorsRequireAcknowledgement() {
        val gate = CompletableDeferred<Unit>()
        val bank = FakeBank(failAccounts = true, accountRead = gate)
        launch(bank); signIn()
        waitForText("Espera la respuesta del banco.")
        compose.onNode(hasText("Cargando tus cuentas…") and hasAnyAncestor(isDialog())).assertIsDisplayed()
        compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo)).assertCountEquals(1)
        compose.onNodeWithText("No se pudo completar la solicitud").assertDoesNotExist()
        assertEquals(1, bank.paths.count { it.endsWith("summary/summary/accounts") })
        compose.runOnIdle { gate.complete(Unit) }
        waitForText("Servicio no disponible (W9914)")
        compose.onNodeWithText("Entendido").assertDoesNotExist()
        compose.onNodeWithTag("live-read-retry").performClick()
        waitForText("Servicio no disponible (W9914)")
        compose.onNodeWithText("Entendido").assertDoesNotExist()
        assertEquals(2, bank.paths.count { it.endsWith("summary/summary/accounts") })
    }

    private fun confirmLogout() {
        openFixtureBankMenu(compose)
        compose.onNodeWithTag("live-logout").performClick()
        compose.onNodeWithTag("live-logout-confirm").performClick()
    }

    @Test fun savedLoginFormRemainsPrefilledAfterLogoutAndRequiresBiometricsAgain() {
        val generation = mutableStateOf(0)
        val bank = FakeBank()
        val saved = FakeSavedLogin(saved = true)
        launch(bank, saved, onExit = { generation.value++ }, generation = generation)
        compose.runOnIdle { saved.pendingUnlock!!.invoke(BankCredentials("fake-user", "fake-password")) }
        openFixtureHome(compose); waitForText("Cuenta del simulador")
        confirmLogout()
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("live-login-entry").fetchSemanticsNodes().isNotEmpty() }
        assertEquals(0, generation.value)
        assertEquals(1, saved.unlockRequests)
        compose.onNodeWithTag("live-login-preview", useUnmergedTree = true).assertTextContains("fake-user", substring = true)
        compose.onNodeWithTag("live-login-entry").performScrollTo().performClick()
        compose.waitUntil(10_000) { saved.unlockRequests == 2 }
        assertEquals(1, bank.paths.count { it.endsWith("/auth/api/auth/init/") })
        compose.runOnIdle { saved.pendingError!!.invoke("Biometría cancelada.") }
        compose.onNodeWithText("Entendido").performClick()
        compose.onNodeWithTag("live-username").assertTextContains("fake-user")
        assertEquals("", compose.onNodeWithTag("live-password").fetchSemanticsNode().config[SemanticsProperties.EditableText].text)
        compose.onNodeWithTag("live-remember-access").assertIsOff()
        compose.onNodeWithTag("live-login-close").performScrollTo().performClick()
        compose.onNodeWithTag("live-login-entry").performScrollTo().performClick()
        assertEquals(3, saved.unlockRequests)
        assertEquals(1, bank.paths.count { it.endsWith("/auth/api/auth/init/") })
        compose.runOnIdle { saved.pendingUnlock!!.invoke(BankCredentials("fake-user", "fake-password")) }
        openFixtureHome(compose); waitForText("Cuenta del simulador")
        assertEquals(2, bank.paths.count { it.endsWith("/auth/api/auth/init/") })
    }

    @Test fun loginErrorsAreModalOnlyAndFaqIsAnIconInTheTopBar() {
        val bank = FakeBank(failLogin = true)
        launch(bank); signIn()
        waitForText("No se pudo completar la solicitud")
        compose.onNode(hasText("Acceso temporalmente no disponible (AUTH_UNAVAILABLE)") and hasAnyAncestor(isDialog())).assertIsDisplayed()
        compose.onNodeWithTag("live-error").assertDoesNotExist()
        compose.onNodeWithText("Entendido").performClick()
        compose.onNodeWithText("Acceso temporalmente no disponible (AUTH_UNAVAILABLE)").assertDoesNotExist()
        compose.onNodeWithText("Preguntas frecuentes del banco").assertDoesNotExist()
        compose.onNodeWithTag("live-login-close").performScrollTo().performClick()
        openFixtureBankMenu(compose)
        compose.onNodeWithTag("live-faq").assertIsDisplayed().performClick()
        waitForText("Consulta del simulador")
    }

    @Test fun biometricLoginUsesOnlyTheModalProgressIndicator() {
        val gate = CompletableDeferred<Unit>()
        val bank = FakeBank(loginGate = gate)
        val savedLogin = FakeSavedLogin(saved = true)
        launch(bank, savedLogin)
        compose.runOnIdle { savedLogin.pendingUnlock!!.invoke(BankCredentials("fake-user", "fake-password")) }
        waitForText("Validando tu acceso con el banco…")
        compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo)).assertCountEquals(1)
        compose.runOnIdle { gate.complete(Unit) }
        openFixtureHome(compose); waitForText("Cuenta del simulador")
        assertEquals(1, savedLogin.unlockRequests)
    }

    @Test fun successfulLogoutUsesOneSpinnerClearsAccountsAndReturnsToLogin() {
        val gate = CompletableDeferred<Unit>()
        val bank = FakeBank(logoutGate = gate)
        var exits = 0
        launch(bank, onExit = { exits++ }); signIn(); openFixtureHome(compose); waitForText("Cuenta del simulador")
        confirmLogout()
        waitForText("Cerrando sesión con el banco…")
        compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo)).assertCountEquals(1)
        compose.onNodeWithText("Cuenta del simulador").assertDoesNotExist()
        assertEquals(0, exits)
        compose.runOnIdle { gate.complete(Unit) }
        openFixtureLogin(compose)
        assertEquals(0, exits)
        compose.onNodeWithText("No se pudo completar la solicitud").assertDoesNotExist()
        assertEquals(1, bank.paths.count { it.endsWith("home/signOut") })
    }

    @Test fun offlineLogoutShowsClosureNoticeAndKeepsLoginAfterAcknowledgement() {
        val bank = FakeBank(logoutFailure = IOException("simulated offline logout"))
        var exits = 0
        launch(bank, onExit = { exits++ }); signIn(); openFixtureHome(compose); waitForText("Cuenta del simulador")
        confirmLogout()
        waitForText("Sesión cerrada en este dispositivo")
        compose.onNodeWithText("No se pudo completar la solicitud").assertDoesNotExist()
        compose.onNodeWithText("El acceso local se cerró; no pudimos confirmar el cierre de esa sesión en el banco.").assertIsDisplayed()
        compose.onNodeWithText("Cuenta del simulador").assertDoesNotExist()
        assertEquals(0, exits)
        compose.onNodeWithText("Entendido").performClick()
        compose.runOnIdle { assertEquals(0, exits) }
        compose.onNodeWithText("Sesión cerrada en este dispositivo").assertDoesNotExist()
        assertEquals(1, bank.paths.count { it.endsWith("home/signOut") })
    }

    @Test fun timedOutLogoutClosesLocallyAndShowsSessionNoticeWithoutRetrying() {
        var startedAt: Long? = null
        val bank = FakeBank(logoutGate = CompletableDeferred(), onLogout = {
            startedAt = effectDispatcher.scheduler.currentTime
            compose.mainClock.autoAdvance = false
        })
        var exits = 0
        try {
            launch(bank, onExit = { exits++ }, revocationDispatcher = effectDispatcher)
            signIn(); openFixtureHome(compose); waitForText("Cuenta del simulador")
            confirmLogout()
            compose.waitUntil(5_000) { startedAt != null }
            compose.runOnUiThread {
                effectDispatcher.scheduler.advanceTimeBy(startedAt!! + 4_999 - effectDispatcher.scheduler.currentTime)
                effectDispatcher.scheduler.runCurrent()
            }
            compose.onNodeWithText("Sesión cerrada en este dispositivo").assertDoesNotExist()
            compose.runOnUiThread {
                effectDispatcher.scheduler.advanceTimeBy(1)
                effectDispatcher.scheduler.runCurrent()
            }
            compose.mainClock.autoAdvance = true
            waitForText("Sesión cerrada en este dispositivo")
            compose.onNodeWithText("No se pudo completar la solicitud").assertDoesNotExist()
            compose.onNodeWithText("Entendido").performClick()
            compose.runOnIdle { assertEquals(0, exits) }
            assertEquals(1, bank.paths.count { it.endsWith("home/signOut") })
        } finally {
            compose.mainClock.autoAdvance = true
        }
    }
    @Test fun publicFaqDoesNotSubmitPersonalLogin() {
        val bank = FakeBank()
        launch(bank, openLogin = false)
        openFixtureBankMenu(compose)
        compose.onNodeWithTag("live-faq").performClick()
        waitForText("Consulta del simulador")
        compose.onNodeWithText("Consulta del simulador").performClick()
        waitForText("Respuesta pública de prueba")
        assertTrue(bank.paths.any { it.endsWith("initAnonymous") })
        assertFalse(bank.paths.any { it.endsWith("/auth/api/auth/init/") })
    }

    @Test fun faqReadFailureRetriesOnlyAfterExplicitTap() {
        val bank = FakeBank(failFaq = true)
        launch(bank, openLogin = false)
        openFixtureBankMenu(compose)
        compose.onNodeWithTag("live-faq").performClick()
        waitForText("FIXTURE_FAQ_FAILED")
        compose.onNodeWithTag("live-read-error").assertExists()
        compose.onNodeWithText("Entendido").assertDoesNotExist()
        assertEquals(1, bank.paths.count { it.endsWith("home/getFAQ") })
        assertFalse(bank.paths.any { it.endsWith("/auth/api/auth/init/") })
        compose.runOnIdle { bank.failFaq = false }
        compose.onNodeWithTag("live-read-retry").performClick()
        waitForText("Consulta del simulador")
        compose.onNodeWithTag("live-read-error").assertDoesNotExist()
        assertEquals(2, bank.paths.count { it.endsWith("home/getFAQ") })
    }

    @Test fun combinedQuestionAndTokenRemainSeparateBeforeBankAuthentication() {
        val bank = FakeBank(combined = true)
        launch(bank); signIn()
        waitForText("¿Cuál es tu color?")
        compose.onNodeWithTag("live-challenge-answer").performTextInput("azul")
        compose.onNodeWithTag("live-challenge-submit").assertIsNotEnabled()
        assertFalse(bank.paths.any { it.endsWith("summary/summary/accounts") })
        compose.onNodeWithTag("live-challenge-token").performTextInput("654321")
        submitChallenge()
        openFixtureHome(compose); waitForText("Cuenta del simulador")
        assertEquals("azul", bank.answeredChallenge!!["__answerChallengeId"]!!.jsonPrimitive.content)
        assertEquals("654321", bank.answeredChallenge!!["__answerChallengeIdExt"]!!.jsonPrimitive.content)
    }

    @Test fun loadedHistorySearchDirectionAndAccountDetailsWorkWithoutExtraBankCalls() {
        val bank = FakeBank()
        launch(bank); signIn()
        openFixtureHome(compose); waitForText("Cuenta del simulador")
        selectFixtureHomeAccount(compose, "Cuenta del simulador")
        compose.onNodeWithTag("home-receipts").performScrollTo().performClick()
        waitForText("1 visible · 1 cargado")
        compose.onNodeWithTag("live-account-number").assertTextContains("•••• 3456")
        compose.onNodeWithTag("live-account-reveal").performScrollTo().performClick()
        compose.onNodeWithTag("live-account-number").assertTextContains("00123456")
        compose.onNodeWithTag("live-history-search").performTextInput("compra")
        hideFixtureKeyboard(compose)
        scrollTo(hasText("Compra del simulador"))
        compose.onNodeWithText("Compra del simulador").assertIsDisplayed()
        scrollTo(hasTestTag("live-history-IN"))
        compose.onNodeWithTag("live-history-IN").performScrollTo().performClick()
        compose.onNodeWithTag("live-history-IN").assertIsSelected()
        compose.onNodeWithText("0 visibles · 1 cargado").assertExists()
        compose.onNodeWithText("Compra del simulador").assertDoesNotExist()
        compose.onNodeWithTag("live-history-OUT").performScrollTo().performClick()
        compose.onNodeWithTag("live-history-OUT").assertIsSelected()
        waitForText("1 visible · 1 cargado")
        compose.onNodeWithText("1 visible · 1 cargado").assertExists()
        scrollTo(hasText("Compra del simulador"))
        compose.onNodeWithText("Compra del simulador").assertIsDisplayed()
        assertEquals(1, bank.paths.count { it.endsWith("account/searchTransactions") })
    }

    @Test fun historyReceiptOpensWithoutBankRequestsAndBackRetainsFilters() {
        val bank = FakeBank()
        launch(bank); signIn(); openFixtureHome(compose); waitForText("Cuenta del simulador")
        selectFixtureHomeAccount(compose, "Cuenta del simulador")
        compose.onNodeWithTag("home-receipts").performScrollTo().performClick()
        waitForText("1 visible · 1 cargado")
        compose.onNodeWithTag("live-history-search").performTextInput("compra")
        hideFixtureKeyboard(compose)
        scrollTo(hasContentDescription("Ver comprobante"))
        val reads = bank.paths.count { it.endsWith("account/searchTransactions") }
        val writes = bank.businessPosts.toList()
        compose.onNodeWithContentDescription("Ver comprobante").performClick()
        compose.waitUntil(15_000) { compose.onAllNodes(hasTestTag("receipt-print") and isEnabled()).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("FAKE-01").assertExists()
        compose.onNodeWithTag("receipt-preview").assertDoesNotExist()
        // History uses a semantic summary; PDF generation tests separately retain
        // the original bank timestamp. The summary keeps an explicit time zone.
        compose.onNodeWithText("UTC", substring = true).assertExists()
        compose.onNodeWithText("2026-10-14T00:00:00Z").assertDoesNotExist()
        assertEquals(reads, bank.paths.count { it.endsWith("account/searchTransactions") })
        assertEquals(writes, bank.businessPosts)
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithTag("live-history-search").assertTextContains("compra")
        assertEquals(reads, bank.paths.count { it.endsWith("account/searchTransactions") })
    }

    private fun verifyReceiptExpiry(openBeforeExpiry: Boolean) {
        val guard = PersistentSubmissionGuard(InstrumentationRegistry.getInstrumentation().targetContext)
        guard.acknowledgeReconciled(); guard.begin()
        try {
            var now = 0L
            val bank = FakeBank()
            launch(bank, monotonicMillis = { now }); signIn(); openFixtureHome(compose); waitForText("Cuenta del simulador")
            selectFixtureHomeAccount(compose, "Cuenta del simulador")
            compose.onNodeWithTag("home-receipts").performScrollTo().performClick()
            waitForText("1 visible · 1 cargado")
            scrollTo(hasContentDescription("Ver comprobante"))
            if (openBeforeExpiry) {
                compose.onNodeWithContentDescription("Ver comprobante").performClick()
                compose.waitUntil(15_000) { compose.onAllNodes(hasTestTag("receipt-print") and isEnabled()).fetchSemanticsNodes().isNotEmpty() }
            }
            val requests = bank.paths.toList()
            compose.runOnIdle { now = 30 * 60_000L }
            if (openBeforeExpiry) compose.onNodeWithTag("receipt-print").performScrollTo().performClick()
            else compose.onNodeWithContentDescription("Ver comprobante").performClick()
            waitForText("La sesión del banco expiró. Vuelve a iniciar sesión.")
            compose.onNodeWithText("Cuenta del simulador").assertDoesNotExist()
            compose.onNodeWithText("Compra del simulador").assertDoesNotExist()
            compose.onNodeWithTag("receipt-preview").assertDoesNotExist()
            assertEquals(requests, bank.paths)
            assertTrue(guard.isOutstanding())
            assertTrue(bank.businessPosts.isEmpty())
        } finally { guard.acknowledgeReconciled() }
    }

    @Test fun expiredSessionWhenOpeningReceiptClosesPrivateHistoryAndKeepsMoneyGuard() = verifyReceiptExpiry(false)
    @Test fun expiredSessionWhenPrintingReceiptClosesPrivateHistoryAndKeepsMoneyGuard() = verifyReceiptExpiry(true)

    @Test fun accountCardOpensActionsAndOnlyHistoryActionFetchesTransactions() {
        val bank = FakeBank()
        launch(bank); signIn(); openFixtureHome(compose); waitForText("Cuenta del simulador")
        compose.onNodeWithTag("live-transfer-entry").assertDoesNotExist()
        compose.onNodeWithTag("live-payment-entry").assertDoesNotExist()
        compose.onNodeWithTag("live-scan-transfer").assertDoesNotExist()
        selectFixtureHomeAccount(compose, "Cuenta del simulador")
        compose.onNodeWithTag("home-account-details").assertExists()
        compose.onNodeWithTag("live-account-number").assertTextContains("•••• 3456")
        compose.onNodeWithTag("live-history").assertDoesNotExist()
        assertEquals(1, bank.paths.count { it.endsWith("account/searchTransactions") })
        compose.onNodeWithTag("home-receipts").performScrollTo().performClick()
        waitForText("1 visible · 1 cargado")
        scrollTo(hasText("Compra del simulador"))
        compose.onNodeWithText("Compra del simulador").assertIsDisplayed()
        backFixtureToHome(compose)
        compose.onNodeWithTag("home-account-details").assertExists()
        compose.onNodeWithTag("live-history").assertDoesNotExist()
        assertEquals(1, bank.paths.count { it.endsWith("account/searchTransactions") })
        backFixtureToHome(compose)
        compose.onNodeWithTag("bank-home").assertExists()
    }

    @Test fun homeMoreOpensExistingSettingsWithoutReadingActivity() {
        val bank = FakeBank()
        launch(bank); signIn(); openFixtureHome(compose); waitForText("Cuenta del simulador")
        compose.onNodeWithTag("bank-tab-more").performClick()
        compose.onNodeWithTag("live-settings").assertIsDisplayed().performClick()
        compose.onNodeWithTag("sms-assistance-switch").assertExists()
        compose.onNode(hasText("Volver") or hasContentDescription("Volver")).performClick()
        compose.onNodeWithTag("bank-tab-more").assertIsSelected()
        assertEquals(1, bank.paths.count { it.endsWith("account/searchTransactions") })
        assertTrue(bank.transferQuotes.isEmpty())
        assertTrue(bank.transferSubmissions.isEmpty())
    }

    @Test fun directAccountHistoryRetainsFiltersUntilRefresh() {
        val bank = FakeBank()
        launch(bank); signIn(); openFixtureHome(compose); waitForText("Cuenta del simulador")
        assertEquals(1, bank.paths.count { it.endsWith("account/searchTransactions") })
        openFixtureHistory(compose, "00123456")
        waitForText("1 visible · 1 cargado")
        compose.onNodeWithTag("live-history-search").performTextInput("unmatched")
        hideFixtureKeyboard(compose)
        compose.onNodeWithTag("live-history-OUT").performScrollTo().performClick()
        backFixtureToHome(compose)
        backFixtureToHome(compose)
        openFixtureHistory(compose, "00123456")
        compose.onNodeWithTag("live-history-search").assertTextContains("unmatched")
        compose.onNodeWithTag("live-history-OUT").assertIsSelected()
        assertEquals(1, bank.paths.count { it.endsWith("account/searchTransactions") })
        compose.onNodeWithTag("live-refresh").performClick()
        compose.waitUntil(10_000) { bank.paths.count { it.endsWith("account/searchTransactions") } == 2 }
        waitForText("0 visibles · 1 cargado")
        backFixtureToHome(compose)
        backFixtureToHome(compose)
        compose.onNodeWithTag("live-refresh").performClick()
        compose.waitUntil(10_000) { bank.paths.count { it.endsWith("summary/summary/accounts") } == 2 }
        openFixtureHistory(compose, "00123456")
        waitForText("1 visible · 1 cargado")
        assertEquals(3, bank.paths.count { it.endsWith("account/searchTransactions") })
        assertEquals("", compose.onNodeWithTag("live-history-search").fetchSemanticsNode().config[SemanticsProperties.EditableText].text)
    }

    @Test fun accountTransferPreselectsOnlyMatchingBankOfferedPayer() {
        val bank = FakeBank()
        launch(bank); signIn(); openFixtureHome(compose); waitForText("Cuenta del simulador")
        selectFixtureHomeAccount(compose, "Cuenta del simulador")
        compose.onNodeWithTag("live-home-transfer").performScrollTo().performClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("live-transfer-destination").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("live-transfer-source").assertDoesNotExist()
        assertTrue(bank.businessPosts.isEmpty())
    }

    private fun submitUnknownTransfer(bank: FakeBank, chooseSource: Boolean) {
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("live-transfer-destination").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Entre mis cuentas").performScrollTo().performClick()
        if (chooseSource) {
            compose.onNodeWithTag("live-transfer-source").performScrollTo().performClick()
            val payerSuffix = "•••• ${bank.reviewedAccount.takeLast(6)}"
            waitForText(payerSuffix)
            compose.onNodeWithText(payerSuffix, substring = true).performClick()
        } else compose.onNodeWithTag("live-transfer-source").assertDoesNotExist()
        compose.onNodeWithTag("live-transfer-destination").performScrollTo().performClick()
        compose.onNodeWithText("Destino de la prueba", substring = true).performClick()
        compose.onNodeWithTag("live-transfer-amount").performScrollTo().performTextInput("10.00")
        hideFixtureKeyboard(compose)
        compose.onNodeWithTag("live-transfer-next").performScrollTo().performClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("live-transfer-submit").fetchSemanticsNodes().isNotEmpty() }
        assertTrue(bank.transferSubmissions.isEmpty())
        assertEquals(bank.reviewedAccount.toLong(), bank.transferQuotes.single()["accountFrom"]!!.jsonPrimitive.long)
        compose.onNodeWithTag("live-transfer-submit").performScrollTo().performClick()
        waitForText("Resultado por confirmar")
        compose.onNodeWithText("Entendido").performClick()
        assertEquals(1, bank.transferSubmissions.size)
        assertEquals(bank.reviewedAccount.toLong(), bank.transferSubmissions.single()["transactionInfo"]!!.jsonObject["accountFrom"]!!.jsonPrimitive.long)
    }

    private fun verifyUnknownTransferHistoryNavigation(payer: UnknownPayer, scoped: Boolean = false,
        restoreOnOtherAccount: Boolean = false) {
        val guard = PersistentSubmissionGuard(InstrumentationRegistry.getInstrumentation().targetContext)
        guard.acknowledgeReconciled()
        try {
            val bank = FakeBank(unknownPayer = payer)
            launch(bank); signIn(); openFixtureHome(compose); waitForText("Cuenta del simulador")
            selectFixtureHomeAccount(compose, "Cuenta de origen")
            if (payer == UnknownPayer.AVAILABLE) {
                // Cache this account's history first: the uncertainty action must make a fresh read.
                openFixtureHistory(compose, "00876543")
                waitForText("1 visible · 1 cargado")
                backFixtureToHome(compose)
                backFixtureToHome(compose)
                assertEquals(listOf("00876543"), bank.historyAccounts.filter { it == "00876543" })
            }
            val previousHistory = bank.historyAccounts.toList()
            if (scoped) {
                selectFixtureHomeAccount(compose, "Cuenta de origen")
                compose.onNodeWithTag("live-home-transfer").performScrollTo().performClick()
            } else {
                scrollTo(hasTestTag("live-home-transfer"))
                compose.onNodeWithTag("live-home-transfer").performClick()
            }
            if (payer == UnknownPayer.UNAVAILABLE) {
                compose.waitUntil(10_000) { compose.onAllNodesWithTag("live-transfer-next").fetchSemanticsNodes().isNotEmpty() }
                compose.onNodeWithTag("live-transfer-source").assertDoesNotExist()
                compose.onNodeWithTag("live-transfer-next").performScrollTo().assertIsNotEnabled()
                assertTrue(bank.transferQuotes.isEmpty()); assertTrue(bank.transferSubmissions.isEmpty())
                assertFalse(guard.isOutstanding())
                return
            }
            submitUnknownTransfer(bank, chooseSource = false)
            assertTrue(guard.isOutstanding())
            if (restoreOnOtherAccount) {
                compose.onNodeWithContentDescription("Volver").assertIsDisplayed().performClick()
                selectFixtureHomeAccount(compose, "Cuenta del simulador")
                compose.onNodeWithTag("live-home-transfer").performScrollTo().performClick()
                waitForText("Resultado por confirmar")
                compose.onNodeWithText("Entendido").performClick()
                compose.onNodeWithTag("live-transfer-submit").assertDoesNotExist()
            }
            compose.onNodeWithText("Volver a mis cuentas y revisar").performScrollTo().performClick()
            if (payer == UnknownPayer.AVAILABLE && !restoreOnOtherAccount) {
                waitForText("1 visible · 1 cargado")
                compose.onNodeWithTag("live-history").assertExists()
                compose.onNodeWithText("Cuenta de origen").assertExists()
                assertEquals(listOf("00876543", "00876543"), bank.historyAccounts.filter { it == "00876543" })
            } else {
                compose.onNodeWithTag("bank-home").assertExists()
                compose.onNodeWithTag("live-history").assertDoesNotExist()
                assertEquals(previousHistory, bank.historyAccounts)
            }
            assertTrue(guard.isOutstanding())
            assertEquals(1, bank.transferQuotes.size)
            assertEquals(1, bank.transferSubmissions.size)
            assertEquals(1, bank.businessPosts.count { it.endsWith("submitTransaction") })
            assertEquals(1, bank.paths.count { it.endsWith("summary/summary/accounts") })
        } finally { guard.acknowledgeReconciled() }
    }

    @Test fun unknownTransferOpensFreshHistoryForExactReviewedPayer() = verifyUnknownTransferHistoryNavigation(UnknownPayer.AVAILABLE)
    @Test fun homeTransferWithUnavailablePayerCannotQuoteOrSubstituteFunding() = verifyUnknownTransferHistoryNavigation(UnknownPayer.UNAVAILABLE)
    @Test fun unknownTransferWithAmbiguousPayerReturnsAccountsWithoutSubstituteHistory() = verifyUnknownTransferHistoryNavigation(UnknownPayer.AMBIGUOUS)
    @Test fun unknownTransferWithAmbiguousScopedPayerReturnsAccountsWithoutSubstituteHistory() = verifyUnknownTransferHistoryNavigation(UnknownPayer.AMBIGUOUS, scoped = true)
    @Test fun restoredUnknownTransferFromAnotherAccountNeverSubstitutesHistory() = verifyUnknownTransferHistoryNavigation(UnknownPayer.AVAILABLE, restoreOnOtherAccount = true)

    private fun verifyUnknownBackInvalidatesCachedHistory(direct: Boolean) {
        val guard = PersistentSubmissionGuard(InstrumentationRegistry.getInstrumentation().targetContext)
        val freshHistory = CompletableDeferred<Unit>()
        guard.acknowledgeReconciled()
        try {
            val bank = FakeBank(unknownPayer = UnknownPayer.AVAILABLE)
            launch(bank); signIn(); openFixtureHome(compose); waitForText("Cuenta del simulador")
            openFixtureHistory(compose, "00876543")
            waitForText("1 visible · 1 cargado")
            backFixtureToHome(compose)
            compose.runOnIdle { bank.historyRead = freshHistory }
            compose.onNodeWithTag("live-home-transfer").performScrollTo().performClick()
            submitUnknownTransfer(bank, chooseSource = false)
            assertTrue(guard.isOutstanding())
            compose.onNodeWithContentDescription("Volver").assertIsDisplayed().performClick()
            waitForText("Hay una operación cuyo resultado debes comprobar.")
            compose.onNodeWithTag("live-history-reconcile").assertDoesNotExist()
            assertEquals(listOf("00876543"), bank.historyAccounts.filter { it == "00876543" })
            // Visiting B before returning to A also catches an old active snapshot being cached again.
            backFixtureToHome(compose)
            selectFixtureHomeAccount(compose, "Cuenta del simulador")
            backFixtureToHome(compose)
            if (direct) {
                openFixtureHistory(compose, "00876543")
            } else {
                selectFixtureHomeAccount(compose, "Cuenta de origen")
                compose.onNodeWithTag("home-receipts").performScrollTo().performClick()
            }
            compose.waitUntil(10_000) { bank.historyAccounts.count { it == "00876543" } == 2 }
            assertEquals(listOf("00876543", "00876543"), bank.historyAccounts.filter { it == "00876543" })
            compose.onNodeWithTag("live-history-reconcile").assertDoesNotExist()
            assertTrue(guard.isOutstanding())
            compose.runOnIdle { freshHistory.complete(Unit) }
            waitForText("1 visible · 1 cargado")
            scrollTo(hasTestTag("live-history-reconcile"))
            compose.onNodeWithTag("live-history-reconcile").performClick()
            compose.onNodeWithTag("live-history-reconcile-checked").assertIsOff().performClick()
            compose.onNodeWithTag("live-history-reconcile-confirm").assertIsEnabled()
            assertTrue(guard.isOutstanding())
            compose.onNodeWithText("Seguir revisando").performClick()
            assertTrue(guard.isOutstanding())
            assertEquals(1, bank.transferQuotes.size)
            assertEquals(1, bank.transferSubmissions.size)
            assertEquals(1, bank.businessPosts.count { it.endsWith("submitTransaction") })
        } finally { freshHistory.complete(Unit); guard.acknowledgeReconciled() }
    }

    @Test fun unknownBackInvalidatesDirectHistoryAfterAnotherAccountRoundTrip() = verifyUnknownBackInvalidatesCachedHistory(direct = true)
    @Test fun unknownBackInvalidatesDetailsHistoryAfterAnotherAccountRoundTrip() = verifyUnknownBackInvalidatesCachedHistory(direct = false)

    @Test fun unknownHistoryShortcutFailureCannotRestorePreOperationCache() {
        val guard = PersistentSubmissionGuard(InstrumentationRegistry.getInstrumentation().targetContext)
        val retryHistory = CompletableDeferred<Unit>()
        guard.acknowledgeReconciled()
        try {
            val bank = FakeBank(unknownPayer = UnknownPayer.AVAILABLE)
            launch(bank); signIn(); openFixtureHome(compose); waitForText("Cuenta del simulador")
            openFixtureHistory(compose, "00876543")
            waitForText("1 visible · 1 cargado")
            backFixtureToHome(compose)
            compose.onNodeWithTag("live-home-transfer").performScrollTo().performClick()
            submitUnknownTransfer(bank, chooseSource = false)
            compose.runOnIdle { bank.failHistory = true }
            compose.onNodeWithText("Volver a mis cuentas y revisar").performScrollTo().performClick()
            waitForText("FIXTURE_HISTORY_FAILED")
            compose.onNodeWithTag("live-read-error").assertExists()
            compose.onNodeWithTag("live-history-reconcile").assertDoesNotExist()
            compose.onNodeWithText("Compra del simulador").assertDoesNotExist()
            assertEquals(listOf("00876543", "00876543"), bank.historyAccounts.filter { it == "00876543" })
            assertTrue(guard.isOutstanding())
            backFixtureToHome(compose)
            backFixtureToHome(compose)
            compose.runOnIdle { bank.failHistory = false; bank.historyRead = retryHistory }
            openFixtureHistory(compose, "00876543")
            compose.waitUntil(10_000) { bank.historyAccounts.count { it == "00876543" } == 3 }
            assertEquals(listOf("00876543", "00876543", "00876543"), bank.historyAccounts.filter { it == "00876543" })
            compose.onNodeWithTag("live-history-reconcile").assertDoesNotExist()
            compose.onNodeWithText("Compra del simulador").assertDoesNotExist()
            assertTrue(guard.isOutstanding())
            compose.runOnIdle { retryHistory.complete(Unit) }
            waitForText("1 visible · 1 cargado")
            assertTrue(guard.isOutstanding())
            assertEquals(1, bank.transferQuotes.size)
            assertEquals(1, bank.transferSubmissions.size)
            assertEquals(1, bank.businessPosts.count { it.endsWith("submitTransaction") })
        } finally { retryHistory.complete(Unit); guard.acknowledgeReconciled() }
    }

    @Test fun acknowledgedUnknownTransferCannotReusePreOperationHistory() {
        val guard = PersistentSubmissionGuard(InstrumentationRegistry.getInstrumentation().targetContext)
        val freshHistory = CompletableDeferred<Unit>()
        guard.acknowledgeReconciled()
        try {
            val bank = FakeBank(unknownPayer = UnknownPayer.AVAILABLE)
            launch(bank); signIn(); openFixtureHome(compose); waitForText("Cuenta del simulador")
            openFixtureHistory(compose, "00876543")
            waitForText("1 visible · 1 cargado")
            backFixtureToHome(compose)
            compose.runOnIdle { bank.historyRead = freshHistory }
            compose.onNodeWithTag("live-home-transfer").performScrollTo().performClick()
            submitUnknownTransfer(bank, chooseSource = false)
            assertTrue(guard.isOutstanding())
            compose.onNodeWithTag("live-transfer-reconcile").performScrollTo().performClick()
            compose.onNodeWithTag("live-reconciliation-checked").assertIsOff()
            compose.onNodeWithTag("live-reconciliation-confirm").assertIsNotEnabled()
            compose.onNodeWithTag("live-reconciliation-checked").performClick()
            compose.onNodeWithTag("live-reconciliation-confirm").performClick()
            compose.waitUntil(10_000) { compose.onAllNodes(hasTestTag("live-transfer-amount") and isEnabled()).fetchSemanticsNodes().isNotEmpty() }
            assertFalse(guard.isOutstanding())
            assertEquals("", compose.onNodeWithTag("live-transfer-amount").fetchSemanticsNode().config[SemanticsProperties.EditableText].text)
            compose.onNodeWithContentDescription("Volver").assertIsDisplayed().performClick()
            compose.onNodeWithText("Hay una operación cuyo resultado debes comprobar.", substring = true).assertDoesNotExist()
            // Home resumes a fresh automatic read only after the marker is acknowledged.
            compose.waitUntil(10_000) { bank.historyAccounts.count { it == "00876543" } == 2 }
            compose.onNodeWithText("Compra del simulador").assertDoesNotExist()
            // Switching accounts cancels that pending read; it cannot restore old rows.
            backFixtureToHome(compose)
            selectFixtureHomeAccount(compose, "Cuenta del simulador")
            backFixtureToHome(compose)
            openFixtureHistory(compose, "00876543")
            compose.waitUntil(10_000) { bank.historyAccounts.count { it == "00876543" } == 3 }
            assertEquals(listOf("00876543", "00876543", "00876543"), bank.historyAccounts.filter { it == "00876543" })
            compose.onNodeWithText("Compra del simulador").assertDoesNotExist()
            compose.onNodeWithTag("live-history-reconcile").assertDoesNotExist()
            assertFalse(guard.isOutstanding())
            compose.runOnIdle { freshHistory.complete(Unit) }
            waitForText("1 visible · 1 cargado")
            assertFalse(guard.isOutstanding())
            assertEquals(1, bank.transferQuotes.size)
            assertEquals(1, bank.transferSubmissions.size)
            assertEquals(1, bank.businessPosts.count { it.endsWith("submitTransaction") })
        } finally { freshHistory.complete(Unit); guard.acknowledgeReconciled() }
    }

    @Test fun beneficiaryPreloadWaitsOnlyWhenPickerOpensAndSearchSelectsExactRecipient() {
        val gate = CompletableDeferred<Unit>()
        val bank = FakeBank(beneficiaryRead = gate)
        launch(bank); signIn(); openFixtureHome(compose); waitForText("Cuenta del simulador")
        compose.waitUntil(10_000) { bank.paths.any { it.endsWith("payee/getAccountsThirdPartyPayees") } }
        compose.onNodeWithText("Espera la respuesta del banco.").assertDoesNotExist()
        selectFixtureHomeAccount(compose, "Cuenta del simulador")
        compose.onNodeWithTag("live-home-transfer").performScrollTo().performClick()
        compose.onNodeWithText("Banco Santa Cruz", substring = false).performClick()
        compose.onNodeWithText("Espera la respuesta del banco.").assertDoesNotExist()
        compose.onNodeWithTag("live-transfer-destination").performScrollTo().performClick()
        waitForText("Cargando cuentas y destinatarios…")
        compose.onNodeWithTag("live-transfer-options-loading").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Espera la respuesta del banco.").assertDoesNotExist()
        assertEquals(1, bank.paths.count { it.endsWith("payee/getAccountsThirdPartyPayees") })
        assertTrue(bank.businessPosts.isEmpty())
        compose.runOnIdle { gate.complete(Unit) }
        waitForText("María Pérez")
        compose.onNodeWithText("El banco no devolvió cuentas o destinatarios disponibles", substring = true).assertDoesNotExist()
        val input = hasSetTextAction() and hasAnyAncestor(hasTestTag("live-transfer-destination"))
        compose.onNode(input).performTextInput("maria 7766 RD")
        compose.onNodeWithText("María Pérez").assertIsDisplayed()
        compose.onNodeWithText("Luis Gómez").assertDoesNotExist()
        compose.onNodeWithText("María Pérez").performClick()
        compose.onNode(input).assertTextContains("María Pérez")
        compose.onNodeWithText("Banco Santa Cruz · •••• 887766 · RD$").assertExists()
        assertEquals(1, bank.paths.count { it.endsWith("payee/getAccountsThirdPartyPayees") })
        assertTrue(bank.businessPosts.isEmpty())
    }

    @Test fun scannedOtherBankRecipientPrefillsBeneficiaryFormWithoutValidatingOrSavingAutomatically() {
        val bank = FakeBank()
        launch(bank); signIn(); openFixtureHome(compose); waitForText("Cuenta del simulador")
        selectFixtureHomeAccount(compose, "Cuenta del simulador")
        compose.onNodeWithTag("live-home-transfer").performScrollTo().performClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("live-transfer-scan").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("live-transfer-scan").performScrollTo().performClick()
        val payload = PaymentRecipientCode.encode(ScannedRecipient("0000123456", BeneficiaryKind.OTHER_BANK,
            "Otro banco dominicano", Currency.USD, "Persona del simulador", false))
        compose.onNodeWithTag("recipient-scan-manual").performScrollTo().performClick()
        compose.onNodeWithTag("recipient-scan-text").performTextInput(payload)
        compose.onNodeWithTag("recipient-scan-read").performScrollTo().performClick()
        compose.onNodeWithTag("recipient-scan-continue").performScrollTo().performClick()
        waitForText("Validar destinatario")
        compose.onNodeWithTag("live-beneficiaries-number").assertTextContains("0000123456")
        compose.onNodeWithText("Otros bancos").assertIsSelected()
        waitForText("Otro banco dominicano")
        compose.onNode(hasText("Otro banco dominicano", substring = true) and hasAnyAncestor(hasTestTag("live-beneficiaries-bank"))).assertExists()
        assertTrue(bank.businessPosts.isEmpty())
        assertEquals(0, bank.beneficiaryWrites)
    }

    @Test fun bankBeneficiaryDeletionRequiresReviewAndFinalConfirmationThenReloadsList() {
        val bank = FakeBank()
        launch(bank); signIn(); openFixtureHome(compose); waitForText("Cuenta del simulador")
        compose.onNodeWithTag("bank-tab-more").performClick()
        compose.onNodeWithTag("live-beneficiaries-entry").performScrollTo().performClick()
        waitForText("Rosa del simulador")
        assertEquals(0, bank.beneficiaryWrites)
        compose.onNodeWithTag("live-beneficiaries-delete-entry-0").performScrollTo().performClick()
        waitForText("Eliminar beneficiario del banco")
        assertEquals(0, bank.beneficiaryWrites)
        compose.onNodeWithTag("live-beneficiaries-delete").performScrollTo().performClick()
        assertEquals(0, bank.beneficiaryWrites)
        compose.onNodeWithTag("live-beneficiaries-confirm").performClick()
        compose.waitUntil(10_000) { bank.beneficiaryWrites == 1 }
        assertTrue(bank.beneficiaryDeleted)
    }
}
