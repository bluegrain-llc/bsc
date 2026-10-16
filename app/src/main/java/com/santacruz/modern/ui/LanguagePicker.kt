package com.santacruz.modern.ui

import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Language
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.santacruz.modern.R
import com.santacruz.modern.i18n.*

@Composable
fun LanguageButton() {
    var open by remember { mutableStateOf(false) }
    IconButton(onClick = { open = true }, modifier = Modifier.testTag("language-button")) {
        LocalizedIcon(Icons.Default.Language, message(R.string.language))
    }
    if (open) LanguageDialog { open = false }
}

@Composable
fun LanguageSetting() {
    var open by remember { mutableStateOf(false) }
    val configuration = androidx.compose.ui.platform.LocalConfiguration.current
    val selection = remember(configuration, AppLanguage.revision) { AppCompatDelegate.getApplicationLocales()[0]?.language }
    OutlinedButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("language-setting")) {
        LocalizedIcon(Icons.Default.Language, null)
        Spacer(Modifier.width(12.dp))
        LocalizedText(joinedText(message(R.string.language), ": ", AppLanguage.supported[selection] ?: message(R.string.follow_system)))
    }
    if (open) LanguageDialog { open = false }
}

@Composable
private fun LanguageDialog(onDismiss: () -> Unit) {
    val configuration = androidx.compose.ui.platform.LocalConfiguration.current
    val selection = remember(configuration, AppLanguage.revision) { AppCompatDelegate.getApplicationLocales()[0]?.language }
    AlertDialog(onDismissRequest = onDismiss,
        title = { LocalizedText(message(R.string.language)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                (listOf(null to message(R.string.follow_system)) + AppLanguage.supported.map { it.key to it.value }).forEach { (tag, name) ->
                    Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).selectable(selected = selection == tag,
                        onClick = { AppLanguage.set(tag); onDismiss() }, role = Role.RadioButton).testTag("language-${tag ?: "system"}")) {
                        RadioButton(selected = selection == tag, onClick = null)
                        LocalizedText(name, Modifier.weight(1f).padding(vertical = 12.dp))
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { LocalizedText(message(R.string.language_close)) } })
}
