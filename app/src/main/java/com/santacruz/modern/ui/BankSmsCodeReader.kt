package com.santacruz.modern.ui

import android.view.View
import androidx.compose.runtime.*
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.AutofillNode
import androidx.compose.ui.autofill.AutofillType
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalAutofill
import androidx.compose.ui.platform.LocalAutofillTree
import androidx.compose.ui.platform.LocalView

/** Expose only the current OTP field to the user's system autofill service. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun Modifier.bankSmsAutofill(scope: Any?, enabled: Boolean, value: String, onFill: (String) -> Unit): Modifier {
    val autofill = LocalAutofill.current
    val tree = LocalAutofillTree.current
    val view = LocalView.current
    val currentValue by rememberUpdatedState(value)
    val allowed by rememberUpdatedState(enabled)
    val fill by rememberUpdatedState(onFill)
    val active = remember(scope) { booleanArrayOf(false) }
    val node = remember(scope) {
        AutofillNode(listOf(AutofillType.SmsOtpCode), onFill = { code ->
            if (active[0] && allowed && currentValue.isEmpty() && code.matches(Regex("[0-9]{4,6}"))) fill(code)
        })
    }
    DisposableEffect(node, enabled) {
        val former = view.importantForAutofill
        if (enabled && scope != null) {
            active[0] = true
            tree += node
            // Compose's autofill tree contains this OTP only, never login credentials.
            view.importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_YES
        }
        onDispose {
            active[0] = false
            autofill?.cancelAutofillForNode(node)
            tree.children.remove(node.id)
            if (enabled && scope != null) view.importantForAutofill = former
        }
    }
    return this.onGloballyPositioned { node.boundingBox = it.boundsInWindow() }
        .onFocusChanged {
            if (enabled && scope != null && it.isFocused && node.boundingBox != null) autofill?.requestAutofillForNode(node)
            else autofill?.cancelAutofillForNode(node)
        }
}
