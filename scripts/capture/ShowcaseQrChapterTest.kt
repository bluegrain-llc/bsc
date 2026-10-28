package com.santacruz.modern

import android.accessibilityservice.AccessibilityService
import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.core.app.ActivityOptionsCompat
import androidx.test.platform.app.InstrumentationRegistry
import com.google.zxing.BinaryBitmap
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import com.santacruz.modern.data.*
import com.santacruz.modern.network.*
import com.santacruz.modern.ui.*
import java.io.File
import java.net.URI
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.math.abs
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

/** Capture-only QR journeys. Fictional data; native composables and export/print behavior. */
class ShowcaseQrChapterTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val account = Account("qr-fictional", "Ahorros ficticios", "0000123456", Currency.DOP, 10000)

    /** Destination selection is injected, not presented as a real Android file-picker recording. */
    private class QrCapturePicker : ActivityResultRegistry(), ActivityResultRegistryOwner {
        override val activityResultRegistry get() = this
        var requestCode = 0
        val intents = mutableListOf<Intent>()
        override fun <I, O> onLaunch(requestCode: Int, contract: ActivityResultContract<I, O>,
            input: I, options: ActivityOptionsCompat?) {
            this.requestCode = requestCode
            intents += contract.createIntent(InstrumentationRegistry.getInstrumentation().targetContext, input)
        }
        fun result(uri: Uri?) {
            dispatchResult(requestCode, if (uri == null) Activity.RESULT_CANCELED else Activity.RESULT_OK,
                uri?.let { Intent().setData(it) })
        }
    }

    /** Only authentication and recipient catalogue reads are allowed; validation/money routes fail. */
    private class QrCaptureBank : BankTransport {
        val reads = CopyOnWriteArrayList<String>()
        val unexpected = CopyOnWriteArrayList<String>()
        override suspend fun execute(request: BankRequest): BankHttpResponse {
            val path = URI(request.url).path
            val body = when (request.method to path) {
                "POST" to "/auth/api/auth/initAnonymous" ->
                    """{"Code":"0000","Data":{"Token":"fictional-qr-public"}}"""
                "POST" to "/auth/api/auth/init/" ->
                    """{"Code":"0000","Data":{"Token":"fictional-qr-private","isDeviceSecure":true}}"""
                "GET" to "${BankProtocol.API}payee/getBankPayeesList" -> { reads += path; "[]" }
                "GET" to "${BankProtocol.API}payee/getCompanyServices" -> { reads += path; """{"CompaniesServices":[]}""" }
                "GET" to "${BankProtocol.API}payments/getCurrencyList" -> {
                    reads += path
                    """[{"shortName":"DOP","label":"Pesos dominicanos"},{"shortName":"USD","label":"Dólares estadounidenses"}]"""
                }
                else -> {
                    unexpected += "${request.method} $path"
                    error("Unexpected QR capture route: ${request.method} $path")
                }
            }
            return BankHttpResponse(200, body)
        }
    }

    private fun waitForTag(tag: String) = compose.waitUntil(10_000) {
        compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    }

    private fun fullyVisible(node: SemanticsNodeInteraction): Boolean {
        if (!node.isDisplayed()) return false
        val clipped = node.getBoundsInRoot()
        val full = node.getUnclippedBoundsInRoot()
        return abs(clipped.top.value - full.top.value) <= 1f && abs(clipped.bottom.value - full.bottom.value) <= 1f
    }

    /** Show actual reading swipes, including their direction and navigation pause. */
    private fun reveal(matcher: SemanticsMatcher, up: Boolean = true) {
        showcaseHideKeyboard()
        compose.waitForIdle()
        repeat(10) {
            if (fullyVisible(compose.onNode(matcher))) return
            compose.onNode(hasScrollAction()).showcaseSwipe(up)
        }
        assertTrue("QR capture control must be fully visible", fullyVisible(compose.onNode(matcher)))
    }

    private fun reveal(tag: String, up: Boolean = true) = reveal(hasTestTag(tag), up)

    private fun spanishString(id: Int): String = compose.activity.createConfigurationContext(
        android.content.res.Configuration(compose.activity.resources.configuration).apply {
            setLocale(java.util.Locale.forLanguageTag("es-DO"))
        }).getString(id)

    private fun decode(image: Bitmap): ScannedRecipient {
        val pixels = IntArray(image.width * image.height)
        image.getPixels(pixels, 0, image.width, 0, 0, image.width, image.height)
        val payload = QRCodeReader().decode(BinaryBitmap(HybridBinarizer(
            RGBLuminanceSource(image.width, image.height, pixels)))).text
        return PaymentRecipientCode.decode(payload, false)
    }

    private fun decodedVisibleQr(): ScannedRecipient {
        reveal("recipient-share-qr")
        val image = compose.onNodeWithTag("recipient-share-qr").captureToImage().asAndroidBitmap()
        return try { decode(image) } finally { image.recycle() }
    }

    private fun assertPayment(recipient: ScannedRecipient, currency: Currency = Currency.DOP) {
        assertEquals(account.number, recipient.accountNumber)
        assertEquals(currency, recipient.currency)
        assertEquals("Servicio ficticio", recipient.payment!!.service)
        assertEquals(12345L, recipient.payment!!.amountMinor)
    }

    private fun pickerEvent(result: String) {
        ShowcasePacing.log(JSONObject().put("type", "fixture-callback")
            .put("action", "qr-document-result").put("result", result)
            .put("method", "synthetic ActivityResultRegistry callback; no Android picker footage"))
    }

    @Test fun createRequestAndSaveAfterCanceledDestination() {
        val picker = QrCapturePicker()
        compose.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides picker) {
                SpanishTestTheme { RecipientShareScreen(account, false, {}) }
            }
        }
        compose.onNodeWithTag("recipient-share-details-mode").assertIsSelected()
        compose.onNodeWithTag("recipient-share-send").assertIsEnabled()
        val details = decodedVisibleQr()
        assertEquals(account.number, details.accountNumber)
        assertEquals(Currency.DOP, details.currency)
        assertNull(details.payment)
        showcaseBeat("qr-01-account-details", 3500)

        reveal("recipient-share-payment-mode", up = false)
        compose.onNodeWithTag("recipient-share-payment-mode").showcaseClick()
        compose.onNodeWithTag("recipient-share-send").assertIsNotEnabled()
        compose.onNodeWithTag("recipient-share-save").assertIsNotEnabled()
        compose.onNodeWithTag("recipient-share-print").assertIsNotEnabled()
        reveal("recipient-share-service")
        compose.onNodeWithTag("recipient-share-service").showcaseTextInput("Servicio ficticio")
        reveal("recipient-share-amount")
        compose.onNodeWithTag("recipient-share-amount").showcaseTextInput("123.45")
        showcaseHideKeyboard()
        compose.waitForIdle()
        compose.onNodeWithTag("recipient-share-service").assertTextContains("Servicio ficticio")
        compose.onNodeWithTag("recipient-share-amount").assertTextContains("123.45")
        showcaseBeat("qr-01-request-input-review", 8000)
        assertPayment(decodedVisibleQr())
        showcaseBeat("review", 8000)

        reveal("recipient-share-save")
        compose.onNodeWithTag("recipient-share-send").assertIsEnabled()
        compose.onNodeWithTag("recipient-share-print").assertIsEnabled()
        compose.onNodeWithTag("recipient-share-save").showcaseClick()
        assertEquals(Intent.ACTION_CREATE_DOCUMENT, picker.intents.single().action)
        assertEquals("image/png", picker.intents.single().type)
        compose.onNodeWithTag("recipient-share-save").assertIsNotEnabled()
        pickerEvent("canceled")
        compose.runOnIdle { picker.result(null) }
        compose.onNodeWithTag("recipient-share-save").assertIsEnabled()
        compose.onNodeWithText(spanishString(R.string.qr_saved)).assertDoesNotExist()
        showcaseBeat("qr-01-canceled-destination-can-retry", 3500)

        val file = File.createTempFile("fictional-qr-capture-", ".png", compose.activity.cacheDir)
        try {
            compose.onNodeWithTag("recipient-share-save").showcaseClick()
            assertEquals(2, picker.intents.size)
            assertEquals(0L, file.length())
            pickerEvent("fictional-cache-destination")
            compose.runOnIdle { picker.result(Uri.fromFile(file)) }
            val saved = spanishString(R.string.qr_saved)
            compose.waitUntil(10_000) {
                compose.onAllNodesWithText(saved).fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithTag("recipient-share-save").assertIsEnabled()
            val image = requireNotNull(BitmapFactory.decodeFile(file.path))
            try {
                assertPayment(decode(image))
                assertTrue("Saved image includes readable details below QR", image.height > 608)
            } finally { image.recycle() }
            reveal(hasText(saved))
            compose.onNodeWithText(saved).assertIsDisplayed()
            showcaseBeat("qr-01-saved-request", 8000)
        } finally { file.delete() }

        reveal("recipient-share-details-mode", up = false)
        compose.onNodeWithTag("recipient-share-details-mode").showcaseClick()
        compose.onNodeWithTag("recipient-share-service").assertDoesNotExist()
        compose.onNodeWithTag("recipient-share-amount").assertDoesNotExist()
        val accountOnly = decodedVisibleQr()
        assertNull(accountOnly.payment)
        assertEquals(account.number, accountOnly.accountNumber)
        assertEquals(Currency.DOP, accountOnly.currency)
        showcaseBeat("qr-01-account-details-exclude-request", 8000)
    }

    @Test fun scannedPaymentNeedsExplicitContinuationToBeneficiaryDraft() {
        val bank = QrCaptureBank()
        val client = MobileBankClient(ClientSigningConfiguration("fictional-qr-app", "fictional-qr-secret"),
            DeviceIdentity("fictional-qr-device", "Pixel", "Google", "Android"), bank)
        runBlocking { client.login("fictional-qr-user", "fictional-qr-password") }
        val selected = mutableStateOf<ScannedRecipient?>(null)
        var scans = 0
        val payload = PaymentRecipientCode.encode(ScannedRecipient(account.number, BeneficiaryKind.SAME_BANK,
            "Banco Santa Cruz", Currency.USD, "Persona Ficticia", false,
            RecipientPaymentRequest("Servicio ficticio", 12345)))
        val scannerFactory: (android.content.Context) -> RecipientScanner = {
            RecipientScanner { read, _, _ -> scans++; read(payload) }
        }
        compose.setContent { SpanishTestTheme {
            val recipient = selected.value
            if (recipient == null) RecipientScanScreen(false, {}, { selected.value = it }, scannerFactory)
            else LiveBeneficiariesScreen(client, onBack = {}, onChanged = {}, initialRecipient = recipient)
        } }
        waitForTag("recipient-scan-continue")
        ShowcaseScript.begin()
        ShowcasePacing.log(JSONObject().put("type", "fixture-callback").put("action", "qr-decoded-request")
            .put("method", "synthetic RecipientScanner callback; no camera footage"))
        assertEquals(1, scans)
        assertNull(selected.value)
        assertTrue(bank.reads.isEmpty())
        compose.onNodeWithText(account.number).assertIsDisplayed()
        compose.onNodeWithText("Persona Ficticia").assertIsDisplayed()
        showcaseBeat("qr-02-account-and-holder", 3500)
        reveal(hasText("Servicio ficticio"))
        compose.onNodeWithText("Servicio ficticio").assertIsDisplayed()
        reveal(hasText(Money.format(12345, Currency.USD)))
        compose.onNodeWithText(Money.format(12345, Currency.USD)).assertIsDisplayed()
        showcaseBeat("qr-02-request-review", 8000)
        reveal(hasText("USD"))
        compose.onNodeWithText("USD").assertIsDisplayed()
        showcaseBeat("qr-02-request-currency", 3500)
        reveal("recipient-scan-continue")
        assertNull(selected.value)
        assertTrue(bank.reads.isEmpty())
        compose.onNodeWithTag("recipient-scan-continue").showcaseClick()
        waitForTag("live-beneficiaries-number")
        assertPayment(selected.value!!, Currency.USD)
        compose.onNodeWithTag("live-beneficiaries-number").assertTextContains(account.number)
        compose.onNodeWithTag("live-beneficiaries-validate").assertExists()
        compose.onNodeWithTag("live-beneficiaries-save").assertDoesNotExist()
        compose.onNodeWithTag("live-transfer-amount").assertDoesNotExist()
        assertEquals(3, bank.reads.size)
        assertTrue(bank.unexpected.isEmpty())
        reveal("live-beneficiaries-number")
        showcaseBeat("qr-02-prefilled-unvalidated-draft", 8000)
        reveal("live-beneficiaries-validate")
        showcaseBeat("qr-02-validation-remains-explicit", 3500)
        assertEquals(3, bank.reads.size)
        assertTrue(bank.unexpected.isEmpty())
    }

    @Test fun accountQrOpensNativePrintPreviewThenReturns() {
        compose.setContent { SpanishTestTheme { RecipientShareScreen(account, false, {}) } }
        compose.onNodeWithTag("recipient-share-details-mode").assertIsSelected()
        showcaseBeat("qr-03-account-card", 3500)
        reveal("recipient-share-print")
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        compose.onNodeWithTag("recipient-share-print").showcaseClick()
        try {
            compose.waitUntil(15_000) {
                automation.rootInActiveWindow?.packageName?.toString() == "com.android.printspooler"
            }
            showcaseBeat("qr-03-native-print-preview", 8000)
        } finally {
            automation.showcaseGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
        }
        compose.onNodeWithTag("recipient-share-print").assertIsDisplayed().assertIsEnabled()
        compose.onNodeWithTag("recipient-share-send").assertIsEnabled()
        showcaseBeat("qr-03-returned-without-printing", 3500)
    }
}
