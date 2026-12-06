package com.santacruz.modern

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.santacruz.modern.data.Money
import com.santacruz.modern.network.*
import com.santacruz.modern.ui.LiveTransferScreen
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

/** Full parent transfer -> saved beneficiary -> refreshed transfer, using fictional bank data only. */
class TransferBeneficiaryRoundTripTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    private enum class FreshRecipient { UNIQUE, AMBIGUOUS, UNAVAILABLE }
    private enum class FreshPayer { REORDERED, AMBIGUOUS, UNAVAILABLE }

    private class Bank(
        val recipient: FreshRecipient = FreshRecipient.UNIQUE,
        val payer: FreshPayer = FreshPayer.REORDERED,
    ) : BankTransport {
        var saved = false
        val writes = mutableListOf<JsonObject>()
        val quotes = mutableListOf<JsonObject>()
        val routes = mutableListOf<String>()

        private fun payer(number: String, alias: String) = buildJsonObject {
            put("number", number); put("currency", "DOP"); put("alias", alias)
            put("typeShortName", "SAVINGS"); put("availableBalance", if (saved) 900 else 1000)
        }
        private fun payee(id: String, number: String, alias: String) = buildJsonObject {
            put("number", id); put("payeeNumber", number); put("currency", "DOP")
            put("alias", alias); put("payeeType", "BANK"); put("typeShortName", "SAVINGS")
        }
        private fun transferContext(route: String): String {
            val selected = payer("100002", "Selected fictional payer")
            val other = payer("100001", "Other fictional payer")
            val accounts = if (!saved) listOf(other, selected) else when (payer) {
                FreshPayer.REORDERED -> listOf(selected, other)
                FreshPayer.AMBIGUOUS -> listOf(selected, other, selected)
                FreshPayer.UNAVAILABLE -> listOf(other)
            }
            val old = payee("800808", "99887766", "Existing fictional recipient")
            val registered = payee("700707", "123456", "Freshly registered recipient")
            val sameSuffix = payee("600606", "99123456", "Other recipient with same suffix")
            val recipients = if (route != "getAccountsThirdPartyPayees") emptyList() else if (!saved) listOf(old) else when (recipient) {
                FreshRecipient.UNIQUE -> listOf(sameSuffix, registered, old)
                FreshRecipient.AMBIGUOUS -> listOf(registered, sameSuffix, payee("700708", "000123456", "Ambiguous registered recipient"))
                FreshRecipient.UNAVAILABLE -> listOf(sameSuffix, old)
            }
            return buildJsonObject {
                put("Accounts", JsonArray(accounts)); put("Payees", JsonArray(recipients))
            }.toString()
        }
        override suspend fun execute(request: BankRequest): BankHttpResponse {
            val route = java.net.URI(request.url).path.substringAfterLast('/')
            routes += route
            val body = when {
                request.url.contains("initAnonymous") -> """{"Code":"0000","Data":{"Token":"fake-anonymous"}}"""
                request.url.contains("/auth/api/auth/init/") -> """{"Code":"0000","Data":{"Token":"fake-private","isDeviceSecure":true}}"""
                route in setOf("getMyAccountsPayees", "getAccountsThirdPartyPayees", "getInterbankingPayees") -> transferContext(route)
                route == "getBankPayeesList" -> "[]"
                route == "getCompanyServices" -> """{"CompaniesServices":[]}"""
                route == "getCurrencyList" -> """[{"shortName":"DOP","label":"Pesos ficticios"}]"""
                route == "validatePayee" -> """{"PayeesInfo":{"customerName":"Freshly registered recipient","type":"SAVING","currency":"DOP"}}"""
                route == "addPayee" -> {
                    writes += Json.parseToJsonElement(request.body!!).jsonObject
                    saved = true
                    // This acknowledgment identity must never select the transfer destination.
                    """{"id":"ack-only","number":"99999999"}"""
                }
                route == "checkTransaction" -> {
                    val quote = Json.parseToJsonElement(request.body!!).jsonObject
                    quotes += quote
                    JsonObject(quote + buildJsonObject {
                        put("currencyFrom", "DOP"); put("currencyTo", "DOP")
                        put("commissionAmount", 0); put("electronicTaxAmount", 0)
                    }).toString()
                }
                else -> error("Unexpected fake-bank route $route")
            }
            return BankHttpResponse(200, body)
        }
    }

    @After fun cleanup() {
        PersistentSubmissionGuard(context).acknowledgeReconciled()
        PersistentSubmissionGuard(context, "beneficiaries").acknowledgeReconciled()
    }

    private fun waitFor(tag: String) = compose.waitUntil(10_000) {
        compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    }
    private fun input(tag: String) = compose.onNode(hasSetTextAction() and hasAnyAncestor(hasTestTag(tag)))

    private fun scanClient(bank: Bank): MobileBankClient {
        cleanup()
        val client = MobileBankClient(ClientSigningConfiguration("fake-app", "fake-secret"),
            DeviceIdentity("fake-device", "Pixel", "Google", "Android"), bank)
        runBlocking { client.login("fake-user", "fake-password") }
        return client
    }
    private val scanSource = com.santacruz.modern.data.Account("100002", "Selected fictional payer", "100002", com.santacruz.modern.data.Currency.DOP, 100000)
    private fun recipientCode(number: String) = com.santacruz.modern.data.PaymentRecipientCode.encode(
        com.santacruz.modern.data.ScannedRecipient(number, com.santacruz.modern.data.BeneficiaryKind.SAME_BANK,
            "Banco Santa Cruz", com.santacruz.modern.data.Currency.DOP, "Scanned fictional holder", false))

    @Test fun transferScanSelectsOnlyExistingBankRecipientAndRetainsDraftWithoutQuoting() {
        val bank = Bank(); val client = scanClient(bank)
        compose.setContent { SpanishTestTheme {
            LiveTransferScreen(client, {}, {}, initialSourceAccount = scanSource,
                scannerFactory = { com.santacruz.modern.ui.RecipientScanner { read, _, _ -> read(recipientCode("99887766")) } })
        } }
        waitFor("live-transfer-amount")
        compose.waitUntil(10_000) { bank.routes.count { it == "getAccountsThirdPartyPayees" } == 1 }
        compose.onNodeWithTag("live-transfer-amount").performScrollTo().performTextInput("25.50")
        hideFixtureKeyboard(compose)
        compose.onNodeWithTag("live-transfer-scan").performScrollTo().performClick()
        waitFor("recipient-scan-continue")
        compose.onNodeWithTag("recipient-scan-continue").performScrollTo().performClick()
        waitFor("live-transfer-amount")
        compose.onNodeWithTag("live-transfer-amount").assertTextContains("25.50")
        input("live-transfer-destination").performScrollTo().assertTextContains("Existing fictional recipient")
        compose.onNodeWithTag("live-transfer-source").assertDoesNotExist()
        assertTrue(bank.writes.isEmpty()); assertTrue(bank.quotes.isEmpty())
        assertEquals(0, bank.routes.count { it == "validatePayee" || it == "submitTransaction" })
    }

    @Test fun cancellingTransferScannerRestoresSourceAmountAndMemo() {
        val bank = Bank(); val client = scanClient(bank)
        compose.setContent { SpanishTestTheme {
            LiveTransferScreen(client, {}, {}, initialSourceAccount = scanSource,
                scannerFactory = { com.santacruz.modern.ui.RecipientScanner { _, cancel, _ -> cancel() } })
        } }
        waitFor("live-transfer-amount")
        compose.onNodeWithTag("live-transfer-amount").performScrollTo().performTextInput("17.25")
        compose.onNodeWithTag("live-transfer-additional-details").performScrollTo().performClick()
        compose.onNodeWithTag("live-transfer-note").performScrollTo().performTextInput("Keep this memo")
        hideFixtureKeyboard(compose)
        compose.onNodeWithTag("live-transfer-scan").performScrollTo().performClick()
        waitFor("recipient-scan-camera")
        compose.onNodeWithContentDescription("Volver").performClick()
        waitFor("live-transfer-amount")
        compose.onNodeWithTag("live-transfer-amount").assertTextContains("17.25")
        compose.onNodeWithTag("live-transfer-note").performScrollTo().assertTextContains("Keep this memo")
        assertTrue(bank.writes.isEmpty()); assertTrue(bank.quotes.isEmpty())
    }

    @Test fun addBeneficiaryScanPrefillsTheSameFormWithoutValidationOrSaving() {
        val bank = Bank(); val client = scanClient(bank)
        compose.setContent { SpanishTestTheme {
            com.santacruz.modern.ui.LiveBeneficiariesScreen(client, {}, {}, startAdding = true,
                scannerFactory = { com.santacruz.modern.ui.RecipientScanner { read, _, _ -> read(recipientCode("123456")) } })
        } }
        waitFor("live-beneficiaries-number")
        compose.onNodeWithTag("live-beneficiaries-number").performScrollTo().performTextInput("99887766")
        hideFixtureKeyboard(compose)
        compose.onNodeWithTag("live-beneficiaries-scan").performScrollTo().performClick()
        waitFor("recipient-scan-continue")
        compose.onNodeWithTag("recipient-scan-continue").performScrollTo().performClick()
        waitFor("live-beneficiaries-number")
        compose.onNodeWithTag("live-beneficiaries-number").assertTextContains("123456")
        compose.onNodeWithTag("live-transfer-amount").assertDoesNotExist()
        assertTrue(bank.writes.isEmpty()); assertTrue(bank.quotes.isEmpty())
        assertEquals(0, bank.routes.count { it == "validatePayee" || it == "submitTransaction" })
    }

    private fun saveAndReturn(bank: Bank, switchToOwnBeforeAdding: Boolean = false) {
        cleanup()
        val client = MobileBankClient(ClientSigningConfiguration("fake-app", "fake-secret"),
            DeviceIdentity("fake-device", "Pixel", "Google", "Android"), bank)
        runBlocking { client.login("fake-user", "fake-password") }
        compose.setContent { SpanishTestTheme { LiveTransferScreen(client, {}, {}) } }
        waitFor("live-transfer-amount")
        input("live-transfer-source").performScrollTo().performClick()
        compose.onNode(hasText("Ahorros · •••• 100002") and hasClickAction()).performClick()
        compose.onNodeWithText("Banco Santa Cruz").performScrollTo().performClick()
        input("live-transfer-destination").performScrollTo().performClick()
        compose.onNode(hasText("Existing fictional recipient") and hasClickAction()).performClick()
        input("live-transfer-destination").assertTextContains("Existing fictional recipient")
        compose.onNodeWithTag("live-transfer-amount").performScrollTo().performTextInput("25.50")
        compose.onNodeWithTag("live-transfer-additional-details").performScrollTo().performClick()
        compose.onNodeWithTag("live-transfer-note").performScrollTo().performTextInput("Fictional saved memo")
        hideFixtureKeyboard(compose)
        if (switchToOwnBeforeAdding) {
            compose.onNodeWithTag("live-transfer-category-OWN").performScrollTo().performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick) { it() }
            compose.onNodeWithTag("live-transfer-category-OWN").assertIsSelected()
            input("live-transfer-destination").assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString("")))
        }
        compose.onNodeWithTag("live-transfer-add-beneficiary").performScrollTo().performClick()
        waitFor("live-beneficiaries-number")
        compose.onNodeWithTag("live-beneficiaries-number").performScrollTo().performTextInput("0000123456")
        compose.onNodeWithTag("live-beneficiaries-validate").performScrollTo().performClick()
        waitFor("live-beneficiaries-save")
        assertTrue(bank.writes.isEmpty())
        assertTrue(bank.quotes.isEmpty())
        compose.onNodeWithTag("live-beneficiaries-save").performScrollTo().performClick()
        waitFor("live-beneficiaries-transfer")
        assertEquals(1, bank.writes.size)
        compose.onNodeWithTag("live-transfer-amount").assertDoesNotExist()
        compose.onNodeWithTag("live-beneficiaries-transfer").performScrollTo().performClick()
        waitFor("live-transfer-amount")
        compose.onNodeWithTag("live-transfer-amount").assertTextContains("25.50")
        compose.onNodeWithTag("live-transfer-note").performScrollTo().assertTextContains("Fictional saved memo")
        assertTrue(bank.quotes.isEmpty())
        assertFalse(bank.routes.contains("submitTransaction"))
        assertEquals(2, bank.routes.count { it == "getAccountsThirdPartyPayees" })
        assertEquals("0000123456", bank.writes.single()["PayeesInfo"]!!.jsonObject["contractNumber"]!!.jsonPrimitive.content)
    }

    @Test fun successfulSaveReturnsToPopulatedGeneralTransferAndQuotesFreshRegisteredIdentityAfterReordering() {
        val bank = Bank()
        saveAndReturn(bank, switchToOwnBeforeAdding = true)
        compose.onNodeWithText("Banco Santa Cruz").assertIsSelected()
        input("live-transfer-source").performScrollTo().assertTextContains("Ahorros · •••• 100002")
        input("live-transfer-destination").performScrollTo().assertTextContains("Freshly registered recipient")
        compose.onNodeWithText("Banco Santa Cruz · •••• 123456 · RD$").assertExists()
        compose.onNodeWithTag("live-transfer-next").performScrollTo().performClick()
        waitFor("live-transfer-submit")
        val quote = bank.quotes.single()
        assertEquals("THIRD-PARTY-PAYMENT", quote["transactionType"]!!.jsonPrimitive.content)
        assertEquals("100002", quote["accountFrom"]!!.jsonPrimitive.content)
        assertEquals("700707", quote["payeeID"]!!.jsonPrimitive.content)
        assertEquals("123456", quote["payeeNumber"]!!.jsonPrimitive.content)
        assertEquals(2550L, Money.parseMinor(quote["amountTo"]!!.jsonPrimitive.content))
        compose.onNodeWithText("Fictional saved memo").assertExists()
        assertEquals(1, bank.writes.size)
        assertFalse(bank.routes.contains("submitTransaction"))
    }

    private fun assertRecipientBlocked(recipient: FreshRecipient) {
        val bank = Bank(recipient = recipient)
        saveAndReturn(bank)
        input("live-transfer-source").performScrollTo().assertTextContains("Ahorros · •••• 100002")
        input("live-transfer-destination").performScrollTo().assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString("")))
        compose.onNodeWithText("El destino seleccionado no está disponible o no es único. Elige un destino de la lista del banco.").assertExists()
        compose.onNodeWithTag("live-transfer-next").performScrollTo().performClick()
        compose.waitForIdle()
        assertTrue(bank.quotes.isEmpty())
        assertFalse(bank.routes.contains("submitTransaction"))
    }
    @Test fun ambiguousRegisteredRecipientCannotSelectAnotherDestination() = assertRecipientBlocked(FreshRecipient.AMBIGUOUS)
    @Test fun unavailableRegisteredRecipientCannotSelectSameSuffixDestination() = assertRecipientBlocked(FreshRecipient.UNAVAILABLE)

    private fun assertPayerBlocked(payer: FreshPayer) {
        val bank = Bank(payer = payer)
        saveAndReturn(bank)
        input("live-transfer-source").performScrollTo().assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString("")))
        compose.onNodeWithText("Esta cuenta no está disponible como origen de esta operación. Vuelve y elige otra cuenta.").assertExists()
        input("live-transfer-destination").performScrollTo().assertTextContains("Freshly registered recipient")
        compose.onNodeWithTag("live-transfer-next").performScrollTo().performClick()
        compose.waitForIdle()
        assertTrue(bank.quotes.isEmpty())
        assertFalse(bank.routes.contains("submitTransaction"))
    }
    @Test fun ambiguousRetainedGeneralPayerCannotQuoteAfterBeneficiarySave() = assertPayerBlocked(FreshPayer.AMBIGUOUS)
    @Test fun unavailableRetainedGeneralPayerCannotSwitchToSoleOtherPayerAfterBeneficiarySave() = assertPayerBlocked(FreshPayer.UNAVAILABLE)
}
