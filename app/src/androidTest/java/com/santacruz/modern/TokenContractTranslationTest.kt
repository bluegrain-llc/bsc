package com.santacruz.modern

import androidx.activity.ComponentActivity
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.santacruz.modern.i18n.DisplayLocale
import com.santacruz.modern.translation.ContractTranslator
import com.santacruz.modern.ui.*
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.Assert.*
import java.util.Locale

class TokenContractTranslationTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    @Before fun language() { DisplayLocale.current = Locale.ENGLISH }
    @After fun restore() { DisplayLocale.current = Locale.forLanguageTag("es-DO") }
    private val html = "<style>p { padding-inline-start: 8px; }</style><p>Contrato ficticio</p>"
    private fun show(translator: ContractTranslator) {
        compose.setContent { SantaCruzTheme { Page("Token BSC") { TokenContractContent(html, translator) } } }
    }
    private fun translate() = compose.onNodeWithTag("token-contract-translate").performScrollTo().performClick()
    @Test fun translatesOnlyOnTapAndKeepsTheOriginalAvailable() {
        val calls = mutableListOf<Pair<String, String>>()
        show { source, target -> calls += source to target; "Fictitious contract" }
        compose.onNodeWithText("Contrato ficticio").assertExists()
        assertTrue(calls.isEmpty())
        translate()
        compose.onNodeWithText("Fictitious contract").assertExists()
        compose.onNodeWithTag("token-contract-translation-warning").assertExists()
        assertEquals(listOf("Contrato ficticio" to "en"), calls)
        translate()
        compose.onNodeWithText("Contrato ficticio").assertExists()
        translate()
        assertEquals(1, calls.size)
    }
    @Test fun failureLeavesOriginalReadableAndExplicitRetryCanSucceed() {
        var attempts = 0
        show { _, _ -> if (++attempts == 1) error("Fake failure") else "Fictitious contract" }
        translate()
        compose.onNodeWithTag("token-contract-translation-error").assertExists()
        compose.onNodeWithText("Contrato ficticio").assertExists()
        translate()
        compose.onNodeWithText("Fictitious contract").assertExists()
        assertEquals(2, attempts)
    }
    @Test fun canceledLateResultCannotReplaceTheOriginalOrANewTranslation() {
        val gate = CompletableDeferred<String>()
        var attempts = 0
        show { _, _ -> if (++attempts == 1) withContext(NonCancellable) { gate.await() } else "New translation" }
        translate()
        compose.onNodeWithTag("token-contract-cancel-translation").performScrollTo().performClick()
        translate()
        compose.onNodeWithText("New translation").assertExists()
        compose.runOnIdle { gate.complete("Stale translation") }
        compose.waitForIdle()
        compose.onNodeWithText("Stale translation").assertDoesNotExist()
        compose.onNodeWithText("New translation").assertExists()
    }
}
