package com.santacruz.modern

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.test.platform.app.InstrumentationRegistry
import android.graphics.Bitmap
import com.santacruz.modern.data.Account
import com.santacruz.modern.data.Currency
import com.santacruz.modern.i18n.*
import com.santacruz.modern.network.*
import com.santacruz.modern.ui.*
import kotlinx.coroutines.runBlocking
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** Fake banking context only; no payment or transfer is submitted. */
class AmountCurrencyScreenTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private fun launch(kind: LiveTransferKind) {
        val client = MobileBankClient(ClientSigningConfiguration("fake-app", "fake-secret"),
            DeviceIdentity("fake-device", "Pixel", "Google", "Android"), object : BankTransport {
                override suspend fun execute(request: BankRequest): BankHttpResponse {
                    val route = java.net.URI(request.url).path.substringAfterLast('/')
                    val body = when {
                        request.url.contains("initAnonymous") -> """{"Code":"0000","Data":{"Token":"fake-anonymous"}}"""
                        request.url.contains("/auth/api/auth/init/") -> """{"Code":"0000","Data":{"Token":"fake-private","isDeviceSecure":true}}"""
                        route in setOf("getMyAccountsPayees", "getAccountsThirdPartyPayees", "getInterbankingPayees", "getCreditCardPayees", "getContractServices") -> """{"Accounts":[{"number":"100001","currency":"DOP","alias":"Fake source"}],"Payees":[{"number":"200002","currency":"DOP","alias":"Peso recipient","payeeType":"ACCOUNT"},{"number":"300003","currency":"US$","alias":"Dollar recipient","payeeType":"CREDIT_CARD"}]}"""
                        route == "getCreditCardBalance" -> """{"currency":"USD","currentBalance":100,"minPayment":10}"""
                        route == "getBillBalance" -> """{"monetaryInfo":{"currency":"US$","currentBalance":100},"generalInfo":{"payeeNumber":"resolved-bill","billerAccountType":"SERVICE"}}"""
                        else -> error("Unexpected fake request: $route")
                    }
                    return BankHttpResponse(200, body)
                }
            })
        runBlocking { client.login("fake-user", "fake-password") }
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        PersistentSubmissionGuard(context).acknowledgeReconciled()
        val payment = kind == LiveTransferKind.CREDIT_CARD || kind == LiveTransferKind.SERVICE
        compose.setContent { SantaCruzTheme { AppLanguageProvider {
            LiveTransferScreen(client, {}, {}, paymentMode = payment,
                initialKind = kind, initialSourceAccount = Account("100001", "Fake source", "100001", Currency.DOP, 100000))
        } } }
        if (kind == LiveTransferKind.SERVICE) {
            compose.onNodeWithText(message(R.string.msg_services).resolve(compose.activity)).performClick()
        }
        val prefix = if (payment) "live-payment" else "live-transfer"
        compose.waitUntil(8_000) { compose.onAllNodesWithTag("$prefix-amount").fetchSemanticsNodes().isNotEmpty() }
        if (!payment) compose.onNodeWithText(when (kind) {
            LiveTransferKind.SAME_BANK -> "Banco Santa Cruz"
            LiveTransferKind.OTHER_BANK -> message(R.string.msg_other_banks).resolve(compose.activity)
            else -> message(R.string.msg_among_my_accounts).resolve(compose.activity)
        }).performScrollTo().performClick()
    }

    private fun currency(prefix: String, code: String) = compose.onNode(
        hasText(code) and hasAnyAncestor(hasTestTag("$prefix-amount")), useUnmergedTree = true)

    private fun select(prefix: String, recipient: String) {
        compose.onNodeWithTag("$prefix-destination").performScrollTo().performClick()
        compose.onNodeWithText(recipient, substring = true).performClick()
    }

    private fun screenshot(name: String) {
        if (InstrumentationRegistry.getArguments().getString("captureAmountScreenshots") != "true") return
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        File(instrumentation.targetContext.getExternalFilesDir(null), name).outputStream().use {
            instrumentation.uiAutomation.takeScreenshot().compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    private fun transferCurrencies(kind: LiveTransferKind) {
        launch(kind)
        currency("live-transfer", "—").assertExists()
        select("live-transfer", "Peso recipient")
        currency("live-transfer", "DOP").assertExists()
        compose.onNodeWithTag("live-transfer-amount").performScrollTo().performTextInput("12.50")
        compose.activityRule.scenario.onActivity { activity ->
            activity.getSystemService(android.view.inputmethod.InputMethodManager::class.java)
                .hideSoftInputFromWindow(activity.window.decorView.windowToken, 0)
        }
        select("live-transfer", "Dollar recipient")
        currency("live-transfer", "USD").assertExists()
        currency("live-transfer", "DOP").assertDoesNotExist()
        compose.onNodeWithTag("live-transfer-amount").assertTextContains("12.50")
        compose.onNodeWithTag("live-transfer-amount").performScrollTo()
        screenshot("amount-${kind.name.lowercase()}.png")
    }

    @Test fun ownTransferUsesRecipientCurrencyAndUpdatesOnSelection() = transferCurrencies(LiveTransferKind.OWN)
    @Test fun sameBankTransferUsesRecipientCurrencyAndUpdatesOnSelection() = transferCurrencies(LiveTransferKind.SAME_BANK)
    @Test fun otherBankTransferUsesRecipientCurrencyAndUpdatesOnSelection() = transferCurrencies(LiveTransferKind.OTHER_BANK)

    @Test fun cardPaymentShowsCardCurrencyInsteadOfFundingCurrency() {
        launch(LiveTransferKind.CREDIT_CARD)
        select("live-payment", "Dollar recipient")
        compose.onNodeWithTag("live-payment-amount").performScrollTo()
        currency("live-payment", "USD").assertExists()
        currency("live-payment", "DOP").assertDoesNotExist()
        screenshot("amount-card.png")
    }

    @Test fun servicePaymentUsesCurrencyResolvedByBillBalance() {
        launch(LiveTransferKind.SERVICE)
        select("live-payment", "Peso recipient")
        compose.waitUntil(8_000) {
            compose.onAllNodes(hasText("USD") and hasAnyAncestor(hasTestTag("live-payment-amount")), useUnmergedTree = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        currency("live-payment", "DOP").assertDoesNotExist()
        compose.onNodeWithTag("live-payment-amount").performScrollTo()
        screenshot("amount-service.png")
    }

    @Test fun emptyAmountKeepsCurrencyVisibleAtLargeFontSize() {
        var entered = ""
        compose.setContent { SantaCruzTheme { AppLanguageProvider {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 1.5f)) {
                Column(Modifier.safeDrawingPadding()) {
                    var amount by remember { mutableStateOf("") }
                    AmountField(amount, { amount = it; entered = it }, message(R.string.msg_amount_to_transfer), "DOP",
                        Modifier.testTag("large-amount"))
                }
            }
        } } }
        compose.onNodeWithText("DOP", useUnmergedTree = true).assertIsDisplayed()
        screenshot("amount-empty-large-font.png")
        compose.onNodeWithTag("large-amount").performTextInput("123456789.50")
        compose.onNodeWithText("DOP", useUnmergedTree = true).assertIsDisplayed()
        compose.runOnIdle { assertEquals("123456789.50", entered) }
    }
}
