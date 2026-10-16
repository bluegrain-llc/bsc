package com.santacruz.modern.ui

import com.santacruz.modern.R
import com.santacruz.modern.i18n.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy

/** Viewport-level feedback remains visible when forms or bank terms have been scrolled. */
@Composable
fun BankFeedbackHost(loading: Boolean, label: CharSequence, error: CharSequence?, requestId: Int,
    errorTitle: CharSequence = message(R.string.msg_the_request_could_not_be_completed), onErrorAcknowledged: () -> Unit = {},
    content: @Composable () -> Unit) {
    content()
    var acknowledged by remember(error, requestId) { mutableStateOf(false) }
    if (loading) {
        Dialog(onDismissRequest = {}, properties = DialogProperties(
            dismissOnBackPress = false, dismissOnClickOutside = false, securePolicy = SecureFlagPolicy.Inherit)) {
            Surface(shape = RoundedCornerShape(24.dp), color = Ivory) {
                Column(Modifier.fillMaxWidth().padding(28.dp).semantics { liveRegion = LiveRegionMode.Polite },
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(18.dp)) {
                    CircularProgressIndicator(Modifier.size(42.dp), color = Forest)
                    LocalizedText(label, style = MaterialTheme.typography.titleMedium)
                    LocalizedText(message(R.string.msg_wait_for_the_bank_s_response), style = MaterialTheme.typography.bodyMedium, color = Muted)
                }
            }
        }
    } else if (!error.isNullOrBlank() && !acknowledged) {
        fun acknowledge() { acknowledged = true; onErrorAcknowledged() }
        AlertDialog(onDismissRequest = ::acknowledge,
            icon = { LocalizedText("!", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.headlineLarge) },
            title = { LocalizedText(errorTitle) },
            text = { SelectionContainer {
                LocalizedText(error, Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState())
                    .semantics { liveRegion = LiveRegionMode.Assertive }, color = MaterialTheme.colorScheme.onSurface)
            } },
            confirmButton = { TextButton(onClick = ::acknowledge) { LocalizedText(message(R.string.msg_got_it)) } },
            properties = DialogProperties(securePolicy = SecureFlagPolicy.Inherit))
    }
}
