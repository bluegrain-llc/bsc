package com.santacruz.modern

import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.santacruz.modern.data.Account
import com.santacruz.modern.network.*
import com.santacruz.modern.security.*
import com.santacruz.modern.ui.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.io.File

internal class StatementFakeBank(val productType: String = "SAVINGS", val protected: Boolean = false) : BankTransport {
    val calls = mutableListOf<BankRequest>()
    var periods = """[{"DateStart":"2026-09-01","DateEnd":"2026-09-30","ExportStatement":true},{"DateStart":"2026-08-01","DateEnd":"2026-08-31","ExportStatement":false}]"""
    var catalogueStatus: Int? = null
    var pdfStatus: Int? = null

    override suspend fun execute(request: BankRequest): BankHttpResponse {
        calls += request
        val url = request.url
        fun ok(body: String) = BankHttpResponse(200, body)
        return when {
            url.endsWith("home/signOut") -> ok("""{"Code":"0000","Data":{}}""")
            url.endsWith("initAnonymous") -> ok("""{"Code":"0000","Data":{"Token":"fake-public"}}""")
            url.endsWith("/auth/api/auth/init/") -> ok("""{"Code":"0000","Data":{"Token":"fake-private","isDeviceSecure":true}}""")
            url.endsWith("summary/summary/accounts") -> ok("""[{"accountNumber":"001234","accountCurrency":"DOP","accountType":"$productType","alias":"Cuenta ficticia","availableBalance":100}]""")
            url.contains("StatementDates") -> catalogueStatus?.let { BankHttpResponse(it, "{}") } ?: ok(periods)
            url.contains("getAccountStatementDownloadFile") -> pdfStatus?.let { BankHttpResponse(it, "{}") }
                ?: BankHttpResponse(200, "", statementFixture(protected), "application/pdf")
            url.contains("getMyAccountsPayees") || url.contains("getAccountsThirdPartyPayees") || url.contains("getInterbankingPayees") -> ok("""{"Accounts":[],"Payees":[]}""")
            url.endsWith("creditcardsforactivateblock") -> ok("""{"CreditCards":[]}""")
            url.endsWith("getVisaCreditCards") || url.endsWith("getCardListNonUI") -> ok("[]")
            else -> error("Unexpected fake route: ${java.net.URI(url).path}")
        }
    }
    fun client() = MobileBankClient(ClientSigningConfiguration("fake-app", "fake-secret"), DeviceIdentity("fake-device", "Pixel", "Google", "Android"), this)
}
internal fun statementFixture(protected: Boolean = false) = InstrumentationRegistry.getInstrumentation().context.assets
    .open("statements/${if (protected) "protected" else "plain"}.pdf").use { it.readBytes() }

class StatementsScreenTest {
    @get:Rule val compose = visualFixtureRule()
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private fun waitFor(tag: String) = compose.waitUntil(10_000) { compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }
    private fun load(bank: StatementFakeBank): Pair<MobileBankClient, Account> {
        val client = bank.client()
        return client to runBlocking { client.login("fake-user", "fake-password"); client.accounts().single() }
    }
    private fun openParentStatements(bank: StatementFakeBank): MobileBankClient {
        val client = bank.client()
        val noLogin = object : SavedLogin {
            override fun available() = false
            override fun hasSavedCredentials() = false
            override fun save(credentials: BankCredentials, onSaved: () -> Unit, onError: (CharSequence) -> Unit) = Unit
            override fun unlock(onCredentials: (BankCredentials) -> Unit, onError: (CharSequence) -> Unit) = Unit
            override fun forget() = Unit
            override fun cancel() = Unit
        }
        compose.setFixtureContent { SpanishTestTheme { LiveBankScreen({}, { client }, { noLogin }) } }
        openFixtureLogin(compose)
        compose.onNodeWithTag("live-username").performScrollTo().performTextInput("fake-user")
        compose.onNodeWithTag("live-password").performScrollTo().performTextInput("fake-password")
        hideFixtureKeyboard(compose)
        compose.onNodeWithTag("live-login").performScrollTo().performClick()
        openFixtureProducts(compose)
        waitFor("live-accounts")
        compose.onNodeWithText("Cuenta ficticia").performScrollTo().performClick()
        waitFor("live-account-actions")
        compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasTestTag("live-statements-entry"))
        compose.onNodeWithTag("live-statements-entry").performClick()
        return client
    }
    private fun assertParentClosed() {
        waitFor("live-login-entry")
        compose.onNodeWithTag("live-accounts").assertDoesNotExist()
        compose.onNodeWithTag("live-account-actions").assertDoesNotExist()
        compose.onNodeWithText("Cuenta ficticia").assertDoesNotExist()
        assertTrue(File(context.cacheDir, "statement-previews").listFiles().orEmpty().isEmpty())
    }
    @Test fun unauthorizedStatementCatalogueClosesParentAndKeepsMoneyUncertainty() {
        val guard = PersistentSubmissionGuard(context)
        guard.acknowledgeReconciled(); guard.begin()
        try {
            val bank = StatementFakeBank().apply { catalogueStatus = 401 }
            openParentStatements(bank)
            assertParentClosed()
            compose.onNodeWithText("La sesión del banco expiró. Vuelve a iniciar sesión.", substring = true).assertExists()
            assertTrue(guard.isOutstanding())
            assertEquals(1, bank.calls.count { it.url.contains("StatementDates") })
        } finally { guard.acknowledgeReconciled() }
    }
    @Test fun forbiddenStatementDownloadClosesParentWithoutReturningToCachedAccounts() {
        val bank = StatementFakeBank().apply { pdfStatus = 403 }
        openParentStatements(bank)
        waitFor("statement-period-0")
        compose.onNodeWithTag("statement-period-0").performScrollTo().performClick()
        assertParentClosed()
        compose.onNodeWithText("La sesión del banco expiró. Vuelve a iniciar sesión.", substring = true).assertExists()
        assertEquals(1, bank.calls.count { it.responseType == BankResponseType.PDF })
    }
    @Test fun previewSessionValidationClosesParentAndDeletesPrivateFiles() {
        val bank = StatementFakeBank()
        val client = openParentStatements(bank)
        waitFor("statement-period-0")
        compose.onNodeWithTag("statement-period-0").performScrollTo().performClick()
        waitFor("statement-viewer")
        compose.runOnIdle { client.clearSession() }
        assertParentClosed()
        assertEquals(1, bank.calls.count { it.responseType == BankResponseType.PDF })
    }
    @Test fun listDoesNotDownloadUntilSelectedAndViewerPagesAndSharesOriginalPdf() {
        val bank = StatementFakeBank(); val (client, account) = load(bank)
        var shared: Intent? = null
        val wrapper = object : ContextWrapper(compose.activity) { override fun startActivity(intent: Intent) { shared = intent } }
        compose.setFixtureContent { CompositionLocalProvider(LocalContext provides wrapper) { SpanishTestTheme { LiveStatementsScreen(client, account, {}) } } }
        waitFor("statement-period-0")
        assertEquals(0, bank.calls.count { it.responseType == BankResponseType.PDF })
        compose.onNodeWithTag("statement-period-1").assertIsNotEnabled()
        compose.onNodeWithTag("statement-period-0").performScrollTo().performClick()
        waitFor("statement-viewer")
        waitFor("statement-image")
        captureClassicFixture(compose, "statements")
        compose.onNodeWithTag("statement-page").assertTextEquals("Página 1 de 2")
        compose.onNodeWithTag("statement-previous").assertIsNotEnabled()
        assertNull(shared)
        compose.onNodeWithTag("statement-next").performClick()
        compose.waitUntil(5000) { compose.onAllNodesWithText("Página 2 de 2").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("statement-next").assertIsNotEnabled()
        compose.onNodeWithTag("statement-zoom").performClick()
        compose.onNodeWithTag("statement-share").performClick()
        compose.waitUntil(5000) { shared != null }
        @Suppress("DEPRECATION") val send = shared!!.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)!!
        assertEquals("application/pdf", send.type)
        assertTrue(send.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
        val uri = send.clipData!!.getItemAt(0).uri
        assertEquals("statement-1234-2026-Sep.pdf", send.getStringExtra(Intent.EXTRA_TITLE))
        context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)!!.use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("statement-1234-2026-Sep.pdf", cursor.getString(0))
        }
        assertArrayEquals(statementFixture(), context.contentResolver.openInputStream(uri)!!.use { it.readBytes() })
        shared = null
        compose.onNodeWithTag("statement-open").performClick()
        compose.waitUntil(5000) { shared != null }
        @Suppress("DEPRECATION") val view = shared!!.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)!!
        assertEquals(Intent.ACTION_VIEW, view.action)
        assertEquals("application/pdf", view.type)
        assertTrue(view.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
        assertArrayEquals(statementFixture(), context.contentResolver.openInputStream(view.data!!)!!.use { it.readBytes() })
        val files = File(context.cacheDir, "statement-previews").listFiles().orEmpty()
        assertTrue(files.isNotEmpty())
        compose.onNodeWithTag("statements-back").performClick()
        waitFor("statement-period-0")
        assertTrue(files.none { it.exists() })
        assertEquals(1, bank.calls.count { it.responseType == BankResponseType.PDF })
        assertFalse(bank.calls.any { it.method == "POST" && !it.url.contains("/auth/") })
    }
    @Test fun logoutClosesPreviewWithoutReissuingTheDownload() {
        val bank = StatementFakeBank(); val (client, account) = load(bank)
        compose.setFixtureContent { SpanishTestTheme { LiveStatementsScreen(client, account, {}) } }
        waitFor("statement-period-0"); compose.onNodeWithTag("statement-period-0").performScrollTo().performClick(); waitFor("statement-viewer")
        compose.runOnIdle { client.clearSession() }
        compose.waitUntil(5000) { compose.onAllNodesWithTag("statement-viewer").fetchSemanticsNodes().isEmpty() }
        assertTrue(File(context.cacheDir, "statement-previews").listFiles().orEmpty().isEmpty())
        assertEquals(1, bank.calls.count { it.responseType == BankResponseType.PDF })
    }
    @Test fun protectedPdfCanBeSharedWithoutInventingAPreviewOrAskingForBankPassword() {
        val bank = StatementFakeBank(protected = true); val (client, account) = load(bank)
        compose.setFixtureContent { SpanishTestTheme { LiveStatementsScreen(client, account, {}) } }
        waitFor("statement-period-0"); compose.onNodeWithTag("statement-period-0").performScrollTo().performClick()
        waitFor("statement-preview-unavailable")
        compose.onNodeWithTag("statement-share").assertIsEnabled()
        compose.onNodeWithTag("statement-page").assertDoesNotExist()
        assertEquals(1, bank.calls.count { it.responseType == BankResponseType.PDF })
    }
    @Test fun accountEntryLoadsStatementsOnlyWhenOpened() {
        val bank = StatementFakeBank(); val client = bank.client()
        val noLogin = object : SavedLogin {
            override fun available() = false
            override fun hasSavedCredentials() = false
            override fun save(credentials: BankCredentials, onSaved: () -> Unit, onError: (CharSequence) -> Unit) = Unit
            override fun unlock(onCredentials: (BankCredentials) -> Unit, onError: (CharSequence) -> Unit) = Unit
            override fun forget() = Unit
            override fun cancel() = Unit
        }
        compose.setFixtureContent { SpanishTestTheme { LiveBankScreen({}, { client }, { noLogin }) } }
        openFixtureLogin(compose)
        compose.onNodeWithTag("live-username").performScrollTo().performTextInput("fake-user")
        compose.onNodeWithTag("live-password").performScrollTo().performTextInput("fake-password")
        compose.onNodeWithTag("live-login").performScrollTo().performClick()
        openFixtureProducts(compose)
        waitFor("live-accounts")
        assertFalse(bank.calls.any { it.url.contains("StatementDates") })
        compose.waitUntil(10_000) { compose.onAllNodes(isDialog()).fetchSemanticsNodes().isEmpty() }
        hideFixtureKeyboard(compose)
        compose.onNodeWithText("Cuenta ficticia").performScrollTo().performClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("live-accounts").fetchSemanticsNodes().isEmpty() }
        compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasTestTag("live-statements-entry"))
        compose.onNodeWithTag("live-statements-entry").performClick()
        waitFor("statement-period-0")
        assertEquals(1, bank.calls.count { it.url.contains("StatementDates") })
        compose.onNodeWithTag("statements-back").performClick()
        waitFor("live-account-actions")
    }
}
