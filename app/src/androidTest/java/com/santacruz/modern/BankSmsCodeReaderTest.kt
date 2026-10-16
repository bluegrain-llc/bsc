package com.santacruz.modern

import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.*
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.AutofillNode
import androidx.compose.ui.autofill.AutofillTree
import androidx.compose.ui.autofill.AutofillType
import androidx.compose.ui.platform.LocalAutofillTree
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.santacruz.modern.ui.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

/** Simulates the system autofill callback, without SMS inbox access or banking. */
@OptIn(ExperimentalComposeUiApi::class)
class BankSmsCodeReaderTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    @Test fun systemOtpFillsVisibleFieldWithoutSubmittingOrOverwritingManualInput() {
        lateinit var tree: AutofillTree
        var value by mutableStateOf("")
        var fills = 0
        compose.setContent { SantaCruzTheme {
            tree = LocalAutofillTree.current
            OutlinedTextField(value, { value = it }, Modifier.testTag("code").bankSmsAutofill("first", true, value) { value = it; fills++ })
        } }
        compose.onNodeWithTag("code").assertIsDisplayed()
        compose.runOnIdle {
            val node = tree.children.values.single()
            assertEquals(listOf(AutofillType.SmsOtpCode), node.autofillTypes)
            node.onFill!!("042719")
        }
        compose.onNodeWithTag("code").assertTextContains("042719")
        compose.onNodeWithTag("code").performTextClearance()
        compose.onNodeWithTag("code").performTextInput("654321")
        compose.runOnIdle { tree.children.values.single().onFill!!("111111") }
        compose.onNodeWithTag("code").assertTextContains("654321")
        assertEquals(1, fills)
    }
    @Test fun staleScopeDisabledFieldAndMalformedCodesCannotFill() {
        lateinit var tree: AutofillTree
        lateinit var old: AutofillNode
        var key by mutableStateOf("first")
        var enabled by mutableStateOf(true)
        var value by mutableStateOf("")
        compose.setContent { SantaCruzTheme {
            tree = LocalAutofillTree.current
            OutlinedTextField(value, { value = it }, Modifier.testTag("code").bankSmsAutofill(key, enabled, value) { value = it })
        } }
        compose.runOnIdle { old = tree.children.values.single(); key = "second" }
        compose.runOnIdle {
            old.onFill!!("123456")
            val current = tree.children.values.single()
            listOf("123", "1234567", "code 123456", "abcd").forEach { current.onFill!!(it) }
        }
        compose.runOnIdle { assertEquals("", value); old = tree.children.values.single(); enabled = false }
        compose.runOnIdle { assertTrue(tree.children.isEmpty()); old.onFill!!("123456"); assertEquals("", value) }
    }
}
