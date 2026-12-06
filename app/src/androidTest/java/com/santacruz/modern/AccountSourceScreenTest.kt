package com.santacruz.modern

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.material3.Text
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.santacruz.modern.data.Account
import com.santacruz.modern.data.Currency
import com.santacruz.modern.data.Money
import com.santacruz.modern.i18n.LocalAppLocale
import com.santacruz.modern.network.*
import com.santacruz.modern.ui.*
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.util.Locale

/** Real Compose forms; every bank response and identity is fictional. No financial submission. */
class AccountSourceScreenTest {
    @get:Rule val compose = visualFixtureRule()
    private enum class QuoteCosts { ZERO, FEES, MISSING }
    private class Bank(val eligible: Boolean = true, val paymentBalances: JsonObject? = null, val failingContext: String? = null, val singlePayer: Boolean = false, val enrichSameBankPayer: Boolean = false, val ambiguousEnrichedPayer: Boolean = false, val conflictOtherBankPayer: Boolean = false, val unsafePartyMasks: Boolean = false, val quoteCosts: QuoteCosts = QuoteCosts.ZERO,
        val codedPayerType: Boolean = false, val secondService: Boolean = false, val servicePayerNumber: String? = null,
        val packedServiceLabel: Boolean = false, val packedSourceLabel: Boolean = false, val delayedRoute: String? = null,
        val readGate: CompletableDeferred<Unit>? = null, val completeAfterCancellation: Boolean = false,
        val requireContract: Boolean = false) : BankTransport {
        val quotes = mutableListOf<JsonObject>()
        val routes = mutableListOf<String>()
        var remainingFailures = if (failingContext != null) 1 else 0
        var cancelledReads = 0
        var completedDelayedReads = 0
        override suspend fun execute(request: BankRequest): BankHttpResponse {
            val route = java.net.URI(request.url).path.substringAfterLast('/')
            routes += route
            if (route == delayedRoute) try { readGate?.await() }
                catch (cancelled: kotlinx.coroutines.CancellationException) {
                    cancelledReads++
                    if (!completeAfterCancellation) throw cancelled
                    withContext(NonCancellable) { withTimeout(5_000) { readGate?.await() } }
                }
            if (route == failingContext && remainingFailures-- > 0) return BankHttpResponse(503, "{\"Code\":\"UNAVAILABLE\",\"Message\":\"<p>Destinos ficticios temporalmente no disponibles.</p>\"}")
            if (route == "checkTransaction" && requireContract) return BankHttpResponse(200,
                """{"Code":"SEC-0003","Message":"Lee el contrato ficticio antes de continuar.","Data":{"contractId":"fictional-contract"}}""")
            val body = when {
                request.url.contains("initAnonymous") -> """{"Code":"0000","Data":{"Token":"fake-anonymous"}}"""
                request.url.contains("/auth/api/auth/init/") -> """{"Code":"0000","Data":{"Token":"fake-private","isDeviceSecure":true}}"""
                route in setOf("getMyAccountsPayees", "getAccountsThirdPartyPayees", "getInterbankingPayees", "getCreditCardPayees", "getContractServices") -> {
                    val payeeType = if (route == "getCreditCardPayees") "CREDIT_CARD" else if (route == "getContractServices") "SERVICE" else if (unsafePartyMasks && route == "getAccountsThirdPartyPayees") "CREDIT_CARD" else "ACCOUNT"
                    val sourceMask = if (unsafePartyMasks) ",\"maskedNumber\":\"000123456\"" else ""
                    val recipientMask = if (unsafePartyMasks && route == "getAccountsThirdPartyPayees") ",\"payeeNumber\":\"5555444433332222\",\"maskedNumber\":\"5555444433332222\"" else ""
                    val chosen = servicePayerNumber?.takeIf { route == "getContractServices" }
                        ?: if (eligible) (if (enrichSameBankPayer) "00123456" else "123456") else "777777"
                    val chosenCurrency = if (enrichSameBankPayer) "DOP" else "RD$"
                    val payerType = if (packedSourceLabel) ",\"typeShortName\":${JsonPrimitive("SAVINGS\\000123456\\RD$")},\"availableBalance\":\"1234.56\""
                        else if (codedPayerType) ",\"accountType\":\"1\",\"typeShortName\":\"SAVINGS\""
                        else if (enrichSameBankPayer && route == "getAccountsThirdPartyPayees") ",\"typeShortName\":\"SAVINGS\""
                        else if (conflictOtherBankPayer && route == "getInterbankingPayees") ",\"typeShortName\":\"CHECKING\"" else ""
                    val priorPayer = if (ambiguousEnrichedPayer && route == "getAccountsThirdPartyPayees") ",{\"number\":\"$chosen\",\"currency\":\"$chosenCurrency\",\"alias\":\"Chosen bank account\"}" else ""
                    val contract = if (route == "getContractServices") ",\"contractNumber\":\"${if (packedServiceLabel) "7654321" else "fictional-service-contract"}\"" else ""
                    val destinationName = if (packedServiceLabel && route == "getContractServices") "ALEX RIVERA/7654321" else "Fictional destination"
                    val otherPayer = if (singlePayer) "" else """{"number":"999999","currency":"DOP","alias":"Other account"},"""
                    val extraService = if (secondService && route == "getContractServices") """,{"number":"200003","currency":"DOP","alias":"Second fictional service","payeeType":"SERVICE","companyId":18,"contractNumber":"second-fictional-contract"}""" else ""
                    val sourceName = JsonPrimitive(if (packedSourceLabel) "ALEX RIVERA\\ALEX RIVERA\\000123456\\RD$" else "Chosen bank account")
                    """{"Accounts":[$otherPayer{"number":"$chosen","currency":"$chosenCurrency","alias":$sourceName$payerType$sourceMask}$priorPayer],"Payees":[{"number":"200002","currency":"DOP","alias":"$destinationName","payeeType":"$payeeType","companyId":17$contract$recipientMask}$extraService]}"""
                }
                route == "getCreditCardBalance" -> paymentBalances?.let { JsonObject(it + ("currency" to JsonPrimitive("DOP"))).toString() }
                    ?: """{"currency":"DOP","currentBalance":100,"minPayment":10,"allowPartialPayment":true}"""
                route == "getBillBalance" -> paymentBalances?.let { buildJsonObject {
                    put("monetaryInfo", JsonObject(it + ("currency" to JsonPrimitive("DOP")))); put("generalInfo", buildJsonObject {})
                }.toString() } ?: """{"monetaryInfo":{"currency":"DOP","currentBalance":100,"allowPartialPayment":true},"generalInfo":{}}"""
                route in setOf("getBankPayeesList", "list", "getBankList", "getAccountTypeListTransfers") -> "[]"
                route == "getCompanyServices" -> """{"CompaniesServices":[]}"""
                route == "getCurrencyList" -> """[{"shortName":"DOP","value":"DOP"}]"""
                route == "GetContract" -> buildJsonObject {
                    put("Code", "0000"); put("Data", buildJsonObject {
                        put("Contract", "<p>" + "Términos ficticios para revisar. ".repeat(200) + "</p>")
                    })
                }.toString()
                route == "checkTransaction" -> {
                    val input = BankProtocol.json.parseToJsonElement(request.body!!).jsonObject
                    quotes += input
                    JsonObject(input + buildJsonObject {
                        put("currencyFrom", "DOP"); put("currencyTo", "DOP")
                        val servicePayment = input["transactionType"]?.jsonPrimitive?.content == "PAYSERVICE"
                        val tax = if (quoteCosts == QuoteCosts.FEES) java.math.BigDecimal("0.20")
                            else if (servicePayment) java.math.BigDecimal(input["amountTo"]!!.jsonPrimitive.content)
                                .multiply(java.math.BigDecimal("0.0015")) else java.math.BigDecimal.ZERO
                        if (quoteCosts != QuoteCosts.MISSING) {
                            put("commissionAmount", if (quoteCosts == QuoteCosts.FEES) JsonPrimitive("1.50") else JsonPrimitive(0))
                            put("electronicTaxAmount", JsonPrimitive(tax))
                        }
                        if (quoteCosts != QuoteCosts.FEES) put("electronicTaxPercent", if (servicePayment) 0.15 else 0)
                        put("exchangeRate", 1)
                        if (servicePayment) put("networks", JsonNull)
                    }).toString()
                }
                else -> error("Unexpected fake route $route")
            }
            if (route == delayedRoute) completedDelayedReads++
            return BankHttpResponse(200, body)
        }
    }
    private fun launch(bank: Bank, payment: Boolean = false, scoped: Boolean = true, language: State<String>? = null, textScale: State<Float>? = null,
        loggedIn: Boolean = true, onSessionExpired: (() -> Unit)? = null, accountProducts: List<LiveAccountProduct> = emptyList(),
        onBack: () -> Unit = {}, cachedRecipients: Boolean = false): MobileBankClient {
        val client = MobileBankClient(ClientSigningConfiguration("fake-app", "fake-secret"),
            DeviceIdentity("fake-device", "Pixel", "Google", "Android"), bank)
        if (loggedIn) runBlocking { client.login("fake-user", "fake-password") }
        PersistentSubmissionGuard(compose.activity).acknowledgeReconciled()
        compose.setFixtureContent {
            val sessionScope = rememberCoroutineScope()
            val cache = remember(client) { if (cachedRecipients) LiveTransferOptionsCache(client, sessionScope) else null }
            val cacheReady = remember { mutableStateOf(!cachedRecipients) }
            LaunchedEffect(cache) {
                if (cache != null) {
                    cache.get(LiveTransferKind.SAME_BANK)
                    cache.get(LiveTransferKind.OTHER_BANK)
                    cache.preload()
                    cacheReady.value = true
                }
            }
            val tag = language?.value ?: "es"
            val scale = textScale?.value ?: LocalDensity.current.fontScale
            val locale = remember(tag) { Locale.forLanguageTag(tag) }
            val config = remember(tag, scale) { android.content.res.Configuration(compose.activity.resources.configuration).apply {
                setLocale(locale); fontScale = scale
            } }
            val translated = remember(config) { compose.activity.createConfigurationContext(config) }
            CompositionLocalProvider(LocalContext provides translated, LocalConfiguration provides config, LocalAppLocale provides locale,
                LocalDensity provides Density(LocalDensity.current.density, scale)) {
                val visible = remember { mutableStateOf(true) }
                SantaCruzTheme { if (!cacheReady.value) Text("Preparing fictional session cache")
                    else if (visible.value) LiveTransferScreen(client, { visible.value = false; onBack() }, {}, paymentMode = payment,
                    initialSourceAccount = if (scoped) Account("selected", "Chosen summary account", "000123456", Currency.DOP, 1000000) else null,
                    onSessionExpired = onSessionExpired, accountProducts = accountProducts, optionsCache = cache)
                    else Text("Returned to accounts", Modifier.testTag("returned-to-accounts")) }
            }
        }
        return client
    }
    private fun pickerInput(tag: String) = compose.onNode(hasSetTextAction() and hasAnyAncestor(hasTestTag(tag)))
    private fun waitFor(tag: String) = compose.waitUntil(10_000) { compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }
    private fun review(prefix: String, totalBalance: Boolean = false) {
        waitFor("$prefix-amount")
        compose.onNodeWithTag("$prefix-source").assertDoesNotExist()
        compose.onNodeWithTag("$prefix-destination").performScrollTo().performClick()
        compose.onNode(hasText("Fictional destination", substring = true) and hasClickAction()).performClick()
        if (totalBalance) {
            waitFor("live-balance-currentBalance")
            compose.onNodeWithTag("live-balance-currentBalance").performScrollTo().performClick()
        } else {
            compose.onNodeWithTag("$prefix-amount").performScrollTo().performTextClearance()
            compose.onNodeWithTag("$prefix-amount").performTextInput("10.00")
        }
        compose.onNodeWithTag("$prefix-next").performScrollTo().performClick()
        waitFor("$prefix-submit")
        val captureName = if (prefix == "live-payment") "payment-review" else "transfer-review"
        captureClassicFixture(compose, captureName)
        if (androidx.test.platform.app.InstrumentationRegistry.getArguments().getString("captureClassic") == "true") {
            val layouts = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
            compose.onNodeWithTag("$prefix-review-consequence").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult) { it(layouts) }
            assertEquals(compose.activity.resources.configuration.fontScale, layouts.single().layoutInput.density.fontScale, .01f)
            if (compose.activity.resources.configuration.fontScale > 1.2f) {
                val quotedAmount = if (totalBalance) "DOP 100,00" else "DOP 10,00"
                val totalAmount = if (totalBalance) "DOP 100,15" else "DOP 10,00"
                compose.onAllNodesWithText(totalAmount).onLast().performScrollTo().assertIsDisplayed()
                captureClassicFixture(compose, "$captureName-total")
                compose.onAllNodesWithText(quotedAmount).onFirst().performScrollTo().assertIsDisplayed()
                captureClassicFixture(compose, "$captureName-amount")
            }
        }
        compose.onNodeWithText("Chosen bank account · •••• 3456 · RD$").assertExists()
    }
    @Test fun bankContractInstructionsRemainReadableBeforeExplicitAcceptance() {
        val bank = Bank(requireContract = true); launch(bank)
        waitFor("live-transfer-amount")
        compose.onNodeWithText("Entre mis cuentas").performScrollTo().performClick()
        compose.onNodeWithTag("live-transfer-destination").performScrollTo().performClick()
        compose.onNode(hasText("Fictional destination", substring = true) and hasClickAction()).performClick()
        compose.onNodeWithTag("live-transfer-amount").performScrollTo().performTextInput("10.00")
        hideFixtureKeyboard(compose)
        compose.onNodeWithTag("live-transfer-next").performScrollTo().performClick()
        waitFor("live-contract-accept")
        compose.waitUntil(10_000) { compose.onAllNodesWithText("Lee hasta el final para habilitar la aceptación.").fetchSemanticsNodes().isNotEmpty() }
        for (text in listOf("Contrato del banco", "Lee el contrato ficticio antes de continuar.",
            "He leído y acepto los términos enviados por el banco", "Lee hasta el final para habilitar la aceptación.")) {
            val pixels = compose.onNodeWithText(text, useUnmergedTree = true).captureToImage().toPixelMap()
            var low = 1f; var high = 0f
            for (y in 0 until pixels.height) for (x in 0 until pixels.width) {
                val luminance = pixels[x, y].luminance()
                low = minOf(low, luminance); high = maxOf(high, luminance)
            }
            assertTrue("Text contrast for '$text'", (high + .05f) / (low + .05f) >= 4.5f)
        }
        compose.onNodeWithTag("live-contract-accept").assertIsNotEnabled()
        compose.onNodeWithTag("live-contract-submit").assertIsNotEnabled()
        assertTrue(bank.routes.contains("GetContract"))
        assertFalse(bank.routes.contains("RecordSignedContract"))
        assertFalse(bank.routes.contains("submitTransaction"))
        if (androidx.test.platform.app.InstrumentationRegistry.getArguments().getString("captureEvidence", "true").toBooleanStrict()) {
            val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
            java.io.File(compose.activity.getExternalFilesDir(null), "fictional-contract.png").outputStream().use {
                bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
            }
        }
    }
    @Test fun accountEntryKeepsSamePayerAcrossOwnSameBankAndOtherBankTransfers() {
        val bank = Bank(); launch(bank)
        for ((index, label) in listOf("Entre mis cuentas", "Banco Santa Cruz", "Otros bancos").withIndex()) {
            compose.onNodeWithText(label).performScrollTo().performClick()
            review("live-transfer")
            assertEquals("123456", bank.quotes.last()["accountFrom"]!!.jsonPrimitive.content)
            assertFalse(bank.routes.contains("submitTransaction"))
            compose.onNode(hasText("Volver") or hasContentDescription("Volver")).assertIsDisplayed().performClick()
        }
        assertEquals(3, bank.quotes.size)
    }
    @Test fun accountEntryKeepsSamePayerForCardAndServicePayments() {
        val bank = Bank(); launch(bank, payment = true)
        for ((index, label) in listOf("Mis tarjetas", "Servicios").withIndex()) {
            if (index > 0) compose.onNodeWithText(label).performScrollTo().performClick()
            review("live-payment", totalBalance = index == 1)
            assertEquals("123456", bank.quotes.last()["accountFrom"]!!.jsonPrimitive.content)
            assertEquals(if (index == 1) 10000L else 1000L, Money.parseMinor(bank.quotes.last()["amountTo"]!!.jsonPrimitive.content))
            assertFalse(bank.routes.contains("submitTransaction"))
            compose.onNode(hasText("Volver") or hasContentDescription("Volver")).assertIsDisplayed().performClick()
        }
        assertEquals(2, bank.quotes.size)
    }

    private val unavailableSource = "Esta cuenta no está disponible como origen de esta operación. Vuelve y elige otra cuenta."

    @Test fun serviceEntryDoesNotWarnAboutAnAccountTheOwnerHasNotChosen() {
        val bank = Bank(singlePayer = true, servicePayerNumber = "777777")
        launch(bank, payment = true, scoped = false)
        waitFor("live-payment-amount")
        compose.onNodeWithText(unavailableSource).assertDoesNotExist()
        compose.onNodeWithText("Servicios").performScrollTo().performClick()
        compose.waitForIdle()
        pickerInput("live-payment-source").assert(SemanticsMatcher.expectValue(
            androidx.compose.ui.semantics.SemanticsProperties.EditableText, androidx.compose.ui.text.AnnotatedString("")))
        compose.onNodeWithText(unavailableSource).assertDoesNotExist()
        assertTrue(bank.quotes.isEmpty())
        assertFalse(bank.routes.contains("submitTransaction"))
    }

    @Test fun fixedDopPayerWithTypeCodeAndNameSurvivesSwitchingToServices() {
        val bank = Bank(codedPayerType = true)
        launch(bank, payment = true)
        waitFor("live-payment-amount")
        compose.onNodeWithText("Servicios").performScrollTo().performClick()
        review("live-payment", totalBalance = true)
        compose.onNodeWithText(unavailableSource).assertDoesNotExist()
        assertEquals("123456", bank.quotes.single()["accountFrom"]!!.jsonPrimitive.content)
        assertEquals("PAYSERVICE", bank.quotes.single()["transactionType"]!!.jsonPrimitive.content)
        assertFalse(bank.routes.contains("submitTransaction"))
    }

    @Test fun changingRegisteredServiceKeepsTheExplicitlyChosenPayer() {
        val bank = Bank(codedPayerType = true, secondService = true)
        launch(bank, payment = true, scoped = false)
        waitFor("live-payment-amount")
        compose.onNodeWithText("Servicios").performScrollTo().performClick()
        pickerInput("live-payment-source").performScrollTo().performClick()
        compose.onNode(hasText("Ahorros · •••• 123456", substring = true) and hasClickAction()).performClick()
        for (service in listOf("Fictional destination", "Second fictional service")) {
            pickerInput("live-payment-destination").performScrollTo().performClick()
            compose.onNode(hasText(service, substring = true) and hasClickAction()).performClick()
            waitFor("live-balance-currentBalance")
            pickerInput("live-payment-source").assertTextContains("Ahorros · •••• 123456")
            compose.onNodeWithText(unavailableSource).assertDoesNotExist()
        }
        assertTrue(bank.quotes.isEmpty())
        compose.onNodeWithTag("live-balance-currentBalance").performScrollTo().performClick()
        compose.onNodeWithTag("live-payment-next").performScrollTo().performClick()
        waitFor("live-payment-submit")
        assertEquals("123456", bank.quotes.single()["accountFrom"]!!.jsonPrimitive.content)
        assertEquals("200003", bank.quotes.single()["payeeID"]!!.jsonPrimitive.content)
        assertFalse(bank.routes.contains("submitTransaction"))
    }

    @Test fun explicitlyChosenPayerMissingFromServicesStillWarnsWithoutSubstitution() {
        val bank = Bank(servicePayerNumber = "777777")
        launch(bank, payment = true, scoped = false)
        waitFor("live-payment-amount")
        pickerInput("live-payment-source").performScrollTo().performClick()
        compose.onNode(hasText("Chosen bank account", substring = true) and hasClickAction()).performClick()
        compose.onNodeWithText("Servicios").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithText(unavailableSource).assertExists()
        pickerInput("live-payment-source").assert(SemanticsMatcher.expectValue(
            androidx.compose.ui.semantics.SemanticsProperties.EditableText, androidx.compose.ui.text.AnnotatedString("")))
        assertTrue(bank.quotes.isEmpty())
        assertFalse(bank.routes.contains("submitTransaction"))
    }

    @Test fun paymentPayerShowsAvailableSummaryBalanceDespitePaddingAndCurrencyAlias() {
        val bank = Bank()
        val product = LiveAccountProduct(Account("selected", "Savings/000123456", "000123456", Currency.DOP, 123456),
            buildJsonObject { put("accountType", "SAVINGS"); put("availableBalance", "1234.56") })
        launch(bank, payment = true, scoped = false, accountProducts = listOf(product))
        waitFor("live-payment-amount")
        pickerInput("live-payment-source").performScrollTo().performClick()
        compose.onNodeWithText("RD$ 1,234.56 disponibles").assertIsDisplayed()
        compose.onNode(hasText("Ahorros · •••• 123456", substring = true) and hasClickAction()).performClick()
        compose.onNodeWithText("RD$ 1,234.56 disponibles").assertExists()
        assertTrue(bank.quotes.isEmpty())
        assertFalse(bank.routes.contains("submitTransaction"))
    }

    @Test fun servicePickerSeparatesPackedHolderAndContractAndQuotesOriginalBankIdentity() {
        val bank = Bank(packedServiceLabel = true)
        launch(bank, payment = true)
        waitFor("live-payment-amount")
        compose.onNodeWithText("Servicios").performScrollTo().performClick()
        pickerInput("live-payment-destination").performScrollTo().performClick()
        compose.onNodeWithText("ALEX RIVERA/7654321").assertDoesNotExist()
        compose.onNodeWithText("Número de contrato: •••• 654321 · RD$").assertIsDisplayed()
        compose.onNode(hasText("ALEX RIVERA") and hasClickAction()).performClick()
        waitFor("live-balance-currentBalance")
        pickerInput("live-payment-destination").assertTextContains("ALEX RIVERA")
        compose.onNodeWithTag("live-balance-currentBalance").performScrollTo().performClick()
        compose.onNodeWithTag("live-payment-next").performScrollTo().performClick()
        waitFor("live-payment-submit")
        compose.onNodeWithText("ALEX RIVERA · •••• 654321 · DOP").assertExists()
        assertEquals("200002", bank.quotes.single()["payeeID"]!!.jsonPrimitive.content)
        assertEquals("7654321", bank.quotes.single()["contractNumber"]!!.jsonPrimitive.content)
        assertFalse(bank.routes.contains("submitTransaction"))
    }

    @Test fun serviceAndPayerIdentitiesFitAllLanguagesAndLargeTextWithoutRepeatingReads() {
        val language = mutableStateOf("es")
        val scale = mutableStateOf(1f)
        val bank = Bank(packedServiceLabel = true)
        val product = LiveAccountProduct(Account("selected", "Owner/000123456", "000123456", Currency.DOP, 123456),
            buildJsonObject { put("accountType", "SAVINGS"); put("availableBalance", "1234.56") })
        launch(bank, payment = true, scoped = false, language = language, textScale = scale, accountProducts = listOf(product))
        waitFor("live-payment-amount")
        compose.onNodeWithText("Servicios").performScrollTo().performClick()
        pickerInput("live-payment-source").performScrollTo().performClick()
        compose.onNode(hasText("Ahorros · •••• 123456", substring = true) and hasClickAction()).performClick()
        pickerInput("live-payment-destination").performScrollTo().performClick()
        compose.onNode(hasText("ALEX RIVERA") and hasClickAction()).performClick()
        waitFor("live-balance-currentBalance")
        val reads = bank.routes.toList()
        val folder = java.io.File(compose.activity.getExternalFilesDir(null), "language-qa").apply { mkdirs() }
        for (tag in listOf("es", "en", "de", "fr", "ru", "uk", "pt")) {
            for (size in listOf(1f, 1.5f)) {
                compose.runOnIdle { language.value = tag; scale.value = size }
                pickerInput("live-payment-source").performScrollTo().assertIsDisplayed()
                val layouts = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
                pickerInput("live-payment-source").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult) { it(layouts) }
                assertTrue(layouts.isNotEmpty())
                val width = pickerInput("live-payment-source").fetchSemanticsNode().boundsInRoot.width
                layouts.forEach { layout ->
                    assertFalse("$tag/$size clips the selected account", layout.hasVisualOverflow)
                    assertTrue("$tag/$size overflows the account field", layout.size.width <= width)
                }
                pickerInput("live-payment-destination").assertTextContains("ALEX RIVERA").assertIsDisplayed()
                compose.onNodeWithText("ALEX RIVERA/7654321").assertDoesNotExist()
                compose.onNodeWithText("654321", substring = true).assertExists()
                compose.onRoot().captureToImage().asAndroidBitmap().let { image ->
                    java.io.File(folder, "$tag-service-identities-$size.png").outputStream().use {
                        image.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
                    }
                }
                assertEquals(reads, bank.routes)
                assertTrue(bank.quotes.isEmpty())
            }
        }
    }
    private fun verifyBalanceChoices(service: Boolean) {
        val amounts = linkedMapOf("minPayment" to "12.34", "currentBalance" to "150.00", "duePayment" to "98.76", "balanceAtCutoff" to "88.50")
        val bank = Bank(paymentBalances = buildJsonObject { amounts.forEach { (key, value) -> put(key, value) } })
        launch(bank, payment = true)
        waitFor("live-payment-amount")
        if (service) compose.onNodeWithText("Servicios").performScrollTo().performClick()
        compose.onNodeWithTag("live-payment-destination").performScrollTo().performClick()
        compose.onNode(hasText("Fictional destination", substring = true) and hasClickAction()).performClick()
        waitFor("live-balance-currentBalance")
        amounts.forEach { (key, value) ->
            compose.onNodeWithTag("live-balance-$key").performScrollTo().assertHasClickAction().assertIsEnabled().performClick()
            compose.onNodeWithTag("live-payment-amount").performScrollTo().assertTextContains(value)
            assertTrue(bank.quotes.isEmpty())
            assertFalse(bank.routes.contains("submitTransaction"))
        }
        val reads = bank.routes.toList()
        compose.onNodeWithTag("live-payment-destination").performScrollTo().performClick()
        compose.onNode(hasText("Fictional destination", substring = true) and hasClickAction()).performClick()
        compose.onNodeWithTag("live-balance-currentBalance").performScrollTo().assertIsEnabled()
        compose.onNodeWithTag("live-payment-amount").assertTextContains("88.50")
        assertEquals(reads, bank.routes)
        hideFixtureKeyboard(compose)
        compose.onNodeWithTag("live-payment-next").performScrollTo().assertTextContains("Pagar").assertIsEnabled().performClick()
        waitFor("live-payment-submit")
        assertEquals(8850L, Money.parseMinor(bank.quotes.single()["amountTo"]!!.jsonPrimitive.content))
        if (service) compose.onNodeWithText("DOP 0,13275").assertExists()
        assertEquals("123456", bank.quotes.single()["accountFrom"]!!.jsonPrimitive.content)
        assertFalse(bank.routes.contains("submitTransaction"))
    }
    @Test fun cardBalanceButtonsFillExactAmountsWithoutSubmitting() = verifyBalanceChoices(service = false)
    @Test fun serviceBalanceButtonsFillExactAmountsWithoutSubmitting() = verifyBalanceChoices(service = true)

    @Test fun paymentBalanceChoicesFitEveryLanguageAtNormalAndLargeText() {
        val language = mutableStateOf("es")
        val scale = mutableStateOf(1f)
        val bank = Bank(paymentBalances = buildJsonObject {
            put("minPayment", "12.34"); put("currentBalance", "1234567.89")
            put("duePayment", "987654.32"); put("balanceAtCutoff", "876543.21")
        })
        launch(bank, payment = true, language = language, textScale = scale)
        waitFor("live-payment-amount")
        compose.onNodeWithTag("live-payment-destination").performScrollTo().performClick()
        compose.onNode(hasText("Fictional destination", substring = true) and hasClickAction()).performClick()
        waitFor("live-balance-currentBalance")
        val initialRoutes = bank.routes.toList()
        val folder = java.io.File(compose.activity.getExternalFilesDir(null), "language-qa").apply { mkdirs() }
        for (tag in listOf("es", "en", "de", "fr", "ru", "uk", "pt")) {
            for (size in listOf(1f, 1.5f)) {
                compose.runOnIdle { language.value = tag; scale.value = size }
                listOf("minPayment", "currentBalance", "duePayment", "balanceAtCutoff").forEach { key ->
                    compose.onNodeWithTag("live-balance-$key").performScrollTo().assertIsDisplayed().assertIsEnabled()
                }
                compose.onNodeWithTag("live-balance-currentBalance").performScrollTo().performClick()
                compose.onNodeWithTag("live-payment-amount").performScrollTo().assertTextContains("1234567.89")
                compose.onNodeWithTag("live-payment-next").performScrollTo().assertIsDisplayed()
                compose.onRoot().captureToImage().asAndroidBitmap().let { image ->
                    java.io.File(folder, "$tag-payment-amount-$size.png").outputStream().use { image.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
                }
                compose.onNodeWithTag("live-balance-minPayment").performScrollTo()
                compose.onRoot().captureToImage().asAndroidBitmap().let { image ->
                    java.io.File(folder, "$tag-payment-balances-$size.png").outputStream().use { image.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
                }
                assertEquals(initialRoutes, bank.routes)
                assertTrue(bank.quotes.isEmpty())
            }
        }
    }

    @Test fun unavailableOrInvalidBalanceChoicesStayDisabled() {
        val bank = Bank(paymentBalances = buildJsonObject {
            put("minPayment", "12.34"); put("activateMinPayment", false)
            put("currentBalance", "0.00"); put("duePayment", "-4.00"); put("balanceAtCutoff", "12.345")
        })
        launch(bank, payment = true)
        waitFor("live-payment-amount")
        compose.onNodeWithTag("live-payment-destination").performScrollTo().performClick()
        compose.onNode(hasText("Fictional destination", substring = true) and hasClickAction()).performClick()
        waitFor("live-balance-currentBalance")
        listOf("minPayment", "currentBalance", "duePayment", "balanceAtCutoff").forEach { key ->
            compose.onNodeWithTag("live-balance-$key").performScrollTo().assertIsNotEnabled()
        }
        assertTrue(bank.quotes.isEmpty())
        assertFalse(bank.routes.contains("submitTransaction"))
    }

    @Test fun unavailableAccountBlocksQuoteAndNeverFallsBackToOtherPayer() {
        val bank = Bank(eligible = false); launch(bank)
        waitFor("live-transfer-next")
        compose.onNodeWithTag("live-transfer-source").assertDoesNotExist()
        compose.onNodeWithTag("live-transfer-next").performScrollTo().assertIsNotEnabled()
        assertTrue(bank.quotes.isEmpty())
        assertFalse(bank.routes.contains("submitTransaction"))
    }
    @Test fun generalEntryStillOffersSourceSelection() {
        val bank = Bank(); launch(bank, scoped = false)
        waitFor("live-transfer-next")
        compose.onNodeWithTag("live-transfer-source").performScrollTo().performClick()
        compose.onNodeWithText("Other account", substring = true).assertExists()
    }

    @Test fun initialOptionsShowInlineProgressAndToolbarBackCancelsTheRead() {
        val gate = CompletableDeferred<Unit>()
        val bank = Bank(delayedRoute = "getMyAccountsPayees", readGate = gate)
        val language = mutableStateOf("es")
        val textScale = mutableStateOf(1f)
        launch(bank, scoped = false, language = language, textScale = textScale)
        compose.waitUntil(5_000) { bank.routes.contains("getMyAccountsPayees") }
        compose.onNodeWithTag("live-transfer-options-loading").assertIsDisplayed()
        compose.onNodeWithText("Cargando cuentas y destinatarios…").assertIsDisplayed()
        for (tag in listOf("es", "en", "de", "fr", "ru", "uk", "pt")) for (scale in listOf(1f, 1.5f)) {
            language.value = tag; textScale.value = scale
            compose.waitForIdle()
            compose.onNodeWithTag("live-transfer-options-loading").performScrollTo().assertIsDisplayed()
            val image = compose.onRoot().captureToImage().asAndroidBitmap()
            val file = java.io.File(compose.activity.getExternalFilesDir(null), "language-qa/transfer-loading-$tag-$scale.png")
            file.parentFile!!.mkdirs()
            file.outputStream().use { image.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        }
        assertEquals(1, bank.routes.count { it == "getMyAccountsPayees" })
        language.value = "es"; textScale.value = 1f
        compose.waitForIdle()
        pickerInput("live-transfer-destination").performScrollTo().performClick()
        compose.onNode(hasText("Volver") or hasContentDescription("Volver")).assertIsDisplayed().performClick()
        compose.onNodeWithTag("returned-to-accounts").assertIsDisplayed()
        compose.waitUntil(5_000) { bank.cancelledReads == 1 }
        gate.complete(Unit)
        compose.waitForIdle()
        compose.onNodeWithTag("live-transfer-amount").assertDoesNotExist()
        assertTrue(bank.quotes.isEmpty())
        assertFalse(bank.routes.contains("submitTransaction"))
    }

    @Test fun androidBackLeavesWhileInitialOptionsAreStillPending() {
        val bank = Bank(delayedRoute = "getMyAccountsPayees", readGate = CompletableDeferred())
        launch(bank)
        compose.onNodeWithTag("live-transfer-options-loading").assertIsDisplayed()
        compose.waitUntil(5_000) { bank.routes.contains("getMyAccountsPayees") }
        compose.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithTag("returned-to-accounts").assertIsDisplayed()
        compose.waitUntil(5_000) { bank.cancelledReads == 1 }
        assertTrue(bank.quotes.isEmpty())
    }

    @Test fun toolbarBackRejectsAnActualLateOptionsResponse() {
        val gate = CompletableDeferred<Unit>()
        val bank = Bank(delayedRoute = "getMyAccountsPayees", readGate = gate, completeAfterCancellation = true)
        try {
            launch(bank)
            compose.waitUntil(5_000) { bank.routes.contains("getMyAccountsPayees") }
            compose.onNode(hasText("Volver") or hasContentDescription("Volver")).assertIsDisplayed().performClick()
            compose.onNodeWithTag("returned-to-accounts").assertIsDisplayed()
            compose.waitUntil(5_000) { bank.cancelledReads == 1 }
            assertEquals(0, bank.completedDelayedReads)
            gate.complete(Unit)
            compose.waitUntil(5_000) { bank.completedDelayedReads == 1 }
            compose.onNodeWithTag("returned-to-accounts").assertIsDisplayed()
            compose.onNodeWithTag("live-transfer-amount").assertDoesNotExist()
            assertTrue(bank.quotes.isEmpty())
            assertFalse(bank.routes.contains("submitTransaction"))
        } finally { gate.complete(Unit) }
    }

    @Test fun cachedRecipientChoicesStayUsableWhileOwnReadIsPending() {
        val gate = CompletableDeferred<Unit>()
        val bank = Bank(delayedRoute = "getMyAccountsPayees", readGate = gate)
        try {
            launch(bank, cachedRecipients = true)
            compose.waitUntil(5_000) { bank.routes.contains("getMyAccountsPayees") }
            compose.onNodeWithTag("live-transfer-options-loading").assertIsDisplayed()
            compose.onNodeWithText("Banco Santa Cruz").performScrollTo().performClick()
            compose.onNodeWithTag("live-transfer-destination").performScrollTo().performClick()
            compose.onNode(hasText("Fictional destination", substring = true) and hasClickAction()).performClick()
            compose.onNodeWithTag("live-transfer-amount").performScrollTo().performTextInput("12.34")
            compose.onNodeWithTag("live-transfer-next").performScrollTo().assertIsNotEnabled()
            assertEquals(0, bank.completedDelayedReads)
            gate.complete(Unit)
            compose.waitUntil(5_000) { compose.onAllNodesWithTag("live-transfer-options-loading").fetchSemanticsNodes().isEmpty() }
            pickerInput("live-transfer-destination").performScrollTo().assertTextContains("Fictional destination", substring = true)
            compose.onNodeWithTag("live-transfer-amount").assertTextContains("12.34")
            compose.onNodeWithTag("live-transfer-next").performScrollTo().assertIsEnabled()
            assertEquals(1, bank.routes.count { it == "getAccountsThirdPartyPayees" })
            assertEquals(1, bank.routes.count { it == "getInterbankingPayees" })
            assertTrue(bank.quotes.isEmpty())
        } finally { gate.complete(Unit) }
    }

    @Test fun filteredPendingDestinationWaitsForItsOwnCategoryBeforeOpening() {
        val gate = CompletableDeferred<Unit>()
        val bank = Bank(delayedRoute = "getAccountsThirdPartyPayees", readGate = gate)
        try {
            launch(bank)
            compose.waitUntil(5_000) { bank.routes.contains("getAccountsThirdPartyPayees") }
            compose.onNodeWithTag("live-transfer-amount").assertExists()
            compose.onNodeWithText("Banco Santa Cruz").performScrollTo().performClick()
            pickerInput("live-transfer-destination").performScrollTo().performClick()
            compose.onNodeWithText("No hay opciones disponibles").assertDoesNotExist()
            compose.onAllNodes(hasText("Fictional destination", substring = true) and hasClickAction()).assertCountEquals(0)
            compose.onNodeWithTag("live-transfer-options-loading").performScrollTo().assertIsDisplayed()
            assertEquals(0, bank.completedDelayedReads)
            gate.complete(Unit)
            compose.waitUntil(5_000) {
                compose.onAllNodes(hasText("Fictional destination", substring = true) and hasClickAction()).fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNode(hasText("Fictional destination", substring = true) and hasClickAction()).performClick()
            pickerInput("live-transfer-destination").assertTextContains("Fictional destination", substring = true)
            assertEquals(1, bank.routes.count { it == "getAccountsThirdPartyPayees" })
            assertTrue(bank.quotes.isEmpty())
            assertFalse(bank.routes.contains("submitTransaction"))
        } finally { gate.complete(Unit) }
    }

    @Test fun completedChoicesAndAmountStayUsableWhileAnotherCategoryLoads() {
        val gate = CompletableDeferred<Unit>()
        val bank = Bank(delayedRoute = "getAccountsThirdPartyPayees", readGate = gate)
        launch(bank)
        compose.waitUntil(5_000) { bank.routes.contains("getAccountsThirdPartyPayees") }
        compose.onNodeWithTag("live-transfer-options-loading").assertIsDisplayed()
        compose.onNodeWithTag("live-transfer-destination").performScrollTo().performClick()
        compose.onNode(hasText("Fictional destination", substring = true) and hasClickAction()).performClick()
        compose.onNodeWithTag("live-transfer-amount").performScrollTo().performTextInput("12.34")
        compose.onNodeWithTag("live-transfer-next").performScrollTo().assertIsNotEnabled()
        gate.complete(Unit)
        compose.waitUntil(5_000) { compose.onAllNodesWithTag("live-transfer-options-loading").fetchSemanticsNodes().isEmpty() }
        compose.onNodeWithTag("live-transfer-amount").performScrollTo().assertTextContains("12.34")
        pickerInput("live-transfer-destination").performScrollTo().assertTextContains("Fictional destination", substring = true)
        compose.onNodeWithTag("live-transfer-next").performScrollTo().assertIsEnabled()
        assertTrue(bank.quotes.isEmpty())
    }

    @Test fun addBeneficiaryOpensFormAndReturnsToTransferWithoutSubmittingMoney() {
        val bank = Bank(); launch(bank)
        waitFor("live-transfer-amount")
        compose.onNodeWithText("Entre mis cuentas").performScrollTo().performClick()
        compose.onNodeWithTag("live-transfer-destination").performScrollTo().performClick()
        compose.onNode(hasText("Fictional destination", substring = true) and hasClickAction()).performClick()
        compose.onNodeWithTag("live-transfer-additional-details").performScrollTo().performClick()
        compose.onNodeWithTag("live-transfer-note").performScrollTo().performTextInput("Fictional memo")
        hideFixtureKeyboard(compose)
        compose.onNodeWithTag("live-transfer-add-beneficiary").performScrollTo().assertIsDisplayed()
        val image = compose.onRoot().captureToImage().asAndroidBitmap()
        val scale = compose.activity.resources.configuration.fontScale
        java.io.File(compose.activity.getExternalFilesDir(null), "transfer-add-beneficiary-$scale.png").outputStream().use {
            image.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
        }
        compose.onNodeWithTag("live-transfer-amount").performScrollTo().performTextInput("25.00")
        hideFixtureKeyboard(compose)
        compose.onNodeWithTag("live-transfer-add-beneficiary").performScrollTo().performClick()
        waitFor("live-beneficiaries-number")
        compose.onNodeWithTag("live-beneficiaries-number").performScrollTo().assertIsDisplayed()
        compose.onNode(hasText("Volver") or hasContentDescription("Volver")).assertIsDisplayed().performClick()
        waitFor("live-transfer-amount")
        compose.onNodeWithTag("live-transfer-amount").assertTextContains("25.00")
        compose.onNodeWithTag("live-transfer-note").performScrollTo().assertTextContains("Fictional memo")
        pickerInput("live-transfer-destination").performScrollTo().assertTextContains("Fictional destination", substring = true)
        compose.onNodeWithTag("live-transfer-source").assertDoesNotExist()
        assertTrue(bank.quotes.isEmpty())
        assertFalse(bank.routes.contains("submitTransaction"))
    }
    @Test fun toolbarAndAndroidBackRestoreDraftAndEditsRequestNewQuoteWithoutSending() {
        val bank = Bank(quoteCosts = QuoteCosts.FEES); launch(bank)
        waitFor("live-transfer-amount")
        compose.onNodeWithText("Entre mis cuentas").performScrollTo().performClick()
        review("live-transfer")
        compose.onNodeWithText("DOP 1,50").assertExists()
        compose.onNodeWithText("DOP 0,20").assertExists()
        compose.onNodeWithText("Se debitarán DOP 11,70 de tu cuenta.").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("live-transfer-submit").assertIsEnabled()
        compose.onNode(hasText("Volver") or hasContentDescription("Volver")).assertIsDisplayed().performClick()
        waitFor("live-transfer-amount")
        pickerInput("live-transfer-destination").assertTextContains("Fictional destination", substring = true)
        compose.onNodeWithTag("live-transfer-amount").performScrollTo().assertTextContains("10.00").performTextClearance()
        compose.onNodeWithTag("live-transfer-amount").performTextInput("20.00")
        compose.onNodeWithTag("live-transfer-next").performScrollTo().performClick()
        waitFor("live-transfer-submit")
        assertEquals(2, bank.quotes.size)
        compose.onNodeWithText("Se debitarán DOP 21,70 de tu cuenta.").performScrollTo().assertIsDisplayed()
        assertEquals(2000L, Money.parseMinor(bank.quotes.last()["amountTo"]!!.jsonPrimitive.content))
        compose.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        waitFor("live-transfer-amount")
        compose.onNodeWithTag("live-transfer-amount").assertTextContains("20.00")
        pickerInput("live-transfer-destination").performScrollTo().assertTextContains("Fictional destination", substring = true)
        assertFalse(bank.routes.contains("submitTransaction"))
    }

    @Test fun partialDestinationFailureRemainsVisibleAndRetryLoadsMissingCategoryWithoutWriting() {
        val language = mutableStateOf("es")
        val bank = Bank(failingContext = "getInterbankingPayees"); launch(bank, language = language)
        waitFor("live-transfer-retry-destinations")
        compose.onNodeWithTag("live-transfer-amount").assertExists()
        compose.onNodeWithText("Destinos ficticios temporalmente no disponibles. (UNAVAILABLE)", substring = true).assertExists()
        compose.onNodeWithText("No se pudieron cargar los destinos: Otros bancos", substring = true).assertExists()
        compose.onNodeWithText("Entendido").assertDoesNotExist()
        assertEquals(1, bank.routes.count { it == "getInterbankingPayees" })
        assertTrue(bank.quotes.isEmpty())
        compose.runOnIdle { language.value = "en" }
        compose.onNodeWithText("Could not load destinations: Other banks", substring = true).assertExists()
        compose.onNodeWithText("Destinos ficticios temporalmente no disponibles. (UNAVAILABLE)", substring = true).assertExists()
        assertEquals(1, bank.routes.count { it == "getInterbankingPayees" })
        assertFalse(bank.routes.contains("submitTransaction"))
        compose.runOnIdle { language.value = "es" }
        compose.onNodeWithTag("live-transfer-retry-destinations").performScrollTo().performClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("live-transfer-retry-destinations").fetchSemanticsNodes().isEmpty() }
        compose.onNodeWithText("UNAVAILABLE", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Otros bancos").performScrollTo().performClick()
        compose.onNodeWithTag("live-transfer-destination").performScrollTo().performClick()
        compose.onNodeWithText("Fictional destination", substring = true).assertExists()
        assertEquals(2, bank.routes.count { it == "getInterbankingPayees" })
        assertTrue(bank.quotes.isEmpty())
        assertFalse(bank.routes.contains("submitTransaction"))
    }

    @Test fun soleGeneralPayerIsVisibleAndAutoSelectedBeforeExplicitQuote() {
        val bank = Bank(singlePayer = true); launch(bank, scoped = false)
        waitFor("live-transfer-amount")
        pickerInput("live-transfer-source").assertTextContains("Chosen bank account", substring = true)
        compose.onNodeWithText("Entre mis cuentas").performScrollTo().performClick()
        compose.onNodeWithTag("live-transfer-destination").performScrollTo().performClick()
        compose.onNode(hasText("Fictional destination", substring = true) and hasClickAction()).performClick()
        assertTrue(bank.quotes.isEmpty())
        compose.onNodeWithTag("live-transfer-amount").performScrollTo().performTextInput("10.00")
        compose.onNodeWithTag("live-transfer-next").performScrollTo().performClick()
        waitFor("live-transfer-submit")
        assertEquals("123456", bank.quotes.single()["accountFrom"]!!.jsonPrimitive.content)
        assertFalse(bank.routes.contains("submitTransaction"))
    }

    @Test fun generalPayerSurvivesSameBankContextAddingKnownAccountType() {
        val bank = Bank(enrichSameBankPayer = true); launch(bank, scoped = false)
        waitFor("live-transfer-amount")
        pickerInput("live-transfer-source").performScrollTo().performClick()
        compose.onNode(hasText("Chosen bank account", substring = true) and hasClickAction()).performClick()
        compose.onNodeWithText("Banco Santa Cruz").performScrollTo().performClick()
        pickerInput("live-transfer-destination").performScrollTo().performClick()
        compose.onNode(hasText("Fictional destination", substring = true) and hasClickAction()).performClick()
        pickerInput("live-transfer-source").assertTextContains("Ahorros · •••• 123456")
        assertTrue(bank.quotes.isEmpty())
        compose.onNodeWithTag("live-transfer-amount").performScrollTo().performTextInput("10.00")
        compose.onNodeWithTag("live-transfer-next").performScrollTo().performClick()
        waitFor("live-transfer-submit")
        assertEquals("123456", bank.quotes.single()["accountFrom"]!!.jsonPrimitive.content)
        assertEquals("THIRD-PARTY-PAYMENT", bank.quotes.single()["transactionType"]!!.jsonPrimitive.content)
        assertFalse(bank.routes.contains("submitTransaction"))
    }

    @Test fun ambiguousPayerEnrichmentBlocksEvenWhenOneOfferedRecordMatchesPreviousStrictKey() {
        val bank = Bank(enrichSameBankPayer = true, ambiguousEnrichedPayer = true); launch(bank, scoped = false)
        waitFor("live-transfer-amount")
        pickerInput("live-transfer-source").performScrollTo().performClick()
        compose.onNode(hasText("Chosen bank account", substring = true) and hasClickAction()).performClick()
        compose.onNodeWithText("Banco Santa Cruz").performScrollTo().performClick()
        pickerInput("live-transfer-destination").performScrollTo().performClick()
        compose.onNode(hasText("Fictional destination", substring = true) and hasClickAction()).performClick()
        pickerInput("live-transfer-source").assert(SemanticsMatcher.expectValue(
            androidx.compose.ui.semantics.SemanticsProperties.EditableText, androidx.compose.ui.text.AnnotatedString("")))
        compose.onNodeWithText("Esta cuenta no está disponible como origen de esta operación. Vuelve y elige otra cuenta.").assertExists()
        compose.onNodeWithTag("live-transfer-amount").performScrollTo().performTextInput("10.00")
        compose.onNodeWithTag("live-transfer-next").performScrollTo().performClick()
        compose.waitForIdle()
        assertTrue(bank.quotes.isEmpty())
        assertFalse(bank.routes.contains("submitTransaction"))
    }

    @Test fun knownPayerTypeSurvivesMissingContextAndBlocksLaterConflictingType() {
        val bank = Bank(enrichSameBankPayer = true, conflictOtherBankPayer = true); launch(bank, scoped = false)
        waitFor("live-transfer-amount")
        pickerInput("live-transfer-source").performScrollTo().performClick()
        compose.onNode(hasText("Chosen bank account", substring = true) and hasClickAction()).performClick()
        fun chooseDestination(category: String) {
            compose.onNodeWithText(category).performScrollTo().performClick()
            pickerInput("live-transfer-destination").performScrollTo().performClick()
            compose.onNode(hasText("Fictional destination", substring = true) and hasClickAction()).performClick()
        }
        chooseDestination("Banco Santa Cruz")
        pickerInput("live-transfer-source").assertTextContains("Ahorros · •••• 123456")
        chooseDestination("Entre mis cuentas")
        pickerInput("live-transfer-source").assertTextContains("Chosen bank account", substring = true)
        chooseDestination("Otros bancos")
        pickerInput("live-transfer-source").assert(SemanticsMatcher.expectValue(
            androidx.compose.ui.semantics.SemanticsProperties.EditableText, androidx.compose.ui.text.AnnotatedString("")))
        compose.onNodeWithText("Esta cuenta no está disponible como origen de esta operación. Vuelve y elige otra cuenta.").assertExists()
        compose.onNodeWithTag("live-transfer-amount").performScrollTo().performTextInput("10.00")
        compose.onNodeWithTag("live-transfer-next").performScrollTo().performClick()
        compose.waitForIdle()
        assertTrue(bank.quotes.isEmpty())
        assertFalse(bank.routes.contains("submitTransaction"))
    }

    @Test fun loginRequiredDuringInitialOptionsTerminatesSessionWithoutBankRequests() {
        val bank = Bank()
        val terminated = java.util.concurrent.atomic.AtomicInteger()
        launch(bank, loggedIn = false, onSessionExpired = { terminated.incrementAndGet() })
        compose.waitUntil(10_000) { terminated.get() > 0 }
        compose.onNodeWithText("LOGIN_REQUIRED", substring = true).assertExists()
        assertEquals(1, terminated.get())
        assertTrue(bank.routes.isEmpty())
        assertTrue(bank.quotes.isEmpty())
    }

    @Test fun loginRequiredBeforeQuoteTerminatesSessionWithoutQuotingOrSending() {
        val bank = Bank()
        val terminated = java.util.concurrent.atomic.AtomicInteger()
        val client = launch(bank, onSessionExpired = { terminated.incrementAndGet() })
        waitFor("live-transfer-amount")
        compose.onNodeWithText("Entre mis cuentas").performScrollTo().performClick()
        pickerInput("live-transfer-destination").performScrollTo().performClick()
        compose.onNode(hasText("Fictional destination", substring = true) and hasClickAction()).performClick()
        compose.onNodeWithTag("live-transfer-amount").performScrollTo().performTextInput("10.00")
        compose.runOnIdle { client.clearSession() }
        compose.onNodeWithTag("live-transfer-next").performScrollTo().performClick()
        compose.waitUntil(10_000) { terminated.get() > 0 }
        compose.onNode(hasText("LOGIN_REQUIRED", substring = true) and hasAnyAncestor(isDialog())).assertExists()
        assertEquals(1, terminated.get())
        assertTrue(bank.quotes.isEmpty())
        assertFalse(bank.routes.contains("checkTransaction"))
        assertFalse(bank.routes.contains("submitTransaction"))
        assertFalse(PersistentSubmissionGuard(compose.activity).isOutstanding())
    }

    @Test fun passiveSourceAndFilteredCardRecipientSummariesNeverExposeUnboundedBankMasks() {
        val bank = Bank(unsafePartyMasks = true); launch(bank)
        waitFor("live-transfer-amount")
        compose.onNodeWithText("Chosen bank account · •••• 123456").assertExists()
        compose.onNodeWithText("000123456", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Banco Santa Cruz").performScrollTo().performClick()
        pickerInput("live-transfer-destination").performScrollTo().performClick()
        compose.onNode(hasText("Fictional destination") and hasClickAction()).performClick()
        compose.onNodeWithText("Entre mis cuentas").performScrollTo().performClick()
        pickerInput("live-transfer-destination").assert(SemanticsMatcher.expectValue(
            androidx.compose.ui.semantics.SemanticsProperties.EditableText, androidx.compose.ui.text.AnnotatedString("")))
        compose.onNodeWithText("Fictional destination", substring = true).assertDoesNotExist()
        compose.onNodeWithText("5555444433332222", substring = true).assertDoesNotExist()
        compose.onNodeWithText("332222", substring = true).assertDoesNotExist()
        assertTrue(bank.quotes.isEmpty())
        compose.onNodeWithTag("live-transfer-amount").performScrollTo().performTextInput("10.00")
        compose.onNodeWithTag("live-transfer-next").performScrollTo().performClick()
        assertTrue(bank.quotes.isEmpty())
        hideFixtureKeyboard(compose)
        compose.onNodeWithText("Todos los destinos").performScrollTo().performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick) { it() }
        compose.onNodeWithText("Todos los destinos").assertIsSelected()
        pickerInput("live-transfer-destination").assertTextContains("Fictional destination")
        compose.onNodeWithText("Banco Santa Cruz · •••• 2222 · RD$").assertExists()
        compose.onNodeWithTag("live-transfer-next").performScrollTo().performClick()
        waitFor("live-transfer-submit")
        assertEquals("5555444433332222", bank.quotes.single()["payeeNumber"]!!.jsonPrimitive.content)
        assertEquals("123456", bank.quotes.single()["accountFrom"]!!.jsonPrimitive.content)
        assertFalse(bank.routes.contains("submitTransaction"))
    }

    @Test fun typingWhileAFilterHidesTheRecipientClearsItsRememberedIdentity() {
        val bank = Bank(); launch(bank)
        waitFor("live-transfer-amount")
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("live-transfer-options-loading").fetchSemanticsNodes().isEmpty() }
        compose.onNodeWithText("Entre mis cuentas").performScrollTo().performClick()
        pickerInput("live-transfer-destination").performScrollTo().performClick()
        compose.onNode(hasText("Fictional destination", substring = true) and hasClickAction()).performClick()
        compose.onNodeWithTag("live-transfer-amount").performScrollTo().performTextInput("10.00")
        compose.onNodeWithText("Otros bancos").performScrollTo().performClick()
        pickerInput("live-transfer-destination").performScrollTo().performTextInput("unselected search")
        androidx.test.espresso.Espresso.pressBack()
        compose.onNodeWithText("Todos los destinos").performScrollTo().performClick()
        pickerInput("live-transfer-destination").assert(SemanticsMatcher.expectValue(
            androidx.compose.ui.semantics.SemanticsProperties.EditableText, androidx.compose.ui.text.AnnotatedString("")))
        compose.onNodeWithTag("live-transfer-next").performScrollTo().performClick()
        assertTrue(bank.quotes.isEmpty())
        assertFalse(bank.routes.contains("submitTransaction"))
    }

    @Test fun destinationTabsShowEmptyChoiceAndRestoreTheLastRecipientInItsOwnTabOrAll() {
        val bank = Bank(); launch(bank)
        waitFor("live-transfer-amount")
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("live-transfer-options-loading").fetchSemanticsNodes().isEmpty() }
        val reads = bank.routes.toList()
        compose.onNodeWithText("Entre mis cuentas").performScrollTo().performClick()
        pickerInput("live-transfer-destination").performScrollTo().performClick()
        compose.onNode(hasText("Fictional destination", substring = true) and hasClickAction()).performClick()
        compose.onNodeWithTag("live-transfer-amount").performScrollTo().performTextInput("10.00")
        hideFixtureKeyboard(compose)
        for (tab in listOf("Banco Santa Cruz", "Otros bancos")) {
            compose.onNodeWithText(tab).performScrollTo().performClick()
            pickerInput("live-transfer-destination").assert(SemanticsMatcher.expectValue(
                androidx.compose.ui.semantics.SemanticsProperties.EditableText, androidx.compose.ui.text.AnnotatedString("")))
            compose.onNodeWithText("Fictional destination", substring = true).assertDoesNotExist()
            compose.onNodeWithTag("live-transfer-amount").assertTextContains("10.00")
            compose.onNodeWithTag("live-transfer-fixed-source").assertExists()
            compose.onNodeWithTag("live-transfer-next").performScrollTo().performClick()
            assertTrue(bank.quotes.isEmpty())
            compose.onNodeWithText("Entre mis cuentas").performScrollTo().performClick()
            pickerInput("live-transfer-destination").assertTextContains("Fictional destination", substring = true)
            compose.onNodeWithText("Todos los destinos").performScrollTo().performClick()
            pickerInput("live-transfer-destination").assertTextContains("Fictional destination", substring = true)
            compose.onNodeWithText("Entre mis cuentas").performScrollTo().performClick()
            pickerInput("live-transfer-destination").assertTextContains("Fictional destination", substring = true)
        }
        assertEquals(reads, bank.routes.toList())
        compose.onNodeWithTag("live-transfer-next").performScrollTo().performClick()
        waitFor("live-transfer-submit")
        assertEquals("TRANSFER", bank.quotes.single()["transactionType"]!!.jsonPrimitive.content)
        assertEquals("123456", bank.quotes.single()["accountFrom"]!!.jsonPrimitive.content)
        compose.onNode(hasText("Volver") or hasContentDescription("Volver")).assertIsDisplayed().performClick()
        waitFor("live-transfer-amount")
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("live-transfer-options-loading").fetchSemanticsNodes().isEmpty() }
        pickerInput("live-transfer-destination").assertTextContains("Fictional destination", substring = true)
        compose.onNodeWithText("Banco Santa Cruz").performScrollTo().performClick()
        pickerInput("live-transfer-destination").performScrollTo().performClick()
        compose.onNode(hasText("Fictional destination") and hasClickAction()).performClick()
        compose.onNodeWithText("Todos los destinos").performScrollTo().performClick()
        pickerInput("live-transfer-destination").assertTextContains("Fictional destination")
        compose.onNodeWithText("Entre mis cuentas").performScrollTo().performClick()
        pickerInput("live-transfer-destination").assert(SemanticsMatcher.expectValue(
            androidx.compose.ui.semantics.SemanticsProperties.EditableText, androidx.compose.ui.text.AnnotatedString("")))
        compose.onNodeWithTag("live-transfer-next").performScrollTo().performClick()
        assertEquals(1, bank.quotes.size)
        compose.onNodeWithText("Todos los destinos").performScrollTo().performClick()
        compose.onNodeWithTag("live-transfer-next").performScrollTo().performClick()
        waitFor("live-transfer-submit")
        assertEquals("THIRD-PARTY-PAYMENT", bank.quotes.last()["transactionType"]!!.jsonPrimitive.content)
        assertEquals(2, bank.quotes.size)
        assertFalse(bank.routes.contains("submitTransaction"))
    }

    @Test fun accountEntryUsesCompactFundingLabelAcrossLanguagesAndTextSizesWithoutWriting() {
        val language = mutableStateOf("es")
        val textScale = mutableStateOf(1f)
        val bank = Bank(packedSourceLabel = true)
        launch(bank, language = language, textScale = textScale)
        waitFor("live-transfer-fixed-source")
        for (tag in listOf("es", "en", "de", "fr", "ru", "uk", "pt")) {
            for (scale in listOf(1f, 1.5f)) {
                compose.runOnIdle { language.value = tag; textScale.value = scale }
                compose.onNodeWithTag("live-transfer-source").assertDoesNotExist()
                compose.onNode(hasText("•••• 123456", substring = true) and
                    hasAnyAncestor(hasTestTag("live-transfer-fixed-source"))).performScrollTo().assertIsDisplayed()
                compose.onNode(hasText("RD$", substring = true) and
                    hasAnyAncestor(hasTestTag("live-transfer-fixed-source"))).performScrollTo().assertIsDisplayed()
                compose.onNodeWithText("ALEX RIVERA", substring = true).assertDoesNotExist()
                compose.onNodeWithText("000123456", substring = true).assertDoesNotExist()
                compose.onNodeWithText("\\", substring = true).assertDoesNotExist()
                val image = compose.onRoot().captureToImage().asAndroidBitmap()
                java.io.File(compose.activity.getExternalFilesDir(null), "fixed-source-$tag-$scale.png").outputStream().use {
                    image.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
                }
            }
        }
        assertTrue(bank.quotes.isEmpty())
        assertFalse(bank.routes.contains("submitTransaction"))
    }

    @Test fun addBeneficiaryDefaultsToExplicitOtherBankFilterWithoutWritingAndRetainsDraftOnCancel() {
        val bank = Bank(); launch(bank)
        waitFor("live-transfer-amount")
        compose.onNodeWithTag("live-transfer-amount").performScrollTo().performTextInput("25.00")
        hideFixtureKeyboard(compose)
        compose.onNodeWithTag("live-transfer-additional-details").performScrollTo().assertIsDisplayed()
            .performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick) { it() }
        compose.onNodeWithTag("live-transfer-note").performScrollTo().performTextInput("Fictional other-bank memo")
        hideFixtureKeyboard(compose)
        compose.onNodeWithTag("live-transfer-category-OTHER_BANK").performScrollTo().performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick) { it() }
        compose.onNodeWithTag("live-transfer-category-OTHER_BANK").assertIsSelected()
        compose.onNodeWithTag("live-transfer-add-beneficiary").performScrollTo().performClick()
        waitFor("live-beneficiaries-number")
        compose.onNodeWithText("Otros bancos").assertIsSelected()
        compose.onNodeWithTag("live-beneficiaries-bank").assertExists()
        assertTrue(bank.routes.contains("getBankList"))
        assertFalse(bank.routes.any { it in setOf("validatePayee", "validateDocumentNumber", "addPayee", "addPayees", "submitTransaction") })
        assertTrue(bank.quotes.isEmpty())
        compose.onNode(hasText("Volver") or hasContentDescription("Volver")).assertIsDisplayed().performClick()
        waitFor("live-transfer-amount")
        compose.onNodeWithTag("live-transfer-amount").assertTextContains("25.00")
        compose.onNodeWithTag("live-transfer-note").performScrollTo().assertTextContains("Fictional other-bank memo")
        compose.onNodeWithText("Otros bancos").assertIsSelected()
        assertFalse(bank.routes.any { it in setOf("validatePayee", "validateDocumentNumber", "addPayee", "addPayees", "submitTransaction") })
        assertTrue(bank.quotes.isEmpty())
    }

    @Test fun missingRequiredQuotedCostsShowMissingChargesAndDisableSendWithoutChallengeOrSubmission() {
        val bank = Bank(quoteCosts = QuoteCosts.MISSING); launch(bank)
        waitFor("live-transfer-amount")
        compose.onNodeWithText("Entre mis cuentas").performScrollTo().performClick()
        review("live-transfer")
        compose.onNodeWithText("Faltan cargos cotizados por el banco").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("live-transfer-review-consequence").assertDoesNotExist()
        compose.onNodeWithTag("live-transfer-submit").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithTag("live-transaction-code").assertDoesNotExist()
        assertEquals(1, bank.quotes.size)
        assertEquals(1000L, Money.parseMinor(bank.quotes.single()["amountTo"]!!.jsonPrimitive.content))
        assertFalse(bank.routes.contains("submitTransaction"))
        assertFalse(PersistentSubmissionGuard(compose.activity).isOutstanding())
    }

}
