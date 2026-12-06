package com.santacruz.modern

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.santacruz.modern.data.BankRepository
import com.santacruz.modern.data.MemoryPersistence
import com.santacruz.modern.ui.AndroidPersistence
import com.santacruz.modern.ui.TermsAcceptanceStore
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/** End-to-end demo checks; never enters real bank credentials or calls monetary APIs. */
class BankingFlowTest {
    @get:Rule val compose = createEmptyComposeRule()
    private lateinit var scenario: ActivityScenario<DemoActivity>
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val preferences get() = context.getSharedPreferences("santacruz_demo", 0)
    private fun snapshot() = BankRepository(MemoryPersistence(preferences.getString(AndroidPersistence.STATE_KEY, null))).snapshot()

    @Before fun freshDemo() {
        preferences.edit().clear().commit()
        check(TermsAcceptanceStore(context).accept())
        scenario = ActivityScenario.launch(DemoActivity::class.java)
        scenario.onActivity { com.santacruz.modern.i18n.AppLanguage.set("es") }
    }
    @After fun close() { scenario.close() }
    private fun tap(tag: String) = compose.onNodeWithTag(tag).performScrollTo().performClick()
    private fun waitFor(tag: String) = compose.waitUntil(10_000) {
        compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    }
    private fun enter() { waitFor("welcome-enter"); tap("welcome-enter"); waitFor("nav-home") }

    @Test fun demoTaskRetainsThemeStatusIconsAboveForestHeader() {
        enter()
        compose.onNodeWithText("Ahorro en pesos").performClick()
        tap("account-transfer-entry")
        waitFor("transfer-amount")
        compose.waitForIdle()
        scenario.onActivity { activity ->
            val light = activity.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK != android.content.res.Configuration.UI_MODE_NIGHT_YES
            assertEquals(light, androidx.core.view.WindowCompat.getInsetsController(activity.window, activity.window.decorView).isAppearanceLightStatusBars)
        }
    }

    @Test fun transferRequiresCorrectAuthorizationAndPersistsOnceAcrossActivityRestart() {
        enter()
        val before = snapshot()
        compose.onNodeWithText("Ahorro en pesos").performClick()
        tap("account-transfer-entry")
        compose.onNodeWithTag("transfer-amount").performTextInput("100.50")
        tap("transfer-next")
        waitFor("confirm-code")
        assertEquals(before, snapshot())
        compose.onNodeWithTag("confirm-code").performTextInput("000000")
        tap("confirm-submit")
        compose.onNodeWithText("Código incorrecto. El código de prueba es 123456.").assertExists()
        assertEquals(before, snapshot())
        compose.onNodeWithTag("confirm-code").performTextClearance()
        compose.onNodeWithTag("confirm-code").performTextInput("123456")
        tap("confirm-submit")
        compose.waitUntil(10_000) { snapshot().receipts.size == 1 }
        compose.onAllNodesWithText("No se movió dinero real.", substring = true).onFirst().assertExists()
        val after = snapshot()
        assertEquals(before.accounts.first { it.id == "dop-savings" }.balanceMinor - 10050,
            after.accounts.first { it.id == "dop-savings" }.balanceMinor)
        assertEquals(before.accounts.first { it.id == "dop-current" }.balanceMinor + 10050,
            after.accounts.first { it.id == "dop-current" }.balanceMinor)
        assertEquals(before.transactions.size + 2, after.transactions.size)
        scenario.recreate()
        compose.onAllNodesWithText("No se movió dinero real.", substring = true).onFirst().assertExists()
        // A configuration change retains the ViewModel/receipt; a fresh Activity reads disk.
        scenario.close()
        scenario = ActivityScenario.launch(DemoActivity::class.java)
        scenario.onActivity { com.santacruz.modern.i18n.AppLanguage.set("es") }
        waitFor("nav-home")
        assertEquals(after, snapshot())
    }

    @Test fun servicePaymentReviewDoesNotDebitUntilConfirmed() {
        enter()
        val before = snapshot()
        compose.onNodeWithText("Ahorro en pesos").performClick()
        tap("account-payment-entry")
        waitFor("payment-amount")
        compose.onNodeWithTag("payment-amount").performTextClearance()
        compose.onNodeWithTag("payment-amount").performTextInput("100.00")
        tap("payment-next")
        waitFor("confirm-code")
        assertEquals(before, snapshot())
        compose.onNodeWithTag("confirm-code").performTextInput("123456")
        tap("confirm-submit")
        compose.waitUntil(10_000) { snapshot().receipts.size == 1 }
        val after = snapshot()
        assertEquals(before.accounts.first().balanceMinor - 10000, after.accounts.first().balanceMinor)
        assertEquals(before.bills.first().amountMinor - 10000, after.bills.first().amountMinor)
        assertFalse(after.bills.first().paid)
    }

    @Test fun invalidAmountKeepsFormAndBalanceIntact() {
        enter()
        val before = snapshot()
        compose.onNodeWithText("Ahorro en pesos").performClick()
        tap("account-transfer-entry")
        compose.onNodeWithTag("transfer-amount").performTextInput("999999999.99")
        tap("transfer-next")
        compose.onNodeWithText("Saldo insuficiente en la cuenta de origen.").assertExists()
        compose.onNodeWithTag("transfer-amount").assertTextContains("999999999.99")
        compose.onNodeWithTag("confirm-code").assertDoesNotExist()
        assertEquals(before, snapshot())
    }

    @Test fun accountDetailsHideLedgerUntilHistoryActionAndBackReturnsToActions() {
        enter()
        compose.onNodeWithText("Ahorro en pesos").performClick()
        compose.onNodeWithTag("account-history-entry").assertExists()
        compose.onNodeWithTag("account-history").assertDoesNotExist()
        tap("account-history-entry")
        compose.onNodeWithTag("account-history").assertExists()
        compose.onNode(hasText("Volver") or hasContentDescription("Volver")).performClick()
        compose.onNodeWithTag("account-history-entry").assertExists()
        compose.onNodeWithTag("account-history").assertDoesNotExist()
    }
}
