package com.santacruz.modern

import android.Manifest
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.santacruz.modern.data.Account
import com.santacruz.modern.data.Currency
import com.santacruz.modern.network.*
import com.santacruz.modern.ui.*
import java.io.IOException
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test

/** Real state machines under fake transports and injected system OTP autofill. */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
class AutomaticOperationCodeTest {
    @androidx.compose.runtime.Composable
    private fun SpanishFixture(content: @androidx.compose.runtime.Composable () -> Unit) {
        val host = androidx.compose.ui.platform.LocalContext.current
        val locale = java.util.Locale.forLanguageTag("es")
        val configuration = android.content.res.Configuration(host.resources.configuration).apply { setLocale(locale) }
        val translated = androidx.compose.runtime.remember(host) { host.createConfigurationContext(configuration) }
        androidx.compose.runtime.CompositionLocalProvider(
            androidx.compose.ui.platform.LocalContext provides translated,
            androidx.compose.ui.platform.LocalConfiguration provides configuration,
            com.santacruz.modern.i18n.LocalAppLocale provides locale,
        ) { SantaCruzTheme(content = content) }
    }
    private lateinit var autofillTree: androidx.compose.ui.autofill.AutofillTree
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val settings get() = SmsAccessSettings(context)
    private fun prepare() {
        settings.setPreferredMedium("SMS")
        PersistentSubmissionGuard(context).acknowledgeReconciled()
        PersistentSubmissionGuard(context, "beneficiaries").acknowledgeReconciled()
    }
    private fun receive() {
        compose.waitUntil(5000) { autofillTree.children.isNotEmpty() }
        compose.runOnIdle { autofillTree.children.values.single().onFill!!("042719") }
    }
    @After fun cleanup() {
        settings.setPreferredMedium(null)
        PersistentSubmissionGuard(context).acknowledgeReconciled()
        PersistentSubmissionGuard(context, "beneficiaries").acknowledgeReconciled()
    }
    private class Bank(val ambiguous: Boolean = false, val tokenType: String? = null, val nativeToken: Boolean = false) : BankTransport {
        val writes = mutableListOf<JsonObject>()
        var deliveries = 0
        private fun obj(text: String) = BankProtocol.json.parseToJsonElement(text).jsonObject
        private fun ok(body: String) = BankHttpResponse(200, body)
        override suspend fun execute(request: BankRequest): BankHttpResponse {
            val route = java.net.URI(request.url).path.substringAfterLast('/')
            val body = request.body?.let { BankProtocol.json.parseToJsonElement(it).jsonObject }
            return when {
                request.url.contains("initAnonymous") -> ok("""{"Code":"0000","Data":{"Token":"fake-anonymous"}}""")
                request.url.contains("/auth/api/auth/init/") -> ok("""{"Code":"0000","Data":{"Token":"fake-private","isDeviceSecure":true,"customerId":"fake-customer","IsPersonalUser":true}}""")
                route in setOf("getMyAccountsPayees", "getCreditCardPayees") -> ok("""{"Accounts":[{"number":"100001","currency":"DOP","typeShortName":"SAVINGS","alias":"Origen ficticio","availableBalance":10000}],"Payees":[{"number":"200002","currency":"DOP","payeeType":"${if (route == "getCreditCardPayees") "CREDIT_CARD" else "ACCOUNT"}","alias":"Destino ficticio","maskedNumber":"****0002"}]}""")
                route == "getCreditCardBalance" -> ok("""{"currency":"DOP","currentBalance":100,"minPayment":10,"activateCurrentBalance":true,"allowPartialPayment":true}""")
                route == "checkTransaction" -> {
                    val quote = JsonObject(body!! + obj("""{"currencyFrom":"DOP","currencyTo":"DOP","taxAmountFrom":0,"taxAmountTo":0,"commissionAmount":0,"electronicTaxAmount":0,"electronicTaxPercent":0,"exchangeRate":1}"""))
                    ok(quote.toString())
                }
                route == "getBankPayeesList" -> ok("""[{"number":"17","payeeType":"BANK","currency":"DOP","alias":"Destino ficticio","maskedNumber":"****7788"}]""")
                route == "GetCustomerAllowedMedias" -> ok("""{"Medias":[{"ShortName":"${if (tokenType == null) "SMS" else "TOKEN"}","Label":"Método del banco","ContactInfos":[]}]}""")
                route == "askToken" -> { deliveries++; ok("""{"__challengeId":"delivered-sms"}""") }
                route in setOf("submitTransaction", "deletePayee") -> {
                    writes += body!!
                    if (!body.containsKey("challenge")) ok("""{"Code":"SEC-0001","Data":{"__type":"${tokenType ?: "SOFT_TOKEN"}","__challengeId":"original-sms","__challengeContent":"Código bancario","opaque":"preserve"}}""")
                    else {
                        if (ambiguous) throw IOException("fake uncertain response")
                        ok(if (route == "submitTransaction") """{"Code":"0000","Data":{"transactionID":"FAKE-RECEIPT"}}""" else """{"Code":"0000","Data":{}}""")
                    }
                }
                else -> error("Unexpected fake route $route")
            }
        }
    }
    private fun client(bank: Bank) = MobileBankClient(ClientSigningConfiguration("test-app", "test-secret"), DeviceIdentity("fake-device", "Pixel", "Google", "Android"), bank,
        tokenCode = { user, customer, device ->
            if (!bank.nativeToken) null else {
                assertEquals("fictitious-user", user); assertEquals("fake-customer", customer); assertEquals("fake-device", device)
                com.santacruz.modern.security.TotpParameters("GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ").code(59)
            }
        }).also {
        runBlocking { it.login("fictitious-user", "fictitious-password") }
    }
    private fun moneyFlow(payment: Boolean, ambiguous: Boolean = false, tokenType: String? = null, nativeToken: Boolean = false) {
        prepare(); val bank = Bank(ambiguous, tokenType, nativeToken); val client = client(bank)
        val prefix = if (payment) "live-payment" else "live-transfer"
        compose.setContent { autofillTree = androidx.compose.ui.platform.LocalAutofillTree.current; SpanishFixture {
            LiveTransferScreen(client, {}, {}, paymentMode = payment, initialSourceAccount = Account("100001", "Origen ficticio", "100001", Currency.DOP, 1000000))
        } }
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("$prefix-destination").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("$prefix-destination").performScrollTo().performClick()
        compose.onNodeWithText("Destino ficticio", substring = true).performClick()
        compose.onNodeWithTag("$prefix-amount").performScrollTo().performTextInput("10.00")
        compose.onNodeWithTag("$prefix-next").performScrollTo().performClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("$prefix-submit").fetchSemanticsNodes().isNotEmpty() }
        assertTrue(bank.writes.isEmpty())
        compose.onNodeWithTag("$prefix-submit").performScrollTo().performClick()
        assertTrue(bank.writes.isEmpty())
        compose.onNodeWithText(if (payment) "Enviar pago" else "Enviar transferencia").performClick()
        val codeTag = if (payment) "live-payment-code" else "live-transaction-code"
        if (nativeToken) {
            compose.onNodeWithTag(codeTag).assertDoesNotExist()
            assertEquals(0, bank.deliveries)
        } else if (tokenType == null) {
            compose.waitUntil(10_000) { compose.onAllNodesWithTag(codeTag).fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithTag(codeTag).assertExists()
            assertEquals(1, bank.writes.size); assertEquals(1, bank.deliveries)
            receive()
            assertEquals(1, bank.writes.size)
            compose.onNodeWithTag("$codeTag-submit").performScrollTo().performClick()
        } else {
            compose.waitUntil(10_000) { compose.onAllNodesWithTag(codeTag).fetchSemanticsNodes().isNotEmpty() }
            assertEquals(1, bank.writes.size); assertEquals(0, bank.deliveries)
            compose.onNodeWithTag("$prefix-sms-wait").assertDoesNotExist()
            compose.onNodeWithTag(codeTag).performScrollTo().performTextInput("042719")
            compose.onNodeWithTag("$codeTag-submit").performScrollTo().performClick()
        }
        compose.waitUntil(15_000) { bank.writes.size == 2 && (if (ambiguous) PersistentSubmissionGuard(context).isOutstanding() else compose.onAllNodesWithText("Comprobante bancario").fetchSemanticsNodes().isNotEmpty()) }
        assertEquals(if (tokenType == null) "delivered-sms" else "original-sms", bank.writes.last()["challenge"]!!.jsonObject["__challengeId"]!!.jsonPrimitive.content)
        assertEquals(if (nativeToken) "287082" else "042719", bank.writes.last()["challenge"]!!.jsonObject["__answerChallengeId"]!!.jsonPrimitive.content)
        assertEquals("preserve", bank.writes.last()["challenge"]!!.jsonObject["opaque"]!!.jsonPrimitive.content)
        assertEquals(ambiguous, PersistentSubmissionGuard(context).isOutstanding())
        assertEquals(2, bank.writes.size)
    }
    @Test fun enrolledNativeTokenAuthorizesOnlyTheConfirmedTransfer() = moneyFlow(false, tokenType = "SII-TOTP", nativeToken = true)
    @Test fun uncertainNativeTokenPaymentRetainsMoneyGuardWithoutRetry() = moneyFlow(true, ambiguous = true, tokenType = "SII-TOTP", nativeToken = true)
    @Test fun tokenOnlyTransferUsesManualCodeDespiteSavedSms() = moneyFlow(false, tokenType = "SOFT_TOKEN")
    @Test fun totpPaymentUsesExplicitAnswerAndNeverSendsSms() = moneyFlow(true, tokenType = "SII-TOTP")
    @Test fun transferRetainsExplicitReviewThenFillsSmsAndWaitsForVerify() = moneyFlow(false)
    @Test fun paymentRetainsExplicitReviewThenFillsSmsAndWaitsForVerify() = moneyFlow(true)
    @Test fun uncertainExplicitAnswerKeepsMoneyGuardWithoutRetry() = moneyFlow(false, true)
    @Test fun beneficiaryDeletionRetainsReviewAndExplicitSmsVerification() {
        prepare(); val bank = Bank(); val client = client(bank)
        compose.setContent { autofillTree = androidx.compose.ui.platform.LocalAutofillTree.current; SpanishFixture { LiveBeneficiariesScreen(client, onBack = {}, onChanged = {}) } }
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("live-beneficiaries-delete-entry-0").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("live-beneficiaries-delete-entry-0").performScrollTo().performClick()
        compose.onNodeWithTag("live-beneficiaries-delete").performScrollTo().performClick()
        assertTrue(bank.writes.isEmpty())
        compose.onNodeWithTag("live-beneficiaries-confirm").performClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("live-beneficiaries-code").fetchSemanticsNodes().isNotEmpty() }
        receive()
        assertEquals(1, bank.writes.size)
        compose.onNodeWithTag("live-beneficiaries-code-submit").performScrollTo().performClick()
        compose.waitUntil(15_000) { compose.onAllNodesWithText("Respuesta del banco").fetchSemanticsNodes().isNotEmpty() }
        assertEquals(2, bank.writes.size)
        assertEquals("042719", bank.writes.last()["challenge"]!!.jsonObject["__answerChallengeId"]!!.jsonPrimitive.content)
        assertFalse(PersistentSubmissionGuard(context, "beneficiaries").isOutstanding())
    }
}
