package com.santacruz.modern

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.santacruz.modern.ui.BankDestination
import com.santacruz.modern.ui.BankNavigation
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.santacruz.modern.network.*
import com.santacruz.modern.ui.LiveBankScreen
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.util.concurrent.CopyOnWriteArrayList

/** Fictional live transport verifies real Home navigation and shared activity reads. */
class BankHomeScreenTest {
    @get:Rule val compose = visualFixtureRule()
    @Test fun largeNavigationKeepsFullAccessibleNamesOnOneLine() {
        val selected = androidx.compose.runtime.mutableStateOf(BankDestination.HOME)
        compose.setFixtureContent { SpanishTestTheme {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 1.5f)) {
                Box(Modifier.width(320.dp)) { BankNavigation(selected.value, false, true, { selected.value = it }) }
            }
        } }
        val labels = listOf("Inicio", "Servicios", "Más")
        BankDestination.entries.zip(labels).forEach { (destination, label) ->
            val control = compose.onNodeWithTag("bank-tab-${destination.name.lowercase()}")
            control.assertTextEquals(label).assertHasClickAction()
            val bounds = control.fetchSemanticsNode().boundsInRoot
            assertTrue(bounds.width / compose.density.density >= 48f)
            assertTrue(bounds.height / compose.density.density >= 48f)
            val layouts = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
            compose.onNodeWithText(label, useUnmergedTree = true).performSemanticsAction(
                androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult) { it(layouts) }
            assertEquals(1, layouts.single().lineCount)
            assertEquals(1.5f, layouts.single().layoutInput.density.fontScale, .01f)
            control.performClick()
            compose.runOnIdle { assertEquals(destination, selected.value) }
        }
    }
    private class Bank : BankTransport {
        val reads = CopyOnWriteArrayList<String>()
        @Volatile var failHistory = false
        @Volatile var removeSelected = false
        @Volatile var creditOnly = false
        var catalogueReads = 0
        override suspend fun execute(request: BankRequest): BankHttpResponse {
            val path = java.net.URI(request.url).path
            fun ok(value: String) = BankHttpResponse(200, value)
            return when {
                path.endsWith("initAnonymous") -> ok("""{"Code":"0000","Data":{"Token":"fake-public"}}""")
                path.endsWith("/auth/api/auth/init/") -> ok("""{"Code":"0000","Data":{"Token":"fake-private","isDeviceSecure":true,"customerId":"fictional-customer","IsPersonalUser":true}}""")
                path.endsWith("summary/accounts") && creditOnly -> {
                    catalogueReads++
                    ok("""[{"accountNumber":"33333333","accountCurrency":"DOP","accountType":"CREDITCARD","alias":"Crédito ficticio","availableBalance":500}]""")
                }
                path.endsWith("summary/accounts") && removeSelected -> {
                    catalogueReads++
                    ok("""[{"accountNumber":"22222222","accountCurrency":"USD","accountType":"CHECKING","alias":"Dólares ficticios","availableBalance":200}]""")
                }
                path.endsWith("summary/accounts") -> { catalogueReads++; ok("""[
                  {"accountNumber":"11111111","accountCurrency":"DOP","accountType":"SAVINGS","alias":"Ahorro ficticio","availableBalance":1500.25},
                  {"accountNumber":"22222222","accountCurrency":"USD","accountType":"CHECKING","alias":"Dólares ficticios","availableBalance":200}]""") }
                path.endsWith("searchTransactions") -> {
                    reads += android.net.Uri.parse(request.url).getQueryParameter("accountNumber")!!
                    if (failHistory) BankHttpResponse(500, """{"Code":"FAKE_OFFLINE","Message":"Historial ficticio no disponible"}""")
                    else ok("""{"maxResults":4,"transactions":[
                      {"postedDate":"2026-01-14","description":"Última compra ficticia","type":"DEBIT","amount":25.75,"referenceNumber":"FAKE-1"},
                      {"postedDate":"2026-01-13","description":"Depósito ficticio","type":"CREDIT","amount":50,"referenceNumber":"FAKE-2"},
                      {"postedDate":"2026-01-12","description":"Servicio ficticio","type":"DEBIT","amount":10,"referenceNumber":"FAKE-3"},
                      {"postedDate":"2026-01-11","description":"Cuarta operación ficticia","type":"DEBIT","amount":20,"referenceNumber":"FAKE-4"}]}""")
                }
                path.endsWith("creditcardsforactivateblock") -> ok("""{"CreditCards":[]}""")
                path.endsWith("getVisaCreditCards") || path.endsWith("getCardListNonUI") -> ok("[]")
                path.endsWith("getMyAccountsPayees") || path.endsWith("getAccountsThirdPartyPayees") || path.endsWith("getInterbankingPayees") -> ok("""{"Accounts":[],"Payees":[]}""")
                path.endsWith("signOut") -> ok("null")
                else -> error("Unexpected Home fixture request $path")
            }
        }
    }
    private fun waitFor(tag: String) = compose.waitUntil(10_000) { compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }
    private fun launch(bank: Bank, expectActivity: Boolean = true) {
        val client = MobileBankClient(ClientSigningConfiguration("fake-app", "fake-secret"), DeviceIdentity("fake-device", "Pixel", "Google", "Android"), bank)
        compose.runOnUiThread { compose.activity.window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE) }
        compose.setFixtureContent { SpanishTestTheme { LiveBankScreen({}, clientFactory = { client }) } }
        openFixtureLogin(compose)
        compose.onNodeWithTag("live-username").performTextInput("fictional-user")
        compose.onNodeWithTag("live-password").performTextInput("fictional-password")
        hideFixtureKeyboard(compose)
        if (androidx.test.platform.app.InstrumentationRegistry.getArguments().getString("captureClassic") == "true") {
            compose.onNodeWithTag("live-login-close").performScrollTo()
            captureClassicFixture(compose, "login", dialog = true)
            if (compose.activity.resources.configuration.fontScale > 1.2f) {
                compose.onNodeWithText("Recuperar acceso en BSC en Línea").performScrollTo().assertIsDisplayed()
                compose.onNodeWithTag("login-security-details").performScrollTo()
                captureClassicFixture(compose, "login-actions", dialog = true)
                compose.onNodeWithTag("login-security-details").assertIsDisplayed()
            }
        }
        compose.onNodeWithTag("live-login").performScrollTo().performClick()
        waitFor("bank-home")
        compose.waitUntil(10_000) { (!expectActivity || bank.reads.isNotEmpty()) && compose.onAllNodesWithTag("home-activity-loading").fetchSemanticsNodes().isEmpty() }
    }
    @Test fun signedOutLandingHasOneBrandAndNoToolbarBack() {
        val bank = Bank()
        val client = MobileBankClient(ClientSigningConfiguration("fake-app", "fake-secret"), DeviceIdentity("fake-device", "Pixel", "Google", "Android"), bank)
        compose.setFixtureContent { SpanishTestTheme { LiveBankScreen({}, clientFactory = { client }) } }
        waitFor("live-login-entry")
        compose.onAllNodesWithText("Santa Cruz\nModern").assertCountEquals(1)
        compose.onNodeWithContentDescription("Volver").assertDoesNotExist()
        captureClassicFixture(compose, "login-landing")
        compose.onNodeWithTag("live-login-entry").performScrollTo().performClick()
        compose.onNodeWithTag("live-login-close").assertIsDisplayed().performClick()
        waitFor("live-login-entry")
    }
    @Test fun refreshRemovingSelectedDepositClearsFundingWithoutSelectingAnotherAccount() {
        val bank = Bank(); launch(bank)
        bank.removeSelected = true
        compose.onNodeWithTag("live-refresh").performClick()
        compose.waitUntil(10_000) { bank.catalogueReads == 2 && compose.onAllNodesWithTag("home-balance").fetchSemanticsNodes().isEmpty() }
        compose.onNodeWithTag("live-home-transfer").assertIsNotEnabled()
        assertEquals(listOf("11111111"), bank.reads.toList())
        compose.onNodeWithTag("home-account-selector").performScrollTo().performClick()
        compose.onNodeWithTag("home-account-22222222-USD").performScrollTo().performClick()
        compose.waitUntil(10_000) { bank.reads.toList() == listOf("11111111", "22222222") }
        compose.onNodeWithTag("live-home-transfer").assertIsEnabled()
    }
    @Test fun creditOnlyCatalogueRemainsReachableWithoutDepositFunding() {
        val bank = Bank().apply { creditOnly = true }; launch(bank, expectActivity = false)
        compose.onNodeWithTag("live-home-transfer").assertIsNotEnabled()
        assertTrue(bank.reads.isEmpty())
        compose.onNodeWithTag("home-account-selector").performScrollTo().performClick()
        compose.onNodeWithTag("home-account-33333333-DOP").performScrollTo().assertExists()
        compose.onNodeWithContentDescription("Cancelar").performClick()
        compose.onNodeWithTag("bank-tab-services").assertIsEnabled()
    }
    @Test fun classicHomeAndReceiptKeepAllFourDocumentActions() {
        val bank = Bank(); launch(bank)
        captureClassicFixture(compose, "home")
        compose.onNodeWithText("Última compra ficticia").performScrollTo()
        if (compose.activity.resources.configuration.fontScale > 1.2f) captureClassicFixture(compose, "home-activity")
        compose.onNodeWithText("Última compra ficticia").performClick()
        waitFor("receipt-actions")
        compose.waitUntil(10_000) { !compose.onNodeWithTag("receipt-share").fetchSemanticsNode().config.contains(
            androidx.compose.ui.semantics.SemanticsProperties.Disabled) }
        listOf("share", "print", "save", "open").forEach { compose.onNodeWithTag("receipt-$it").assertExists() }
        captureClassicFixture(compose, "receipt")
        if (androidx.test.platform.app.InstrumentationRegistry.getArguments().getString("captureClassic") == "true" &&
            compose.activity.resources.configuration.fontScale > 1.2f) {
            compose.onNodeWithTag("receipt-open").performScrollTo()
            listOf("share", "print", "save", "open").forEach { compose.onNodeWithTag("receipt-$it").assertIsDisplayed() }
            captureClassicFixture(compose, "receipt-actions")
        }
    }
    @Test fun homeLoadsThreeRealRowsAndFullHistoryReusesItsRead() {
        val bank = Bank(); launch(bank)
        compose.onNodeWithText("Última compra ficticia").assertExists()
        compose.onNodeWithText("Depósito ficticio").assertExists()
        compose.onNodeWithText("Servicio ficticio").assertExists()
        compose.onNodeWithText("Cuarta operación ficticia").assertDoesNotExist()
        assertEquals(listOf("11111111"), bank.reads.toList())
        compose.onNodeWithTag("home-receipts").performScrollTo().performClick()
        waitFor("live-history")
        compose.onNodeWithTag("bank-tab-home").assertDoesNotExist()
        compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Cuarta operación ficticia"))
        compose.onNodeWithText("Cuarta operación ficticia").assertExists()
        assertEquals(listOf("11111111"), bank.reads.toList())
    }
    @Test fun destinationsAndSystemBackReturnToHomeWithTheSelectedAccount() {
        val bank = Bank(); launch(bank)
        compose.onNodeWithTag("home-account-selector").performClick()
        compose.onNodeWithTag("home-account-22222222-USD").performClick()
        compose.waitUntil(10_000) { bank.reads.toList() == listOf("11111111", "22222222") && compose.onAllNodesWithTag("home-activity-loading").fetchSemanticsNodes().isEmpty() }
        compose.onNodeWithTag("bank-tab-products").assertDoesNotExist()
        compose.onNodeWithTag("home-account-selector").performClick()
        compose.onNodeWithTag("home-account-11111111-DOP").assertExists()
        compose.onNodeWithContentDescription("Cancelar").performClick()
        compose.onNodeWithTag("bank-tab-services").performClick()
        compose.onNodeWithTag("service-entry-service").assertExists()
        compose.onNodeWithTag("service-entry-tax").assertExists()
        compose.onNodeWithTag("service-entry-credit_card").assertExists()
        compose.onNodeWithTag("bank-tab-more").performClick()
        compose.onNodeWithTag("live-settings").assertExists()
        compose.onNodeWithTag("live-beneficiaries-entry").assertExists()
        compose.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        waitFor("bank-home")
        compose.onNodeWithTag("home-account-selector").assertTextContains("Dólares ficticios", substring = true)
        compose.onNodeWithTag("home-balance").assertTextContains("US$", substring = true)
        assertEquals(listOf("11111111", "22222222"), bank.reads.toList())
    }
    @Test fun changingAccountLoadsItsCurrencyAndPrivacyMasksActivity() {
        val bank = Bank(); launch(bank)
        compose.onNodeWithTag("home-account-selector").performClick()
        compose.onNodeWithTag("home-account-22222222-USD").performClick()
        compose.waitUntil(10_000) { bank.reads.toList() == listOf("11111111", "22222222") && compose.onAllNodesWithTag("home-activity-loading").fetchSemanticsNodes().isEmpty() }
        compose.onNodeWithTag("home-balance").assertTextContains("US$", substring = true)
        compose.onNodeWithTag("home-balance-privacy").performClick()
        compose.onNodeWithTag("home-balance").assertTextEquals("••••••")
        compose.onAllNodesWithText("••••••").assertCountEquals(4)
        compose.onNodeWithTag("home-account-selector").performClick()
        compose.onNodeWithTag("home-account-11111111-DOP").performClick()
        compose.waitForIdle()
        assertEquals(2, bank.reads.size)
    }

    @Test fun expandedAccountDetailsExposeQrAndReturnToTheSameHome() {
        val bank = Bank(); launch(bank)
        compose.onNodeWithTag("home-account-details").performScrollTo().performClick()
        compose.onNodeWithTag("live-account-reveal").assertExists()
        compose.onNodeWithTag("live-account-copy").assertExists()
        compose.onNodeWithTag("live-account-scan-transfer").assertDoesNotExist()
        compose.onNodeWithTag("live-account-share-qr").assertContentDescriptionEquals("Mostrar QR de la cuenta")
        captureClassicFixture(compose, "home-expanded")
        compose.onNodeWithTag("live-account-share-qr").performScrollTo().performClick()
        waitFor("recipient-share-qr")
        compose.onNodeWithTag("recipient-share-account-label").assertTextEquals("Ahorro ficticio")
        compose.onNodeWithTag("recipient-share-payment-mode").assertDoesNotExist()
        listOf("share", "print", "save", "open").forEach {
            compose.onNodeWithTag("recipient-share-$it").performScrollTo().assertIsDisplayed().assertIsEnabled()
        }
        captureClassicFixture(compose, "account-qr", modalWindow = true)
        compose.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        waitFor("bank-home")
        compose.onNodeWithTag("live-account-share-qr").assertExists()
        assertEquals(listOf("11111111"), bank.reads.toList())
    }
    @Test fun failedAutomaticReadStaysInlineAndExplicitRetryLoadsActualRows() {
        val bank = Bank().apply { failHistory = true }; launch(bank)
        waitFor("home-activity-retry")
        compose.onNodeWithTag("bank-tab-services").assertIsEnabled()
        bank.failHistory = false
        compose.onNodeWithTag("home-activity-retry").performScrollTo().performClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithText("Última compra ficticia").fetchSemanticsNodes().isNotEmpty() }
        assertEquals(2, bank.reads.size)
    }
}
