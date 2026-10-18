package com.santacruz.modern

import androidx.activity.ComponentActivity
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.santacruz.modern.ui.BankFeedbackHost
import com.santacruz.modern.ui.SantaCruzTheme
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class BankFeedbackTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Before fun spanishFixtureLocale() { com.santacruz.modern.i18n.DisplayLocale.current = java.util.Locale.forLanguageTag("es-DO") }

    @androidx.compose.runtime.Composable
    private fun SpanishFixture(content: @androidx.compose.runtime.Composable () -> Unit) {
        val host = androidx.compose.ui.platform.LocalContext.current
        val locale = java.util.Locale.forLanguageTag("es-DO")
        val configuration = android.content.res.Configuration(host.resources.configuration).apply { setLocale(locale) }
        val context = androidx.compose.runtime.remember(host) { host.createConfigurationContext(configuration) }
        androidx.compose.runtime.CompositionLocalProvider(
            androidx.compose.ui.platform.LocalContext provides context,
            androidx.compose.ui.platform.LocalConfiguration provides configuration,
            com.santacruz.modern.i18n.LocalAppLocale provides locale,
        ) { SantaCruzTheme(content) }
    }


    @Test fun loadingBlocksBackThenShowsErrorAndAnnouncesRepeatedFailure() {
        val loading = mutableStateOf(true)
        val label = mutableStateOf("Consultando al banco…")
        val error = mutableStateOf<String?>("Error simulado del banco")
        val request = mutableStateOf(1)
        var acknowledgements = 0
        compose.setContent { SpanishFixture {
            BankFeedbackHost(loading.value, label.value, error.value, request.value,
                onErrorAcknowledged = { acknowledgements++ }) {
                Button(onClick = {}) { Text("Acción de prueba") }
            }
        } }
        compose.onNodeWithText("Espera la respuesta del banco.").assertIsDisplayed()
        compose.onNodeWithText("Entendido").assertDoesNotExist()
        InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand("input keyevent 4").use { descriptor ->
            android.os.ParcelFileDescriptor.AutoCloseInputStream(descriptor).use { it.readBytes() }
        }
        compose.waitForIdle()
        compose.onNodeWithText("Espera la respuesta del banco.").assertIsDisplayed()
        compose.runOnIdle { label.value = "Verificando código con el banco…" }
        compose.onNodeWithText(label.value).assertIsDisplayed()
        compose.runOnIdle { loading.value = false }
        compose.onNodeWithText("No se pudo completar la solicitud").assertIsDisplayed()
        compose.onNodeWithText("Error simulado del banco").assertIsDisplayed()
        compose.onNodeWithText("Entendido").performClick()
        compose.onNodeWithText("Error simulado del banco").assertDoesNotExist()
        assertEquals(1, acknowledgements)
        compose.runOnIdle { request.value++; loading.value = true }
        compose.onNodeWithText("Espera la respuesta del banco.").assertIsDisplayed()
        compose.runOnIdle { loading.value = false }
        compose.onNodeWithText("Error simulado del banco").assertIsDisplayed()
        compose.onNodeWithText("Entendido").performClick()
        assertEquals(2, acknowledgements)
    }
}
