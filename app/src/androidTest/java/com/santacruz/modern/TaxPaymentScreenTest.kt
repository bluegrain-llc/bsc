package com.santacruz.modern

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import com.santacruz.modern.data.Account
import com.santacruz.modern.data.Currency
import com.santacruz.modern.i18n.LocalAppLocale
import com.santacruz.modern.i18n.DisplayLocale
import com.santacruz.modern.network.*
import com.santacruz.modern.ui.*
import java.io.File
import java.util.Locale
import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.After
import org.junit.Rule
import org.junit.Test

/** Tax UI with fictional authorities, references and responses; never connects to the bank. */
class TaxPaymentScreenTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val originalDisplayLocale = DisplayLocale.current
    @After fun restoreDisplayLocale() { DisplayLocale.current = originalDisplayLocale }
    private val language = mutableStateOf("en")
    private val scale = mutableStateOf(1f)
    private class Bank(val eligible: Boolean = true, var invalid: Boolean = false) : BankTransport {
        val calls = CopyOnWriteArrayList<String>()
        val quotes = CopyOnWriteArrayList<JsonObject>()
        override suspend fun execute(request: BankRequest): BankHttpResponse {
            val route = java.net.URI(request.url).path.substringAfterLast('/')
            calls += route
            val body = when {
                request.url.contains("initAnonymous") -> """{"Code":"0000","Data":{"Token":"fake-anonymous"}}"""
                request.url.contains("/auth/api/auth/init/") -> """{"Code":"0000","Data":{"Token":"fake-private","isDeviceSecure":true}}"""
                route == "getCreditCardPayees" -> """{"Accounts":[{"number":"100001","currency":"DOP","alias":"Fictional payer"}],"Payees":[]}"""
                route == "getPayTaxInfo" -> """{"Accounts":[{"number":"${if (eligible) "100001" else "999999"}","currency":"DOP","alias":"Fictional payer"}],"Companies":[{"id":17,"name":"Fictional tax authority","currency":"DOP","nicLabel":"Fictional reference","minDigits":8,"maxDigits":12,"allowLetters":false}]}"""
                route == "getTaxBalance" -> if (invalid) """{"Code":"TAX_NOT_FOUND","Message":"Fictional reference unavailable"}"""
                    else """{"PayeesInfo":{"contractNumber":"canonical-77","balance":"1250.50","currency":"DOP","customerName":"Fictional taxpayer","dueDate":"2026/12/31"}}"""
                route == "checkTransaction" -> {
                    val input = Json.parseToJsonElement(request.body!!).jsonObject
                    quotes += input
                    JsonObject(input + buildJsonObject {
                        put("currencyFrom", "DOP"); put("currencyTo", "DOP")
                        put("commissionAmount", "2.75"); put("electronicTaxAmount", "1.87575")
                    }).toString()
                }
                else -> error("Unexpected fake request: $route") // Submission forbidden in these tests.
            }
            return BankHttpResponse(200, body)
        }
    }
    private fun waitFor(tag: String) = compose.waitUntil(10_000) { compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }
    private fun launch(bank: Bank) {
        val client = MobileBankClient(ClientSigningConfiguration("fake-app", "fake-secret"),
            DeviceIdentity("fake-device", "Pixel", "Google", "Android"), bank)
        runBlocking { client.login("fake-user", "fake-password") }
        PersistentSubmissionGuard(compose.activity).acknowledgeReconciled()
        compose.setContent {
            val locale = Locale.forLanguageTag(language.value)
            SideEffect { DisplayLocale.current = locale }
            val config = android.content.res.Configuration(compose.activity.resources.configuration).apply { setLocale(locale); fontScale = scale.value }
            val context = compose.activity.createConfigurationContext(config)
            CompositionLocalProvider(LocalContext provides context, LocalConfiguration provides config, LocalAppLocale provides locale,
                LocalDensity provides Density(LocalDensity.current.density, scale.value)) {
                SantaCruzTheme { LiveTransferScreen(client, {}, {}, paymentMode = true,
                    initialSourceAccount = Account("fake-source", "Fictional payer", "100001", Currency.DOP, 1000000)) }
            }
        }
        waitFor("live-payment-category-TAX")
        compose.onNodeWithTag("live-payment-category-TAX").performScrollTo().performClick()
        waitFor("live-tax-company")
        compose.waitUntil(10_000) { bank.calls.contains("getPayTaxInfo") }
        compose.onNodeWithTag("live-tax-company").performScrollTo().performClick()
        compose.onNode(hasText("Fictional tax authority") and hasClickAction()).performClick()
        compose.onNodeWithTag("live-tax-reference").performScrollTo().performTextInput("0001")
        compose.onNodeWithTag("live-tax-validate").assertIsNotEnabled()
        compose.onNodeWithTag("live-tax-reference").performTextInput("2345")
    }
    private fun validate() {
        compose.onNodeWithTag("live-tax-validate").performScrollTo().performClick()
        waitFor("live-tax-details")
    }
    @Test fun validatesFixedAssessmentAndReviewBackRequiresFreshValidation() {
        val bank = Bank(); launch(bank)
        compose.onNodeWithTag("live-payment-source").assertDoesNotExist()
        compose.onNodeWithTag("live-payment-next").assertIsNotEnabled()
        validate()
        compose.onNodeWithText("Fictional taxpayer").assertExists()
        compose.onNodeWithTag("live-payment-amount").assertDoesNotExist()
        assertFalse(bank.calls.contains("checkTransaction"))
        compose.onNodeWithTag("live-payment-next").performScrollTo().performClick()
        waitFor("live-payment-submit")
        compose.onNodeWithTag("live-payment-submit").assertIsEnabled()
        assertEquals("PAYTAX", bank.quotes.single()["transactionType"]!!.jsonPrimitive.content)
        compose.onNodeWithContentDescription("Back").assertIsDisplayed().performClick()
        waitFor("live-tax-reference")
        compose.onNodeWithTag("live-tax-reference").assertTextContains("00012345")
        compose.onNodeWithTag("live-payment-next").assertIsNotEnabled()
        assertFalse(bank.calls.contains("submitTransaction"))
    }
    @Test fun referenceEditsInvalidateBankAmountAndValidationFailureCanRetry() {
        val bank = Bank(invalid = true); launch(bank)
        compose.onNodeWithTag("live-tax-validate").performScrollTo().performClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithText("Fictional reference unavailable (TAX_NOT_FOUND)", substring = true).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("live-payment-next").assertIsNotEnabled()
        bank.invalid = false
        validate()
        compose.onNodeWithTag("live-tax-reference").performScrollTo().performTextReplacement("87654321")
        compose.onNodeWithTag("live-tax-details").assertDoesNotExist()
        compose.onNodeWithTag("live-payment-next").assertIsNotEnabled()
        assertFalse(bank.calls.contains("checkTransaction"))
    }
    @Test fun accountScopedTaxPaymentCannotUseDifferentOfferedPayer() {
        val bank = Bank(eligible = false); launch(bank); validate()
        compose.onNodeWithTag("live-payment-next").assertIsNotEnabled()
        assertFalse(bank.calls.contains("checkTransaction"))
    }
    @Test fun taxDraftAndReviewRetainStateAcrossSevenLanguagesAndLargeText() {
        val bank = Bank(); launch(bank); validate()
        val dir = File(compose.activity.getExternalFilesDir(null), "tax-qa").apply { mkdirs() }
        for (fontScale in listOf(1f, 1.5f)) for (tag in listOf("es", "en", "de", "fr", "ru", "uk", "pt")) {
            compose.runOnIdle { language.value = tag; scale.value = fontScale }
            compose.onNodeWithTag("live-payment-category-TAX").performScrollTo().assertIsDisplayed()
            compose.onNodeWithTag("live-tax-reference").performScrollTo().assertTextContains("00012345")
            compose.onNodeWithTag("live-tax-details").assertExists()
            compose.onRoot().captureToImage().asAndroidBitmap().let { bitmap ->
                File(dir, "$tag-$fontScale-draft.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            }
            compose.onNodeWithTag("live-payment-next").performScrollTo().assertIsDisplayed().assertIsEnabled()
            compose.onRoot().captureToImage().asAndroidBitmap().let { bitmap ->
                File(dir, "$tag-$fontScale-assessment.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            }
        }
        assertEquals(1, bank.calls.count { it == "getTaxBalance" })
        compose.onNodeWithTag("live-payment-next").performScrollTo().performClick()
        waitFor("live-payment-submit")
        for (tag in listOf("es", "en", "de", "fr", "ru", "uk", "pt")) {
            compose.runOnIdle { language.value = tag }
            compose.onNodeWithTag("live-tax-details").performScrollTo().assertIsDisplayed()
            compose.onRoot().captureToImage().asAndroidBitmap().let { bitmap ->
                File(dir, "$tag-review-details.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            }
            compose.onNodeWithTag("live-payment-submit").performScrollTo().assertIsEnabled().assertIsDisplayed()
            compose.onRoot().captureToImage().asAndroidBitmap().let { bitmap ->
                File(dir, "$tag-review.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            }
        }
        assertEquals(1, bank.calls.count { it == "checkTransaction" })
        assertFalse(bank.calls.contains("submitTransaction"))
    }
}
