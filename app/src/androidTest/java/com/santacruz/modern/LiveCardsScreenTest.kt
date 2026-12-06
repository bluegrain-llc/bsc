package com.santacruz.modern

import android.Manifest
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assume.assumeTrue
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.santacruz.modern.network.*
import com.santacruz.modern.security.*
import com.santacruz.modern.ui.*
import kotlinx.serialization.json.*
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/** Fictitious transport only; these tests never pay or change an owner's card. */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class, ExperimentalTestApi::class,
    ExperimentalCoroutinesApi::class)
class LiveCardsScreenTest {
    private lateinit var autofillTree: androidx.compose.ui.autofill.AutofillTree
    private val effectDispatcher = StandardTestDispatcher()
    // Queue resumptions for the Compose main clock instead of recomposing on an IO completion thread.
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>(
        effectContext = effectDispatcher
    )
    @Suppress("DEPRECATION")
    @Before fun useSpanishFixtureLocale() {
        // Compose 1.7's idler pumps frames but misses queued work without a frame awaiter,
        // such as lazy-list scrolling. Espresso polls this resource on the Android main thread.
        compose.registerIdlingResource(object : IdlingResource {
            override val isIdleNow: Boolean
                get() {
                    effectDispatcher.scheduler.runCurrent()
                    return true
                }
        })
        // These fixtures assert Spanish copy; do not inherit another suite's locale.
        compose.runOnUiThread {
            for (context in listOf(compose.activity, InstrumentationRegistry.getInstrumentation().targetContext)) {
                val configuration = android.content.res.Configuration(context.resources.configuration)
                configuration.setLocale(java.util.Locale.forLanguageTag("es-DO"))
                context.resources.updateConfiguration(configuration, context.resources.displayMetrics)
            }
        }
    }
    private class FakeBank(var failCards: Boolean = false, val visaEnabled: Boolean = false, val cardGate: CompletableDeferred<Unit>? = null,
        val catalogueGate: CompletableDeferred<Unit>? = null, val detailsGate: CompletableDeferred<Unit>? = null,
        val failAllCards: Boolean = false, val failDetails: Boolean = false,
        val numericPaymentProduct: Boolean = false) : BankTransport {
        private val creditNumber = if (numericPaymentProduct) "554433" else "card-profile"
        val paths = mutableListOf<String>()
        val cardBodies = mutableListOf<JsonObject>()
        val quotes = mutableListOf<JsonObject>()
        var blocked = false
        var failCardHistory = false
        var historyDescription = "Consumo ficticio"
        override suspend fun execute(request: BankRequest): BankHttpResponse {
            val path = java.net.URI(request.url).path
            paths += path
            if (path.endsWith("cab/creditcardsforactivateblock")) catalogueGate?.await()
            if (path.endsWith("summary/summary/account/detail/$creditNumber")) detailsGate?.await()
            fun ok(data: String) = BankHttpResponse(200, data)
            return when {
                failAllCards && (path.endsWith("creditcardsforactivateblock") || path.endsWith("getVisaCreditCards") || path.endsWith("getCardListNonUI")) -> BankHttpResponse(500, """{"Code":"CARD_UNAVAILABLE","Message":"Tarjetas no disponibles"}""")
                failDetails && path.endsWith("summary/summary/account/detail/$creditNumber") -> BankHttpResponse(500, """{"Code":"CARD_UNAVAILABLE","Message":"Detalles no disponibles"}""")
                path.endsWith("initAnonymous") -> ok("""{"Code":"0000","Data":{"Token":"fictional-anonymous"}}""")
                path.endsWith("/auth/api/auth/init/") -> ok("""{"Code":"0000","Data":{"Token":"fictional-private","isDeviceSecure":true,"SessionTimeout":30}}""")
                path.endsWith("summary/summary/accounts") -> ok("""[{"accountNumber":"00123456","accountId":"deposit-id","accountType":"SAVINGS","alias":"Ahorros ficticios","accountCurrency":"DOP","availableBalance":1500.25},{"accountNumber":"$creditNumber","accountId":"credit-id","cardId":"credit-plastic","accountType":"CREDITCARD","alias":"Crédito ficticio","accountCurrency":"DOP","maskedNumber":"****1122","availableBalance":9000,"currentBalance":1000}]""")
                path.endsWith("cab/creditcardsforloststolen") -> ok("""{"CreditCards":[]}""")
                path.endsWith("cab/creditcardsforactivateblock") && failCards -> BankHttpResponse(500, """{"Code":"CARD_UNAVAILABLE","Message":"Tarjetas no disponibles"}""")
                path.endsWith("cab/creditcardsforactivateblock") -> ok("""{"CreditCards":[{"id":"unlinked","number":"4000000000007788","currency":"DOP","status":"ACTIVA"}]}""")
                path.endsWith("cab/getVisaCreditCards") -> ok(if (visaEnabled) """[{"AccountId":"visa-physical","MaskedNumber":"****3344","BrandName":"Visa","status":"ACTIVA"}]""" else "[]")
                path.endsWith("cab/getGlobalControlByCard") -> ok("""[{"ControlName":"TCT_GLOBAL","ControlDescription":"Usos de tarjeta","ShouldDeclineAll":$blocked,"HasSubFunctions":false}]""")
                path.endsWith("cab/changeCreditCardControl") -> {
                    val body = BankProtocol.json.parseToJsonElement(request.body!!).jsonObject
                    cardBodies += body
                    cardGate?.await()
                    if (!body.containsKey("challenge")) ok("""{"Code":"SEC-0001","Message":"&lt;p&gt;Verifica el cambio&lt;/p&gt;","Data":{"__type":"SMS","__challengeId":"fictional-challenge","opaque":"preserve"}}""")
                    else { blocked = true; ok("""{"Code":"0000","Data":{}}""") }
                }
                path.endsWith("digitalWallet/getCardListNonUI") -> ok("""{"Code":"0000","Data":[{"cardId":"debit-1","cardHolderName":"ANA EJEMPLO","cardNumber":"4111111111111111","accountId":"deposit-id","plasticType":"DEBIT","maskedNumber":"****1111","brandName":"Visa","status":"ACTIVA"},{"cardId":"debit-2","accountId":"deposit-id","plasticType":"DEBIT","maskedNumber":"****5678","brandName":"Visa","status":"ACTIVA"},{"cardId":"debit-3","accountId":"deposit-id","plasticType":"DEBIT","maskedNumber":"****9012","brandName":"Visa","status":"BLOQUEADA"},{"cardId":"credit-plastic","accountId":"credit-id","plasticType":"CREDIT","maskedNumber":"****1122","brandName":"Visa","status":"ACTIVA"}]}""")
                path.endsWith("summary/summary/account/detail/$creditNumber") -> ok("""{"Summary":{"currentBalance":1000,"availableBalance":9000,"minPayment":100,"paymentDate":"2026-11-01"}}""")
                path.endsWith("getPayTaxInfo") -> ok("""{"Accounts":[],"Companies":[]}""")
                path.endsWith("payee/getCreditCardPayees") -> ok("""{"Accounts":[{"number":"00123456","currency":"DOP","typeShortName":"SAVINGS","alias":"Origen ficticio"}],"Payees":[{"number":"another-card","currency":"DOP","typeShortName":"CREDIT_CARD","maskedNumber":"****1122"},{"number":"$creditNumber","currency":"DOP","typeShortName":"CREDIT_CARD","maskedNumber":"****1122","alias":"Tarjeta correcta"}]}""")
                path.endsWith("payee/getCreditCardBalance") -> ok("""{"currency":"DOP","currentBalance":1000,"minPayment":100,"activateCurrentBalance":true,"activateMinPayment":true}""")
                path.endsWith("account/getRecentTransactions") && failCardHistory -> BankHttpResponse(500,
                    """{"Code":"CARD_HISTORY_FAILED","Message":"Movimientos ficticios no disponibles"}""")
                path.endsWith("account/getRecentTransactions") -> ok("""{"maxResults":1,"transactions":[{"postedDate":"2026-10-14T00:00:00Z","description":"$historyDescription","type":"DEBIT","amount":25,"referenceNumber":"FAKE-CARD"}]}""")
                path.endsWith("getStatementDates") || path.endsWith("getCreditCardStatementDates") -> ok("[]")
                path.endsWith("payments/checkTransaction") -> {
                    val body = BankProtocol.json.parseToJsonElement(request.body!!).jsonObject
                    quotes += body
                    ok(JsonObject(body + buildJsonObject {
                        put("currencyFrom", "DOP"); put("currencyTo", "DOP")
                        put("commissionAmount", 0); put("electronicTaxAmount", 0); put("electronicTaxPercent", 0)
                        put("taxAmountFrom", 0); put("taxAmountTo", 0); put("exchangeRate", 1)
                        if (numericPaymentProduct) put("payeeMaskedNumber", "5555444433331122")
                    }).toString())
                }
                path.endsWith("home/signOut") -> ok("null")
                else -> error("Unexpected fictitious route $path")
            }
        }
    }
    private class NoSavedLogin : SavedLogin {
        override fun available() = false
        override fun hasSavedCredentials() = false
        override fun forget() = Unit
        override fun unlock(onCredentials: (BankCredentials) -> Unit, onError: (CharSequence) -> Unit) { onError("No saved fictitious access") }
        override fun save(credentials: BankCredentials, onSaved: () -> Unit, onError: (CharSequence) -> Unit) { onError("No fictitious storage") }
        override fun cancel() = Unit
    }
    private fun launch(bank: FakeBank) {
        val client = MobileBankClient(ClientSigningConfiguration("fictional-app", "fictional-secret"), DeviceIdentity("fictional-device", "Pixel", "Google", "Android"), bank)
        compose.setContent { autofillTree = androidx.compose.ui.platform.LocalAutofillTree.current; SantaCruzTheme { LiveBankScreen({}, { client }, { NoSavedLogin() }) } }
        openFixtureLogin(compose)
        compose.onNodeWithTag("live-username").performTextInput("fictional-user")
        compose.onNodeWithTag("live-password").performTextInput("fictional-password")
        hideFixtureKeyboard(compose)
        compose.onNodeWithTag("live-login").performScrollTo().assertIsDisplayed().performClick()
        openFixtureCatalogue(compose)
        try { compose.waitUntil(10_000) { compose.onAllNodesWithTag("bank-home").fetchSemanticsNodes().isNotEmpty() && compose.onAllNodesWithTag("live-login-dialog").fetchSemanticsNodes().isEmpty() } }
        catch (error: androidx.compose.ui.test.ComposeTimeoutException) { throw AssertionError("Fake paths: ${bank.paths}\n${compose.onAllNodes(isRoot()).fetchSemanticsNodes().size} UI roots", error) }
    }
    private fun scroll(matcher: SemanticsMatcher) {
        if (compose.onAllNodes(matcher).fetchSemanticsNodes().isEmpty() &&
            compose.onAllNodesWithTag("bank-home").fetchSemanticsNodes().isNotEmpty()) openFixtureCatalogue(compose)
        if (compose.onAllNodesWithTag("home-catalogue").fetchSemanticsNodes().isEmpty())
            compose.onNode(hasScrollToIndexAction()).performScrollToNode(matcher)
        compose.onNode(matcher).performScrollTo()
    }
    private fun back() { compose.onNodeWithContentDescription("Volver").performClick() }
    @Test fun cardServicesExplainUnavailabilityWithoutAdministrationRequests() {
        val bank = FakeBank(); launch(bank)
        val preview = cardPreviewTag("card:debit-1")
        scroll(hasTestTag(preview)); compose.onNodeWithTag(preview).performClick()
        compose.onNodeWithTag("live-card-details").assertExists()
        compose.onNodeWithText("4111111111111111", substring = true).assertDoesNotExist()
        scroll(hasTestTag("live-card-reveal")); compose.onNodeWithTag("live-card-reveal").performClick()
        scroll(hasTestTag("live-card-copy-id")); compose.onNodeWithTag("live-card-copy-id").performClick()
        compose.runOnIdle {
            val clipboard = compose.activity.getSystemService(android.content.ClipboardManager::class.java)
            assertEquals("debit-1", clipboard.primaryClip?.getItemAt(0)?.text?.toString())
        }
        compose.onNodeWithText("ANA EJEMPLO").assertExists()
        compose.onNodeWithText("4111111111111111", substring = true).assertDoesNotExist()
        compose.onAllNodesWithText("•••• 1111").assertCountEquals(2)
        scroll(hasTestTag("live-card-copy-number")); compose.onNodeWithTag("live-card-copy-number").performClick()
        compose.runOnIdle {
            val clipboard = compose.activity.getSystemService(android.content.ClipboardManager::class.java)
            assertEquals("4111111111111111", clipboard.primaryClip?.getItemAt(0)?.text?.toString())
        }
        compose.onNodeWithText("4111111111111111", substring = true).assertDoesNotExist()
        scroll(hasTestTag("live-card-manage")); compose.onNodeWithTag("live-card-manage").performClick()
        compose.onNodeWithTag("live-card-services-unavailable").assertExists()
        assertFalse(bank.paths.any { it.endsWith("getGlobalControlByCard") || it.endsWith("changeCreditCardControl") || it.endsWith("getTravelCountries") })
        assertTrue(bank.cardBodies.isEmpty())
        back(); compose.onNodeWithTag("live-card-details").assertExists()
    }

    @Test fun cardClipboardSurvivesAnAppSwitchWhileDetailsHideAgain() {
        val bank = FakeBank(); launch(bank)
        val preview = cardPreviewTag("card:debit-1")
        scroll(hasTestTag(preview)); compose.onNodeWithTag(preview).performClick()
        scroll(hasTestTag("live-card-reveal")); compose.onNodeWithTag("live-card-reveal").performClick()
        scroll(hasTestTag("live-card-copy-number")); compose.onNodeWithTag("live-card-copy-number").performClick()
        compose.activityRule.scenario.moveToState(androidx.lifecycle.Lifecycle.State.CREATED)
        compose.activityRule.scenario.moveToState(androidx.lifecycle.Lifecycle.State.RESUMED)
        compose.waitForIdle()
        compose.runOnIdle {
            val clipboard = compose.activity.getSystemService(android.content.ClipboardManager::class.java)
            assertEquals("4111111111111111", clipboard.primaryClip?.getItemAt(0)?.text?.toString())
        }
        compose.onNodeWithTag("live-card-copy-number").assertDoesNotExist()
        scroll(hasTestTag("live-card-reveal")); compose.onNodeWithTag("live-card-reveal").performClick()
        scroll(hasTestTag("live-card-reveal")); compose.onNodeWithTag("live-card-reveal").performClick()
        compose.runOnIdle {
            val clipboard = compose.activity.getSystemService(android.content.ClipboardManager::class.java)
            if (android.os.Build.VERSION.SDK_INT >= 28) assertNull(clipboard.primaryClip)
            else assertEquals("", clipboard.primaryClip?.getItemAt(0)?.text?.toString())
        }
        assertTrue(bank.cardBodies.isEmpty())
    }

    @Test fun panIdentifiersStayMaskedWhenCardDetailsAreOpened() {
        val pan = "4111111111111111"
        val raw = Json.parseToJsonElement("""{"cardId":"$pan","cardNumber":"$pan"}""").jsonObject
        val card = LiveCard("fictional-card", LiveCardType.DEBIT, "Visa", "1111", "ACTIVA", records = mapOf("wallet" to raw))
        compose.setContent { SantaCruzTheme {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                LiveCardDetails(card, emptyList(), false, {}, {}, {})
            }
        } }
        compose.onNodeWithText(pan, substring = true).assertDoesNotExist()
        compose.onNodeWithTag("live-card-reveal").performScrollTo().performClick()
        compose.onNodeWithText(pan, substring = true).assertDoesNotExist()
        compose.onAllNodesWithText("•••• 1111").assertCountEquals(3)
        compose.onNodeWithTag("live-card-copy-id").performScrollTo().performClick()
        compose.runOnIdle {
            assertEquals(pan, compose.activity.getSystemService(android.content.ClipboardManager::class.java).primaryClip?.getItemAt(0)?.text?.toString())
        }
        compose.onNodeWithText(pan, substring = true).assertDoesNotExist()
    }

    @Test fun generalUsageControlHandoffAppearsOnlyWithoutReturnedControls() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val fallback = context.getString(R.string.msg_usage_controls)
        var controls by mutableStateOf(emptyList<CardControl>())
        val raw = BankProtocol.json.parseToJsonElement("""{"ControlName":"TCT_GLOBAL","ControlDescription":"Control ficticio","ShouldDeclineAll":false,"HasSubFunctions":false}""").jsonObject
        val card = LiveCard("fixture", LiveCardType.CREDIT, "Visa", "1234", "ACTIVA")
        compose.setContent { SantaCruzTheme {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                LiveCardManagement(card, controls, CardAdministrationResult.Idle, {}, {}, { _, _, _ -> }, {}, {})
            }
        } }
        compose.onNodeWithText(fallback).assertExists()
        compose.runOnIdle { controls = listOf(CardControl(raw)) }
        compose.onNodeWithText(fallback).assertDoesNotExist()
        compose.onNodeWithText("Suspender Control ficticio").assertExists()
        compose.runOnIdle { controls = listOf(CardControl(JsonObject(raw + ("ControlName" to JsonPrimitive("UNPROVEN"))))) }
        compose.onNodeWithText(fallback).assertDoesNotExist()
        compose.onNodeWithText(context.getString(R.string.msg_manage, "Control ficticio")).assertExists()
    }
    @Test fun linkedDebitAndCreditCardsOpenStatementsForTheirActualOwnedProducts() {
        val bank = FakeBank(); launch(bank)
        for ((cardId, route) in listOf("card:debit-1" to "getStatementDates", "card:credit-plastic" to "getCreditCardStatementDates")) {
            scroll(hasTestTag(cardPreviewTag(cardId)))
            compose.onNodeWithTag(cardPreviewTag(cardId)).performClick()
            scroll(hasTestTag("live-card-statements-0"))
            compose.onNodeWithTag("live-card-statements-0").performClick()
            try { compose.waitUntil(10_000) { compose.onAllNodesWithTag("statements-empty").fetchSemanticsNodes().isNotEmpty() } }
            catch (error: androidx.compose.ui.test.ComposeTimeoutException) { throw AssertionError("Fake statement paths: ${bank.paths}\n${compose.onAllNodes(isRoot()).fetchSemanticsNodes().size} UI roots", error) }
            assertTrue(bank.paths.last().endsWith(route))
            compose.onNodeWithTag("statements-back").performClick()
            compose.onNodeWithTag("live-card-details").assertExists()
            back()
        }
        assertEquals(1, bank.paths.count { it.endsWith("getStatementDates") })
        assertEquals(1, bank.paths.count { it.endsWith("getCreditCardStatementDates") })
        assertTrue(bank.cardBodies.isEmpty())
    }
    @Test fun compactPreviewAndPanelHaveIndependentTapTargetsAndBothBackPaths() {
        val bank = FakeBank(); launch(bank)
        val activityReads = bank.paths.count { it.endsWith("getRecentTransactions") || it.endsWith("searchTransactions") }
        val preview = cardPreviewTag("card:debit-1")
        scroll(hasTestTag(preview))
        compose.onNodeWithTag(preview).assertHeightIsAtLeast(48.dp).performClick()
        compose.onNodeWithTag("live-card-details").assertExists()
        assertEquals(activityReads, bank.paths.count { it.endsWith("getRecentTransactions") || it.endsWith("searchTransactions") })
        back(); compose.onNodeWithTag("bank-home").assertExists()
        selectFixtureHomeAccount(compose, "Ahorros ficticios")
        compose.onNodeWithText("Tarjetas de esta cuenta").performScrollTo().assertExists()
        compose.onNodeWithTag("home-linked-card:debit-1").performScrollTo().assertHeightIsAtLeast(48.dp).performClick()
        compose.onNodeWithTag("live-card-details").assertExists()
        back(); compose.onNodeWithTag("bank-home").assertExists()
        compose.onNodeWithTag("live-account-reveal").assertExists()
        openFixtureCatalogue(compose)
        compose.onNodeWithTag(cardPreviewTag("cab:unlinked")).performScrollTo().assertExists()
    }
    @Test fun creditDetailsRespectPrivacyAndHistoryRequiresExplicitTap() {
        val bank = FakeBank(); launch(bank)
        scroll(hasTestTag(cardPreviewTag("card:credit-plastic")))
        compose.onNodeWithTag(cardPreviewTag("card:credit-plastic")).performClick()
        compose.waitUntil(10_000) { bank.paths.any { it.endsWith("getCreditCardPayees") } }
        scroll(hasTestTag("live-card-pay"))
        assertFalse(bank.paths.any { it.endsWith("getRecentTransactions") })
        scroll(hasTestTag("live-card-privacy")); compose.onNodeWithTag("live-card-privacy").performClick()
        scroll(hasText("Crédito disponible")); compose.onAllNodesWithText("••••••").assertCountEquals(3)
        scroll(hasTestTag("live-card-history")); compose.onNodeWithTag("live-card-history").performClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithText("Consumo ficticio").fetchSemanticsNodes().isNotEmpty() }
        assertEquals(1, bank.paths.count { it.endsWith("getRecentTransactions") })
        back(); compose.onNodeWithTag("live-card-details").assertExists()
        back(); compose.onNodeWithTag("bank-home").assertExists()
    }
    @Test fun cardHistoryReceiptUsesSelectedCurrencyWithoutAdditionalReads() {
        val bank = FakeBank(); launch(bank)
        scroll(hasTestTag(cardPreviewTag("card:credit-plastic")))
        compose.onNodeWithTag(cardPreviewTag("card:credit-plastic")).performClick()
        scroll(hasTestTag("live-card-history")); compose.onNodeWithTag("live-card-history").performClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithText("Consumo ficticio").fetchSemanticsNodes().isNotEmpty() }
        scroll(hasContentDescription("Ver comprobante"))
        compose.onNodeWithContentDescription("Ver comprobante").performClick()
        compose.waitUntil(15_000) { compose.onAllNodes(hasTestTag("receipt-print") and isEnabled()).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("receipt-preview").assertDoesNotExist()
        compose.onNodeWithText("FAKE-CARD").assertExists()
        compose.onNodeWithText("DOP", substring = true).assertExists()
        for (action in listOf("share", "print", "save", "open")) compose.onNodeWithTag("receipt-$action").assertIsEnabled()
        assertEquals(1, bank.paths.count { it.endsWith("getRecentTransactions") })
        assertTrue(bank.quotes.isEmpty())
        back(); compose.onNodeWithText("Consumo ficticio").assertExists()
        back(); compose.onNodeWithTag("live-card-details").assertExists()
    }

    @Test fun refreshReloadsTheVisibleCardHistoryWithoutReadingAccountSummaries() {
        val bank = FakeBank(); launch(bank)
        scroll(hasTestTag(cardPreviewTag("card:credit-plastic")))
        compose.onNodeWithTag(cardPreviewTag("card:credit-plastic")).performClick()
        scroll(hasTestTag("live-card-history")); compose.onNodeWithTag("live-card-history").performClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithText("Consumo ficticio").fetchSemanticsNodes().isNotEmpty() }
        val accountReads = bank.paths.count { it.endsWith("summary/summary/accounts") }
        compose.runOnIdle { bank.historyDescription = "Movimiento actualizado" }
        compose.onNodeWithTag("live-refresh").performClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithText("Movimiento actualizado").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Consumo ficticio").assertDoesNotExist()
        assertEquals(2, bank.paths.count { it.endsWith("getRecentTransactions") })
        assertEquals(accountReads, bank.paths.count { it.endsWith("summary/summary/accounts") })
        assertTrue(bank.cardBodies.isEmpty())
        assertTrue(bank.quotes.isEmpty())
    }

    @Test fun cardHistoryFailuresRetryInlineFromInitialAndCurrencyActionsWithoutWriting() {
        val bank = FakeBank().apply { failCardHistory = true }; launch(bank)
        scroll(hasTestTag(cardPreviewTag("card:credit-plastic")))
        compose.onNodeWithTag(cardPreviewTag("card:credit-plastic")).performClick()
        assertFalse(bank.paths.any { it.endsWith("getRecentTransactions") })
        scroll(hasTestTag("live-card-history")); compose.onNodeWithTag("live-card-history").performClick()
        fun assertReadFailure(expectedReads: Int) {
            compose.waitUntil(10_000) { compose.onAllNodesWithTag("live-read-error").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText("Movimientos ficticios no disponibles", substring = true).assertExists()
            compose.onNodeWithText("CARD_HISTORY_FAILED", substring = true).assertExists()
            compose.onNodeWithText("Entendido").assertDoesNotExist()
            compose.onNodeWithText("Consumo ficticio").assertDoesNotExist()
            assertEquals(expectedReads, bank.paths.count { it.endsWith("getRecentTransactions") })
            compose.waitForIdle()
            assertEquals(expectedReads, bank.paths.count { it.endsWith("getRecentTransactions") })
        }
        fun retryAndRead(expectedReads: Int) {
            compose.runOnIdle { bank.failCardHistory = false }
            compose.onNodeWithTag("live-read-retry").performScrollTo().performClick()
            compose.waitUntil(10_000) { compose.onAllNodesWithText("Consumo ficticio").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithTag("live-read-error").assertDoesNotExist()
            assertEquals(expectedReads, bank.paths.count { it.endsWith("getRecentTransactions") })
        }
        assertReadFailure(1)
        retryAndRead(2)
        compose.runOnIdle { bank.failCardHistory = true }
        compose.onNode(hasText("DOP") and hasClickAction()).performScrollTo().performClick()
        assertReadFailure(3)
        retryAndRead(4)
        assertTrue(bank.cardBodies.isEmpty())
        assertTrue(bank.quotes.isEmpty())
        assertFalse(bank.paths.any { it.endsWith("submitTransaction") })
    }

    @Test fun selectedCreditCardUsesExactPayeeAndRequiresFundingSelection() {
        val bank = FakeBank(numericPaymentProduct = true); launch(bank)
        // A previous tax journey must not leak its category into selected-card Pay.
        compose.onNodeWithTag("bank-tab-services").performClick()
        scroll(hasTestTag("service-entry-tax")); compose.onNodeWithTag("service-entry-tax").performClick()
        compose.waitUntil(10_000) { bank.paths.any { it.endsWith("getPayTaxInfo") } }
        compose.onNodeWithTag("live-tax-company").assertExists()
        back()
        compose.onNodeWithTag("bank-tab-home").performClick(); openFixtureCatalogue(compose)
        scroll(hasTestTag(cardPreviewTag("card:credit-plastic")))
        compose.onNodeWithTag(cardPreviewTag("card:credit-plastic")).performClick()
        compose.waitUntil(10_000) { bank.paths.any { it.endsWith("getCreditCardPayees") } }
        scroll(hasTestTag("live-card-pay"))
        scroll(hasTestTag("live-card-pay")); compose.onNodeWithTag("live-card-pay").performClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithText("Tarjeta correcta", substring = true).fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(hasText("Tarjeta correcta", substring = true) and hasAnyAncestor(hasTestTag("live-payment-destination"))).assertExists()
        compose.onNode(hasSetTextAction() and hasAnyAncestor(hasTestTag("live-payment-source"))).assert(
            SemanticsMatcher.expectValue(androidx.compose.ui.semantics.SemanticsProperties.EditableText, androidx.compose.ui.text.AnnotatedString("")))
        assertFalse(bank.paths.any { it.endsWith("submitTransaction") })
        val fundingInput = hasSetTextAction() and hasAnyAncestor(hasTestTag("live-payment-source"))
        compose.waitUntil(10_000) { compose.onAllNodes(fundingInput and isEnabled()).fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(fundingInput).performScrollTo().performClick()
        compose.onNode(hasText("Ahorros · •••• 123456") and hasClickAction()).performClick()
        compose.onNodeWithTag("live-payment-amount").performScrollTo().performTextInput("10.00")
        hideFixtureKeyboard(compose)
        compose.onNodeWithTag("live-payment-next").performScrollTo().performClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("live-payment-submit").fetchSemanticsNodes().isNotEmpty() }
        assertEquals(1, bank.quotes.size)
        compose.onNodeWithText("5555444433331122", substring = true).assertDoesNotExist()
        compose.onNodeWithText("331122", substring = true).assertDoesNotExist()
        compose.onAllNodesWithText("•••• 1122", substring = true).onFirst().assertExists()
        compose.onNode(hasText("Volver") or hasContentDescription("Volver")).assertIsDisplayed().performClick()
        compose.waitUntil(10_000) { compose.onAllNodes(fundingInput).fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(fundingInput).assertTextContains("Ahorros · •••• 123456")
        compose.waitUntil(10_000) { compose.onAllNodes(hasTestTag("live-payment-next") and isEnabled()).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("live-payment-amount").performScrollTo().assertTextContains("10.00").performTextReplacement("20.00")
        hideFixtureKeyboard(compose)
        compose.onNodeWithTag("live-payment-next").performScrollTo().performClick()
        compose.waitUntil(10_000) { bank.quotes.size == 2 && compose.onAllNodesWithTag("live-payment-submit").fetchSemanticsNodes().isNotEmpty() }
        assertTrue(bank.quotes.all { it["accountFrom"]!!.jsonPrimitive.content == "123456" })
        assertTrue(bank.quotes.all { it["payeeNumber"]!!.jsonPrimitive.content == "554433" })
        assertFalse(bank.paths.any { it.endsWith("submitTransaction") })
        compose.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        compose.waitUntil(10_000) { compose.onAllNodes(fundingInput).fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(fundingInput).assertTextContains("Ahorros · •••• 123456")
        compose.onNode(hasText("Volver") or hasContentDescription("Volver")).assertIsDisplayed().performClick()
        compose.onNodeWithTag("live-card-details").assertExists()
    }
    @Test fun partialCatalogueFailureIsSilentAndOnlySuccessfulCardsAppear() {
        val bank = FakeBank(failCards = true); launch(bank)
        compose.waitUntil(10_000) { bank.paths.any { it.endsWith("getCardListNonUI") } }
        compose.onNodeWithText("Entendido").assertDoesNotExist()
        compose.onNodeWithText("No se pudo completar la solicitud").assertDoesNotExist()
        compose.onNodeWithTag("live-catalogue-retry").assertDoesNotExist()
        compose.onNodeWithTag("live-other-cards").assertDoesNotExist()
        scroll(hasTestTag(cardPreviewTag("card:debit-1")))
        compose.onNodeWithTag(cardPreviewTag("card:debit-1")).assertExists()
        assertEquals(1, bank.paths.count { it.endsWith("cab/creditcardsforactivateblock") })
    }
    @Test fun unavailableCardDataShowsNoWidgetsPanelsErrorsOrLoadingIndicator() {
        val bank = FakeBank(failAllCards = true); launch(bank)
        compose.waitUntil(10_000) { bank.paths.any { it.endsWith("getCardListNonUI") } }
        compose.onAllNodesWithTag("live-compact-cards").assertCountEquals(0)
        compose.onNodeWithTag("live-other-cards").assertDoesNotExist()
        compose.onNodeWithText("Entendido").assertDoesNotExist()
        compose.onNodeWithText("No se pudo completar la solicitud").assertDoesNotExist()
        compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo)).assertCountEquals(0)
        selectFixtureHomeAccount(compose, "Ahorros ficticios")
        compose.onNodeWithTag("live-account-cards").assertDoesNotExist()
        compose.onNodeWithTag("home-account-details").assertExists()
    }
    @Test fun delayedCatalogueDoesNotBlockAccountsOrShowPlaceholders() {
        val gate = CompletableDeferred<Unit>()
        val bank = FakeBank(catalogueGate = gate); launch(bank)
        compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo) and hasAnyAncestor(hasTestTag("home-catalogue"))).assertCountEquals(0)
        compose.onAllNodesWithTag("live-compact-cards").assertCountEquals(0)
        selectFixtureHomeAccount(compose, "Ahorros ficticios")
        compose.onNodeWithTag("home-account-details").assertExists()
        compose.onNodeWithTag("live-account-cards").assertDoesNotExist()
        gate.complete(Unit)
        compose.waitUntil(10_000) { compose.onAllNodesWithText("Tarjetas de esta cuenta").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Tarjetas de esta cuenta").assertExists()
    }
    @Test fun detailReadIsSilentAndFailedFieldsNeverAppear() {
        val gate = CompletableDeferred<Unit>()
        val bank = FakeBank(detailsGate = gate, failDetails = true); launch(bank)
        scroll(hasTestTag(cardPreviewTag("card:credit-plastic")))
        compose.onNodeWithTag(cardPreviewTag("card:credit-plastic")).performClick()
        compose.onNodeWithTag("live-card-details").assertExists()
        compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo)).assertCountEquals(0)
        compose.onNodeWithText("Pago mínimo").assertDoesNotExist()
        gate.complete(Unit); compose.waitForIdle()
        compose.onNodeWithText("No se pudo completar la solicitud").assertDoesNotExist()
        compose.onNodeWithText("Entendido").assertDoesNotExist()
        compose.onNodeWithTag("live-card-retry").assertDoesNotExist()
        compose.onNodeWithText("Pago mínimo").assertDoesNotExist()
        back(); compose.onNodeWithTag("bank-home").assertExists()
    }
    @Test fun logoutCancelsBackgroundCatalogueAndLateDataCannotRestoreWidgets() {
        val gate = CompletableDeferred<Unit>()
        val bank = FakeBank(catalogueGate = gate); launch(bank)
        openFixtureBankMenu(compose)
        compose.onNodeWithTag("live-logout").performClick()
        compose.onNodeWithTag("live-logout-confirm").performClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("live-login-entry").fetchSemanticsNodes().isNotEmpty() }
        gate.complete(Unit); compose.waitForIdle()
        compose.onAllNodesWithTag("live-compact-cards").assertCountEquals(0)
        compose.onNodeWithTag("bank-home").assertDoesNotExist()
    }
    @Test fun zeroAndLargeTextCompactLayoutsKeepAccessibleTouchTargets() {
        var cardTaps = 0; var moreTaps = 0
        val cards = (1..5).map { LiveCard("fake-$it", LiveCardType.DEBIT, "Visa", "000$it", "ACTIVA") }
        compose.setContent {
            SantaCruzTheme {
                val density = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(density.density, 2f)) {
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                        Text("Cuenta sin tarjetas")
                        LiveCompactCards(emptyList(), { cardTaps++ }, { moreTaps++ })
                        LiveCompactCards(cards, { cardTaps++ }, { moreTaps++ })
                    }
                }
            }
        }
        compose.onAllNodesWithTag("live-compact-cards").assertCountEquals(1)
        compose.onNodeWithTag(cardPreviewTag("fake-1")).assertHeightIsAtLeast(48.dp).performClick()
        compose.onNodeWithTag("live-cards-more").performScrollTo().assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp).performClick()
        assertEquals(1, cardTaps); assertEquals(1, moreTaps)
    }
}
