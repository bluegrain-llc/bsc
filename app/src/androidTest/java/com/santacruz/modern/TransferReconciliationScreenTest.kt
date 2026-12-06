package com.santacruz.modern

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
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

/** Real transfer reconciliation UI with fictional requests and controlled marker-storage failure. */
class TransferReconciliationScreenTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private enum class Entry { GENERAL, FIXED_ACCOUNT, CARD_DETAIL }
    private class RemovalFailure { var enabled = false }

    /** Strong partial-success fixture: apply removal first, then report failure; other writes stay healthy. */
    private class GuardContext(base: Context, private val failure: RemovalFailure) : ContextWrapper(base) {
        override fun getApplicationContext(): Context = this
        override fun getSharedPreferences(name: String, mode: Int): SharedPreferences {
            val actual = baseContext.applicationContext.getSharedPreferences(name, mode)
            if (name != "santacruz_submission_safety") return actual
            return object : SharedPreferences by actual {
                override fun edit(): SharedPreferences.Editor {
                    val editor = actual.edit()
                    var removingMarker = false
                    return object : SharedPreferences.Editor by editor {
                        override fun remove(key: String?): SharedPreferences.Editor {
                            if (key == "outstanding_operation") removingMarker = true
                            editor.remove(key)
                            return this
                        }
                        override fun commit(): Boolean {
                            val committed = editor.commit()
                            return if (removingMarker && failure.enabled) false else committed
                        }
                    }
                }
            }
        }
    }

    private class Bank : BankTransport {
        val quotes = mutableListOf<JsonObject>()
        val routes = mutableListOf<String>()
        override suspend fun execute(request: BankRequest): BankHttpResponse {
            val route = java.net.URI(request.url).path.substringAfterLast('/')
            routes += route
            val body = when {
                request.url.contains("initAnonymous") -> """{"Code":"0000","Data":{"Token":"fake-anonymous"}}"""
                request.url.contains("/auth/api/auth/init/") -> """{"Code":"0000","Data":{"Token":"fake-private","isDeviceSecure":true}}"""
                route in setOf("getMyAccountsPayees", "getAccountsThirdPartyPayees", "getInterbankingPayees", "getCreditCardPayees") -> {
                    val card = route == "getCreditCardPayees"
                    val number = if (card) "554433" else "200002"
                    val type = if (card) "CREDIT_CARD" else "ACCOUNT"
                    """{"Accounts":[{"number":"100001","currency":"DOP","typeShortName":"SAVINGS","alias":"Fictional payer one"},{"number":"100002","currency":"DOP","typeShortName":"SAVINGS","alias":"Fictional payer two"}],"Payees":[{"number":"$number","currency":"DOP","alias":"Fictional recipient","payeeType":"$type"}]}"""
                }
                route == "getCreditCardBalance" -> """{"currency":"DOP","currentBalance":100,"minPayment":10}"""
                route == "checkTransaction" -> {
                    val input = Json.parseToJsonElement(request.body!!).jsonObject
                    quotes += input
                    JsonObject(input + buildJsonObject {
                        put("currencyFrom", "DOP"); put("currencyTo", "DOP")
                        put("commissionAmount", 0); put("electronicTaxAmount", 0)
                    }).toString()
                }
                route == "submitTransaction" -> throw java.io.IOException("Fictional post-send timeout")
                else -> error("Unexpected fake-bank route $route")
            }
            return BankHttpResponse(200, body)
        }
    }

    private val first = Account("first", "Fictional payer one", "100001", Currency.DOP, 100000)
    private val second = Account("second", "Fictional payer two", "100002", Currency.DOP, 100000)
    private val failure = RemovalFailure()
    @After fun cleanup() {
        failure.enabled = false
        PersistentSubmissionGuard(compose.activity).acknowledgeReconciled()
    }
    private fun waitFor(tag: String) = compose.waitUntil(10_000) {
        compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    }
    private fun input(tag: String) = compose.onNode(hasSetTextAction() and hasAnyAncestor(hasTestTag(tag)))
    private fun assertEmpty(tag: String, picker: Boolean = false) {
        val node = if (picker) input(tag) else compose.onNodeWithTag(tag)
        node.assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString("")))
    }

    private fun verify(entry: Entry) {
        cleanup()
        val bank = Bank()
        val client = MobileBankClient(ClientSigningConfiguration("fake-app", "fake-secret"),
            DeviceIdentity("fake-device", "Pixel", "Google", "Android"), bank)
        runBlocking { client.login("fake-user", "fake-password") }
        val historyTargets = mutableListOf<Account?>()
        val guarded = GuardContext(compose.activity, failure)
        val products = listOf(first, second).map { LiveAccountProduct(it, buildJsonObject { put("accountType", "SAVINGS") }) }
        val card = LiveCard("fake-card", LiveCardType.CREDIT, "Fictional card", "4433", "ACTIVE", profileIds = setOf("554433"), paymentEligible = true)
        compose.setContent { SpanishTestTheme {
            CompositionLocalProvider(LocalContext provides GuardContext(LocalContext.current, failure)) {
                LiveTransferScreen(client, {}, {}, paymentMode = entry == Entry.CARD_DETAIL,
                    initialSourceAccount = second.takeIf { entry == Entry.FIXED_ACCOUNT },
                    initialCard = card.takeIf { entry == Entry.CARD_DETAIL }, accountProducts = products,
                    onReviewHistory = { historyTargets += it })
            }
        } }
        val prefix = if (entry == Entry.CARD_DETAIL) "live-payment" else "live-transfer"
        compose.waitUntil(10_000) { compose.onAllNodes(hasTestTag("$prefix-amount") and isEnabled()).fetchSemanticsNodes().isNotEmpty() }
        if (entry == Entry.FIXED_ACCOUNT) compose.onNodeWithTag("$prefix-source").assertDoesNotExist()
        else {
            assertEmpty("$prefix-source", picker = true)
            input("$prefix-source").performScrollTo().performClick()
            compose.onNode(hasText("Ahorros · •••• 100002") and hasClickAction()).performClick()
        }
        if (entry != Entry.CARD_DETAIL) {
            compose.onNodeWithText("Entre mis cuentas").performScrollTo().performClick()
            input("$prefix-destination").performScrollTo().performClick()
            compose.onNode(hasText("Fictional recipient", substring = true) and hasClickAction()).performClick()
        }
        compose.onNodeWithTag("$prefix-amount").performScrollTo().performTextInput("10.00")
        hideFixtureKeyboard(compose)
        compose.onNodeWithTag("$prefix-additional-details").performScrollTo().performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick) { it() }
        compose.onNodeWithTag("$prefix-note").performScrollTo().performTextInput("Fictional reconciliation memo")
        hideFixtureKeyboard(compose)
        compose.onNodeWithTag("$prefix-next").performScrollTo().assertIsDisplayed().assertIsEnabled()
            .performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick) { it() }
        waitFor("$prefix-submit")
        assertEquals("100002", bank.quotes.single()["accountFrom"]!!.jsonPrimitive.content)
        compose.onNodeWithTag("$prefix-submit").performScrollTo().performClick()
        compose.waitUntil(10_000) { bank.routes.count { it == "submitTransaction" } == 1 && PersistentSubmissionGuard(guarded).isOutstanding() }
        compose.waitUntil(10_000) { compose.onAllNodesWithText("Entendido").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Entendido").performClick()
        waitFor("$prefix-reconcile")

        fun openFreshConfirmation() {
            compose.onNodeWithTag("$prefix-reconcile").performScrollTo().performClick()
            compose.onNodeWithTag("live-reconciliation-checked").assertIsOff()
            compose.onNodeWithTag("live-reconciliation-confirm").assertIsNotEnabled()
        }
        fun assertRetainedUnknown() {
            assertTrue(PersistentSubmissionGuard(guarded).isOutstanding())
            compose.onNodeWithText("Volver a mis cuentas y revisar").performScrollTo().performClick()
            compose.runOnIdle { assertEquals(second, historyTargets.last()) }
            assertEquals(1, bank.routes.count { it == "submitTransaction" })
            assertEquals(1, bank.quotes.size)
        }
        openFreshConfirmation()
        compose.onNodeWithTag("live-reconciliation-checked").performClick()
        compose.onNodeWithTag("live-reconciliation-cancel").performClick()
        assertRetainedUnknown()

        openFreshConfirmation()
        compose.runOnIdle { failure.enabled = true }
        compose.onNodeWithTag("live-reconciliation-checked").performClick()
        compose.onNodeWithTag("live-reconciliation-confirm").performClick()
        compose.onNodeWithText("No se pudo guardar tu revisión.", substring = true).assertExists()
        assertRetainedUnknown()
        compose.runOnIdle { failure.enabled = false }
        openFreshConfirmation()
        compose.onNodeWithTag("live-reconciliation-checked").performClick()
        compose.onNodeWithTag("live-reconciliation-confirm").performClick()
        compose.waitUntil(10_000) { compose.onAllNodes(hasTestTag("$prefix-amount") and isEnabled()).fetchSemanticsNodes().isNotEmpty() }
        assertFalse(PersistentSubmissionGuard(guarded).isOutstanding())
        assertEmpty("$prefix-amount")
        assertEmpty("$prefix-note")
        if (entry == Entry.FIXED_ACCOUNT) {
            compose.onNodeWithTag("$prefix-source").assertDoesNotExist()
            compose.onNodeWithText("Ahorros · •••• 100002").assertExists()
            compose.onNodeWithText("RD$").assertExists()
        } else assertEmpty("$prefix-source", picker = true)
        if (entry != Entry.CARD_DETAIL) assertEmpty("$prefix-destination", picker = true)
        assertEquals(1, bank.routes.count { it == "submitTransaction" })
        assertEquals(1, bank.quotes.size)
    }

    @Test fun generalReconciliationResetsDraftOnlyAfterSuccessfulStoredAcknowledgment() = verify(Entry.GENERAL)
    @Test fun fixedAccountReconciliationKeepsOnlyConfiguredSource() = verify(Entry.FIXED_ACCOUNT)
    @Test fun cardDetailReconciliationClearsManualFundingChoice() = verify(Entry.CARD_DETAIL)
}
