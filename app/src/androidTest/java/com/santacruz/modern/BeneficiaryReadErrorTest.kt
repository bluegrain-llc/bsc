package com.santacruz.modern

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.santacruz.modern.network.*
import com.santacruz.modern.ui.LiveBeneficiariesScreen
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** Catalogue reads use fictional bank data and never validate or write a recipient. */
class BeneficiaryReadErrorTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private class Bank : BankTransport {
        val routes = mutableListOf<String>()

        override suspend fun execute(request: BankRequest): BankHttpResponse {
            val route = java.net.URI(request.url).path.substringAfterLast('/')
            routes += route
            val body = when {
                request.url.contains("initAnonymous") -> """{"Code":"0000","Data":{"Token":"fake-anonymous"}}"""
                request.url.contains("/auth/api/auth/init/") -> """{"Code":"0000","Data":{"Token":"fake-private","isDeviceSecure":true}}"""
                route == "getBankPayeesList" -> "[]"
                route == "getCompanyServices" -> if (routes.count { it == route } == 1)
                    """{"Code":"FIXTURE_OPTIONS_FAILED","Message":"Catálogo ficticio temporalmente no disponible"}"""
                    else """{"CompaniesServices":[]}"""
                route == "getCurrencyList" -> """[{"shortName":"DOP","label":"Pesos ficticios"}]"""
                else -> error("Unexpected fake-bank route $route")
            }
            return BankHttpResponse(200, body)
        }
    }

    @After fun cleanup() {
        PersistentSubmissionGuard(compose.activity, "beneficiaries").acknowledgeReconciled()
    }

    @Test fun initialOptionsFailureShowsActualBankErrorAndOnlyExplicitRetryRestoresForm() {
        cleanup()
        val bank = Bank()
        val client = MobileBankClient(ClientSigningConfiguration("fake-app", "fake-secret"),
            DeviceIdentity("fake-device", "Pixel", "Google", "Android"), bank)
        runBlocking { client.login("fake-user", "fake-password") }
        val loginRoutes = bank.routes.toList()
        compose.setContent { SpanishTestTheme {
            LiveBeneficiariesScreen(client, onBack = {}, onChanged = {}, startAdding = true)
        } }

        val bankError = "Catálogo ficticio temporalmente no disponible (FIXTURE_OPTIONS_FAILED)"
        compose.waitUntil(10_000) {
            compose.onAllNodesWithText(bankError).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText(bankError).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Consultar opciones").performScrollTo().assertIsDisplayed().assertIsEnabled()
        compose.onNodeWithText("Entendido").assertDoesNotExist()
        compose.onNodeWithTag("live-beneficiaries-number").assertDoesNotExist()
        compose.onNodeWithTag("live-beneficiaries-validate").assertDoesNotExist()
        val readsBeforeRetry = bank.routes.toList()
        compose.mainClock.advanceTimeBy(5_000)
        compose.waitForIdle()
        assertEquals(readsBeforeRetry, bank.routes)
        assertEquals(1, bank.routes.count { it == "getBankPayeesList" })
        assertEquals(1, bank.routes.count { it == "getCompanyServices" })
        assertEquals(0, bank.routes.count { it == "getCurrencyList" })

        compose.onNodeWithText("Consultar opciones").performClick()
        compose.waitUntil(10_000) {
            compose.onAllNodesWithTag("live-beneficiaries-number").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText(bankError).assertDoesNotExist()
        compose.onNodeWithTag("live-beneficiaries-number").performScrollTo().assertIsEnabled()
            .performTextInput("0000123456")
        compose.onNodeWithTag("live-beneficiaries-number").assertTextContains("0000123456")
        hideFixtureKeyboard(compose)
        compose.onNodeWithTag("live-beneficiaries-validate").performScrollTo().assertIsDisplayed().assertIsEnabled()
        assertEquals(1, bank.routes.count { it == "getBankPayeesList" })
        assertEquals(2, bank.routes.count { it == "getCompanyServices" })
        assertEquals(1, bank.routes.count { it == "getCurrencyList" })
        assertEquals(loginRoutes + listOf("getBankPayeesList", "getCompanyServices", "getCompanyServices", "getCurrencyList"), bank.routes)
    }
}
