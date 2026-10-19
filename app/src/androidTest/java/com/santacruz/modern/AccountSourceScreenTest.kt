package com.santacruz.modern

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.santacruz.modern.data.Account
import com.santacruz.modern.data.Currency
import com.santacruz.modern.data.Money
import com.santacruz.modern.i18n.LocalAppLocale
import com.santacruz.modern.network.*
import com.santacruz.modern.ui.*
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.util.Locale

/** Real Compose forms; every bank response and identity is fictional. No financial submission. */
class AccountSourceScreenTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private class Bank(val eligible: Boolean = true) : BankTransport {
        val quotes = mutableListOf<JsonObject>()
        val routes = mutableListOf<String>()
        override suspend fun execute(request: BankRequest): BankHttpResponse {
            val route = java.net.URI(request.url).path.substringAfterLast('/')
            routes += route
            val body = when {
                request.url.contains("initAnonymous") -> """{"Code":"0000","Data":{"Token":"fake-anonymous"}}"""
                request.url.contains("/auth/api/auth/init/") -> """{"Code":"0000","Data":{"Token":"fake-private","isDeviceSecure":true}}"""
                route in setOf("getMyAccountsPayees", "getAccountsThirdPartyPayees", "getInterbankingPayees", "getCreditCardPayees", "getContractServices") -> {
                    val payeeType = if (route == "getCreditCardPayees") "CREDIT_CARD" else if (route == "getContractServices") "SERVICE" else "ACCOUNT"
                    val chosen = if (eligible) "123456" else "777777"
                    val contract = if (route == "getContractServices") ",\"contractNumber\":\"fictional-service-contract\"" else ""
                    """{"Accounts":[{"number":"999999","currency":"DOP","alias":"Other account"},{"number":"$chosen","currency":"RD$","alias":"Chosen bank account"}],"Payees":[{"number":"200002","currency":"DOP","alias":"Fictional destination","payeeType":"$payeeType","companyId":17$contract}]}"""
                }
                route == "getCreditCardBalance" -> """{"currency":"DOP","currentBalance":100,"minPayment":10,"allowPartialPayment":true}"""
                route == "getBillBalance" -> """{"monetaryInfo":{"currency":"DOP","currentBalance":100,"allowPartialPayment":true},"generalInfo":{}}"""
                route in setOf("getBankPayeesList", "list", "getBankList", "getAccountTypeListTransfers") -> "[]"
                route == "getCompanyServices" -> """{"CompaniesServices":[]}"""
                route == "getCurrencyList" -> """[{"shortName":"DOP","value":"DOP"}]"""
                route == "checkTransaction" -> {
                    val input = BankProtocol.json.parseToJsonElement(request.body!!).jsonObject
                    quotes += input
                    JsonObject(input + buildJsonObject {
                        put("currencyFrom", "DOP"); put("currencyTo", "DOP"); put("commissionAmount", 0)
                        put("electronicTaxAmount", 0); put("electronicTaxPercent", 0); put("exchangeRate", 1)
                        if (input["transactionType"]?.jsonPrimitive?.content == "PAYSERVICE") put("networks", JsonNull)
                    }).toString()
                }
                else -> error("Unexpected fake route $route")
            }
            return BankHttpResponse(200, body)
        }
    }
    private fun launch(bank: Bank, payment: Boolean = false, scoped: Boolean = true) {
        val client = MobileBankClient(ClientSigningConfiguration("fake-app", "fake-secret"),
            DeviceIdentity("fake-device", "Pixel", "Google", "Android"), bank)
        runBlocking { client.login("fake-user", "fake-password") }
        PersistentSubmissionGuard(compose.activity).acknowledgeReconciled()
        val locale = Locale.forLanguageTag("es")
        val config = android.content.res.Configuration(compose.activity.resources.configuration).apply { setLocale(locale) }
        val translated = compose.activity.createConfigurationContext(config)
        compose.setContent { CompositionLocalProvider(LocalContext provides translated, LocalConfiguration provides config, LocalAppLocale provides locale) {
            SantaCruzTheme { LiveTransferScreen(client, {}, {}, paymentMode = payment,
                initialSourceAccount = if (scoped) Account("selected", "Chosen summary account", "000123456", Currency.DOP, 1000000) else null) }
        } }
    }
    private fun waitFor(tag: String) = compose.waitUntil(10_000) { compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }
    private fun review(prefix: String, totalBalance: Boolean = false) {
        waitFor("$prefix-amount")
        compose.onNodeWithTag("$prefix-source").assertDoesNotExist()
        compose.onNodeWithTag("$prefix-destination").performScrollTo().performClick()
        compose.onNodeWithText("Fictional destination", substring = true).performClick()
        if (totalBalance) {
            compose.waitUntil(10_000) { compose.onAllNodesWithText("Saldo total").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText("Saldo total").performScrollTo().performClick()
        } else {
            compose.onNodeWithTag("$prefix-amount").performScrollTo().performTextClearance()
            compose.onNodeWithTag("$prefix-amount").performTextInput("10.00")
        }
        compose.onNodeWithTag("$prefix-next").performScrollTo().performClick()
        waitFor("$prefix-submit")
        compose.onNodeWithText("Chosen bank account", substring = true).assertExists()
    }
    @Test fun accountEntryKeepsSamePayerAcrossOwnSameBankAndOtherBankTransfers() {
        val bank = Bank(); launch(bank)
        for ((index, label) in listOf("Entre mis cuentas", "Banco Santa Cruz", "Otros bancos").withIndex()) {
            if (index > 0) compose.onNodeWithText(label).performScrollTo().performClick()
            review("live-transfer")
            assertEquals("123456", bank.quotes.last()["accountFrom"]!!.jsonPrimitive.content)
            assertFalse(bank.routes.contains("submitTransaction"))
            compose.onNodeWithText("Volver").performScrollTo().performClick()
        }
        assertEquals(3, bank.quotes.size)
    }
    @Test fun accountEntryKeepsSamePayerForCardAndServicePayments() {
        val bank = Bank(); launch(bank, payment = true)
        for ((index, label) in listOf("Mis tarjetas", "Servicios").withIndex()) {
            if (index > 0) compose.onNodeWithText(label).performScrollTo().performClick()
            review("live-payment", totalBalance = index == 1)
            assertEquals("123456", bank.quotes.last()["accountFrom"]!!.jsonPrimitive.content)
            assertEquals(if (index == 1) 10000L else 1000L, Money.parseMinor(bank.quotes.last()["amountTo"]!!.jsonPrimitive.content))
            assertFalse(bank.routes.contains("submitTransaction"))
            compose.onNodeWithText("Volver").performScrollTo().performClick()
        }
        assertEquals(2, bank.quotes.size)
    }
    @Test fun unavailableAccountBlocksQuoteAndNeverFallsBackToOtherPayer() {
        val bank = Bank(eligible = false); launch(bank)
        waitFor("live-transfer-next")
        compose.onNodeWithTag("live-transfer-source").assertDoesNotExist()
        compose.onNodeWithTag("live-transfer-next").performScrollTo().assertIsNotEnabled()
        assertTrue(bank.quotes.isEmpty())
        assertFalse(bank.routes.contains("submitTransaction"))
    }
    @Test fun generalEntryStillOffersSourceSelection() {
        val bank = Bank(); launch(bank, scoped = false)
        waitFor("live-transfer-next")
        compose.onNodeWithTag("live-transfer-source").performScrollTo().performClick()
        compose.onNodeWithText("Other account", substring = true).assertExists()
    }

    @Test fun addBeneficiaryOpensFormAndReturnsToTransferWithoutSubmittingMoney() {
        val bank = Bank(); launch(bank)
        waitFor("live-transfer-amount")
        compose.onNodeWithTag("live-transfer-add-beneficiary").performScrollTo().assertIsDisplayed()
        val image = compose.onRoot().captureToImage().asAndroidBitmap()
        val scale = compose.activity.resources.configuration.fontScale
        java.io.File(compose.activity.getExternalFilesDir(null), "transfer-add-beneficiary-$scale.png").outputStream().use {
            image.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
        }
        compose.onNodeWithTag("live-transfer-amount").performScrollTo().performTextInput("25.00")
        compose.onNodeWithTag("live-transfer-add-beneficiary").performScrollTo().performClick()
        waitFor("live-beneficiaries-number")
        compose.onNodeWithTag("live-beneficiaries-number").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Volver").performScrollTo().performClick()
        waitFor("live-transfer-amount")
        compose.onNodeWithTag("live-transfer-amount").assertTextContains("25.00")
        compose.onNodeWithTag("live-transfer-source").assertDoesNotExist()
        assertTrue(bank.quotes.isEmpty())
        assertFalse(bank.routes.contains("submitTransaction"))
    }
}
