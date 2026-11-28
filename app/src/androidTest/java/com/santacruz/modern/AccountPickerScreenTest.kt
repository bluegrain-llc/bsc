package com.santacruz.modern

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.santacruz.modern.ui.*
import com.santacruz.modern.data.Account
import com.santacruz.modern.data.Currency
import com.santacruz.modern.i18n.joinedText
import com.santacruz.modern.i18n.message
import androidx.test.platform.app.InstrumentationRegistry
import android.graphics.Bitmap
import java.io.File
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class AccountPickerScreenTest {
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


    private fun screenshot(name: String) {
        if (InstrumentationRegistry.getArguments().getString("capturePickerScreenshots") != "true") return
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val target = File(instrumentation.targetContext.getExternalFilesDir(null), name)
        target.outputStream().use { instrumentation.uiAutomation.takeScreenshot().compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun ownAccountsShowAvailableMoneyAndSearchByCurrency() {
        val options = listOf(
            ownAccountOption("dop", Account("dop", "Cuenta de ahorro", "001234567890", Currency.DOP, 12505000)),
            ownAccountOption("usd", Account("usd", "Cuenta corriente", "009876543210", Currency.USD, 247850)),
        )
        compose.setContent { SpanishFixture { Column(Modifier.safeDrawingPadding()) {
            var selected by remember { mutableStateOf("dop") }
            Page("Transferir", "Entre mis cuentas") {
                AccountPicker("Cuenta de origen", selected, options, { selected = it }, Modifier.testTag("picker"))
            }
        } } }
        val input = hasSetTextAction() and hasAnyAncestor(hasTestTag("picker"))
        compose.onNode(input).performClick()
        compose.onNodeWithText("Ahorros · •••• 567890").assertIsDisplayed()
        compose.onNodeWithText("RD$ 125,050.00 disponibles").assertIsDisplayed()
        compose.onNodeWithText("USD 2,478.50 disponibles").assertIsDisplayed()
        screenshot("picker-own-accounts.png")
        compose.onNode(input).performTextInput("usd")
        compose.onNodeWithText("Ahorros · •••• 567890").assertDoesNotExist()
        compose.onNodeWithText("Corriente · •••• 543210").performClick()
        compose.onNode(input).assertTextContains("Corriente · •••• 543210")
    }

    @Test fun nestedLocalizedSearchMetadataFollowsAllSevenLanguages() {
        val language = mutableStateOf("es")
        val original = ownAccountOption("dop", Account("dop", "Cuenta de ahorro", "001234567890", Currency.DOP, 12345))
        val options = listOf(original.copy(searchText = joinedText(" ", joinedText(original.searchText, " ",
            message(R.string.msg_other_banks)))))
        compose.setContent {
            val host = androidx.compose.ui.platform.LocalContext.current
            val locale = java.util.Locale.forLanguageTag(language.value)
            val configuration = android.content.res.Configuration(host.resources.configuration).apply { setLocale(locale) }
            val context = remember(language.value) { host.createConfigurationContext(configuration) }
            CompositionLocalProvider(
                androidx.compose.ui.platform.LocalContext provides context,
                androidx.compose.ui.platform.LocalConfiguration provides configuration,
                com.santacruz.modern.i18n.LocalAppLocale provides locale,
            ) { SantaCruzTheme { Column(Modifier.safeDrawingPadding()) {
                var selected by remember { mutableStateOf("dop") }
                AccountPicker("Source", selected, options, { selected = it }, Modifier.testTag("picker"))
            } } }
        }
        val input = hasSetTextAction() and hasAnyAncestor(hasTestTag("picker"))
        for (tag in listOf("es", "en", "de", "fr", "ru", "uk", "pt")) {
            language.value = tag
            compose.waitForIdle()
            val configuration = android.content.res.Configuration(compose.activity.resources.configuration).apply {
                setLocale(java.util.Locale.forLanguageTag(tag))
            }
            val translated = compose.activity.createConfigurationContext(configuration)
            val translatedType = translated.getString(R.string.msg_savings)
            val searchOnly = translated.getString(R.string.msg_other_banks)
            compose.onNode(input).performClick()
            compose.onNode(input).performTextInput(searchOnly)
            compose.onNodeWithText("$translatedType · •••• 567890").performClick()
            compose.onNode(input).assertTextContains("$translatedType · •••• 567890")
        }
    }

    @Test fun typingClearsSelectionAndOnlyChoosingAResultRestoresIt() {
        val options = listOf(
            AccountPickerOption("first", "María Pérez", "Banco Santa Cruz · •••• 123456 · RD$", "maria 00123456 DOP alquiler"),
            AccountPickerOption("second", "Luis Gómez", "Banco Popular · •••• 654321 · USD", "luis 00654321 USD"),
        )
        compose.setContent { SpanishFixture {
            var selected by remember { mutableStateOf("first") }
            Column(Modifier.safeDrawingPadding()) {
                Page("Transferir", "A un beneficiario") {
                    AccountPicker("Destino", selected, options, { selected = it }, Modifier.testTag("picker"))
                    Text("Selección: $selected", Modifier.testTag("selection"))
                }
            }
        } }
        val input = hasSetTextAction() and hasAnyAncestor(hasTestTag("picker"))
        compose.onNode(input).assertTextContains("María Pérez")
        compose.onNode(input).performClick()
        compose.onNodeWithText("Luis Gómez").assertIsDisplayed()
        screenshot("picker-beneficiaries.png")
        compose.onNode(input).performTextInput("usd 4321")
        compose.onNodeWithTag("selection").assertTextEquals("Selección: ")
        compose.onNodeWithText("María Pérez").assertDoesNotExist()
        compose.onNodeWithText("Luis Gómez").performClick()
        compose.onNode(input).assertTextContains("Luis Gómez")
        compose.onNodeWithTag("selection").assertTextEquals("Selección: second")
        compose.onNode(input).performClick()
        compose.onNode(input).performTextInput("sin resultados")
        compose.onNodeWithText("Sin coincidencias. Prueba otro dato.").assertIsDisplayed()
    }

    @Test fun pendingInitialSelectionCannotOverrideAnActiveSearch() {
        val ready = mutableStateOf(false)
        val selected = mutableStateOf("")
        val options = listOf(AccountPickerOption("first", "María Pérez", "RD$", "maria"))
        compose.setContent { SpanishFixture {
            AccountPicker("Destino", selected.value, if (ready.value) options else emptyList(), { selected.value = it },
                Modifier.testTag("picker"), ready = ready.value)
        } }
        val input = hasSetTextAction() and hasAnyAncestor(hasTestTag("picker"))
        compose.onNode(input).performTextInput("maria")
        compose.runOnIdle { selected.value = "first"; ready.value = true }
        compose.onNode(input).assertTextContains("maria")
        compose.runOnIdle { org.junit.Assert.assertEquals("", selected.value) }
        compose.onNodeWithText("María Pérez").performClick()
        compose.runOnIdle { org.junit.Assert.assertEquals("first", selected.value) }
    }
    @Test fun pendingPickerOpensOnlyAfterOptionsAndBusyModalAreReady() {
        val ready = mutableStateOf(false)
        val loading = mutableStateOf(false)
        val selected = mutableStateOf("")
        val options = listOf(AccountPickerOption("first", "María Pérez", "RD$", "maria"))
        compose.setContent { SpanishTestTheme {
            BankFeedbackHost(loading.value, "Cargando", null, 0) {
                AccountPicker("Destino", selected.value, if (ready.value) options else emptyList(), { selected.value = it },
                    Modifier.testTag("picker"), ready = ready.value, enabled = !loading.value,
                    onLoad = { loading.value = true })
            }
        } }
        val input = hasSetTextAction() and hasAnyAncestor(hasTestTag("picker"))
        compose.onNode(input).performClick()
        compose.runOnIdle { org.junit.Assert.assertTrue(loading.value); ready.value = true }
        compose.onNodeWithText("María Pérez").assertDoesNotExist()
        compose.runOnIdle { loading.value = false }
        // Dialog teardown restores Android window focus asynchronously.
        compose.waitUntil(10_000) { compose.onNodeWithText("María Pérez").isDisplayed() }
        compose.onNodeWithText("María Pérez").assertIsDisplayed().performClick()
        compose.runOnIdle { org.junit.Assert.assertEquals("first", selected.value) }
        compose.onNode(input).assertTextContains("María Pérez")
    }

}
