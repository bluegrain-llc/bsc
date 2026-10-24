package com.santacruz.modern

import android.accessibilityservice.AccessibilityService
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.santacruz.modern.network.*
import com.santacruz.modern.security.BankCredentials
import com.santacruz.modern.security.SavedLogin
import com.santacruz.modern.security.TokenRecord
import com.santacruz.modern.security.TokenStore
import com.santacruz.modern.ui.LiveBankScreen
import com.santacruz.modern.ui.SmsAccessSettings
import java.net.URI
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.math.abs
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

/** Capture-only current banking Settings. All identities and bank responses are fictional. */
class ShowcaseSettingsChapterTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private class SettingsChapterBank : BankTransport {
        val requests = CopyOnWriteArrayList<BankRequest>()
        val unexpected = CopyOnWriteArrayList<String>()

        override suspend fun execute(request: BankRequest): BankHttpResponse {
            requests += request
            val path = URI(request.url).path
            val body = when (request.method to path) {
                "POST" to "/auth/api/auth/initAnonymous" ->
                    """{"Code":"0000","Data":{"Token":"fictional-settings-public","SessionTimeout":30}}"""
                "POST" to "/auth/api/auth/init/" ->
                    """{"Code":"0000","Data":{"Token":"fictional-settings-private","isDeviceSecure":true,"IsPersonalUser":true,"customerId":"fictional-settings-owner","SessionTimeout":30}}"""
                "GET" to "${BankProtocol.API}summary/summary/accounts" ->
                    """[{"accountNumber":"00123456","alias":"Cuenta ficticia de ajustes","accountCurrency":"DOP","accountType":"SAVINGS","availableBalance":"1500.25"}]"""
                "POST" to "${BankProtocol.API}cab/creditcardsforactivateblock" -> """{"CreditCards":[]}"""
                "GET" to "${BankProtocol.API}cab/getVisaCreditCards" -> "[]"
                "GET" to "${BankProtocol.API}digitalWallet/getCardListNonUI" -> """{"Code":"0000","Data":[]}"""
                "GET" to "${BankProtocol.API}payee/getMyAccountsPayees",
                "GET" to "${BankProtocol.API}payee/getAccountsThirdPartyPayees",
                "GET" to "${BankProtocol.API}payee/getInterbankingPayees" ->
                    """{"Accounts":[{"number":"00123456","currency":"DOP","alias":"Cuenta ficticia de ajustes","typeShortName":"SAVINGS","availableBalance":"1500.25"}],"Payees":[]}"""
                "GET" to "${BankProtocol.API}home/getFAQ" ->
                    """{"groups":[{"description":"APP","groupName":"APP"}],"faqs":[{"question":"Consulta ficticia de ayuda","answer":"<p>Respuesta ficticia para esta demostración. Consulta siempre los canales oficiales.</p>","groupName":"APP"}]}"""
                "GET" to "${BankProtocol.API}account/searchTransactions" -> {
                    assertEquals("00123456", android.net.Uri.parse(request.url).getQueryParameter("accountNumber"))
                    """{"maxResults":1,"transactions":[{"postedDate":"2026-10-14T12:00:00Z","description":"Movimiento ficticio de revisión","type":"DEBIT","amount":25.75,"referenceNumber":"FICTION-SETTINGS-01"}]}"""
                }
                else -> {
                    unexpected += "${request.method} $path"
                    error("Unexpected Settings capture request: ${request.method} $path")
                }
            }
            return BankHttpResponse(200, body)
        }
    }

    private class SettingsChapterSavedLogin : SavedLogin {
        override fun available() = false
        override fun hasSavedCredentials() = false
        override fun save(credentials: BankCredentials, onSaved: () -> Unit, onError: (CharSequence) -> Unit) =
            error("Settings capture must not save credentials")
        override fun unlock(onCredentials: (BankCredentials) -> Unit, onError: (CharSequence) -> Unit) =
            error("Settings capture must not request biometrics")
        override fun forget() = Unit
        override fun cancel() = Unit
    }

    private class SettingsChapterTokenStore : TokenStore {
        override fun read(): TokenRecord? = null
        override fun write(record: TokenRecord) = error("Settings capture must not enroll a token")
        override fun clear() = error("Settings capture must not revoke a token")
    }

    private fun launchSignedIn(): SettingsChapterBank {
        val bank = SettingsChapterBank()
        val client = MobileBankClient(
            ClientSigningConfiguration("fictional-settings-app", "fictional-settings-secret"),
            DeviceIdentity("fictional-settings-device", "Pixel", "Google", "Android", "15"), bank,
        )
        val savedLogin = SettingsChapterSavedLogin()
        val tokenStore = SettingsChapterTokenStore()
        compose.setContent {
            SpanishTestTheme {
                LiveBankScreen(onExit = {}, clientFactory = { client },
                    savedLoginFactory = { savedLogin }, tokenStoreFactory = { tokenStore })
            }
        }
        // The capture lifecycle treats these credential actions as quiet setup.
        openFixtureLogin(compose)
        compose.onNodeWithTag("live-username").showcaseTextInput("fictional-settings-user")
        compose.onNodeWithTag("live-password").showcaseTextInput("fictional-settings-password")
        hideFixtureKeyboard(compose)
        compose.onNodeWithTag("live-login").performScrollTo().showcaseClick()
        compose.waitUntil(10_000) {
            compose.onNodeWithTag("live-accounts").isDisplayed() &&
                listOf("creditcardsforactivateblock", "getVisaCreditCards", "getCardListNonUI",
                    "getMyAccountsPayees", "getAccountsThirdPartyPayees", "getInterbankingPayees").all { route ->
                    bank.requests.count { URI(it.url).path.endsWith(route) } == 1
                }
        }
        compose.waitForIdle()
        return bank
    }

    // A viewport-edge sliver is not enough to demonstrate or tap a control.
    private fun readable(node: SemanticsNodeInteraction): Boolean {
        if (!node.isDisplayed()) return false
        val clipped = node.getBoundsInRoot()
        val full = node.getUnclippedBoundsInRoot()
        return abs(clipped.left.value - full.left.value) <= 1f &&
            abs(clipped.top.value - full.top.value) <= 1f &&
            abs(clipped.right.value - full.right.value) <= 1f &&
            abs(clipped.bottom.value - full.bottom.value) <= 1f
    }

    private fun reveal(matcher: SemanticsMatcher, up: Boolean = true): SemanticsNodeInteraction {
        repeat(8) {
            val node = compose.onNode(matcher)
            if (readable(node)) return node
            compose.onRoot().showcaseSwipe(up)
        }
        return compose.onNode(matcher).also {
            assertTrue("Settings capture target must be fully readable: $matcher", readable(it))
        }
    }

    // Match SpanishTestTheme even when the emulator's system language differs.
    private fun label(resource: Int): String {
        val configuration = android.content.res.Configuration(compose.activity.resources.configuration).apply {
            setLocale(java.util.Locale.forLanguageTag("es-DO"))
        }
        return compose.activity.createConfigurationContext(configuration).getString(resource)
    }

    private fun openSettings() {
        compose.onNodeWithTag("live-more-actions").showcaseClick()
        compose.onNodeWithTag("live-settings").showcaseClick()
        compose.onNodeWithTag("language-setting").assertIsDisplayed()
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("token-settings-inactive").fetchSemanticsNodes().isNotEmpty() }
    }

    private fun back(destinationTag: String) {
        assertTrue(InstrumentationRegistry.getInstrumentation().uiAutomation
            .showcaseGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK))
        // Accessibility accepts Back before the destination is necessarily drawn.
        compose.waitUntil(10_000) {
            compose.onAllNodesWithTag(destinationTag).fetchSemanticsNodes().isNotEmpty()
        }
        compose.waitForIdle()
    }

    private fun assertReadOnly(bank: SettingsChapterBank) {
        assertTrue("Unexpected routes: ${bank.unexpected}", bank.unexpected.isEmpty())
        assertTrue("Settings/help/reconciliation must never submit a bank write", bank.requests.none {
            it.method != "GET" && URI(it.url).path !in setOf(
                "/auth/api/auth/initAnonymous", "/auth/api/auth/init/",
                "${BankProtocol.API}cab/creditcardsforactivateblock", // Read-only card catalogue.
            )
        })
        assertEquals(1, bank.requests.count { URI(it.url).path == "/auth/api/auth/init/" })
    }

    @Test fun deliveryPreferenceReturnsToSms() {
        val bank = launchSignedIn()
        val baseline = bank.requests.toList()
        val settings = SmsAccessSettings(InstrumentationRegistry.getInstrumentation().targetContext)
        try {
            openSettings()
            // Reach the full guidance before showing the switch; this is app guidance,
            // not an Android one-message approval dialog or a permanent SMS grant.
            reveal(hasText(label(R.string.sms_autofill_help)))
            showcaseBeat("configuration", 10_000)
            reveal(hasTestTag("sms-assistance-switch")).assertIsOn().showcaseClick()
            assertFalse(settings.assistanceEnabled())
            showcaseBeat("settings-disabled", 6000)
            compose.onNodeWithTag("sms-assistance-switch").showcaseClick()
            assertTrue(settings.assistanceEnabled())
            assertEquals("SMS", settings.preferredMedium())
            showcaseBeat("settings-enabled", 8000)

            reveal(hasText(label(R.string.msg_ask))).showcaseClick()
            assertNull(settings.preferredMedium())
            compose.onNodeWithText(label(R.string.msg_ask)).assertIsSelected()
            showcaseBeat("settings-ask", 6000)
            reveal(hasText(label(R.string.msg_email_81e1b))).showcaseClick()
            assertEquals("EMAIL", settings.preferredMedium())
            compose.onNodeWithText(label(R.string.msg_email_81e1b)).assertIsSelected()
            showcaseBeat("settings-email", 6000)
            reveal(hasText("SMS")).showcaseClick()
            assertEquals("SMS", settings.preferredMedium())
            compose.onNodeWithText("SMS").assertIsSelected()
            reveal(hasText(label(R.string.msg_we_will_use_your_choice_when_the_bank_offers)))
            showcaseBeat("settings-sms", 8000)
            assertEquals("Local settings must not contact the bank", baseline, bank.requests.toList())
            assertReadOnly(bank)
        } finally {
            // Restore before the generated test-body finally calls ShowcaseScript.finish().
            settings.setAssistanceEnabled(true)
            settings.setPreferredMedium("SMS")
        }
    }

    @Test fun privacyFaqAndLogoutConfirmation() {
        val bank = launchSignedIn()
        val baseline = bank.requests.toList()
        openSettings()
        showcaseBeat("settings-02-current-settings", 5000)
        reveal(hasTestTag("privacy-open-settings")).showcaseClick()
        compose.onNodeWithTag("privacy-policy-body").assertExists()
        showcaseBeat("settings-02-privacy", 10_000)
        compose.onRoot().showcaseSwipe(true)
        showcaseBeat("settings-02-privacy-reading", 6000)
        back("language-setting")
        compose.onNodeWithTag("language-setting").assertIsDisplayed()
        back("live-accounts")
        compose.onNodeWithTag("live-accounts").assertExists()
        assertEquals("Reading privacy must not contact the bank", baseline, bank.requests.toList())

        compose.onNodeWithTag("live-more-actions").showcaseClick()
        compose.onNodeWithTag("live-faq").showcaseClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithText("Consulta ficticia de ayuda").fetchSemanticsNodes().isNotEmpty() }
        reveal(hasText("Consulta ficticia de ayuda")).showcaseClick()
        reveal(hasText("Respuesta ficticia para esta demostración. Consulta siempre los canales oficiales."))
        showcaseBeat("settings-02-faq", 8000)
        back("live-accounts")
        compose.onNodeWithTag("live-accounts").assertExists()
        compose.onNodeWithTag("live-more-actions").showcaseClick()
        compose.onNodeWithTag("live-logout").showcaseClick()
        compose.onNodeWithText(label(R.string.msg_your_account_details_will_no_longer_be_displayed_in)).assertIsDisplayed()
        showcaseBeat("settings-02-logout-confirmation", 8000)
        // Show the real cancel path so signed-out login never enters this chapter's footage.
        compose.onNodeWithText(label(R.string.msg_continue_here)).showcaseClick()
        compose.onNodeWithTag("live-accounts").assertExists()
        compose.onNodeWithTag("live-login-entry").assertDoesNotExist()
        showcaseBeat("settings-02-session-retained", 5000)
        assertEquals(1, bank.requests.count { URI(it.url).path.endsWith("home/getFAQ") })
        assertEquals("Only one explicit FAQ read may follow local settings", baseline.size + 1, bank.requests.size)
        assertReadOnly(bank)
    }

    @Test fun loadedHistoryAndExplicitReconciliation() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val guard = PersistentSubmissionGuard(context)
        assertFalse("Capture checkout must start without an outstanding money marker", guard.isOutstanding())
        val marker = guard.begin() // Synthetic pre-existing uncertain operation, not a fabricated result screen.
        try {
            val bank = launchSignedIn()
            val warning = label(R.string.msg_there_is_an_operation_whose_result_you_must_check_cf929)
            reveal(hasText(warning))
            compose.onNodeWithTag("live-history-reconcile").assertDoesNotExist()
            assertTrue(guard.isOutstanding())
            showcaseBeat("settings-03-existing-uncertainty", 10_000)
            reveal(hasTestTag("live-account-history-00123456")).showcaseClick()
            compose.waitUntil(10_000) { compose.onAllNodesWithTag("live-history-reconcile").fetchSemanticsNodes().isNotEmpty() }
            reveal(hasText("Movimiento ficticio de revisión"))
            reveal(hasText("FICTION-SETTINGS-01", substring = true))
            assertTrue("Keep the movement title and reference readable together",
                readable(compose.onNodeWithText("Movimiento ficticio de revisión")))
            assertTrue(guard.isOutstanding())
            showcaseBeat("settings-03-loaded-history", 10_000)
            reveal(hasTestTag("live-history-reconcile"), up = false).showcaseClick()
            compose.onNodeWithTag("live-history-reconcile-checked").assertIsOff()
            compose.onNodeWithTag("live-history-reconcile-confirm").assertIsNotEnabled()
            showcaseBeat("settings-03-owner-check", 10_000)
            compose.onNodeWithTag("live-history-reconcile-checked").showcaseClick()
            compose.onNodeWithTag("live-history-reconcile-confirm").assertIsEnabled()
            assertTrue(guard.isOutstanding())
            compose.onNodeWithTag("live-history-reconcile-confirm").showcaseClick()
            assertFalse(PersistentSubmissionGuard(context).isOutstanding())
            reveal(hasText(label(R.string.msg_your_review_was_registered_the_previous_operation_is_not)), up = false)
            compose.onNodeWithTag("live-history-reconcile").assertDoesNotExist()
            showcaseBeat("settings-03-review-recorded", 8000)
            assertEquals(1, bank.requests.count { URI(it.url).path.endsWith("account/searchTransactions") })
            assertReadOnly(bank)
        } finally {
            // Remove only this capture's synthetic marker if a failed assertion left it behind.
            guard.resolve(marker)
        }
    }
}
