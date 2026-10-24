package com.santacruz.modern

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.santacruz.modern.i18n.DisplayLocale
import com.santacruz.modern.network.*
import com.santacruz.modern.security.BankCredentials
import com.santacruz.modern.security.SavedLogin
import com.santacruz.modern.security.TokenRecord
import com.santacruz.modern.security.TokenStore
import com.santacruz.modern.ui.LiveBankScreen
import java.math.BigDecimal
import java.net.URI
import java.text.NumberFormat
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Capture-only live account UI, backed exclusively by fictional bank responses. */
class ShowcaseAccountsChapterTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private class AccountsChapterBank : BankTransport {
        val requests = CopyOnWriteArrayList<BankRequest>()
        val unexpected = CopyOnWriteArrayList<String>()

        override suspend fun execute(request: BankRequest): BankHttpResponse {
            val path = URI(request.url).path
            requests += request
            val body = when (request.method to path) {
                "POST" to "/auth/api/auth/initAnonymous" ->
                    """{"Code":"0000","Data":{"Token":"fictional-accounts-public","SessionTimeout":30}}"""
                "POST" to "/auth/api/auth/init/" ->
                    """{"Code":"0000","Data":{"Token":"fictional-accounts-private","isDeviceSecure":true,"customerId":"fictional-accounts-owner","IsPersonalUser":true,"SessionTimeout":30}}"""
                "GET" to "${BankProtocol.API}summary/summary/accounts" ->
                    """[{"accountNumber":"00123456","alias":"Ahorro ficticio en pesos","accountCurrency":"DOP","accountType":"SAVINGS","availableBalance":"1500.25"},{"accountNumber":"00987654","alias":"Ahorro ficticio en dólares","accountCurrency":"USD","accountType":"SAVINGS","availableBalance":"75.01"}]"""
                "POST" to "${BankProtocol.API}cab/creditcardsforactivateblock" -> """{"CreditCards":[]}"""
                "GET" to "${BankProtocol.API}cab/getVisaCreditCards" -> "[]"
                "GET" to "${BankProtocol.API}digitalWallet/getCardListNonUI" -> """{"Code":"0000","Data":[]}"""
                "GET" to "${BankProtocol.API}payee/getMyAccountsPayees",
                "GET" to "${BankProtocol.API}payee/getAccountsThirdPartyPayees",
                "GET" to "${BankProtocol.API}payee/getInterbankingPayees" ->
                    """{"Accounts":[{"number":"00123456","currency":"DOP","alias":"Ahorro ficticio en pesos","typeShortName":"SAVINGS","availableBalance":"1500.25"},{"number":"00987654","currency":"USD","alias":"Ahorro ficticio en dólares","typeShortName":"SAVINGS","availableBalance":"75.01"}],"Payees":[]}"""
                else -> {
                    unexpected += "${request.method} $path"
                    error("Unexpected accounts showcase request: ${request.method} $path")
                }
            }
            return BankHttpResponse(200, body)
        }
    }

    private class AccountsChapterSavedLogin : SavedLogin {
        override fun available() = false
        override fun hasSavedCredentials() = false
        override fun save(credentials: BankCredentials, onSaved: () -> Unit, onError: (CharSequence) -> Unit) =
            error("Accounts capture must not save credentials")
        override fun unlock(onCredentials: (BankCredentials) -> Unit, onError: (CharSequence) -> Unit) =
            error("Accounts capture must not unlock saved access")
        override fun forget() = Unit
        override fun cancel() = Unit
    }

    private class AccountsChapterTokenStore : TokenStore {
        override fun read(): TokenRecord? = null
        override fun write(record: TokenRecord) = error("Accounts capture must not enroll a token")
        override fun clear() = error("Accounts capture must not revoke a token")
    }

    private fun launchAccounts(bank: AccountsChapterBank) {
        val client = MobileBankClient(
            ClientSigningConfiguration("fictional-accounts-app", "fictional-accounts-secret"),
            DeviceIdentity("fictional-accounts-device", "Pixel", "Google", "Android", "15"),
            bank,
        )
        val savedLogin = AccountsChapterSavedLogin()
        val tokenStore = AccountsChapterTokenStore()
        compose.setContent {
            SpanishTestTheme {
                LiveBankScreen(onExit = {}, clientFactory = { client },
                    savedLoginFactory = { savedLogin }, tokenStoreFactory = { tokenStore })
            }
        }
        // Quiet setup: the first capture event starts only after real fixture login completes.
        openFixtureLogin(compose)
        compose.onNodeWithTag("live-username").showcaseTextInput("fictional-accounts-user")
        compose.onNodeWithTag("live-password").showcaseTextInput("fictional-accounts-password")
        hideFixtureKeyboard(compose)
        compose.onNodeWithTag("live-login").performScrollTo().showcaseClick()
        compose.waitUntil(10_000) { compose.onNodeWithTag("live-accounts").isDisplayed() }
        compose.waitUntil(10_000) {
            compose.onAllNodesWithText("Ahorro ficticio en pesos").fetchSemanticsNodes().isNotEmpty() &&
                listOf("creditcardsforactivateblock", "getVisaCreditCards", "getCardListNonUI",
                    "getMyAccountsPayees", "getAccountsThirdPartyPayees", "getInterbankingPayees").all { route ->
                    bank.requests.count { URI(it.url).path.endsWith(route) } == 1
                }
        }
        compose.waitForIdle()
    }

    // isDisplayed alone accepts even a sliver of a control at the viewport edge.
    private fun readable(node: SemanticsNodeInteraction): Boolean {
        if (!node.isDisplayed()) return false
        val clipped = node.getBoundsInRoot()
        val full = node.getUnclippedBoundsInRoot()
        return abs(clipped.left.value - full.left.value) <= 1f &&
            abs(clipped.top.value - full.top.value) <= 1f &&
            abs(clipped.right.value - full.right.value) <= 1f &&
            abs(clipped.bottom.value - full.bottom.value) <= 1f
    }

    /** Every on-screen list movement uses the recorder's real touch/provenance wrapper. */
    private fun reveal(matcher: SemanticsMatcher, up: Boolean, list: SemanticsNodeInteraction) {
        repeat(4) {
            if (readable(compose.onNode(matcher, useUnmergedTree = true))) return
            list.showcaseSwipe(up)
        }
        assertTrue("Capture target must be fully readable: $matcher",
            readable(compose.onNode(matcher, useUnmergedTree = true)))
    }

    private fun balance(prefix: String, amount: String): String {
        val formatter = NumberFormat.getNumberInstance(DisplayLocale.current).apply {
            minimumFractionDigits = 2
            maximumFractionDigits = 2
        }
        return "$prefix ${formatter.format(BigDecimal(amount))}"
    }

    @Test fun accountsOverviewPrivacyCurrenciesAndDetails() {
        val bank = AccountsChapterBank()
        launchAccounts(bank)
        val setupRequests = bank.requests.toList()
        val dop = balance("RD$", "1500.25")
        val usd = balance("US$", "75.01")
        val catalogue = compose.onNodeWithTag("live-accounts")

        compose.onNodeWithTag("live-home-transfer").assertIsDisplayed()
        compose.onNodeWithTag("live-home-payment").assertIsDisplayed()
        compose.onNodeWithText("Ahorro ficticio en pesos").assertIsDisplayed()
        compose.onNodeWithText(dop, useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("•••• 3456", useUnmergedTree = true).assertExists()
        showcaseBeat("accounts-01-orient", 5000)

        compose.onNodeWithTag("live-balance-privacy").showcaseClick()
        compose.onAllNodesWithText(dop, useUnmergedTree = true).assertCountEquals(0)
        compose.onAllNodesWithText(usd, useUnmergedTree = true).assertCountEquals(0)
        compose.onAllNodesWithText("••••••", useUnmergedTree = true).onFirst().assertExists()
        compose.onNodeWithText("•••• 3456", useUnmergedTree = true).assertExists()
        showcaseBeat("accounts-02-balances-hidden", 5000)
        compose.onNodeWithTag("live-balance-privacy").showcaseClick()
        compose.onNodeWithText(dop, useUnmergedTree = true).assertIsDisplayed()
        showcaseBeat("accounts-02-balances-shown", 5000)
        assertEquals("Balance privacy must not request bank data", setupRequests, bank.requests.toList())

        // Live banking has currency-labelled cards, not the demo's DOP/USD tabs.
        catalogue.showcaseSwipe(true)
        reveal(hasTestTag("live-account-history-00987654"), up = true, list = catalogue)
        compose.onNodeWithText("Ahorro ficticio en dólares").assertIsDisplayed()
        compose.onNodeWithText(usd, useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("•••• 7654", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("USD", substring = true, useUnmergedTree = true).assertIsDisplayed()
        showcaseBeat("accounts-03-usd-card", 6000)
        catalogue.showcaseSwipe(false)
        reveal(hasText("Ahorro ficticio en pesos"), up = false, list = catalogue)
        compose.onNodeWithText(dop, useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("DOP", substring = true, useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithTag("live-account-history-00123456").assertIsDisplayed()
        showcaseBeat("accounts-03-dop-card", 6000)

        compose.onNodeWithText("Ahorro ficticio en pesos").showcaseClick()
        compose.onNodeWithText(dop, useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("DOP", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithTag("live-account-number").assertTextEquals("•••• 3456")
        compose.onNodeWithTag("live-history").assertDoesNotExist()
        showcaseBeat("accounts-04-detail-summary", 8000)
        compose.onNodeWithTag("live-account-reveal").showcaseClick()
        compose.onNodeWithTag("live-account-number").assertTextEquals("00123456")
        showcaseBeat("accounts-04-number-disclosed", 5000)
        compose.onNodeWithTag("live-account-reveal").showcaseClick()
        compose.onNodeWithTag("live-account-number").assertTextEquals("•••• 3456")

        reveal(hasTestTag("live-history-entry"), up = true,
            list = compose.onNode(hasScrollToIndexAction()))
        compose.onNodeWithTag("live-account-transfer").assertIsDisplayed()
        compose.onNodeWithTag("live-account-payment").assertIsDisplayed()
        compose.onNodeWithTag("live-history-entry").assertIsDisplayed()
        showcaseBeat("accounts-04-account-actions", 8000)

        assertTrue("All routes must be explicit fixture reads/login: ${bank.unexpected}", bank.unexpected.isEmpty())
        assertEquals("Reading accounts and disclosing a number must use the loaded catalogue only",
            setupRequests, bank.requests.toList())
        assertEquals(1, bank.requests.count { URI(it.url).path.endsWith("summary/summary/accounts") })
        assertTrue(bank.requests.none { URI(it.url).path.endsWith("account/searchTransactions") })
        assertTrue(bank.requests.none {
            it.method != "GET" && URI(it.url).path !in setOf(
                "/auth/api/auth/initAnonymous", "/auth/api/auth/init/",
                "${BankProtocol.API}cab/creditcardsforactivateblock", // Read-only card catalogue.
            )
        })
    }
}
