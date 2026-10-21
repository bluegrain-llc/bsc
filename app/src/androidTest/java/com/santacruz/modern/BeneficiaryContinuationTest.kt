package com.santacruz.modern

import androidx.activity.ComponentActivity
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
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

    @Composable private fun SpanishFixture(content: @Composable () -> Unit) {
        val host = androidx.compose.ui.platform.LocalContext.current
        val locale = java.util.Locale.forLanguageTag("es")
        val configuration = android.content.res.Configuration(host.resources.configuration).apply { setLocale(locale) }
        val translated = remember(host) { host.createConfigurationContext(configuration) }
        CompositionLocalProvider(androidx.compose.ui.platform.LocalContext provides translated,
            androidx.compose.ui.platform.LocalConfiguration provides configuration,
            com.santacruz.modern.i18n.LocalAppLocale provides locale) { SantaCruzTheme(content = content) }
    }

    private fun launch(bank: Bank, onAdded: (BeneficiaryTransferTarget) -> Unit = {}) {
        guard.acknowledgeReconciled()
        val client = MobileBankClient(ClientSigningConfiguration("test-app", "test-secret"),
            DeviceIdentity("fake-device", "Pixel", "Google", "Android"), bank)
        runBlocking { client.login("fictitious-user", "fictitious-password") }
        compose.setContent { SpanishFixture {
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
        compose.waitForIdle()
        compose.onNodeWithText("Entendido").assertDoesNotExist()
        assertFalse(bank.routes.contains("validatePayee"))
        compose.onNodeWithTag("live-beneficiaries-number").performScrollTo().performTextReplacement("0000123456")
        compose.onNodeWithTag("live-beneficiaries-additional-details").performScrollTo().performClick()
        compose.onNodeWithTag("live-beneficiaries-alias").performScrollTo().performTextInput("Mi destinatario ficticio")
        compose.onNodeWithTag("live-beneficiaries-validate").performScrollTo().performClick()
        waitForTag("live-beneficiaries-save")
        compose.onNodeWithText("Volver").performScrollTo().performClick()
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
        assertFalse(bank.routes.contains("validatePayee"))
        assertTrue(bank.writes.isEmpty())
    }
}
