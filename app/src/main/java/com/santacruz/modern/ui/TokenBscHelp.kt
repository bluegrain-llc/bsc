package com.santacruz.modern.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.santacruz.modern.R
import com.santacruz.modern.i18n.*

/** Native token entry; the isolated preview shows explanatory guidance only. */
@Composable
fun TokenBscNotice() {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        LocalizedText(message(R.string.token_bsc_notice), style = MaterialTheme.typography.bodyMedium)
        TokenBscHelpButton()
    }
}

@Composable
fun TokenBscHelpButton(enabled: Boolean = true) {
    var open by remember { mutableStateOf(false) }
    val openNative = LocalNativeTokenAction.current
    TextButton(onClick = { if (openNative != null) openNative() else { open = true } }, enabled = enabled,
        modifier = Modifier.heightIn(min = 48.dp).testTag("token-bsc-help")) {
        LocalizedText(message(R.string.token_bsc_help))
    }
    if (open) AlertDialog(
        onDismissRequest = { open = false },
        title = { LocalizedText(message(R.string.token_bsc_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()).testTag("token-bsc-guidance"),
                verticalArrangement = Arrangement.spacedBy(16.dp)) {
                LocalizedText(message(R.string.token_bsc_notice))
                LocalizedText(message(R.string.token_bsc_activation))
                LocalizedText(message(R.string.token_bsc_code_help))
            }
        },
        confirmButton = {
            TextButton(onClick = { open = false; openNative?.invoke() }, enabled = openNative != null, modifier = Modifier.testTag("token-bsc-open-native")) {
                LocalizedText(message(R.string.nt_manage))
            }
        },
        dismissButton = { TextButton(onClick = { open = false }) { LocalizedText(message(R.string.msg_back)) } },
    )
}
