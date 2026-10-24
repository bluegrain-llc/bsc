package com.santacruz.modern

import androidx.activity.ComponentActivity
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.autofill.AutofillTree
import androidx.compose.ui.autofill.AutofillType
import androidx.compose.ui.platform.LocalAutofillTree
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.AnnotatedString
import androidx.test.platform.app.InstrumentationRegistry
import com.santacruz.modern.data.BeneficiaryKind
import com.santacruz.modern.data.Currency
import com.santacruz.modern.data.PaymentRecipientCode
import com.santacruz.modern.data.ScannedRecipient
import com.santacruz.modern.network.*
import com.santacruz.modern.ui.*
import java.net.URI
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.math.abs
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

/** Capture-only native beneficiary journeys. No real bank, camera, SMS inbox or money routes. */
@OptIn(ExperimentalComposeUiApi::class)
class ShowcaseBeneficiariesChapterTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val settings get() = SmsAccessSettings(context)
    private lateinit var autofillTree: AutofillTree

    private enum class BeneficiariesCaptureMode { PREFILL, DELETE, SAVE }

    private class BeneficiariesCaptureBank(val mode: BeneficiariesCaptureMode) : BankTransport {
        val reads = CopyOnWriteArrayList<String>()
        val validations = CopyOnWriteArrayList<JsonObject>()
        val writes = CopyOnWriteArrayList<JsonObject>()
        val unexpected = CopyOnWriteArrayList<String>()
        @Volatile var deliveries = 0
        private fun ok(body: String) = BankHttpResponse(200, body)
        private fun body(request: BankRequest) = BankProtocol.json.parseToJsonElement(requireNotNull(request.body)).jsonObject

        override suspend fun execute(request: BankRequest): BankHttpResponse {
            val path = URI(request.url).path
            return when (request.method to path) {
                "POST" to "/auth/api/auth/initAnonymous" ->
                    ok("""{"Code":"0000","Data":{"Token":"fictional-beneficiaries-public"}}""")
                "POST" to "/auth/api/auth/init/" ->
                    ok("""{"Code":"0000","Data":{"Token":"fictional-beneficiaries-private","isDeviceSecure":true}}""")
                "GET" to "${BankProtocol.API}payee/getBankPayeesList" -> {
                    reads += path
                    ok(if (mode == BeneficiariesCaptureMode.DELETE)
                        """[{"number":"0000777788","payeeType":"BANK","currency":"DOP","alias":"Rosa Ficticia","customerName":"Rosa Ficticia","maskedNumber":"•••• 7788"}]"""
                    else "[]")
                }
                "GET" to "${BankProtocol.API}payee/getInterbankingPayees/list" -> {
                    check(mode == BeneficiariesCaptureMode.PREFILL)
                    reads += path; ok("[]")
                }
                "GET" to "${BankProtocol.API}payee/getCompanyServices" -> {
                    reads += path; ok("""{"CompaniesServices":[]}""")
                }
                "GET" to "${BankProtocol.API}payments/getBankList" -> {
                    check(mode == BeneficiariesCaptureMode.PREFILL)
                    reads += path; ok("""[{"bankID":77,"name":"Banco ficticio del Caribe","bic":"FICTDOXX"}]""")
                }
                "GET" to "${BankProtocol.API}payments/getAccountTypeListTransfers" -> {
                    check(mode == BeneficiariesCaptureMode.PREFILL)
                    reads += path; ok("""[{"ID":1,"shortName":"SAVING","typeName":"Ahorro ficticio"}]""")
                }
                "GET" to "${BankProtocol.API}payments/getCurrencyList" -> {
                    reads += path
                    ok("""[{"shortName":"DOP","label":"Pesos dominicanos"},{"shortName":"USD","label":"Dólares estadounidenses"}]""")
                }
                "POST" to "${BankProtocol.API}payee/validatePayee" -> {
                    check(mode == BeneficiariesCaptureMode.SAVE)
                    val submitted = body(request)
                    check(submitted["PayeesInfo"]!!.jsonObject["contractNumber"]!!.jsonPrimitive.content == "0000123456")
                    validations += submitted
                    ok("""{"PayeesInfo":{"customerName":"Persona Ficticia","type":"SAVING","currency":"DOP"}}""")
                }
                "POST" to "${BankProtocol.API}payee/addPayee" -> {
                    check(mode == BeneficiariesCaptureMode.SAVE && validations.size == 1 && writes.isEmpty())
                    writes += body(request)
                    ok("""{"Code":"0000","Data":{"Message":"Registro ficticio recibido","reference":"FICTICIO-REGISTRO"}}""")
                }
                "GET" to "${BankProtocol.API}customer/GetCustomerAllowedMedias" -> {
                    check(mode == BeneficiariesCaptureMode.DELETE)
                    ok("""{"Medias":[{"ShortName":"SMS","Label":"SMS ficticio","ContactInfos":[]}]}""")
                }
                "POST" to "${BankProtocol.API}device/askToken" -> {
                    check(mode == BeneficiariesCaptureMode.DELETE && deliveries == 0)
                    deliveries++
                    ok("""{"__challengeId":"fictional-beneficiaries-delivered"}""")
                }
                "POST" to "${BankProtocol.API}payee/deletePayee" -> {
                    check(mode == BeneficiariesCaptureMode.DELETE)
                    val submitted = body(request)
                    check(submitted["payeeID"]!!.jsonPrimitive.content == "0000777788")
                    writes += submitted
                    if (!submitted.containsKey("challenge")) {
                        check(writes.size == 1)
                        ok("""{"Code":"SEC-0001","Data":{"__type":"SOFT_TOKEN","__challengeId":"fictional-beneficiaries-original","__challengeContent":"Código para eliminar destinatario ficticio","opaque":"fictional-delete-binding"}}""")
                    } else {
                        check(writes.size == 2)
                        ok("""{"Code":"0000","Data":{"Message":"Eliminación ficticia recibida","reference":"FICTICIO-ELIMINACION"}}""")
                    }
                }
                else -> {
                    unexpected += "${request.method} $path"
                    error("Unexpected beneficiaries capture route: ${request.method} $path")
                }
            }
        }
    }

    private fun client(bank: BeneficiariesCaptureBank): MobileBankClient {
        settings.setPreferredMedium("SMS")
        settings.setAssistanceEnabled(true)
        // Only the disposable recording app's fictional administrative marker.
        PersistentSubmissionGuard(context, "beneficiaries").acknowledgeReconciled()
        return MobileBankClient(ClientSigningConfiguration("fictional-beneficiaries-app", "fictional-beneficiaries-secret"),
            DeviceIdentity("fictional-beneficiaries-device", "Pixel", "Google", "Android"), bank).also {
            runBlocking { it.login("fictional-beneficiaries-user", "fictional-beneficiaries-password") }
        }
    }

    @After fun restoreBeneficiariesCaptureState() {
        settings.setPreferredMedium("SMS")
        settings.setAssistanceEnabled(true)
        PersistentSubmissionGuard(context, "beneficiaries").acknowledgeReconciled()
    }

    private fun waitForTag(tag: String) = compose.waitUntil(10_000) {
        compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    }

    private fun readable(node: SemanticsNodeInteraction): Boolean {
        if (!node.isDisplayed()) return false
        val clipped = node.getBoundsInRoot()
        val full = node.getUnclippedBoundsInRoot()
        return abs(clipped.top.value - full.top.value) <= 1f && abs(clipped.bottom.value - full.bottom.value) <= 1f
    }

    /** Physical swipes show the reading path; no fabricated touch cue for semantic scrolling. */
    private fun reveal(matcher: SemanticsMatcher, up: Boolean = true) {
        showcaseHideKeyboard()
        repeat(10) {
            if (readable(compose.onNode(matcher))) return
            compose.onNode(hasScrollAction()).showcaseSwipe(up)
        }
        assertTrue("Beneficiary capture control must be readable", readable(compose.onNode(matcher)))
    }

    @Test fun pastedRecipientNeedsReviewAndOnlyPrefillsOtherBankDraft() {
        val bank = BeneficiariesCaptureBank(BeneficiariesCaptureMode.PREFILL)
        val client = client(bank)
        val selected = mutableStateOf<ScannedRecipient?>(null)
        // Deliberate manual fallback after a synthetic scanner cancellation; no camera claim.
        val scannerFactory: (android.content.Context) -> RecipientScanner = {
            RecipientScanner { _, cancelled, _ -> cancelled() }
        }
        compose.setContent { SpanishTestTheme {
            val recipient = selected.value
            if (recipient == null) RecipientScanScreen(false, {}, { selected.value = it }, scannerFactory)
            else LiveBeneficiariesScreen(client, onBack = {}, onChanged = {}, initialRecipient = recipient)
        } }
        waitForTag("recipient-scan-manual")
        showcaseBeat("beneficiaries-01-manual-fallback", 3500)
        compose.onNodeWithTag("recipient-scan-manual").showcaseClick()
        val payload = PaymentRecipientCode.encode(ScannedRecipient("0000123456", BeneficiaryKind.OTHER_BANK,
            "Banco ficticio del Caribe", Currency.USD, "Persona Ficticia", false))
        reveal(hasTestTag("recipient-scan-text"))
        compose.onNodeWithTag("recipient-scan-text").showcaseTextInput(payload)
        reveal(hasTestTag("recipient-scan-read"))
        compose.onNodeWithTag("recipient-scan-read").showcaseClick()
        waitForTag("recipient-scan-continue")
        compose.onNodeWithText("0000123456").assertExists()
        compose.onNodeWithText("Persona Ficticia").assertExists()
        assertNull(selected.value)
        assertTrue(bank.reads.isEmpty())
        // Decoding reuses RecipientScanScreen's Page and can retain its prior scroll.
        reveal(hasText("0000123456"), up = false)
        reveal(hasText("Persona Ficticia"))
        assertTrue("Decoded account must be readable during review", readable(compose.onNodeWithText("0000123456")))
        assertTrue("Decoded holder must be readable during review", readable(compose.onNodeWithText("Persona Ficticia")))
        showcaseBeat("beneficiaries-01-decoded-recipient-review", 8000)
        reveal(hasTestTag("recipient-scan-continue"))
        compose.onNodeWithTag("recipient-scan-continue").showcaseClick()
        waitForTag("live-beneficiaries-number")
        compose.onNodeWithText("Otros bancos").assertIsSelected()
        compose.onNode(hasText("Banco ficticio del Caribe", substring = true) and
            hasAnyAncestor(hasTestTag("live-beneficiaries-bank"))).assertExists()
        reveal(hasTestTag("live-beneficiaries-bank"), up = false)
        showcaseBeat("beneficiaries-01-bank-options-prefilled", 3500)
        reveal(hasTestTag("live-beneficiaries-currency"))
        compose.onAllNodes(isToggleable() and hasAnyAncestor(hasTestTag("live-beneficiaries-currency")))[0].assertIsOff()
        compose.onAllNodes(isToggleable() and hasAnyAncestor(hasTestTag("live-beneficiaries-currency")))[1].assertIsOn()
        showcaseBeat("beneficiaries-01-usd-preserved", 3500)
        reveal(hasTestTag("live-beneficiaries-name"))
        compose.onNodeWithTag("live-beneficiaries-name").assertTextContains("Persona Ficticia")
        showcaseBeat("beneficiaries-01-holder-prefilled", 3500)
        reveal(hasTestTag("live-beneficiaries-number"))
        compose.onNodeWithTag("live-beneficiaries-number").assertTextContains("0000123456")
        assertEquals(Currency.USD, selected.value!!.currency)
        compose.onNodeWithTag("live-beneficiaries-save").assertDoesNotExist()
        assertTrue(bank.validations.isEmpty())
        assertTrue(bank.writes.isEmpty())
        assertTrue(bank.unexpected.isEmpty())
        showcaseBeat("beneficiaries-01-draft-awaits-explicit-validation", 8000)
    }

    @Test fun deletionReviewsIdentityThenSmsAutofillWaitsForVerify() {
        val bank = BeneficiariesCaptureBank(BeneficiariesCaptureMode.DELETE)
        val client = client(bank)
        compose.setContent {
            autofillTree = LocalAutofillTree.current
            SpanishTestTheme { LiveBeneficiariesScreen(client, onBack = {}, onChanged = {}) }
        }
        waitForTag("live-beneficiaries-delete-entry-0")
        showcaseBeat("beneficiaries-02-listed-recipient", 3500)
        reveal(hasTestTag("live-beneficiaries-delete-entry-0"))
        compose.onNodeWithTag("live-beneficiaries-delete-entry-0").showcaseClick()
        waitForTag("live-beneficiaries-delete")
        compose.onNodeWithText("Rosa Ficticia").assertExists()
        showcaseBeat("beneficiaries-02-deletion-review", 8000)
        reveal(hasTestTag("live-beneficiaries-delete"))
        compose.onNodeWithTag("live-beneficiaries-delete").showcaseClick()
        compose.onNodeWithTag("live-beneficiaries-confirm").assertIsDisplayed()
        assertTrue(bank.writes.isEmpty())
        compose.onNodeWithTag("live-beneficiaries-confirm").showcaseClick()
        waitForTag("live-beneficiaries-code")
        compose.waitUntil(10_000) { bank.deliveries == 1 && autofillTree.children.values.any { AutofillType.SmsOtpCode in it.autofillTypes } }
        compose.onNodeWithTag("live-beneficiaries-code").assert(
            SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString("")))
        compose.onNodeWithTag("live-beneficiaries-code-submit").assertIsNotEnabled()
        assertEquals(1, bank.writes.size)
        reveal(hasTestTag("live-beneficiaries-code"))
        showcaseBeforeSms()
        compose.runOnIdle {
            autofillTree.children.values.single { AutofillType.SmsOtpCode in it.autofillTypes }.onFill!!("042719")
        }
        compose.waitForIdle()
        assertEquals("••••••", compose.onNodeWithTag("live-beneficiaries-code")
            .fetchSemanticsNode().config[SemanticsProperties.EditableText].text)
        showcaseAfterSms()
        compose.onNodeWithTag("live-beneficiaries-code-submit").assertIsEnabled()
        assertEquals("Autofill must not submit beneficiary deletion", 1, bank.writes.size)
        reveal(hasTestTag("live-beneficiaries-code-submit"))
        compose.onNodeWithTag("live-beneficiaries-code-submit").showcaseClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithText("Eliminación ficticia recibida").fetchSemanticsNodes().isNotEmpty() }
        assertEquals(2, bank.writes.size)
        val first = bank.writes.first()
        val verified = bank.writes.last()
        assertEquals(first, JsonObject(verified.filterKeys { it != "challenge" }))
        val challenge = verified["challenge"]!!.jsonObject
        assertEquals("042719", challenge["__answerChallengeId"]!!.jsonPrimitive.content)
        assertEquals("fictional-beneficiaries-delivered", challenge["__challengeId"]!!.jsonPrimitive.content)
        assertEquals("fictional-delete-binding", challenge["opaque"]!!.jsonPrimitive.content)
        assertFalse(PersistentSubmissionGuard(context, "beneficiaries").isOutstanding())
        compose.onNodeWithTag("live-beneficiaries-transfer").assertDoesNotExist()
        assertTrue(bank.unexpected.isEmpty())
        reveal(hasText("Eliminación ficticia recibida"), up = false)
        compose.onNodeWithText("Eliminación ficticia recibida").assertIsDisplayed()
        showcaseBeat("beneficiaries-02-fictional-bank-response", 8000)
    }

    @Test fun validatedRecipientReviewSavesOnceWithoutSecondDialog() {
        val bank = BeneficiariesCaptureBank(BeneficiariesCaptureMode.SAVE)
        val client = client(bank)
        val continuations = mutableListOf<BeneficiaryTransferTarget>()
        compose.setContent { SpanishTestTheme {
            LiveBeneficiariesScreen(client, onBack = {}, onChanged = {}, startAdding = true,
                onAdded = { continuations += it })
        } }
        waitForTag("live-beneficiaries-number")
        showcaseBeat("beneficiaries-03-new-recipient", 3500)
        compose.onNodeWithTag("live-beneficiaries-alias").assertDoesNotExist()
        reveal(hasTestTag("live-beneficiaries-number"))
        compose.onNodeWithTag("live-beneficiaries-number").showcaseTextInput("0000123456")
        reveal(hasTestTag("live-beneficiaries-additional-details"))
        compose.onNodeWithTag("live-beneficiaries-additional-details").showcaseClick()
        reveal(hasTestTag("live-beneficiaries-alias"))
        compose.onNodeWithTag("live-beneficiaries-alias").showcaseTextInput("Destino ficticio")
        reveal(hasTestTag("live-beneficiaries-validate"))
        compose.onNodeWithTag("live-beneficiaries-validate").showcaseClick()
        waitForTag("live-beneficiaries-save")
        assertEquals(1, bank.validations.size)
        assertTrue(bank.writes.isEmpty())
        compose.onNodeWithText("0000123456").assertExists()
        compose.onNodeWithText("Destino ficticio").assertExists()
        compose.onNodeWithText("Persona Ficticia").assertExists()
        reveal(hasText("0000123456"), up = false)
        reveal(hasText("Destino ficticio"))
        assertTrue("Reviewed account must remain readable with alias", readable(compose.onNodeWithText("0000123456")))
        showcaseBeat("beneficiaries-03-account-and-alias-review", 8000)
        reveal(hasText("Persona Ficticia"))
        showcaseBeat("beneficiaries-03-validated-review", 8000)
        reveal(hasTestTag("live-beneficiaries-save"))
        compose.onNodeWithTag("live-beneficiaries-confirm").assertDoesNotExist()
        compose.onNodeWithTag("live-beneficiaries-save").showcaseClick()
        waitForTag("live-beneficiaries-transfer")
        compose.onNodeWithTag("live-beneficiaries-confirm").assertDoesNotExist()
        compose.onNodeWithText("Registro ficticio recibido").assertExists()
        compose.onNodeWithText("FICTICIO-REGISTRO").assertExists()
        assertEquals(1, bank.writes.size)
        val saved = bank.writes.single()["PayeesInfo"]!!.jsonObject
        assertEquals("0000123456", saved["contractNumber"]!!.jsonPrimitive.content)
        assertEquals("Destino ficticio", saved["alias"]!!.jsonPrimitive.content)
        assertEquals("Persona Ficticia", saved["customerName"]!!.jsonPrimitive.content)
        assertEquals("DOP", saved["currency"]!!.jsonPrimitive.content)
        assertTrue("Registration must not continue a transfer automatically", continuations.isEmpty())
        assertFalse(PersistentSubmissionGuard(context, "beneficiaries").isOutstanding())
        assertTrue(bank.unexpected.isEmpty())
        reveal(hasText("Registro ficticio recibido"), up = false)
        compose.onNodeWithText("Registro ficticio recibido").assertIsDisplayed()
        showcaseBeat("beneficiaries-03-bank-acknowledgment", 8000)
        reveal(hasTestTag("live-beneficiaries-transfer"))
        showcaseBeat("beneficiaries-03-continuation-remains-explicit", 3500)
    }
}
