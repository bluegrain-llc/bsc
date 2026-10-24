package com.santacruz.modern

import android.content.res.Configuration
import androidx.activity.ComponentActivity
import androidx.compose.runtime.*
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.autofill.AutofillTree
import androidx.compose.ui.platform.LocalAutofillTree
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.santacruz.modern.i18n.LocalAppLocale
import com.santacruz.modern.network.*
import com.santacruz.modern.security.*
import com.santacruz.modern.ui.*
import java.net.URI
import java.util.Locale
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.math.abs
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

/** Capture-only current token journeys. No real bank, browser, credentials or persistent seed. */
@OptIn(ExperimentalComposeUiApi::class)
class ShowcaseTokenChapterTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private lateinit var autofillTree: AutofillTree
    private var proofLaunches = 0

    private class TokenChapterStore : TokenStore {
        @Volatile var value: TokenRecord? = null
        override fun read() = value
        override fun write(record: TokenRecord) { value = record }
        override fun clear() { value = null }
    }

    private class TokenChapterSavedAccess : SavedLogin {
        override fun available() = false
        override fun hasSavedCredentials() = false
        override fun save(credentials: BankCredentials, onSaved: () -> Unit, onError: (CharSequence) -> Unit) =
            error("Token capture must not save credentials")
        override fun unlock(onCredentials: (BankCredentials) -> Unit, onError: (CharSequence) -> Unit) =
            error("Token capture must not unlock saved access")
        override fun forget() = Unit
        override fun cancel() = Unit
    }

    private class TokenChapterBank(private val smsChallenge: Boolean = false) : BankTransport {
        val requests = CopyOnWriteArrayList<BankRequest>()
        val unexpected = CopyOnWriteArrayList<String>()
        @Volatile var approved = false

        fun count(route: String) = requests.count { URI(it.url).path.endsWith("/$route") }

        override suspend fun execute(request: BankRequest): BankHttpResponse {
            requests += request
            val path = URI(request.url).path
            val body = when (request.method to path) {
                "POST" to "/auth/api/auth/initAnonymous" ->
                    """{"Code":"0000","Data":{"Token":"fictional-token-public","SessionTimeout":30}}"""
                "POST" to "/auth/api/auth/init/" ->
                    """{"Code":"0000","Data":{"Token":"fictional-token-private","isDeviceSecure":true,"customerId":"fictional-token-owner","IsPersonalUser":true,"SessionTimeout":30}}"""
                "GET" to "${BankProtocol.API}summary/summary/accounts" ->
                    """[{"accountNumber":"00123456","alias":"Cuenta ficticia de Token","accountCurrency":"DOP","accountType":"SAVINGS","availableBalance":"1500.25"}]"""
                "POST" to "${BankProtocol.API}cab/creditcardsforactivateblock" -> """{"CreditCards":[]}"""
                "GET" to "${BankProtocol.API}cab/getVisaCreditCards" -> "[]"
                "GET" to "${BankProtocol.API}digitalWallet/getCardListNonUI" -> """{"Code":"0000","Data":[]}"""
                "GET" to "${BankProtocol.API}payee/getMyAccountsPayees",
                "GET" to "${BankProtocol.API}payee/getAccountsThirdPartyPayees",
                "GET" to "${BankProtocol.API}payee/getInterbankingPayees" ->
                    """{"Accounts":[{"number":"00123456","currency":"DOP","alias":"Cuenta ficticia de Token","typeShortName":"SAVINGS","availableBalance":"1500.25"}],"Payees":[]}"""
                "GET" to "${BankProtocol.API}customer/getTemplateContractFilled" ->
                    buildJsonObject { put("Contract", CONTRACT) }.toString()
                "GET" to "${BankProtocol.API}customer/GetCustomerAllowedMedias" ->
                    """{"Medias":[{"ShortName":"SMS","Label":"SMS ficticio","ContactInfos":[]}]}"""
                "POST" to "${BankProtocol.API}device/TOTPEnroll" -> {
                    val data = BankProtocol.json.parseToJsonElement(requireNotNull(request.body)).jsonObject
                    check(data["contractSigned"]?.jsonPrimitive?.boolean == true)
                    check(data["deviceId"]?.jsonPrimitive?.content == "fictional-token-device")
                    if (smsChallenge && count("TOTPEnroll") == 1) {
                        check(data["challenge"] == null)
                        """{"Code":"SEC-0001","Message":"Verifica esta activación ficticia","Data":{"__type":"SMS","__challengeId":"fictional-token-sms","__challengeContent":"Código enviado al teléfono ficticio"}}"""
                    } else {
                        check(count("TOTPEnroll") == if (smsChallenge) 2 else 1)
                        if (smsChallenge) {
                            val challenge = data["challenge"]!!.jsonObject
                            check(challenge["__challengeId"]?.jsonPrimitive?.content == "fictional-token-sms")
                            check(challenge["__answerChallengeId"]?.jsonPrimitive?.content == "042719")
                        }
                        """{"secretB32":"GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ","totpId":"fictional-token-enrollment","requiresLiveProof":true,"liveProofLink":"https://verify.bank.example/fictional-token"}"""
                    }
                }
                "POST" to "${BankProtocol.API}live-proof/oneSpan/checkLiveProofStatus" ->
                    if (approved) """{"Code":"200"}"""
                    else """{"Code":"204","KeepChecking":false,"Message":"Verificación ficticia pendiente de aprobación"}"""
                "POST" to "${BankProtocol.API}device/TOTPEnrollmentConfirm" -> {
                    check(approved && count("TOTPEnrollmentConfirm") == 1)
                    """{"Code":"0000","Data":{}}"""
                }
                "POST" to "${BankProtocol.API}device/TOTPDisable" -> {
                    check(count("TOTPDisable") == 1)
                    """{"Code":"0000","Data":{}}"""
                }
                else -> {
                    unexpected += "${request.method} $path"
                    error("Unexpected token capture route: ${request.method} $path")
                }
            }
            return BankHttpResponse(200, body)
        }

        private companion object {
            // Long enough to exercise the real read-to-end gate; plainly fictional bank text.
            val CONTRACT = "<h2>Contrato bancario ficticio de Token BSC</h2>" +
                (1..4).joinToString("") { number ->
                    "<p>Cláusula ficticia $number. El banco revisa esta solicitud de activación. " +
                        "Solo su aprobación confirma el resultado; volver del navegador no lo confirma.</p>"
                } + "<p>Fin del contrato ficticio.</p>"
        }
    }

    @Composable
    private fun TokenChapterSpanishFixture(content: @Composable () -> Unit) {
        autofillTree = LocalAutofillTree.current
        val host = LocalContext.current
        val locale = remember { Locale.forLanguageTag("es") }
        val configuration = remember(host) { Configuration(host.resources.configuration).apply { setLocale(locale) } }
        val resources = remember(host) { host.createConfigurationContext(configuration).resources }
        val context = remember(host) {
            object : android.content.ContextWrapper(host) {
                override fun getResources() = resources
                override fun getAssets() = resources.assets
            }
        }
        CompositionLocalProvider(
            LocalContext provides context,
            LocalConfiguration provides configuration,
            LocalAppLocale provides locale,
            LocalTokenProofLauncher provides { url ->
                check(url == "https://verify.bank.example/fictional-token")
                proofLaunches++
                ShowcasePacing.log(JSONObject().put("type", "fixture-callback")
                    .put("method", "intercepted fictional identity-page launch; browser not shown"))
            },
        ) { SantaCruzTheme(content = content) }
    }

    private fun waitFor(tag: String) = compose.waitUntil(10_000) {
        compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    }

    private fun fixtureClient(bank: TokenChapterBank, store: TokenChapterStore) =
        MobileBankClient(
            ClientSigningConfiguration("fictional-token-app", "fictional-token-secret"),
            DeviceIdentity("fictional-token-device", "Pixel", "Google", "Android", "15"), bank,
            tokenRecoveryMarker = { store.read()?.let { it.localId to it.phase } },
        )

    private fun launchAccounts(bank: TokenChapterBank, store: TokenChapterStore) {
        val client = fixtureClient(bank, store)
        val saved = TokenChapterSavedAccess()
        compose.setContent { TokenChapterSpanishFixture {
            LiveBankScreen(onExit = {}, clientFactory = { client }, savedLoginFactory = { saved },
                tokenStoreFactory = { store })
        } }
        // Capture lifecycle keeps these actual login controls outside exported footage.
        openFixtureLogin(compose)
        compose.onNodeWithTag("live-username").showcaseTextInput("fictional-token-user")
        compose.onNodeWithTag("live-password").showcaseTextInput("fictional-token-password")
        hideFixtureKeyboard(compose)
        compose.onNodeWithTag("live-login").performScrollTo().showcaseClick()
        waitFor("live-accounts")
        compose.waitUntil(10_000) {
            compose.onAllNodesWithText("Cuenta ficticia de Token").fetchSemanticsNodes().isNotEmpty() &&
                listOf("creditcardsforactivateblock", "getVisaCreditCards", "getCardListNonUI",
                    "getMyAccountsPayees", "getAccountsThirdPartyPayees", "getInterbankingPayees")
                    .all { bank.count(it) == 1 }
        }
        compose.waitForIdle()
    }

    private fun readable(node: SemanticsNodeInteraction): Boolean {
        if (!node.isDisplayed()) return false
        val clipped = node.getBoundsInRoot()
        val full = node.getUnclippedBoundsInRoot()
        return abs(clipped.left.value - full.left.value) <= 1f &&
            abs(clipped.top.value - full.top.value) <= 1f &&
            abs(clipped.right.value - full.right.value) <= 1f &&
            abs(clipped.bottom.value - full.bottom.value) <= 1f
    }

    private fun reveal(tag: String, scroller: SemanticsNodeInteraction) {
        repeat(6) {
            if (readable(compose.onNodeWithTag(tag))) return
            scroller.showcaseSwipe(up = true)
        }
        assertTrue("Token capture control must be fully visible: $tag", readable(compose.onNodeWithTag(tag)))
    }

    private fun tokenPageWith(tag: String) =
        compose.onNode(hasScrollAction() and hasAnyDescendant(hasTestTag(tag)))

    private fun assertNoCodeViewer() {
        compose.onNodeWithTag("native-token-code").assertDoesNotExist()
        compose.onNodeWithTag("native-token-copy").assertDoesNotExist()
        compose.onNodeWithTag("native-token-unlock").assertDoesNotExist()
    }

    private fun readAndAcceptContract(bank: TokenChapterBank, beat: String, fromHome: Boolean = true) {
        if (fromHome) compose.onNodeWithTag("token-bsc-help").assertIsDisplayed().showcaseClick()
        waitFor("native-token-contract-text")
        assertEquals(1, bank.count("getTemplateContractFilled"))
        assertEquals(0, bank.count("TOTPEnroll"))
        compose.onNodeWithTag("native-token-consent").assertDoesNotExist()
        compose.onNodeWithTag("native-token-read-contract").assertDoesNotExist()
        compose.onNodeWithTag("native-token-enroll").assertIsNotEnabled()
        val page = tokenPageWith("native-token-enroll")
        reveal("native-token-contract-scroll", page)
        showcaseBeat("$beat-bank-contract", 10_000)
        val contract = compose.onNodeWithTag("native-token-contract-scroll")
        fun endReached(): Boolean {
            val range = contract.fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange]
            return range.value() >= range.maxValue() - 0.5f
        }
        repeat(10) { if (!endReached()) contract.showcaseSwipe(up = true) }
        assertTrue("Actual contract scroll must reach its end before agreement", endReached())
        compose.onNodeWithText("Fin del contrato ficticio.", substring = true).assertExists()
        reveal("native-token-enroll", page)
        compose.onNodeWithTag("native-token-enroll").assertIsEnabled().assertIsDisplayed()
        compose.onAllNodes(isToggleable()).assertCountEquals(0)
        assertEquals(0, bank.count("TOTPEnroll"))
        showcaseBeat("$beat-contract-and-encrypted-storage-consent", 10_000)
        compose.onNodeWithTag("native-token-enroll").showcaseClick()
    }

    @Test fun contractEndAndBankProofPrecedeActivatedCompletion() {
        val bank = TokenChapterBank()
        val store = TokenChapterStore()
        launchAccounts(bank, store)
        showcaseBeat("token-01-authenticated-setup-entry", 3500)
        readAndAcceptContract(bank, beat = "token-01")
        waitFor("native-token-proof")
        assertEquals(TokenPhase.PROOF, store.value!!.phase)
        assertEquals(1, bank.count("TOTPEnroll"))
        assertEquals(1, proofLaunches)
        assertNoCodeViewer()
        reveal("native-token-check-proof", tokenPageWith("native-token-check-proof"))
        showcaseBeat("token-01-bank-identity-proof-pending", 8000)
        compose.onNodeWithTag("native-token-check-proof").showcaseClick()
        waitFor("native-token-proof-paused")
        compose.onNodeWithTag("native-token-proof-message")
            .assertTextEquals("Verificación ficticia pendiente de aprobación")
        assertEquals(0, bank.count("TOTPEnrollmentConfirm"))
        compose.onNodeWithTag("native-token-active").assertDoesNotExist()
        compose.runOnIdle { bank.approved = true }
        ShowcasePacing.log(JSONObject().put("type", "fixture-callback")
            .put("method", "fictional bank proof status changes to approved; explicit check follows"))
        compose.onNodeWithTag("native-token-check-proof").showcaseClick()
        waitFor("native-token-active")
        assertEquals(TokenPhase.ACTIVE, store.value!!.phase)
        assertEquals(1, bank.count("TOTPEnrollmentConfirm"))
        assertEquals(1, bank.count("TOTPEnroll"))
        assertEquals(0, bank.count("TOTPDisable"))
        assertEquals(1, proofLaunches)
        compose.onNodeWithTag("native-token-active").assertTextEquals("Token BSC activado")
        compose.onNodeWithTag("native-token-disable").assertDoesNotExist()
        assertNoCodeViewer()
        reveal("native-token-done", tokenPageWith("native-token-done"))
        showcaseBeat("token-01-activated-completion", 8000)
        compose.onNodeWithTag("native-token-done").showcaseClick()
        waitFor("live-accounts")
        compose.waitUntil(5000) { compose.onAllNodesWithTag("token-bsc-notice").fetchSemanticsNodes().isEmpty() }
        compose.onNodeWithTag("token-bsc-help").assertDoesNotExist()
        compose.onNodeWithTag("native-token-contract-text").assertDoesNotExist()
        assertTrue(bank.unexpected.isEmpty())
        showcaseBeat("token-01-normal-banking-after-activation", 8000)
    }

    @Test fun settingsStatusAndExplicitRevocationShowRevokedCompletion() {
        val bank = TokenChapterBank()
        val store = TokenChapterStore().apply {
            value = TokenRecord(TokenAccount("fictional-token-user", "fictional-token-owner", "fictional-token-device"),
                TokenPhase.ACTIVE, TotpParameters("GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ"), JsonPrimitive("fictional-token-enrollment"))
        }
        launchAccounts(bank, store)
        compose.onNodeWithTag("token-bsc-notice").assertDoesNotExist()
        compose.onNodeWithTag("token-bsc-help").assertDoesNotExist()
        showcaseBeat("token-02-active-token-hidden-on-home", 3500)
        compose.onNodeWithTag("live-more-actions").showcaseClick()
        compose.onNodeWithTag("live-settings").showcaseClick()
        waitFor("token-settings-active")
        compose.onNodeWithTag("token-settings-active").assertIsDisplayed()
        compose.onNodeWithTag("token-settings-revoke").assertIsDisplayed()
        assertNoCodeViewer()
        showcaseBeat("token-02-active-status-in-settings", 8000)
        compose.onNodeWithTag("token-settings-revoke").showcaseClick()
        waitFor("native-token-disable-confirm")
        assertEquals(0, bank.count("TOTPDisable"))
        showcaseBeat("token-02-revocation-can-be-cancelled", 8000)
        compose.onNodeWithText("Cancelar").showcaseClick()
        assertEquals(TokenPhase.ACTIVE, store.value!!.phase)
        assertEquals(0, bank.count("TOTPDisable"))
        reveal("native-token-disable", tokenPageWith("native-token-disable"))
        compose.onNodeWithTag("native-token-disable").showcaseClick()
        waitFor("native-token-disable-confirm")
        assertEquals(0, bank.count("TOTPDisable"))
        compose.onNodeWithTag("native-token-disable-confirm").showcaseClick()
        waitFor("native-token-revoked")
        assertNull(store.value)
        assertEquals(1, bank.count("TOTPDisable"))
        assertEquals(0, bank.count("TOTPEnroll"))
        assertEquals(0, bank.count("getTemplateContractFilled"))
        assertNoCodeViewer()
        compose.onNodeWithTag("native-token-enroll").assertDoesNotExist()
        reveal("native-token-done", tokenPageWith("native-token-done"))
        showcaseBeat("token-02-revoked-completion", 8000)
        compose.onNodeWithTag("native-token-done").showcaseClick()
        waitFor("token-settings-inactive")
        compose.onNodeWithTag("token-settings-inactive").assertIsDisplayed()
        compose.onNodeWithTag("native-token-contract-text").assertDoesNotExist()
        assertTrue(bank.unexpected.isEmpty())
        showcaseBeat("token-02-return-to-settings", 8000)
    }

    @Test fun enrollmentKeyboardSmsAutofillWaitsForExplicitVerifyAndProof() {
        val bank = TokenChapterBank(smsChallenge = true)
        val store = TokenChapterStore()
        val client = fixtureClient(bank, store)
        // Direct feature entry keeps the actual AutofillTree in this root. A token-management
        // Dialog in LiveBankScreen has its own Android view/root; do not fill the account tree.
        runBlocking { client.login("fictional-token-user", "fictional-token-password") }
        compose.setContent { TokenChapterSpanishFixture { NativeTokenScreen(client, {}, store) } }
        waitFor("native-token-contract-text")
        showcaseBeat("token-03-separate-fictional-enrollment", 3500)
        readAndAcceptContract(bank, beat = "token-03", fromHome = false)
        waitFor("native-token-answer")
        compose.waitUntil(10_000) { autofillTree.children.size == 1 }
        reveal("native-token-answer-submit", tokenPageWith("native-token-answer-submit"))
        compose.onNodeWithTag("native-token-answer").assertIsDisplayed()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString("")))
        compose.onNodeWithTag("native-token-answer-submit").assertIsNotEnabled()
        assertEquals(TokenPhase.CHALLENGE, store.value!!.phase)
        assertEquals(1, bank.count("TOTPEnroll"))
        showcaseBeforeSms()
        compose.runOnIdle { autofillTree.children.values.single().onFill!!("042719") }
        compose.waitForIdle()
        showcaseAfterSms()
        compose.onNodeWithTag("native-token-answer")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString("••••••")))
        assertEquals("Keyboard autofill must not replay enrollment", 1, bank.count("TOTPEnroll"))
        assertEquals(0, bank.count("TOTPEnrollmentConfirm"))
        assertEquals(0, bank.count("askToken")) // Direct SMS was already delivered by the fixture bank.
        assertEquals(0, proofLaunches)
        compose.onNodeWithTag("native-token-answer-submit").assertIsEnabled().showcaseClick()
        waitFor("native-token-proof")
        assertEquals(2, bank.count("TOTPEnroll"))
        assertEquals(0, bank.count("TOTPEnrollmentConfirm"))
        assertEquals(0, bank.count("TOTPDisable"))
        assertEquals(TokenPhase.PROOF, store.value!!.phase)
        assertEquals(1, proofLaunches)
        compose.onNodeWithTag("native-token-active").assertDoesNotExist()
        assertNoCodeViewer()
        reveal("native-token-check-proof", tokenPageWith("native-token-check-proof"))
        assertTrue(bank.unexpected.isEmpty())
        showcaseBeat("token-03-proof-still-required-not-activated", 8000)
    }
}
