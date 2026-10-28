package com.santacruz.modern

import android.content.ClipboardManager
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.santacruz.modern.network.*
import com.santacruz.modern.security.BankCredentials
import com.santacruz.modern.security.SavedLogin
import com.santacruz.modern.security.TokenRecord
import com.santacruz.modern.security.TokenStore
import com.santacruz.modern.ui.LiveBankScreen
import com.santacruz.modern.ui.cardPreviewTag
import java.net.URI
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.math.abs
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

/** Capture-only production card UI. Every identity and bank response is fictional. */
class ShowcaseCardsChapterTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private var captureSwipeCount = 0

    private class CardsChapterBank : BankTransport {
        val requests = CopyOnWriteArrayList<BankRequest>()
        val unexpected = CopyOnWriteArrayList<String>()

        override suspend fun execute(request: BankRequest): BankHttpResponse {
            val path = URI(request.url).path
            requests += request
            val body = when (request.method to path) {
                "POST" to "/auth/api/auth/initAnonymous" ->
                    """{"Code":"0000","Data":{"Token":"fictional-cards-public","SessionTimeout":30}}"""
                "POST" to "/auth/api/auth/init/" ->
                    """{"Code":"0000","Data":{"Token":"fictional-cards-private","isDeviceSecure":true,"customerId":"fictional-cards-owner","IsPersonalUser":true,"SessionTimeout":30}}"""
                "GET" to "${BankProtocol.API}summary/summary/accounts" ->
                    """[{"accountNumber":"00123456","accountId":"fictional-cards-deposit","accountType":"SAVINGS","alias":"Ahorros ficticios","accountCurrency":"DOP","availableBalance":"1500.25"}]"""
                // Despite its historical route name and POST verb, this is catalogue discovery only.
                "POST" to "${BankProtocol.API}cab/creditcardsforactivateblock" -> """{"CreditCards":[]}"""
                "GET" to "${BankProtocol.API}cab/getVisaCreditCards" -> "[]"
                "GET" to "${BankProtocol.API}digitalWallet/getCardListNonUI" ->
                    """{"Code":"0000","Data":[{"cardId":"fictional-cards-debit","cardHolderName":"ANA EJEMPLO","cardNumber":"4111111111111111","accountId":"fictional-cards-deposit","plasticType":"DEBIT","maskedNumber":"****1111","brandName":"Visa","status":"ACTIVA"}]}"""
                // Account home quietly preloads these read-only contexts.
                "GET" to "${BankProtocol.API}payee/getMyAccountsPayees",
                "GET" to "${BankProtocol.API}payee/getAccountsThirdPartyPayees",
                "GET" to "${BankProtocol.API}payee/getInterbankingPayees" ->
                    """{"Accounts":[{"number":"00123456","currency":"DOP","typeShortName":"SAVINGS","alias":"Ahorros ficticios","availableBalance":"1500.25"}],"Payees":[]}"""
                else -> {
                    unexpected += "${request.method} $path"
                    error("Unexpected cards capture route: ${request.method} $path")
                }
            }
            return BankHttpResponse(200, body)
        }
    }

    private class CardsChapterSavedLogin : SavedLogin {
        override fun available() = false
        override fun hasSavedCredentials() = false
        override fun forget() = Unit
        override fun cancel() = Unit
        override fun unlock(onCredentials: (BankCredentials) -> Unit, onError: (CharSequence) -> Unit) =
            error("Cards capture must not unlock saved access")
        override fun save(credentials: BankCredentials, onSaved: () -> Unit, onError: (CharSequence) -> Unit) =
            error("Cards capture must not save credentials")
    }

    private class CardsChapterTokenStore : TokenStore {
        override fun read(): TokenRecord? = null
        override fun write(record: TokenRecord) = error("Cards capture must not enroll a token")
        override fun clear() = error("Cards capture must not revoke a token")
    }

    private fun launchCards(bank: CardsChapterBank) {
        val client = MobileBankClient(
            ClientSigningConfiguration("fictional-cards-app", "fictional-cards-secret"),
            DeviceIdentity("fictional-cards-device", "Pixel", "Google", "Android", "15"), bank,
        )
        val savedLogin = CardsChapterSavedLogin()
        val tokenStore = CardsChapterTokenStore()
        compose.setContent {
            SpanishTestTheme {
                LiveBankScreen(onExit = {}, clientFactory = { client },
                    savedLoginFactory = { savedLogin }, tokenStoreFactory = { tokenStore })
            }
        }
        // Quiet setup: no scene marker until authenticated catalogue and preloads finish.
        openFixtureLogin(compose)
        compose.onNodeWithTag("live-username").showcaseTextInput("fictional-cards-user")
        compose.onNodeWithTag("live-password").showcaseTextInput("fictional-cards-password")
        hideFixtureKeyboard(compose)
        compose.onNodeWithTag("live-login").performScrollTo().showcaseClick()
        compose.waitUntil(10_000) {
            compose.onNodeWithTag("live-accounts").isDisplayed() &&
                compose.onAllNodesWithTag(cardPreviewTag("card:fictional-cards-debit")).fetchSemanticsNodes().isNotEmpty() &&
                listOf("creditcardsforactivateblock", "getVisaCreditCards", "getCardListNonUI",
                    "getMyAccountsPayees", "getAccountsThirdPartyPayees", "getInterbankingPayees").all { route ->
                    bank.requests.count { URI(it.url).path.endsWith(route) } == 1
                }
        }
        compose.waitForIdle()
        // Position the exported opening while setup is still quiet. Existence alone
        // also matches an off-screen child of the account catalogue item.
        // Keep this setup-only call unqualified: the capture preparer rewrites
        // qualified scroll calls into wrappers that start the visible scene.
        with(compose.onNodeWithTag(cardPreviewTag("card:fictional-cards-debit"))) { performScrollTo() }
        assertTrue("Opening card preview must be fully readable",
            readable(compose.onNodeWithTag(cardPreviewTag("card:fictional-cards-debit"))))
        assertTrue(bank.unexpected.isEmpty())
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

    /** Actual touch swipes keep the recorder's direction and event provenance truthful. */
    private fun reveal(matcher: SemanticsMatcher, up: Boolean = true) {
        repeat(6) {
            if (readable(compose.onNode(matcher))) return
            check(captureSwipeCount < 10) { "Cards scenario exceeded its native-speed swipe budget" }
            captureSwipeCount++
            compose.onNode(hasScrollToIndexAction()).showcaseSwipe(up)
        }
        assertTrue("Card control must be fully readable", readable(compose.onNode(matcher)))
    }

    private fun assertPanMasked() {
        compose.onNodeWithText("4111111111111111", substring = true, useUnmergedTree = true).assertDoesNotExist()
        compose.onAllNodesWithContentDescription("4111111111111111", substring = true, useUnmergedTree = true).assertCountEquals(0)
        compose.onAllNodesWithText("•••• 1111", useUnmergedTree = true).onFirst().assertExists()
    }

    private fun assertClipboard(expected: String?) {
        compose.runOnIdle {
            val clipboard = compose.activity.getSystemService(ClipboardManager::class.java)
            if (expected != null) {
                assertEquals(expected, clipboard.primaryClip?.getItemAt(0)?.text?.toString())
                if (Build.VERSION.SDK_INT >= 33) {
                    assertTrue(clipboard.primaryClipDescription?.extras?.getBoolean(
                        android.content.ClipDescription.EXTRA_IS_SENSITIVE) == true)
                }
            } else if (Build.VERSION.SDK_INT >= 28) assertNull(clipboard.primaryClip)
            else assertEquals("", clipboard.primaryClip?.getItemAt(0)?.text?.toString())
        }
    }

    @Test fun maskedDetailsCopyAndUnavailableServices() {
        val bank = CardsChapterBank()
        launchCards(bank)
        val initialRequests = bank.requests.toList()
        reveal(hasTestTag(cardPreviewTag("card:fictional-cards-debit")))
        compose.onNodeWithTag(cardPreviewTag("card:fictional-cards-debit")).showcaseClick()
        compose.onNodeWithTag("live-card-details").assertExists()
        compose.onNodeWithText("ACTIVA", useUnmergedTree = true).assertIsDisplayed()
        compose.onAllNodesWithText("•••• 1111", useUnmergedTree = true).onFirst().assertIsDisplayed()
        assertPanMasked()
        // Read the artwork before scrolling toward the separately supplied holder.
        // The ordinary navigation hold is only 3.5 seconds.
        showcaseBeat("cards-01-status-and-masked-card", 8000)

        reveal(hasText("ANA EJEMPLO"))
        compose.onNodeWithText("ANA EJEMPLO").assertIsDisplayed()
        showcaseBeat("cards-01-holder-and-masked-card", 8000)
        reveal(hasTestTag("live-card-reveal"))
        compose.onNodeWithTag("live-card-reveal").showcaseClick()
        reveal(hasTestTag("live-card-copy-id"), up = false)
        compose.onNodeWithText("fictional-cards-debit").assertIsDisplayed()
        compose.onNodeWithTag("live-card-copy-id").showcaseClick()
        assertClipboard("fictional-cards-debit")
        assertPanMasked()

        reveal(hasTestTag("live-card-copy-number"))
        compose.onNodeWithTag("live-card-copy-number").showcaseClick()
        assertClipboard("4111111111111111")
        assertPanMasked()
        showcaseBeat("cards-01-explicit-copy-stays-masked", 8000)

        reveal(hasTestTag("live-card-reveal"), up = false)
        compose.onNodeWithTag("live-card-reveal").showcaseClick()
        assertClipboard(null)
        compose.onNodeWithTag("live-card-copy-number").assertDoesNotExist()
        compose.onNodeWithTag("live-card-copy-id").assertDoesNotExist()
        compose.onNodeWithText("fictional-cards-debit").assertDoesNotExist()
        assertPanMasked()

        reveal(hasTestTag("live-card-manage"))
        compose.onNodeWithTag("live-card-manage").showcaseClick()
        // Global live-card-manage pacing holds this real information page for 12 seconds.
        compose.onNodeWithTag("live-card-services-unavailable").assertExists()
        compose.onNodeWithText(ShowcaseLocale.resources().getString(R.string.card_services_unavailable)).assertExists()
        reveal(hasText("Abrir canal oficial") and hasClickAction())
        compose.onNode(hasText("Abrir canal oficial") and hasClickAction()).assertIsDisplayed()
        reveal(hasText("Reportar pérdida") and hasClickAction())
        compose.onNode(hasText("Reportar pérdida") and hasClickAction()).assertIsDisplayed()
        // Read the official/urgent choices without launching external apps or sending requests.
        showcaseBeat("cards-01-unavailable-services-official-choices", 8000)
        assertEquals("Details, copies and unavailable services must send no extra bank request",
            initialRequests, bank.requests.toList())
        assertTrue(bank.unexpected.isEmpty())
        compose.onNodeWithContentDescription("Volver").showcaseClick()
        compose.onNodeWithTag("live-card-details").assertExists()
        compose.onNodeWithTag("live-card-copy-number").assertDoesNotExist()
        assertPanMasked()
        assertClipboard(null)
        assertEquals(initialRequests, bank.requests.toList())
        assertTrue(bank.unexpected.isEmpty())
    }
}
