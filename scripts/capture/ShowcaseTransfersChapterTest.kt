package com.santacruz.modern

import androidx.activity.ComponentActivity
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.autofill.AutofillTree
import androidx.compose.ui.autofill.AutofillType
import androidx.compose.ui.platform.LocalAutofillTree
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.santacruz.modern.data.Account
import com.santacruz.modern.data.Currency
import com.santacruz.modern.data.Money
import com.santacruz.modern.network.*
import com.santacruz.modern.ui.LiveTransferScreen
import com.santacruz.modern.ui.SmsAccessSettings
import java.math.BigDecimal
import java.net.URI
import java.text.NumberFormat
import java.util.Locale
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.math.abs
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

/** Capture-only production transfer UI; all identities, balances and responses are fictional. */
@OptIn(ExperimentalComposeUiApi::class)
class ShowcaseTransfersChapterTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private lateinit var autofillTree: AutofillTree
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val settings get() = SmsAccessSettings(context)

    private enum class TransfersDestination(
        val kind: LiveTransferKind, val number: String, val title: String, val mask: String,
    ) {
        OWN(LiveTransferKind.OWN, "200002", "Reserva ficticia", "•••• 0002"),
        SAME(LiveTransferKind.SAME_BANK, "300003", "María Ficticia", "•••• 0003"),
        OTHER(LiveTransferKind.OTHER_BANK, "400004", "Luis Ficticio", "•••• 0004"),
    }

    private class TransfersChapterBank(private val moneyGuardOutstanding: () -> Boolean) : BankTransport {
        val reads = CopyOnWriteArrayList<String>()
        val quotes = CopyOnWriteArrayList<JsonObject>()
        val writes = CopyOnWriteArrayList<JsonObject>()
        val unexpected = CopyOnWriteArrayList<String>()
        @Volatile var deliveries = 0
        private val accounts = """[{"number":"100001","currency":"DOP","typeShortName":"SAVINGS","alias":"Origen ficticio","availableBalance":10000},{"number":"100009","currency":"DOP","typeShortName":"CHECKING","alias":"Gastos ficticios","availableBalance":5000}]"""
        private fun ok(body: String) = BankHttpResponse(200, body)
        private fun body(request: BankRequest) = BankProtocol.json.parseToJsonElement(requireNotNull(request.body)).jsonObject

        override suspend fun execute(request: BankRequest): BankHttpResponse {
            val path = URI(request.url).path
            return when (request.method to path) {
                "POST" to "/auth/api/auth/initAnonymous" ->
                    ok("""{"Code":"0000","Data":{"Token":"fictional-transfers-public"}}""")
                "POST" to "/auth/api/auth/init/" ->
                    ok("""{"Code":"0000","Data":{"Token":"fictional-transfers-private","isDeviceSecure":true,"customerId":"fictional-transfers-owner","IsPersonalUser":true}}""")
                "GET" to "${BankProtocol.API}payee/getMyAccountsPayees",
                "GET" to "${BankProtocol.API}payee/getAccountsThirdPartyPayees",
                "GET" to "${BankProtocol.API}payee/getInterbankingPayees" -> {
                    reads += path
                    val destination = when (path.substringAfterLast('/')) {
                        "getMyAccountsPayees" -> TransfersDestination.OWN
                        "getAccountsThirdPartyPayees" -> TransfersDestination.SAME
                        else -> TransfersDestination.OTHER
                    }
                    val bank = if (destination == TransfersDestination.OTHER) ",\"bankName\":\"Banco ficticio del Caribe\"" else ""
                    // Distinct destinations matter: initialKind alone does not filter the unified list.
                    ok("""{"Accounts":$accounts,"Payees":[{"number":"${destination.number}","currency":"DOP","payeeType":"ACCOUNT","alias":"${destination.title}","maskedNumber":"${destination.mask}"$bank}]}""")
                }
                "POST" to "${BankProtocol.API}payments/checkTransaction" -> {
                    val quote = body(request)
                    quotes += quote
                    val costs = buildJsonObject {
                        put("currencyFrom", "DOP"); put("currencyTo", "DOP")
                        put("taxAmountFrom", 0); put("taxAmountTo", 0); put("exchangeRate", 1)
                        put("commissionAmount", JsonPrimitive("2.50"))
                        put("electronicTaxAmount", JsonPrimitive("0.15")); put("electronicTaxPercent", JsonPrimitive("1.5"))
                        if (quote["transactionType"]!!.jsonPrimitive.content == LiveTransferKind.OTHER_BANK.transactionType) {
                            put("networks", buildJsonArray { add(buildJsonObject {
                                put("name", "ACH"); put("caption", "ACH ficticio")
                                put("commissionAmt", JsonPrimitive("2.50")); put("isWireless", true)
                                put("transferPolicyMessage", "Horario simulado; confirma el estado en movimientos.")
                            }) })
                        }
                    }
                    ok(JsonObject(quote + costs).toString())
                }
                "GET" to "${BankProtocol.API}customer/GetCustomerAllowedMedias" ->
                    ok("""{"Medias":[{"ShortName":"SMS","Label":"SMS ficticio","ContactInfos":[]}]}""")
                "POST" to "${BankProtocol.API}device/askToken" -> {
                    check(deliveries == 0) { "Capture must request exactly one SMS" }
                    deliveries++
                    ok("""{"__challengeId":"fictional-transfers-delivered"}""")
                }
                "POST" to "${BankProtocol.API}payments/submitTransaction" -> {
                    check(moneyGuardOutstanding()) { "Every submit and answer must persist duplicate protection first" }
                    val submitted = body(request)
                    writes += submitted
                    if (!submitted.containsKey("challenge")) {
                        check(writes.size == 1)
                        ok("""{"Code":"SEC-0001","Data":{"__type":"SOFT_TOKEN","__challengeId":"fictional-transfers-original","__challengeContent":"Código para la transferencia ficticia","opaque":"fictional-preserved-metadata"}}""")
                    } else {
                        check(writes.size == 2)
                        val payeeNumber = submitted["payeeInfo"]!!.jsonObject["payeeNumber"]!!.jsonPrimitive.content
                        val destination = TransfersDestination.entries.single { it.number == payeeNumber }
                        ok("""{"Code":"0000","Data":{"transactionID":"FICTICIO-${destination.kind.name}","transactionTypeDescription":"Transferencia ficticia","payeeAlias":"${destination.title}","accountMaskedNumber":"•••• 0001","payeeMaskedNumber":"${destination.mask}","currencyFrom":"DOP","amountFrom":"10.00","currencyTo":"DOP","amountTo":"10.00","commissionAmount":"2.50","electronicTaxAmount":"0.15"}}""")
                    }
                }
                else -> {
                    unexpected += "${request.method} $path"
                    error("Unexpected transfers capture route: ${request.method} $path")
                }
            }
        }
    }

    private fun launchTransfer(bank: TransfersChapterBank, scoped: Boolean = true) {
        settings.setAssistanceEnabled(true)
        settings.setPreferredMedium("SMS")
        // Disposable capture app only; never owner banking state.
        PersistentSubmissionGuard(context).acknowledgeReconciled()
        val client = MobileBankClient(
            ClientSigningConfiguration("fictional-transfers-app", "fictional-transfers-secret"),
            DeviceIdentity("fictional-transfers-device", "Pixel", "Google", "Android"), bank,
        )
        runBlocking { client.login("fictional-transfers-user", "fictional-transfers-password") }
        compose.setContent {
            autofillTree = LocalAutofillTree.current
            SpanishTestTheme {
                LiveTransferScreen(client, onBack = {}, onCommitted = {},
                    initialSourceAccount = if (scoped) Account("100001", "Origen ficticio", "100001", Currency.DOP, 1000000) else null)
            }
        }
        compose.waitUntil(10_000) {
            bank.reads.size == 3 && compose.onAllNodesWithTag("live-transfer-amount").fetchSemanticsNodes().isNotEmpty()
        }
        compose.waitForIdle()
        assertTrue(bank.unexpected.isEmpty())
        assertTrue(bank.quotes.isEmpty())
        assertTrue(bank.writes.isEmpty())
        if (scoped) compose.onNodeWithTag("live-transfer-source").assertDoesNotExist()
    }

    @After fun restoreSmsForCapture() {
        settings.setAssistanceEnabled(true)
        settings.setPreferredMedium("SMS")
        PersistentSubmissionGuard(context).acknowledgeReconciled()
    }

    private fun pickerInput(tag: String) = compose.onNode(hasSetTextAction() and hasAnyAncestor(hasTestTag(tag)))

    private fun quotedMoney(amount: String) = "DOP " + NumberFormat.getNumberInstance(Locale.forLanguageTag("es-DO")).apply {
        minimumFractionDigits = 2
        maximumFractionDigits = 2
    }.format(BigDecimal(amount))

    private fun readable(node: SemanticsNodeInteraction): Boolean {
        if (!node.isDisplayed()) return false
        val clipped = node.getBoundsInRoot()
        val full = node.getUnclippedBoundsInRoot()
        return abs(clipped.top.value - full.top.value) <= 1f && abs(clipped.bottom.value - full.bottom.value) <= 1f
    }

    /** Real swipes and event provenance, including when review exceeds one viewport. */
    private fun reveal(matcher: SemanticsMatcher, up: Boolean = true) {
        showcaseHideKeyboard()
        repeat(6) {
            if (readable(compose.onNode(matcher))) return
            // The draft also has a horizontally scrollable category row. Match only
            // Page's vertical scroller so off-screen controls have one swipe host.
            compose.onNode(hasScrollAction() and SemanticsMatcher("vertical page scroller") {
                it.config.contains(SemanticsProperties.VerticalScrollAxisRange)
            }).showcaseSwipe(up)
        }
        assertTrue("Capture control must be fully readable", readable(compose.onNode(matcher)))
    }

    private fun transferWithSms(destination: TransfersDestination, beat: String) {
        val bank = TransfersChapterBank { PersistentSubmissionGuard(context).isOutstanding() }
        launchTransfer(bank)
        val fixedPayer = "Origen ficticio · •••• 0001 · DOP"
        // Draft summaries use the compact account type; review keeps the bank alias.
        reveal(hasTestTag("live-transfer-fixed-source"))
        compose.onNodeWithTag("live-transfer-fixed-source").assertIsDisplayed()
        compose.onNode(hasText("0001", substring = true) and
            hasAnyAncestor(hasTestTag("live-transfer-fixed-source"))).assertIsDisplayed()
        showcaseBeat("$beat-fixed-payer", 3500)
        reveal(hasTestTag("live-transfer-destination"))
        compose.onNodeWithTag("live-transfer-destination").showcaseClick()
        // Choose exact result from the current unified list; no obsolete kind-switch assumption.
        compose.onNode(hasText(destination.title, substring = true) and hasClickAction()).showcaseClick()
        reveal(hasTestTag("live-transfer-amount"))
        compose.onNodeWithTag("live-transfer-amount").showcaseTextInput("10.00")
        reveal(hasTestTag("live-transfer-next"))
        compose.onNodeWithTag("live-transfer-next").showcaseClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("live-transfer-submit").fetchSemanticsNodes().isNotEmpty() }
        assertEquals(1, bank.quotes.size)
        val quote = bank.quotes.single()
        assertEquals(destination.kind.transactionType, quote["transactionType"]!!.jsonPrimitive.content)
        assertEquals("100001", quote["accountFrom"]!!.jsonPrimitive.content)
        assertEquals(destination.number, quote["payeeNumber"]!!.jsonPrimitive.content)
        assertEquals(1000L, Money.parseMinor(quote["amountTo"]!!.jsonPrimitive.content))
        assertTrue(bank.writes.isEmpty())
        assertFalse(PersistentSubmissionGuard(context).isOutstanding())
        compose.onNodeWithText("${destination.title} · ${destination.mask} · DOP").assertIsDisplayed()
        if (destination == TransfersDestination.OTHER) {
            compose.onNodeWithTag("live-transfer-submit").assertIsNotEnabled()
            reveal(hasTestTag("live-transfer-network"))
            compose.onNode(hasClickAction() and hasAnyAncestor(hasTestTag("live-transfer-network"))).showcaseClick()
            compose.onNodeWithText("ACH ficticio").showcaseClick()
            compose.onNodeWithTag("live-transfer-submit").assertIsEnabled()
            val policy = "Horario simulado; confirma el estado en movimientos."
            reveal(hasText(policy))
            compose.onNodeWithText(policy).assertIsDisplayed()
            showcaseBeat("$beat-network-policy", 3500)
        }
        // Review itself contains the money consequence and Send. No second confirmation dialog exists.
        reveal(hasText(quotedMoney("12.65")))
        compose.onNodeWithText("Total a debitar").assertExists()
        compose.onNodeWithText(quotedMoney("12.65")).assertIsDisplayed()
        compose.onNodeWithText(quotedMoney("2.50")).assertIsDisplayed()
        compose.onNodeWithText(quotedMoney("0.15")).assertIsDisplayed()
        compose.onNodeWithText("Comisión").assertExists()
        compose.onNodeWithText("Impuesto electrónico").assertExists()
        showcaseBeat("$beat-review-costs", 8000)
        val consequence = ShowcaseLocale.resources().getString(R.string.msg_you_will_send_from_to_funds_will_be_debited,
            quotedMoney("12.65"), fixedPayer, "${destination.title} · ${destination.mask} · DOP")
        reveal(hasText(consequence))
        compose.onNodeWithText(consequence).assertIsDisplayed()
        // The extra network controls make this review taller. Frame Send before
        // the reading pause so the complete consequence also clears navigation.
        reveal(hasTestTag("live-transfer-submit"))
        val consentNode = compose.onNodeWithText(consequence)
        val clipped = consentNode.getBoundsInRoot()
        val full = consentNode.getUnclippedBoundsInRoot()
        assertTrue("Complete money consequence must remain readable before Send",
            kotlin.math.abs(clipped.top.value - full.top.value) < 1f &&
                kotlin.math.abs(clipped.bottom.value - full.bottom.value) < 1f)
        // Consent shares the review screen; give its complete consequence its own reading hold.
        assertTrue(bank.writes.isEmpty())
        assertFalse(PersistentSubmissionGuard(context).isOutstanding())
        showcaseBeat("$beat-money-consent", 10000)
        compose.onNodeWithTag("live-transfer-submit").showcaseClick()
        compose.waitUntil(10_000) {
            compose.onAllNodesWithTag("live-transaction-code").fetchSemanticsNodes().isNotEmpty() && bank.deliveries == 1
        }
        compose.onNodeWithTag("live-transaction-code-submit").assertIsNotEnabled()
        assertEquals(1, bank.writes.size)
        // A definite challenge response resolves that request's marker; the replay creates a fresh one.
        assertFalse(PersistentSubmissionGuard(context).isOutstanding())
        reveal(hasTestTag("live-transaction-code"))
        compose.onNodeWithTag("live-transaction-code").assert(
            SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString("")))
        showcaseBeforeSms()
        compose.runOnIdle {
            val otp = autofillTree.children.values.single()
            assertEquals(listOf(AutofillType.SmsOtpCode), otp.autofillTypes)
            otp.onFill!!("042719")
        }
        compose.waitForIdle()
        assertEquals("••••••", compose.onNodeWithTag("live-transaction-code")
            .fetchSemanticsNode().config[SemanticsProperties.EditableText].text)
        showcaseAfterSms()
        assertEquals("Autofill must not answer an operation", 1, bank.writes.size)
        assertFalse(PersistentSubmissionGuard(context).isOutstanding())
        reveal(hasTestTag("live-transaction-code-submit"))
        compose.onNodeWithTag("live-transaction-code-submit").assertIsEnabled().showcaseClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithText("Comprobante bancario").fetchSemanticsNodes().isNotEmpty() }
        assertEquals(2, bank.writes.size)
        assertEquals(1, bank.deliveries)
        assertEquals(1, bank.quotes.size)
        assertEquals(3, bank.reads.size)
        val submitted = bank.writes.last()
        assertEquals(bank.writes.first()["transactionInfo"], submitted["transactionInfo"])
        assertEquals(bank.writes.first()["payeeInfo"], submitted["payeeInfo"])
        assertEquals(destination.kind.transactionType, submitted["transactionInfo"]!!.jsonObject["transactionType"]!!.jsonPrimitive.content)
        if (destination == TransfersDestination.OTHER) assertEquals("ACH", submitted["transactionInfo"]!!.jsonObject["networkCode"]!!.jsonPrimitive.content)
        val challenge = submitted["challenge"]!!.jsonObject
        assertEquals("fictional-transfers-delivered", challenge["__challengeId"]!!.jsonPrimitive.content)
        assertEquals("042719", challenge["__answerChallengeId"]!!.jsonPrimitive.content)
        assertEquals("fictional-preserved-metadata", challenge["opaque"]!!.jsonPrimitive.content)
        assertFalse(PersistentSubmissionGuard(context).isOutstanding())
        assertTrue(bank.unexpected.isEmpty())
        reveal(hasText("Comprobante bancario"), up = false)
        compose.onNodeWithText("FICTICIO-${destination.kind.name}").assertIsDisplayed()
        showcaseBeat("$beat-receipt", 8000)
    }

    @Test fun ownAccountsSms() { transferWithSms(TransfersDestination.OWN, "transfers-01") }
    @Test fun sameBankSms() { transferWithSms(TransfersDestination.SAME, "transfers-02") }
    @Test fun otherBankSms() { transferWithSms(TransfersDestination.OTHER, "transfers-03") }

    @Test fun searchExactRecipientWithoutSubmitting() {
        val bank = TransfersChapterBank { PersistentSubmissionGuard(context).isOutstanding() }
        launchTransfer(bank, scoped = false)
        compose.onNodeWithTag("live-transfer-source").assertExists()
        showcaseBeat("transfers-04-general-entry", 3500)
        reveal(hasTestTag("live-transfer-destination"))
        compose.onNodeWithTag("live-transfer-destination").showcaseClick()
        // Accent/case-insensitive all-term matching includes the actual account digits/currency.
        pickerInput("live-transfer-destination").showcaseTextInput("maria 0003 RD")
        compose.onNode(hasText("María Ficticia") and hasClickAction()).assertIsDisplayed()
        compose.onNodeWithText("Banco Santa Cruz · •••• 0003 · RD$").assertIsDisplayed()
        compose.onNodeWithText("Luis Ficticio").assertDoesNotExist()
        showcaseBeat("transfers-04-exact-search-result", 8000)
        compose.onNode(hasText("María Ficticia") and hasClickAction()).showcaseClick()
        pickerInput("live-transfer-destination").assertTextContains("María Ficticia")
        pickerInput("live-transfer-source").assert(
            SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString("")))
        compose.onNodeWithTag("live-transfer-amount").assert(
            SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString("")))
        compose.onNodeWithText("Banco Santa Cruz · •••• 0003 · RD$").assertExists()
        showcaseBeat("transfers-04-selected-recipient", 8000)
        assertEquals(3, bank.reads.size)
        assertTrue(bank.quotes.isEmpty())
        assertTrue(bank.writes.isEmpty())
        assertEquals(0, bank.deliveries)
        assertTrue(bank.unexpected.isEmpty())
    }
}
