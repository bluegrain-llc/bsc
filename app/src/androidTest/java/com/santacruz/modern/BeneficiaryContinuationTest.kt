package com.santacruz.modern

import androidx.activity.ComponentActivity
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.test.platform.app.InstrumentationRegistry
import com.santacruz.modern.i18n.AppLanguage
import com.santacruz.modern.network.*
import com.santacruz.modern.ui.*
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

/** Recipient writes and handoff use fictional bank responses; no money endpoint is permitted. */
class BeneficiaryContinuationTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val guard get() = PersistentSubmissionGuard(context, "beneficiaries")
    @After fun cleanup() { guard.acknowledgeReconciled() }

    private class Bank(val partialCard: Boolean = false, val challenge: Boolean = false) : BankTransport {
        val writes = mutableListOf<JsonObject>()
        val routes = mutableListOf<String>()
        override suspend fun execute(request: BankRequest): BankHttpResponse {
            val route = java.net.URI(request.url).path.substringAfterLast('/')
            routes += route
            fun ok(body: String) = BankHttpResponse(200, body)
            return when {
                request.url.contains("initAnonymous") -> ok("""{"Code":"0000","Data":{"Token":"fake-anonymous"}}""")
                request.url.contains("/auth/api/auth/init/") -> ok("""{"Code":"0000","Data":{"Token":"fake-private","isDeviceSecure":true}}""")
                route == "getBankPayeesList" -> ok("[]")
                route == "getCompanyServices" -> ok("""{"CompaniesServices":[]}""")
                route == "getCurrencyList" -> ok("""[{"shortName":"DOP","label":"Pesos ficticios"},{"shortName":"USD","label":"Dólares ficticios"}]""")
                route == "validatePayee" -> ok(if (partialCard)
                    """{"PayeesInfo":{"customerName":"Destinatario ficticio","type":"CREDITCARD","companyID":99,"Currencies":[{"currency":"DOP"},{"currency":"USD"}]}}"""
                    else """{"PayeesInfo":{"customerName":"Destinatario ficticio","type":"SAVING","currency":"DOP"}}""")
                route == "addPayee" || route == "addPayees" -> {
                    writes += Json.parseToJsonElement(request.body!!).jsonObject
                    ok(if (challenge && !writes.last().containsKey("challenge"))
                        """{"Code":"SEC-0001","Data":{"__type":"QUESTIONS","__challengeId":"fake-question","__challengeContent":"Pregunta ficticia"}}"""
                        else if (partialCard) """[{"errorCode":"0000"},{"errorCode":"DENIED","errorDescription":"Moneda ficticia rechazada"}]"""
                        else """{"id":"acknowledgment-is-not-payee-id","number":"99999999"}""")
                }
                else -> error("Unexpected fake-bank route: $route")
            }
        }
    }

    @Composable private fun SpanishFixture(language: State<String>? = null, textScale: State<Float>? = null,
        content: @Composable () -> Unit) {
        val host = androidx.compose.ui.platform.LocalContext.current
        val locale = java.util.Locale.forLanguageTag(language?.value ?: "es")
        val density = LocalDensity.current
        val scale = textScale?.value ?: density.fontScale
        val configuration = remember(host, locale, scale) {
            android.content.res.Configuration(host.resources.configuration).apply { setLocale(locale); fontScale = scale }
        }
        val translated = remember(host, configuration) { host.createConfigurationContext(configuration) }
        CompositionLocalProvider(androidx.compose.ui.platform.LocalContext provides translated,
            androidx.compose.ui.platform.LocalConfiguration provides configuration,
            LocalDensity provides Density(density.density, scale),
            com.santacruz.modern.i18n.LocalAppLocale provides locale) { SantaCruzTheme(content = content) }
    }

    private fun launch(bank: Bank, language: State<String>? = null, textScale: State<Float>? = null,
        onAdded: (BeneficiaryTransferTarget) -> Unit = {}) {
        guard.acknowledgeReconciled()
        val client = MobileBankClient(ClientSigningConfiguration("test-app", "test-secret"),
            DeviceIdentity("fake-device", "Pixel", "Google", "Android"), bank)
        runBlocking { client.login("fictitious-user", "fictitious-password") }
        compose.setContent { SpanishFixture(language, textScale) {
            LiveBeneficiariesScreen(client, onBack = {}, onChanged = {}, startAdding = true, onAdded = onAdded)
        } }
        waitForTag("live-beneficiaries-number")
    }

    private fun waitForTag(tag: String) = compose.waitUntil(10_000) {
        compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    }
    private fun review() {
        compose.onNodeWithTag("live-beneficiaries-number").performScrollTo().performTextInput("0000123456")
        compose.onNodeWithTag("live-beneficiaries-validate").performScrollTo().performClick()
        waitForTag("live-beneficiaries-save")
    }

    @Test fun reviewedSaveSubmitsOnceAndOnlyExplicitContinuationHandsOffStagedIdentity() {
        val bank = Bank()
        val continuations = mutableListOf<BeneficiaryTransferTarget>()
        launch(bank) { continuations += it }
        review()
        assertTrue(bank.writes.isEmpty())
        assertTrue(continuations.isEmpty())
        compose.onNodeWithTag("live-beneficiaries-save").performScrollTo().performClick()
        waitForTag("live-beneficiaries-transfer")
        assertEquals(1, bank.writes.size)
        assertTrue(continuations.isEmpty())
        compose.onNodeWithTag("live-beneficiaries-confirm").assertDoesNotExist()
        compose.onNodeWithTag("live-beneficiaries-transfer").performScrollTo().performClick()
        compose.runOnIdle {
            assertEquals(BeneficiaryTransferTarget(LiveBeneficiaryKind.SAME_BANK, "0000123456", setOf("DOP"), accountType = "SAVING"), continuations.single())
            assertEquals(1, bank.writes.size)
            assertFalse(bank.routes.contains("submitTransaction"))
        }
    }

    @Test fun partialMultiCurrencyRegistrationCannotOfferTransferContinuation() {
        val bank = Bank(partialCard = true)
        val continuations = mutableListOf<BeneficiaryTransferTarget>()
        launch(bank) { continuations += it }
        review()
        compose.onNodeWithTag("live-beneficiaries-save").assertIsNotEnabled()
        compose.onAllNodes(isToggleable())[0].performScrollTo().performClick()
        compose.onAllNodes(isToggleable())[1].performScrollTo().performClick()
        compose.onNodeWithTag("live-beneficiaries-save").performScrollTo().performClick()
        compose.waitUntil(10_000) { bank.writes.size == 1 }
        compose.waitUntil(10_000) { compose.onAllNodesWithText("Entendido").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Entendido").performClick()
        compose.onNodeWithTag("live-beneficiaries-transfer").assertDoesNotExist()
        assertTrue(continuations.isEmpty())
        assertEquals(2, bank.writes.single()["PayeesInfoList"]!!.jsonArray.size)
        assertFalse(bank.routes.contains("submitTransaction"))
    }

    @Test fun registrationChallengeRetainsStagedIdentityUntilExplicitVerificationAndContinuation() {
        val bank = Bank(challenge = true)
        val continuations = mutableListOf<BeneficiaryTransferTarget>()
        launch(bank) { continuations += it }
        review()
        compose.onNodeWithTag("live-beneficiaries-save").performScrollTo().performClick()
        waitForTag("live-beneficiaries-code")
        assertEquals(1, bank.writes.size)
        compose.onNodeWithTag("live-beneficiaries-transfer").assertDoesNotExist()
        compose.onNodeWithTag("live-beneficiaries-code").performScrollTo().performTextInput("Respuesta ficticia")
        assertEquals(1, bank.writes.size)
        compose.onNodeWithTag("live-beneficiaries-code-submit").performScrollTo().performClick()
        waitForTag("live-beneficiaries-transfer")
        assertEquals(2, bank.writes.size)
        assertEquals(bank.writes.first()["PayeesInfo"], bank.writes.last()["PayeesInfo"])
        assertTrue(continuations.isEmpty())
        compose.onNodeWithTag("live-beneficiaries-transfer").performScrollTo().performClick()
        compose.runOnIdle { assertEquals("0000123456", continuations.single().number) }
        assertFalse(bank.routes.contains("submitTransaction"))
    }

    @Test fun invalidAccountCanBeCorrectedInlineAndReviewBackRetainsOptionalInputs() {
        val bank = Bank()
        launch(bank)
        compose.onNodeWithTag("live-beneficiaries-alias").assertDoesNotExist()
        compose.onNodeWithTag("live-beneficiaries-number").performScrollTo().performTextInput("12")
        compose.onNodeWithTag("live-beneficiaries-validate").performScrollTo().performClick()
        // The request coroutine can finish after Compose becomes idle.
        val validationMessage = "Escribe un número de cuenta válido de 4 a 34 dígitos."
        compose.waitUntil(10_000) {
            compose.onAllNodesWithText(validationMessage, substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Entendido").assertDoesNotExist()
        compose.onNodeWithText(validationMessage, substring = true).performScrollTo().assertIsDisplayed()
        assertFalse(bank.routes.contains("validatePayee"))
        compose.onNodeWithTag("live-beneficiaries-number").performScrollTo().performTextReplacement("0000123456")
        compose.onNodeWithTag("live-beneficiaries-additional-details").performScrollTo().performClick()
        compose.onNodeWithTag("live-beneficiaries-alias").performScrollTo().performTextInput("Mi destinatario ficticio")
        compose.onNodeWithTag("live-beneficiaries-validate").performScrollTo().performClick()
        waitForTag("live-beneficiaries-save")
        compose.onNode(hasText("Volver") or hasContentDescription("Volver")).assertIsDisplayed().performClick()
        waitForTag("live-beneficiaries-number")
        compose.onNodeWithTag("live-beneficiaries-number").assertTextContains("0000123456")
        compose.onNodeWithTag("live-beneficiaries-alias").assertTextContains("Mi destinatario ficticio")
        assertTrue(bank.writes.isEmpty())
    }

    @Test fun invalidNotificationEmailReopensOptionalDetailsWithoutAnAcknowledgmentDialog() {
        val bank = Bank()
        launch(bank)
        compose.onNodeWithTag("live-beneficiaries-number").performScrollTo().performTextInput("0000123456")
        compose.onNodeWithTag("live-beneficiaries-additional-details").performScrollTo().performClick()
        compose.onNodeWithTag("live-beneficiaries-notify").performScrollTo().performClick()
        compose.onNodeWithTag("live-beneficiaries-email").performScrollTo().performTextInput("invalid-email")
        compose.onNodeWithTag("live-beneficiaries-additional-details").performScrollTo().performClick()
        compose.onNodeWithTag("live-beneficiaries-email").assertDoesNotExist()
        compose.onNodeWithTag("live-beneficiaries-validate").performScrollTo().performClick()
        waitForTag("live-beneficiaries-email")
        compose.onNodeWithTag("live-beneficiaries-email").assertTextContains("invalid-email")
        compose.onNodeWithText("Entendido").assertDoesNotExist()
        compose.onNodeWithText("Escribe el correo al que deseas enviar la notificación.", substring = true).performScrollTo().assertIsDisplayed()
        assertFalse(bank.routes.contains("validatePayee"))
        assertTrue(bank.writes.isEmpty())
    }

    @Test fun beneficiaryFormReviewAndContinuationFitEveryLanguageAtNormalAndLargeTextWithoutRepeatingBankActions() {
        val bank = Bank()
        val language = mutableStateOf("es")
        val textScale = mutableStateOf(1f)
        val continuations = mutableListOf<BeneficiaryTransferTarget>()
        launch(bank, language, textScale) { continuations += it }
        val number = "0000123456"
        val alias = "Mi destinatario ficticio"
        val comment = "Nota ficticia conservada"
        val email = "recipient@example.test"
        fun resources(tag: String, scale: Float) = context.createConfigurationContext(
            android.content.res.Configuration(context.resources.configuration).apply {
                setLocale(java.util.Locale.forLanguageTag(tag)); fontScale = scale
            })
        compose.onNodeWithTag("live-beneficiaries-number").performScrollTo().performTextInput(number)
        hideFixtureKeyboard(compose)
        compose.onNodeWithTag("live-beneficiaries-additional-details").performScrollTo().performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick) { it() }
        waitForTag("live-beneficiaries-alias")
        compose.onNodeWithTag("live-beneficiaries-alias").performScrollTo().performTextInput(alias)
        compose.onNode(hasSetTextAction() and hasText(resources("es", 1f).getString(R.string.msg_comment_optional)))
            .performScrollTo().performTextInput(comment)
        compose.onNodeWithTag("live-beneficiaries-notify").performScrollTo().performClick()
        compose.onNodeWithTag("live-beneficiaries-email").performScrollTo().performTextInput(email)
        hideFixtureKeyboard(compose)
        val folder = java.io.File(compose.activity.getExternalFilesDir(null), "language-qa").apply { mkdirs() }

        fun renderEveryLanguage(stage: String, labelTag: String, labelResource: Int,
            check: (android.content.Context) -> Unit) {
            val before = bank.routes.toList()
            val writeCount = bank.writes.size
            for (tag in AppLanguage.supported.keys) for (scale in listOf(1f, 1.5f)) {
                compose.runOnIdle { language.value = tag; textScale.value = scale }
                compose.waitForIdle()
                val localized = resources(tag, scale)
                check(localized)
                val label = localized.getString(labelResource)
                compose.onNodeWithTag(labelTag).performScrollTo().assertIsDisplayed().assertIsEnabled()
                    .assertTextContains(label)
                val layouts = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
                compose.onNode(hasText(label) and hasAnyAncestor(hasTestTag(labelTag)), useUnmergedTree = true)
                    .performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult) { it(layouts) }
                assertEquals(scale, layouts.single().layoutInput.density.fontScale, 0.01f)
                val image = compose.onRoot().captureToImage().asAndroidBitmap()
                java.io.File(folder, "$tag-beneficiary-$stage-$scale.png").outputStream().use {
                    assertTrue(image.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it))
                }
                compose.runOnIdle {
                    assertEquals("Rendering $stage must not repeat a bank request", before, bank.routes)
                    assertEquals(writeCount, bank.writes.size)
                    assertTrue("Rendering must not continue a transfer", continuations.isEmpty())
                }
            }
        }

        renderEveryLanguage("form", "live-beneficiaries-additional-details", R.string.ux_additional_details) { localized ->
            compose.onNodeWithTag("live-beneficiaries-number").performScrollTo().assertIsDisplayed().assertTextContains(number)
            compose.onNodeWithTag("live-beneficiaries-alias").performScrollTo().assertIsDisplayed().assertTextContains(alias)
            compose.onNode(hasSetTextAction() and hasText(localized.getString(R.string.msg_comment_optional)))
                .performScrollTo().assertIsDisplayed().assertTextContains(comment)
            compose.onNodeWithTag("live-beneficiaries-notify").performScrollTo().assertIsDisplayed().assertIsOn()
            compose.onNodeWithTag("live-beneficiaries-email").performScrollTo().assertIsDisplayed().assertTextContains(email)
            compose.onNodeWithTag("live-beneficiaries-validate").performScrollTo().assertIsDisplayed().assertIsEnabled()
                .assertTextContains(localized.getString(R.string.msg_validate_recipient))
        }
        assertTrue(bank.writes.isEmpty())
        assertEquals(0, bank.routes.count { it == "validatePayee" })
        compose.onNodeWithTag("live-beneficiaries-validate").performScrollTo().performClick()
        waitForTag("live-beneficiaries-save")
        assertEquals(1, bank.routes.count { it == "validatePayee" })

        renderEveryLanguage("review", "live-beneficiaries-save", R.string.msg_save_beneficiary_in_the_bank) { localized ->
            for (retained in listOf(number, alias, comment, email, "Destinatario ficticio")) {
                compose.onNodeWithText(retained).performScrollTo().assertIsDisplayed()
            }
            compose.onNodeWithText(localized.getString(R.string.msg_data_verified_by_the_bank))
                .performScrollTo().assertIsDisplayed()
            compose.onNodeWithTag("live-beneficiaries-confirm").assertDoesNotExist()
        }
        assertTrue(bank.writes.isEmpty())
        compose.onNodeWithTag("live-beneficiaries-save").performScrollTo().performClick()
        waitForTag("live-beneficiaries-transfer")
        val reviewed = bank.writes.single()["PayeesInfo"]!!.jsonObject
        assertEquals(number, reviewed["contractNumber"]!!.jsonPrimitive.content)
        assertEquals(alias, reviewed["alias"]!!.jsonPrimitive.content)
        assertEquals(comment, reviewed["comment"]!!.jsonPrimitive.content)
        assertEquals(email, reviewed["notificationInfo"]!!.jsonPrimitive.content)

        renderEveryLanguage("continuation", "live-beneficiaries-transfer", R.string.ux_continue_transfer) {
            assertEquals(1, bank.writes.size)
            assertEquals(1, bank.routes.count { it == "validatePayee" })
            assertEquals(1, bank.routes.count { it == "addPayee" })
            assertEquals(reviewed, bank.writes.single()["PayeesInfo"])
            compose.onNodeWithTag("live-beneficiaries-save").assertDoesNotExist()
        }
        compose.onNodeWithTag("live-beneficiaries-transfer").performScrollTo().performClick()
        compose.runOnIdle {
            assertEquals(BeneficiaryTransferTarget(LiveBeneficiaryKind.SAME_BANK, number, setOf("DOP"), accountType = "SAVING"), continuations.single())
            assertEquals(1, bank.writes.size)
            assertFalse(bank.routes.contains("submitTransaction"))
        }
    }
}
