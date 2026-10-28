package com.santacruz.modern

import android.accessibilityservice.AccessibilityService
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.santacruz.modern.network.*
import com.santacruz.modern.security.BankCredentials
import com.santacruz.modern.security.SavedLogin
import com.santacruz.modern.security.TokenRecord
import com.santacruz.modern.security.TokenStore
import com.santacruz.modern.ui.LiveBankScreen
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.util.concurrent.CopyOnWriteArrayList

/** Capture-only native history journeys. Every bank response and identity is fictional. */
class ShowcaseHistoryChapterTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Volatile private var sharedChooser: Intent? = null

    private class HistoryCaptureBank : BankTransport {
        val requests = CopyOnWriteArrayList<BankRequest>()
        val unexpectedRequests = CopyOnWriteArrayList<String>()
        val historyReads get() = requests.count { Uri.parse(it.url).path?.endsWith("account/searchTransactions") == true }

        override suspend fun execute(request: BankRequest): BankHttpResponse {
            requests += request
            val path = Uri.parse(request.url).path.orEmpty()
            fun ok(body: String) = BankHttpResponse(200, body)
            return when {
                request.method == "POST" && path.endsWith("/auth/api/auth/initAnonymous") ->
                    ok("""{"Code":"0000","Data":{"Token":"fictional-history-anonymous","SessionTimeout":30}}""")
                request.method == "POST" && path.endsWith("/auth/api/auth/init/") ->
                    ok("""{"Code":"0000","Data":{"Token":"fictional-history-private","isDeviceSecure":true,"SessionTimeout":30,"customerId":"fictional-history-owner","IsPersonalUser":true}}""")
                request.method == "GET" && path.endsWith("summary/summary/accounts") ->
                    ok("""[{"accountNumber":"00123456","alias":"Cuenta ficticia","accountCurrency":"DOP","availableBalance":1500.25}]""")
                request.method == "POST" && path.endsWith("cab/creditcardsforactivateblock") -> ok("""{"CreditCards":[]}""")
                request.method == "GET" && path.endsWith("cab/getVisaCreditCards") -> ok("[]")
                request.method == "GET" && path.endsWith("digitalWallet/getCardListNonUI") -> ok("""{"Code":"0000","Data":[]}""")
                request.method == "GET" && (path.endsWith("payee/getMyAccountsPayees") ||
                    path.endsWith("payee/getAccountsThirdPartyPayees") || path.endsWith("payee/getInterbankingPayees")) ->
                    ok("""{"Accounts":[{"number":"00123456","currency":"DOP","alias":"Cuenta ficticia","typeShortName":"SAVINGS","availableBalance":1500.25}],"Payees":[]}""")
                request.method == "GET" && path.endsWith("account/searchTransactions") -> {
                    val query = Uri.parse(request.url)
                    assertEquals("00123456", query.getQueryParameter("accountNumber"))
                    assertEquals("0", query.getQueryParameter("pageNumber"))
                    ok("""{"maxResults":5,"transactions":[{"postedDate":"2026-10-14T12:00:00Z","description":"Compra ficticia","type":"DEBIT","amount":25.75,"referenceNumber":"FICTION-HISTORY-01"},{"postedDate":"2026-10-13T12:00:00Z","description":"Ingreso ficticio","type":"CREDIT","amount":100.00,"referenceNumber":"FICTION-HISTORY-02"}]}""")
                }
                else -> {
                    unexpectedRequests += "${request.method} $path"
                    error("Unexpected history capture request: ${request.method} $path")
                }
            }
        }
    }

    private class HistoryCaptureSavedLogin : SavedLogin {
        override fun available() = false
        override fun hasSavedCredentials() = false
        override fun save(credentials: BankCredentials, onSaved: () -> Unit, onError: (CharSequence) -> Unit) =
            error("History capture must not save credentials")
        override fun unlock(onCredentials: (BankCredentials) -> Unit, onError: (CharSequence) -> Unit) =
            error("History capture must not request biometrics")
        override fun forget() = Unit
        override fun cancel() = Unit
    }

    private class HistoryCaptureTokenStore : TokenStore {
        override fun read(): TokenRecord? = null
        override fun write(record: TokenRecord) = error("History capture must not enroll a token")
        override fun clear() = Unit
    }

    /** Raw setup actions stay outside scene-start, so no login reaches exported footage. */
    private fun launchSignedIn(): HistoryCaptureBank {
        val bank = HistoryCaptureBank()
        val client = MobileBankClient(
            ClientSigningConfiguration("fictional-history-app", "fictional-history-secret"),
            DeviceIdentity("fictional-history-device", "Pixel", "Google", "Android", "15"), bank,
        )
        val savedLogin = HistoryCaptureSavedLogin()
        val tokenStore = HistoryCaptureTokenStore()
        compose.setContent {
            SpanishTestTheme {
                val host = LocalContext.current
                val captureContext = remember(host) {
                    object : ContextWrapper(host) {
                        override fun startActivity(intent: Intent) {
                            sharedChooser = intent
                            // Observe the real share intent while still opening Android's Sharesheet.
                            super.startActivity(intent)
                        }
                    }
                }
                CompositionLocalProvider(LocalContext provides captureContext) {
                    LiveBankScreen(onExit = {}, clientFactory = { client },
                        savedLoginFactory = { savedLogin }, tokenStoreFactory = { tokenStore })
                }
            }
        }
        openFixtureLogin(compose)
        compose.onNodeWithTag("live-username").performTextInput("fictional-history-user")
        compose.onNodeWithTag("live-password").performTextInput("fictional-history-password")
        hideFixtureKeyboard(compose)
        compose.onNodeWithTag("live-login").performScrollTo().performClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithText("Cuenta ficticia").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("live-accounts").assertExists()
        assertEquals(0, bank.historyReads)
        return bank
    }

    private fun scrollTo(matcher: SemanticsMatcher, captured: Boolean = true) {
        if (compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty()) {
            val node = compose.onNode(matcher)
            if (captured) node.showcaseScrollTo() else node.performScrollTo()
        } else {
            val list = compose.onNode(hasScrollToIndexAction())
            if (captured) list.showcaseScrollToNode(matcher) else list.performScrollToNode(matcher)
        }
    }

    private fun assertCount(visible: Int, captured: Boolean = true) {
        val resources = ShowcaseLocale.resources()
        val counts = resources.getQuantityString(R.plurals.visible_count, visible, visible) + " · " +
            resources.getQuantityString(R.plurals.loaded_count, 2, 2) + resources.getString(R.string.of_total, 5)
        scrollTo(hasText(counts), captured)
        compose.onNodeWithText(counts).assertIsDisplayed()
    }

    private fun assertReadOnly(bank: HistoryCaptureBank) {
        // Optional catalogue readers can catch failures; unexpected routes must still fail capture.
        assertTrue("Unexpected requests: ${bank.unexpectedRequests}", bank.unexpectedRequests.isEmpty())
        assertEquals(1, bank.historyReads)
        assertEquals(1, bank.requests.count { Uri.parse(it.url).path?.endsWith("summary/summary/accounts") == true })
        assertFalse(bank.requests.any { it.method == "POST" &&
            !Uri.parse(it.url).path.orEmpty().endsWith("/auth/api/auth/init/") &&
            !Uri.parse(it.url).path.orEmpty().endsWith("/auth/api/auth/initAnonymous") &&
            !Uri.parse(it.url).path.orEmpty().endsWith("cab/creditcardsforactivateblock") })
    }

    @Test fun loadedHistorySearchDirectionAndRetainedFilters() {
        val bank = launchSignedIn()
        // Direct home-card History is the current shortcut; its Back destination is details.
        compose.onNodeWithTag("live-account-history-00123456").showcaseScrollTo().showcaseClick()
        compose.waitUntil(10_000) { bank.historyReads == 1 && compose.onAllNodesWithTag("live-history-export").fetchSemanticsNodes().isNotEmpty() }
        assertCount(2)
        showcaseBeat("history-loaded-partial", 8000)
        compose.onNodeWithTag("live-account-number").assertTextContains("•••• 3456")
        compose.onNodeWithTag("live-account-reveal").showcaseScrollTo().showcaseClick()
        compose.onNodeWithTag("live-account-number").assertTextContains("00123456")
        showcaseBeat("history-account-identity", 4000)
        compose.onNodeWithTag("live-account-reveal").showcaseClick()
        compose.onNodeWithTag("live-account-number").assertTextContains("•••• 3456")
        compose.onNodeWithTag("live-history-search").showcaseScrollTo().showcaseTextInput("compra")
        hideFixtureKeyboard(compose)
        assertCount(1)
        showcaseBeat("history-search-results", 4000)
        compose.onNodeWithTag("live-history-IN").showcaseScrollTo().showcaseClick()
        compose.onNodeWithTag("live-history-IN").assertIsSelected()
        assertCount(0)
        compose.onNodeWithTag("live-history-export").assertIsNotEnabled()
        scrollTo(hasText("No hay movimientos que coincidan con estos filtros."))
        compose.onNodeWithText("No hay movimientos que coincidan con estos filtros.").assertIsDisplayed()
        showcaseBeat("history-no-matches", 8000)
        compose.onNodeWithTag("live-history-OUT").showcaseScrollTo().showcaseClick()
        compose.onNodeWithTag("live-history-OUT").assertIsSelected()
        assertCount(1)
        compose.onNode(hasScrollToIndexAction()).showcaseSwipe(true)
        scrollTo(hasText("Compra ficticia"))
        compose.onNodeWithText("Compra ficticia").assertIsDisplayed()
        showcaseBeat("history-outgoing-result", 8000)
        compose.onNodeWithContentDescription("Volver").showcaseClick()
        compose.onNodeWithTag("live-account-actions").assertExists()
        compose.onNodeWithTag("live-history-entry").showcaseScrollTo().showcaseClick()
        compose.onNodeWithTag("live-history-search").assertTextContains("compra")
        compose.onNodeWithTag("live-history-OUT").assertIsSelected()
        assertCount(1)
        showcaseBeat("history-retained-filters", 8000)
        assertReadOnly(bank)
    }

    @Test fun exportOnlyVisibleLoadedRowsToAndroidSharesheet() {
        val bank = launchSignedIn()
        // This second scene opens directly on loaded history; setup is excluded from capture.
        compose.onNodeWithTag("live-account-history-00123456").performScrollTo().performClick()
        compose.waitUntil(10_000) { bank.historyReads == 1 && compose.onAllNodesWithTag("live-history-export").fetchSemanticsNodes().isNotEmpty() }
        assertCount(2, captured = false)
        showcaseBeat("history-export-scope", 8000)
        compose.onNodeWithTag("live-history-OUT").showcaseScrollTo().showcaseClick()
        compose.onNodeWithTag("live-history-OUT").assertIsSelected()
        assertCount(1)
        // Privacy masks amounts on screen; the explicit CSV keeps original account/amount data.
        compose.onNodeWithTag("live-balance-privacy").showcaseClick()
        compose.onNode(hasScrollToIndexAction()).showcaseSwipe(true)
        scrollTo(hasText("Compra ficticia"))
        compose.onNodeWithText("Compra ficticia").assertIsDisplayed()
        compose.onNode(hasText("••••••") and hasAnySibling(hasText("Compra ficticia"))).assertIsDisplayed()
        showcaseBeat("history-private-screen", 8000)
        scrollTo(hasTestTag("live-history-export"))
        compose.onNodeWithTag("live-account-number").assertTextContains("•••• 3456")
        compose.onNodeWithTag("live-history-export").assertIsEnabled().showcaseClick()
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        try {
            compose.waitUntil(10_000) {
                automation.rootInActiveWindow?.packageName?.toString() in
                    setOf("android", "com.android.intentresolver", "com.google.android.intentresolver")
            }
            val chooser = requireNotNull(sharedChooser)
            assertEquals(Intent.ACTION_CHOOSER, chooser.action)
            @Suppress("DEPRECATION")
            val send = requireNotNull(chooser.getParcelableExtra<Intent>(Intent.EXTRA_INTENT))
            assertEquals(Intent.ACTION_SEND, send.action)
            assertEquals("text/csv", send.type)
            assertTrue(send.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
            assertEquals(0, send.flags and Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            @Suppress("DEPRECATION")
            val uri = requireNotNull(send.getParcelableExtra<Uri>(Intent.EXTRA_STREAM))
            assertEquals("content", uri.scheme)
            assertEquals("${compose.activity.packageName}.exports", uri.authority)
            assertEquals(uri, send.clipData!!.getItemAt(0).uri)
            val csv = compose.activity.contentResolver.openInputStream(uri)!!.bufferedReader(Charsets.UTF_8).use { it.readText() }
            assertTrue(csv.startsWith("origen,cuenta,alias,moneda,fecha,descripcion,referencia,monto\r\n"))
            assertTrue(csv.contains("\"MOVIMIENTOS_BANCARIOS_CARGADOS\",\"00123456\",\"Cuenta ficticia\",\"DOP\""))
            assertTrue(csv.endsWith(",\"Compra ficticia\",\"FICTION-HISTORY-01\",-25.75\r\n"))
            assertEquals(2, csv.split("\r\n").filter { it.isNotEmpty() }.size)
            assertFalse(csv.contains("Ingreso ficticio"))
            assertFalse(csv.contains("FICTION-HISTORY-02"))
            showcaseBeat("history-android-sharesheet", 8000)
        } finally {
            ShowcasePacing.log(JSONObject().put("type", "system-back").put("action", "dismiss-history-sharesheet"))
            assertTrue(automation.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK))
        }
        compose.waitUntil(10_000) { automation.rootInActiveWindow?.packageName?.toString() == compose.activity.packageName }
        compose.onNodeWithTag("live-history-search").assertExists()
        compose.onNodeWithTag("live-history-OUT").assertIsSelected()
        assertCount(1)
        compose.onNodeWithTag("live-history-export").assertIsEnabled()
        showcaseBeat("history-export-return", 8000)
        assertReadOnly(bank)
    }
}
