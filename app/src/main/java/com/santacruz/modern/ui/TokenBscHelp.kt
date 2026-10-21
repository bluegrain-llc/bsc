package com.santacruz.modern.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.Alignment
import com.santacruz.modern.R
import com.santacruz.modern.i18n.*

internal val LocalNativeTokenRevision = staticCompositionLocalOf { 0 }

/** The compact home notice keeps the bank's original requirement available on expansion. */
@Composable
fun TokenBscNotice(compact: Boolean = false, activeEnrollment: Boolean = false, needsSetup: Boolean = false) {
    if (!compact) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            LocalizedText(message(R.string.token_bsc_notice), style = MaterialTheme.typography.bodyMedium)
            TokenBscHelpButton()
        }
        return
    }
    var expanded by remember { mutableStateOf(false) }
    val expansionState = localized(message(if (expanded) R.string.ux_expanded else R.string.ux_collapsed))
    Surface(Modifier.fillMaxWidth().testTag("token-bsc-notice"), shape = RoundedCornerShape(16.dp),
        color = if (needsSetup) Lime else MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                LocalizedText(message(if (activeEnrollment) R.string.ux_token_ready else R.string.token_bsc_title),
                    style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f), color = Forest)
                IconButton(onClick = { expanded = !expanded }, modifier = Modifier.testTag("token-bsc-notice-expand").semantics { stateDescription = expansionState }) {
                    LocalizedIcon(if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        message(R.string.token_bsc_notice))
                }
            }
            if (expanded) LocalizedText(message(R.string.token_bsc_notice), style = MaterialTheme.typography.bodySmall)
            TokenBscHelpButton()
        }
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
