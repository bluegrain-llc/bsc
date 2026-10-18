package com.santacruz.modern

import androidx.activity.compose.setContent
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.santacruz.modern.i18n.*
import com.santacruz.modern.network.*
import com.santacruz.modern.security.*
import com.santacruz.modern.ui.*
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class LoginPrerequisitesScreenTest {
    @get:Rule val compose = createAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val noSaved = object : SavedLogin {
        override fun available() = false
        override fun hasSavedCredentials() = false
        override fun save(credentials: BankCredentials, onSaved: () -> Unit, onError: (CharSequence) -> Unit) = Unit
        override fun unlock(onCredentials: (BankCredentials) -> Unit, onError: (CharSequence) -> Unit) = Unit
        override fun forget() = Unit
        override fun cancel() = Unit
    }
    private class FakeBank(val password: Boolean) : BankTransport {
        val writes = mutableListOf<JsonObject>()
        var accountReads = 0
        override suspend fun execute(request: BankRequest): BankHttpResponse {
            val data = when {
                request.url.endsWith("initAnonymous") -> """{"Code":"0000","Data":{"Token":"fake-public"}}"""
                request.url.endsWith("/auth/api/auth/init/") -> """{"Code":"0000","Data":{"Token":"fake-pending","isDeviceSecure":true,"mustChangePassword":$password,"completeChallengeQuestion":${!password}}}"""
                request.url.endsWith("ListSecurityQuestionsTemplate") -> """["Pregunta ficticia 1","Pregunta ficticia 2","Pregunta ficticia 3","Pregunta ficticia 4","Pregunta ficticia 5"]"""
                request.url.endsWith("changepassword") || request.url.endsWith("RegisterProfileSecurityQuestions") -> {
                    writes += BankProtocol.json.parseToJsonElement(request.body!!).jsonObject
                    """{"Code":"0000","Data":{}}"""
                }
                request.url.endsWith("accounts") -> { accountReads++; "[]" }
                else -> error("Unexpected fictional setup route")
            }
            return BankHttpResponse(200, data)
        }
    }
    @Before fun prepare() { DisplayLocale.current = java.util.Locale.forLanguageTag("es-DO") }
    @androidx.compose.runtime.Composable
    private fun SpanishFixture(content: @androidx.compose.runtime.Composable () -> Unit) {
        val host = androidx.compose.ui.platform.LocalContext.current
        val locale = java.util.Locale.forLanguageTag("es-DO")
        val configuration = android.content.res.Configuration(host.resources.configuration).apply { setLocale(locale) }
        val context = androidx.compose.runtime.remember(host) { host.createConfigurationContext(configuration) }
        androidx.compose.runtime.CompositionLocalProvider(
            androidx.compose.ui.platform.LocalContext provides context,
            androidx.compose.ui.platform.LocalConfiguration provides configuration,
            LocalAppLocale provides locale,
        ) { SantaCruzTheme(content) }
    }
    private fun launch(bank: FakeBank) {
        val client = MobileBankClient(ClientSigningConfiguration("fake-app", "fake-secret"), DeviceIdentity("fake-device", "Pixel", "Google", "Android"), bank)
        compose.setContent { SpanishFixture { LiveBankScreen({}, { client }, { noSaved }) } }
        compose.waitUntil(5_000) { compose.onAllNodesWithTag("live-username").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("live-username").performTextInput("fake-user")
        compose.onNodeWithTag("live-password").performTextInput("fake-old-password")
        compose.onNodeWithTag("live-login").performScrollTo().performClick()
    }
    private fun scrollToTag(tag: String) = compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasTestTag(tag))
    @Test fun requiredPasswordIsConfirmedAndReturnsToLoginWithoutReadingAccounts() {
        val bank = FakeBank(true); launch(bank)
        compose.onNodeWithTag("login-setup-old").performTextInput("fake-old-password")
        compose.onNodeWithTag("login-setup-new").performTextInput("fake-new-password")
        compose.onNodeWithTag("login-setup-confirm").performTextInput("mismatch")
        scrollToTag("login-setup-submit"); compose.onNodeWithTag("login-setup-submit").assertIsNotEnabled()
        compose.onNodeWithTag("login-setup-confirm").performTextClearance()
        compose.onNodeWithTag("login-setup-confirm").performTextInput("fake-new-password")
        assertTrue(bank.writes.isEmpty())
        scrollToTag("login-setup-submit"); compose.onNodeWithTag("login-setup-submit").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTag("live-username").fetchSemanticsNodes().isNotEmpty() }
        assertEquals(1, bank.writes.size); assertEquals(0, bank.accountReads)
        assertEquals("fake-new-password", bank.writes.single()["NewPassword"]!!.jsonPrimitive.content)
    }
    @Test fun fiveQuestionsRequireReviewAndExplicitConfirmation() {
        val bank = FakeBank(false); launch(bank)
        compose.onNodeWithText("Consultar preguntas del banco").performClick()
        repeat(5) { index ->
            hideFixtureKeyboard(compose.activity, compose)
            scrollToTag("login-setup-question-$index")
            compose.onNodeWithTag("login-setup-question-$index").performClick()
            compose.waitUntil(5_000) { compose.onAllNodesWithText("Pregunta ficticia ${index + 1}").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText("Pregunta ficticia ${index + 1}").performScrollTo().performClick()
            scrollToTag("login-setup-answer-$index")
            compose.onNodeWithTag("login-setup-answer-$index").performTextInput("fake answer $index")
        }
        hideFixtureKeyboard(compose.activity, compose)
        scrollToTag("login-setup-review"); compose.onNodeWithTag("login-setup-review").performClick()
        assertTrue(bank.writes.isEmpty())
        compose.onNodeWithText("fake answer 0").assertDoesNotExist()
        scrollToTag("login-setup-submit"); compose.onNodeWithTag("login-setup-submit").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTag("live-username").fetchSemanticsNodes().isNotEmpty() }
        assertEquals(5, bank.writes.single()["SecurityQuestions"]!!.jsonArray.size)
        assertEquals(0, bank.accountReads)
    }
}
