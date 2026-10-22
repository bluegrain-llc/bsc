package com.santacruz.modern.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.santacruz.modern.R
import com.santacruz.modern.i18n.*
import com.santacruz.modern.translation.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch

/** Agreement is the activation action and covers both the actual bank terms and encrypted storage. */
@Composable
internal fun TokenActivationContract(html: String, busy: Boolean, onAgree: () -> Unit, onDecline: () -> Unit) {
    key(html) {
        val scroll = rememberScrollState()
        var laidOut by remember { mutableStateOf(false) }
        val readable = remember(html) { plainBankText(html).isNotBlank() }
        Column(Modifier.fillMaxWidth().heightIn(max = 360.dp).verticalScroll(scroll)
            .testTag("native-token-contract-scroll").onGloballyPositioned { laidOut = true },
            verticalArrangement = Arrangement.spacedBy(12.dp)) { TokenContractContent(html) }
        LocalizedText(message(R.string.nt_accept))
        LargeButton(message(R.string.nt_agree_activate), onAgree, Modifier.testTag("native-token-enroll"),
            enabled = readable && laidOut && !scroll.canScrollForward && !busy)
        TextButton(onClick = onDecline, enabled = !busy, modifier = Modifier.testTag("native-token-disagree")) {
            LocalizedText(message(R.string.nt_disagree))
        }
    }
}

/** Read-only aid: neither translating nor switching views accepts or submits the bank contract. */
@Composable
fun TokenContractContent(html: String, translator: ContractTranslator = OnDeviceContractTranslator) {
    val original = remember(html) { plainBankText(html).toString() }
    val target = DisplayLocale.current.language
    // Dispose the previous language's work and translated text when the app language changes.
    key(original, target) { ContractTranslation(original, target, translator) }
}

@Composable
private fun ContractTranslation(original: String, target: String, translator: ContractTranslator) {
    val scope = rememberCoroutineScope()
    var translated by remember { mutableStateOf<String?>(null) }
    var showTranslation by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var job by remember { mutableStateOf<Job?>(null) }
    var generation by remember { mutableStateOf(0) }
    if (target != "es") {
        LocalizedText(message(R.string.nt_translation_help), style = MaterialTheme.typography.bodySmall)
        if (busy) {
            LocalizedText(message(R.string.nt_translating), Modifier.testTag("token-contract-translating"))
            TextButton(onClick = { generation++; job?.cancel(); busy = false }, modifier = Modifier.testTag("token-contract-cancel-translation")) { LocalizedText(message(R.string.msg_cancel)) }
        } else TextButton(onClick = {
            if (translated != null) showTranslation = !showTranslation
            else {
                busy = true; failed = false
                val current = ++generation
                job = scope.launch {
                    try {
                        val result = translator.translate(original, target)
                        ensureActive()
                        check(result.isNotBlank())
                        translated = result; showTranslation = true
                    } catch (_: TimeoutCancellationException) { failed = true }
                    catch (cancelled: CancellationException) { throw cancelled }
                    catch (_: Exception) { failed = true }
                    finally { if (current == generation) busy = false }
                }
            }
        }, modifier = Modifier.testTag("token-contract-translate")) {
            LocalizedText(message(if (showTranslation) R.string.nt_show_original else R.string.nt_translate))
        }
        if (failed) LocalizedText(message(R.string.nt_translation_failed), Modifier.testTag("token-contract-translation-error"), color = MaterialTheme.colorScheme.error)
    }
    if (showTranslation) {
        LocalizedText(message(R.string.nt_translation_warning), Modifier.testTag("token-contract-translation-warning"), style = MaterialTheme.typography.bodySmall)
        Image(painterResource(R.drawable.google_translate_attribution), localized(message(R.string.nt_translation_attribution)),
            Modifier.width(180.dp).height(26.dp))
    }
    LocalizedText(if (showTranslation) translated.orEmpty() else original, Modifier.testTag("native-token-contract-text"))
}
