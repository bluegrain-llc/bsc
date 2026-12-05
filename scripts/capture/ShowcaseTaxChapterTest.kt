package com.santacruz.modern

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.santacruz.modern.data.Account
import com.santacruz.modern.data.Currency
import com.santacruz.modern.network.*
import com.santacruz.modern.ui.LiveTransferScreen
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.net.URI

/** Current tax UI, an entirely fictional authority and a deterministic bank response. */
class ShowcaseTaxChapterTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    @After fun clearFictionalGuard() { PersistentSubmissionGuard(context).acknowledgeReconciled() }

    private class TaxBank : BankTransport {
        val quotes = mutableListOf<JsonObject>()
        val writes = mutableListOf<JsonObject>()
        val unexpected = mutableListOf<String>()
        override suspend fun execute(request: BankRequest): BankHttpResponse {
            val route = URI(request.url).path
            fun input() = BankProtocol.json.parseToJsonElement(requireNotNull(request.body)).jsonObject
            val body = when (request.method to route) {
                "POST" to "/auth/api/auth/initAnonymous" -> """{"Code":"0000","Data":{"Token":"fictional-tax-public"}}"""
                "POST" to "/auth/api/auth/init/" -> """{"Code":"0000","Data":{"Token":"fictional-tax-private","isDeviceSecure":true}}"""
                "GET" to "${BankProtocol.API}payee/getCreditCardPayees" ->
                    """{"Accounts":[{"number":"100001","currency":"DOP","typeShortName":"SAVINGS","alias":"Cuenta ficticia","availableBalance":10000}],"Payees":[]}"""
                "GET" to "${BankProtocol.API}payee/getPayTaxInfo" ->
                    """{"Accounts":[{"number":"100001","currency":"DOP","typeShortName":"SAVINGS","alias":"Cuenta ficticia","availableBalance":10000}],"Companies":[{"id":17,"name":"Autoridad fiscal ficticia","currency":"DOP","nicLabel":"Referencia ficticia","minDigits":8,"maxDigits":12,"allowLetters":false}]}"""
                "POST" to "${BankProtocol.API}payee/getTaxBalance" -> {
                    val info = input()["PayeesInfo"]!!.jsonObject
                    assertEquals("00012345", info["contractNumber"]!!.jsonPrimitive.content)
                    assertEquals("17", info["companyID"]!!.jsonPrimitive.content)
                    """{"PayeesInfo":{"contractNumber":"canonical-tax-77","currency":"DOP","balance":"1250.50","customerName":"Contribuyente ficticio","dueDate":"2026/12/31"}}"""
                }
                "POST" to "${BankProtocol.API}payments/checkTransaction" -> {
                    val draft = input(); quotes += draft
                    assertEquals("PAYTAX", draft["transactionType"]!!.jsonPrimitive.content)
                    assertEquals("00012345", draft["contractNumber"]!!.jsonPrimitive.content)
                    assertEquals("canonical-tax-77", draft["payeeNumber"]!!.jsonPrimitive.content)
                    assertEquals(125050L, com.santacruz.modern.data.Money.parseMinor(draft["amountTo"]!!.jsonPrimitive.content))
                    JsonObject(draft + buildJsonObject {
                        put("currencyFrom", "DOP"); put("currencyTo", "DOP")
                        put("commissionAmount", "2.75"); put("electronicTaxAmount", "1.88")
                        put("taxAmountFrom", 0); put("taxAmountTo", 0); put("exchangeRate", 1)
                    }).toString()
                }
                "POST" to "${BankProtocol.API}payments/submitTransaction" -> {
                    writes += input()
                    assertEquals(1, writes.size)
                    // The fake bank requests no further challenge. Production still decides from its response.
                    """{"Code":"0000","Data":{"transactionID":"FICTION-TAX-001","payeeAlias":"Autoridad fiscal ficticia","currencyTo":"DOP","amountTo":"1250.50","statusDescription":"Aceptado por el banco ficticio"}}"""
                }
                else -> { unexpected += "${request.method} $route"; error("Unexpected fictional tax route") }
            }
            return BankHttpResponse(200, body)
        }
    }

    private fun waitFor(tag: String) = compose.waitUntil(10_000) {
        compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    }
    @Test fun validateTaxReviewAndReceiveFictionalReference() {
        PersistentSubmissionGuard(context).acknowledgeReconciled()
        val bank = TaxBank()
        val client = MobileBankClient(ClientSigningConfiguration("fictional-tax-app", "fictional-key"),
            DeviceIdentity("fictional-tax-device", "Pixel", "Google", "Android"), bank)
        runBlocking { client.login("fictional-tax-user", "fictional-password") }
        compose.setContent {
            SpanishTestTheme {
                LiveTransferScreen(client, {}, {}, paymentMode = true,
                    initialSourceAccount = Account("100001", "Cuenta ficticia", "100001", Currency.DOP, 1_000_000))
            }
        }
        waitFor("live-payment-category-TAX")
        compose.onNodeWithTag("live-payment-category-TAX").showcaseScrollTo().showcaseClick()
        waitFor("live-tax-company")
        compose.onNodeWithTag("live-tax-company").showcaseScrollTo().showcaseClick()
        compose.onNode(hasText("Autoridad fiscal ficticia") and hasClickAction()).showcaseClick()
        compose.onNodeWithTag("live-tax-reference").showcaseScrollTo().showcaseTextInput("00012345")
        hideFixtureKeyboard(compose)
        showcaseBeat("tax-reference", 5000)
        compose.onNodeWithTag("live-tax-validate").showcaseScrollTo().showcaseClick()
        waitFor("live-tax-details")
        assertTrue(bank.quotes.isEmpty()); assertTrue(bank.writes.isEmpty())
        compose.onNodeWithTag("live-tax-details").showcaseScrollTo().assertIsDisplayed()
        showcaseBeat("tax-assessment", 8000)
        compose.onNodeWithTag("live-payment-next").showcaseScrollTo().assertIsEnabled().showcaseClick()
        waitFor("live-payment-submit")
        assertEquals(1, bank.quotes.size); assertTrue(bank.writes.isEmpty())
        compose.onNodeWithTag("live-payment-submit").showcaseScrollTo().assertIsDisplayed()
        showcaseBeat("tax-review-consent", 10000)
        compose.onNodeWithTag("live-payment-submit").showcaseClick()
        waitFor("receipt-pdf")
        compose.onNodeWithText("FICTION-TAX-001").showcaseScrollTo().assertIsDisplayed()
        showcaseBeat("tax-receipt", 8000)
        assertEquals(1, bank.writes.size); assertTrue(bank.unexpected.isEmpty())
    }
}
