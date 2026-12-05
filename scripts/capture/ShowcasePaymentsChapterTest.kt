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
import com.santacruz.modern.data.Account
import com.santacruz.modern.data.Currency
import com.santacruz.modern.data.Money
import com.santacruz.modern.i18n.LocalAppLocale
import com.santacruz.modern.network.*
import com.santacruz.modern.ui.LiveTransferScreen
import com.santacruz.modern.ui.SantaCruzTheme
import com.santacruz.modern.ui.SmsAccessSettings
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.net.URI
import java.util.Locale
import java.util.concurrent.CopyOnWriteArrayList

/** Capture-only payment journeys through production UI and state machines; all bank data is fictional. */
@OptIn(ExperimentalComposeUiApi::class)
class ShowcasePaymentsChapterTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private lateinit var autofillTree: AutofillTree
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val settings get() = SmsAccessSettings(context)

    @After fun restorePaymentCaptureSettings() {
        settings.setPreferredMedium("SMS")
        settings.setAssistanceEnabled(true)
        PersistentSubmissionGuard(context).acknowledgeReconciled()
    }

    @Composable
    private fun PaymentsSpanishFixture(content: @Composable () -> Unit) {
        autofillTree = LocalAutofillTree.current
        val host = LocalContext.current
        val locale = remember { Locale.forLanguageTag("es") }
        val configuration = remember(host) { Configuration(host.resources.configuration).apply { setLocale(locale) } }
        val translated = remember(host, configuration) {
            val resources = host.createConfigurationContext(configuration).resources
            object : android.content.ContextWrapper(host) {
                override fun getResources() = resources
                override fun getAssets() = resources.assets
            }
        }
        CompositionLocalProvider(
            LocalContext provides translated,
            LocalConfiguration provides configuration,
            LocalAppLocale provides locale,
        ) { SantaCruzTheme(content = content) }
    }

    private class PaymentsCaptureBank(private val servicePayment: Boolean) : BankTransport {
        val quotes = CopyOnWriteArrayList<JsonObject>()
        val submissions = CopyOnWriteArrayList<JsonObject>()
        val requests = CopyOnWriteArrayList<String>()
        val unexpected = CopyOnWriteArrayList<String>()
        val recipientName = if (servicePayment) "Agua ficticia" else "Tarjeta ficticia"
        val reference = if (servicePayment) "FICTION-SERVICE-001" else "FICTION-CARD-001"
        val amount = if (servicePayment) "100.00" else "15.00"
        val registration = if (servicePayment) "200002" else "200003"
        val destination = if (servicePayment) "7654321" else registration
        val deliveries get() = requests.count { it == "POST ${BankProtocol.API}device/askToken" }

        override suspend fun execute(request: BankRequest): BankHttpResponse {
            val path = URI(request.url).path
            val key = "${request.method} $path"
            requests += key
            fun ok(body: String) = BankHttpResponse(200, body)
            fun input() = BankProtocol.json.parseToJsonElement(requireNotNull(request.body)).jsonObject
            return when (key) {
                "POST /auth/api/auth/initAnonymous" ->
                    ok("""{"Code":"0000","Data":{"Token":"fictional-payments-anonymous"}}""")
                "POST /auth/api/auth/init/" ->
                    ok("""{"Code":"0000","Data":{"Token":"fictional-payments-private","isDeviceSecure":true,"customerId":"fictional-payments-owner","IsPersonalUser":true}}""")
                "GET ${BankProtocol.API}payee/getCreditCardPayees",
                "GET ${BankProtocol.API}payee/getContractServices" -> {
                    val serviceContext = path.endsWith("getContractServices")
                    val payee = if (serviceContext)
                        """{"number":"200002","currency":"DOP","payeeType":"SERVICE","alias":"Agua ficticia / 7654321","contractNumber":"7654321","companyId":771234}"""
                    else
                        """{"number":"200003","currency":"DOP","payeeType":"CREDIT_CARD","alias":"Tarjeta ficticia","maskedNumber":"****0003"}"""
                    ok("""{"Accounts":[{"number":"100001","currency":"DOP","typeShortName":"SAVINGS","alias":"Cuenta ficticia","availableBalance":10000}],"Payees":[$payee]}""")
                }
                "GET ${BankProtocol.API}payee/getBillBalance" -> {
                    check(servicePayment)
                    assertEquals(registration, android.net.Uri.parse(request.url).getQueryParameter("payeeNumber"))
                    ok("""{"monetaryInfo":{"duePayment":100.00,"activateDuePayment":true,"allowPartialPayment":true},"generalInfo":{"payeeNumber":"7654321","billerAccountType":"SERVICE","currency":"DOP"}}""")
                }
                "GET ${BankProtocol.API}payee/getCreditCardBalance" -> {
                    check(!servicePayment)
                    assertEquals(registration, android.net.Uri.parse(request.url).getQueryParameter("payeeNumber"))
                    assertEquals("CREDIT_CARD", android.net.Uri.parse(request.url).getQueryParameter("payeeType"))
                    ok("""{"currency":"DOP","minPayment":15.00,"currentBalance":150.00,"activateMinPayment":true,"activateCurrentBalance":true,"allowPartialPayment":true}""")
                }
                "POST ${BankProtocol.API}payments/checkTransaction" -> {
                    val draft = input()
                    quotes += draft
                    assertEquals("100001", draft["accountFrom"]!!.jsonPrimitive.content)
                    assertEquals(registration, draft["payeeID"]!!.jsonPrimitive.content)
                    assertEquals(destination, draft["payeeNumber"]!!.jsonPrimitive.content)
                    assertEquals(if (servicePayment) "PAYSERVICE" else "PAYCREDITCARD", draft["transactionType"]!!.jsonPrimitive.content)
                    assertEquals(Money.parseMinor(amount), Money.parseMinor(draft["amountTo"]!!.jsonPrimitive.content))
                    if (servicePayment) {
                        assertEquals("771234", draft["companyServiceID"]!!.jsonPrimitive.content)
                        assertEquals("7654321", draft["contractNumber"]!!.jsonPrimitive.content)
                    }
                    ok(JsonObject(draft + buildJsonObject {
                        put("currencyFrom", "DOP"); put("currencyTo", "DOP")
                        put("taxAmountFrom", 0); put("taxAmountTo", 0)
                        put("commissionAmount", "1.50"); put("electronicTaxAmount", "0.20")
                        put("exchangeRate", 1)
                    }).toString())
                }
                "GET ${BankProtocol.API}customer/GetCustomerAllowedMedias" ->
                    ok("""{"Medias":[{"ShortName":"SMS","Label":"SMS","ContactInfos":[]}]}""")
                "POST ${BankProtocol.API}device/askToken" -> {
                    assertEquals("SMS", input()["media"]!!.jsonPrimitive.content)
                    ok("""{"__challengeId":"fictional-delivered-payment-sms"}""")
                }
                "POST ${BankProtocol.API}payments/submitTransaction" -> {
                    val body = input()
                    val info = body["transactionInfo"]!!.jsonObject
                    val payee = body["payeeInfo"]!!.jsonObject
                    assertEquals("100001", info["accountFrom"]!!.jsonPrimitive.content)
                    assertEquals(Money.parseMinor(amount), Money.parseMinor(info["amountTo"]!!.jsonPrimitive.content))
                    assertEquals("1.50", info["commissionAmount"]!!.jsonPrimitive.content)
                    assertEquals("0.20", info["electronicTaxAmount"]!!.jsonPrimitive.content)
                    assertEquals(registration, payee["payeeID"]!!.jsonPrimitive.content)
                    assertEquals(destination, payee["payeeNumber"]!!.jsonPrimitive.content)
                    submissions += body
                    if (!body.containsKey("challenge")) {
                        assertEquals(1, submissions.size)
                        ok("""{"Code":"SEC-0001","Data":{"__type":"SOFT_TOKEN","__challengeId":"fictional-original-payment-sms","__challengeContent":"Código del banco ficticio","opaque":"fictional-payment-envelope"}}""")
                    } else {
                        assertEquals(2, submissions.size)
                        val challenge = body["challenge"]!!.jsonObject
                        assertEquals("fictional-delivered-payment-sms", challenge["__challengeId"]!!.jsonPrimitive.content)
                        assertEquals("042719", challenge["__answerChallengeId"]!!.jsonPrimitive.content)
                        assertEquals("fictional-payment-envelope", challenge["opaque"]!!.jsonPrimitive.content)
                        assertEquals(submissions.first(), JsonObject(body.filterKeys { it != "challenge" }))
                        ok("""{"Code":"0000","Data":{"transactionID":"$reference","payeeAlias":"$recipientName","currencyTo":"DOP","amountTo":"$amount","statusDescription":"Aceptado por el banco ficticio"}}""")
                    }
                }
                else -> {
                    unexpected += key
                    error("Unexpected payments capture route: $key")
                }
            }
        }
    }

    private fun waitFor(tag: String) = compose.waitUntil(10_000) {
        compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    }

    private fun paymentJourney(servicePayment: Boolean) {
        settings.setPreferredMedium("SMS")
        settings.setAssistanceEnabled(true)
        PersistentSubmissionGuard(context).acknowledgeReconciled()
        val bank = PaymentsCaptureBank(servicePayment)
        // Direct authenticated fixture setup creates no login screen or recording events.
        val client = MobileBankClient(
            ClientSigningConfiguration("fictional-payments-app", "fictional-payments-secret"),
            DeviceIdentity("fictional-payments-device", "Pixel", "Google", "Android"), bank,
            tokenCode = { _, _, _ -> null }, tokenRecoveryMarker = { null },
        )
        runBlocking { client.login("fictional-payments-user", "fictional-payments-password") }
        compose.setContent {
            PaymentsSpanishFixture {
                LiveTransferScreen(client, onBack = {}, onCommitted = {}, paymentMode = true,
                    initialSourceAccount = Account("100001", "Cuenta ficticia", "100001", Currency.DOP, 1_000_000))
            }
        }
        waitFor("live-payment-destination")
        waitFor("live-payment-fixed-source")
        compose.onNodeWithTag("live-payment-source").assertDoesNotExist()
        // The fixed source uses the compact account type, not the bank alias.
        compose.onNodeWithTag("live-payment-fixed-source").showcaseScrollTo().assertIsDisplayed()
        compose.onNode(hasText("0001", substring = true) and
            hasAnyAncestor(hasTestTag("live-payment-fixed-source"))).assertIsDisplayed()
        showcaseBeat("payments-form", 3500)
        if (servicePayment) compose.onNodeWithText(ShowcaseLocale.resources().getString(R.string.msg_services))
            .showcaseScrollTo().showcaseClick()

        compose.onNode(hasSetTextAction() and hasAnyAncestor(hasTestTag("live-payment-destination")))
            .showcaseScrollTo().showcaseClick()
        if (servicePayment) {
            compose.onNodeWithText("Agua ficticia / 7654321").assertDoesNotExist()
            compose.onNodeWithText("Número de contrato: •••• 654321 · RD$").showcaseScrollTo().assertIsDisplayed()
        }
        compose.onNode(hasText(bank.recipientName, substring = true) and hasClickAction()).showcaseClick()
        val balanceTag = if (servicePayment) "live-balance-duePayment" else "live-balance-minPayment"
        waitFor(balanceTag)
        if (!servicePayment) {
            // The total can fall below the viewport after scrolling to minimum payment.
            // Read it explicitly before returning to the smaller amount we will select.
            compose.onNodeWithTag("live-balance-currentBalance").showcaseScrollTo()
                .assertIsDisplayed().assertIsEnabled().assertTextContains("DOP 150,00")
            showcaseBeat("payment-total-balance", 8000)
        }
        compose.onNodeWithTag(balanceTag).showcaseScrollTo().assertIsDisplayed().assertIsEnabled()
            .assertTextContains(if (servicePayment) "DOP 100,00" else "DOP 15,00")
        showcaseBeat("payment-balance", 8000)
        compose.onNodeWithTag(balanceTag).showcaseClick()
        compose.onNodeWithTag("live-payment-amount").showcaseScrollTo()
            .assertTextContains(bank.amount.toBigDecimal().toPlainString())
        compose.runOnIdle {
            assertTrue("Selecting a balance must not request a quote", bank.quotes.isEmpty())
            assertTrue("Selecting a balance must not submit money", bank.submissions.isEmpty())
        }
        showcaseBeat("payment-amount-selected", 3500)
        compose.onNodeWithTag("live-payment-next").showcaseScrollTo().showcaseClick()
        waitFor("live-payment-submit")
        compose.onNodeWithText("Revisar pago").showcaseScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Cuenta ficticia · •••• 0001 · DOP").showcaseScrollTo().assertIsDisplayed()
        compose.onNodeWithText("${bank.recipientName} · •••• ${if (servicePayment) "654321" else "0003"} · DOP")
            .showcaseScrollTo().assertIsDisplayed()
        showcaseBeat("review-parties", 8000)
        compose.onNodeWithText(if (servicePayment) "DOP 101,70" else "DOP 16,70")
            .showcaseScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Total a debitar").assertIsDisplayed()
        compose.onNodeWithText("Comisión").assertExists()
        compose.onNodeWithText("Impuesto electrónico").assertExists()
        compose.onNodeWithText(if (servicePayment) "DOP 101,70" else "DOP 16,70").assertIsDisplayed()
        showcaseBeat("review-costs", 8000)
        compose.runOnIdle {
            assertEquals(1, bank.quotes.size)
            assertTrue("Quote/review cannot authorize money", bank.submissions.isEmpty())
        }
        // One explicit Send on review grants consent; production UI has no second send dialog.
        compose.onNodeWithTag("live-payment-submit").showcaseScrollTo().assertIsEnabled().showcaseClick()
        waitFor("live-payment-code")
        compose.waitUntil(10_000) { bank.deliveries == 1 && autofillTree.children.size == 1 }
        compose.onNodeWithTag("live-payment-code-submit").assertIsNotEnabled()
        compose.onNodeWithTag("live-payment-code").showcaseScrollTo().assertIsDisplayed()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString("")))
        showcaseBeforeSms()
        // Actual current OTP AutofillNode callback, not typing/pasting and not Android consent UI.
        compose.runOnIdle { autofillTree.children.values.single().onFill!!("042719") }
        compose.waitForIdle()
        showcaseAfterSms()
        compose.onNodeWithTag("live-payment-code")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString("••••••")))
        compose.runOnIdle {
            assertEquals("Autofill must wait for explicit Verify", 1, bank.submissions.size)
            assertEquals(1, bank.deliveries)
            // The definite challenge resolves the initial request's marker.
            // The single submission above proves autofill has not answered it.
            assertFalse(PersistentSubmissionGuard(context).isOutstanding())
        }
        compose.onNodeWithTag("live-payment-code-submit").showcaseScrollTo().assertIsEnabled().showcaseClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithText(bank.reference).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Comprobante bancario").assertIsDisplayed()
        compose.onNodeWithText(bank.reference).assertIsDisplayed()
        showcaseBeat("receipt", 8000)
        // Bank response fields live in the selectable PDF preview and its accessible description.
        waitFor("receipt-preview")
        compose.onNodeWithTag("receipt-preview").showcaseScrollTo().assertIsDisplayed()
            .assertContentDescriptionContains(ShowcaseLocale.text("Aceptado por el banco ficticio"), substring = true)
        showcaseBeat("payment-bank-response", 8000)
        compose.runOnIdle {
            assertEquals(1, bank.quotes.size)
            assertEquals(2, bank.submissions.size)
            assertEquals(1, bank.deliveries)
            assertTrue("Every route must be explicitly supported by the fake bank", bank.unexpected.isEmpty())
            assertFalse(PersistentSubmissionGuard(context).isOutstanding())
            assertTrue("Completed payment must remove its OTP target", autofillTree.children.isEmpty())
        }
    }

    @Test fun servicePaymentBalanceReviewSmsAndExplicitVerify() {
        paymentJourney(servicePayment = true)
    }

    @Test fun creditCardMinimumReviewSmsAndExplicitVerify() {
        paymentJourney(servicePayment = false)
    }
}
