package com.santacruz.modern

import androidx.activity.compose.setContent
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.santacruz.modern.i18n.*
import com.santacruz.modern.network.*
import com.santacruz.modern.ui.*
import java.time.LocalDate
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class CardOperationsScreenTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private fun json(text: String) = BankProtocol.json.parseToJsonElement(text)
    private val writes = mutableListOf<JsonObject>()
    @Before fun prepare() {
        compose.runOnUiThread { AppLanguage.set("es") }
        compose.waitUntil(5_000) { compose.activity.resources.configuration.locales[0].language == "es" }
        compose.waitForIdle()
    }
    private fun service(kind: CardOperation) = LiveCardOperations(kind, { _, path, body, _ ->
        when (path.substringAfterLast('/')) {
            kind.catalogue -> json("""{"CreditCards":[{"id":"fake-id","number":"4000000000001234","currency":"DOP","status":"Activo","applyFor":"TRAVEL"}]}""")
            "getCountries" -> json("""[{"ID":12,"iscode2":"XX","description":"País ficticio"}]""")
            kind.endpoint -> { writes += body!!; json("""{"Code":"0000","Data":{},"Message":"Recibido"}""") }
            else -> error("Unexpected fictional card route")
        }
    }, MemorySubmissionGuard())
    private fun selectFirstCard() {
        val card = hasTestTag("card-operation-card-0") and isEnabled()
        compose.waitUntil(10_000) { compose.onAllNodes(card).fetchSemanticsNodes().size == 1 }
        compose.onNode(card).performScrollTo().performClick()
    }
    @Test fun lossAndTheftRequireSeparateReviewBeforeSubmitting() {
        var kind by mutableStateOf(CardOperation.LOST)
        compose.runOnUiThread { compose.activity.setContent { AppLanguageProvider { SantaCruzTheme {
            key(kind) { LiveCardOperationsScreen(remember(kind) { service(kind) }, {}, {}) }
        } } } }
        for ((index, operation) in listOf(CardOperation.LOST, CardOperation.STOLEN).withIndex()) {
            compose.runOnUiThread { kind = operation }
            selectFirstCard()
            compose.onNodeWithTag("card-operation-review").performScrollTo().performClick()
            assertEquals(index, writes.size)
            compose.onNodeWithText(message(R.string.co_loss_warning).resolve(compose.activity)).performScrollTo().assertIsDisplayed()
            compose.onNodeWithTag("card-operation-confirm").performScrollTo().performClick()
            compose.onNodeWithTag("card-operation-completed").assertIsDisplayed()
            assertEquals(index + 1, writes.size)
            assertEquals(operation.name, writes.last()["CreditCards"]!!.jsonArray.single().jsonObject["applyFor"]!!.jsonPrimitive.content)
        }
    }
    @Test fun travelCollectsDestinationsBeforeReviewAndSendsOnlyOnConfirmation() {
        val service = service(CardOperation.TRAVEL)
        compose.runOnUiThread { compose.activity.setContent { AppLanguageProvider { SantaCruzTheme { LiveCardOperationsScreen(service, {}, {}) } } } }
        selectFirstCard()
        compose.onNodeWithTag("card-operation-country").performScrollTo().performClick()
        compose.onNodeWithText("País ficticio").performClick()
        compose.onNodeWithTag("card-operation-from").performScrollTo().performTextInput(LocalDate.now().plusDays(1).toString())
        compose.onNodeWithTag("card-operation-to").performScrollTo().performTextInput(LocalDate.now().plusDays(3).toString())
        compose.onNodeWithTag("card-operation-phone").performScrollTo().performTextInput("+1 555 0100")
        compose.onNodeWithTag("card-operation-add-destination").performScrollTo().performClick()
        compose.onNodeWithTag("card-operation-review").performScrollTo().performClick()
        assertTrue(writes.isEmpty())
        compose.onNodeWithTag("card-operation-confirm").performScrollTo().performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTag("card-operation-completed").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("card-operation-completed").assertIsDisplayed()
        val destination = writes.single()["CreditCards"]!!.jsonArray.single().jsonObject["countries"]!!.jsonArray.single().jsonObject
        assertEquals(12, destination["CountryId"]!!.jsonPrimitive.int)
        assertEquals("+1 555 0100", destination["ContactNumber"]!!.jsonPrimitive.content)
    }
}
