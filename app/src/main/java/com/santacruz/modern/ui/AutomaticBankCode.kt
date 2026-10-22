package com.santacruz.modern.ui

import com.santacruz.modern.R
import com.santacruz.modern.i18n.*
import android.content.SharedPreferences
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.santacruz.modern.network.BankTokenMedium
import com.santacruz.modern.network.VerificationPurpose
import kotlinx.coroutines.launch

/** Logical challenge plus delivery generation; delivery IDs never replace the logical identity. */
internal data class VerificationAttempt(val challenge: String?, val generation: Int)

/** Coordinates bank-offered delivery. Submission is permitted separately at the consent callback. */
class BankCodeVerification internal constructor() {
    internal var scope by mutableStateOf<String?>(null)
    internal var selected by mutableStateOf<BankTokenMedium?>(null)
    internal var requested by mutableStateOf(false)
    internal var sending by mutableStateOf(false)
    internal var generation by mutableIntStateOf(0)
    internal var active = true
    internal var allowsAutomatic by mutableStateOf(false)
    val manualEntry = true
    internal val attempt get() = VerificationAttempt(scope, generation)
    var message by mutableStateOf<CharSequence?>(null); internal set
    internal var pick: (BankTokenMedium) -> Unit = {}
    fun select(medium: BankTokenMedium) = pick(medium)
    fun useManualCode() { message = null }
    internal fun reset(key: String?) {
        generation++; scope = key; selected = null; requested = false; sending = false; message = null
    }
}

/** Delivery only; SMS parsing belongs to the Android consent host, never to this coordinator. */
@Composable
fun rememberAutomaticBankCode(
    scopeKey: String?, enabled: Boolean, media: List<BankTokenMedium>, mediaLoaded: Boolean,
    directSms: Boolean = false, receivedSinceMillis: Long? = null, mediaFailed: Boolean = false,
    purpose: VerificationPurpose = VerificationPurpose.EXPLICIT,
    automaticDelivery: Boolean = true,
    onSend: (BankTokenMedium, (Boolean) -> Unit) -> Unit,
): BankCodeVerification {
    val deliveryScope = rememberCoroutineScope()
    val smsConsent = LocalSmsConsent.current
    val context = LocalContext.current
    val settings = remember(context) { SmsAccessSettings(context) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var revision by remember { mutableIntStateOf(0) }
    var foreground by remember { mutableStateOf(lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) }
    DisposableEffect(settings, lifecycle) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> revision++ }
        val observer = LifecycleEventObserver { _, _ -> foreground = lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) }
        settings.observe(listener); lifecycle.addObserver(observer)
        onDispose { settings.stopObserving(listener); lifecycle.removeObserver(observer) }
    }
    val preferred = remember(revision) { settings.preferredMedium() }
    val state = remember { BankCodeVerification() }
    val send by rememberUpdatedState(onSend)
    val currentKey by rememberUpdatedState(scopeKey)
    val canSend by rememberUpdatedState(enabled && foreground)
    DisposableEffect(state) { onDispose { state.active = false; state.reset(null) } }
    LaunchedEffect(scopeKey) { state.reset(scopeKey); state.allowsAutomatic = purpose != VerificationPurpose.EXPLICIT && automaticDelivery }
    state.pick = { medium ->
        if (state.active && enabled && foreground && state.scope == scopeKey && medium in media && medium.supported && !state.sending) {
            smsConsent?.invalidatePendingConsent()
            state.generation++; state.selected = medium; state.requested = false; state.message = null
            state.allowsAutomatic = purpose != VerificationPurpose.EXPLICIT
            if (medium.shortName in setOf("SMS", "EMAIL")) settings.setPreferredMedium(medium.shortName)
        }
    }
    LaunchedEffect(scopeKey, state.scope, mediaLoaded, media, preferred, enabled, foreground, state.selected, state.requested, mediaFailed) {
        if (scopeKey == null || state.scope != scopeKey || !enabled || !foreground) return@LaunchedEffect
        // The direct challenge itself establishes SMS delivery. An optional alternatives read
        // must not prevent assistance for the message that the bank has already sent.
        if (state.selected == null && directSms) {
            state.selected = BankTokenMedium("SMS", "SMS"); state.requested = true
        }
        if (!mediaLoaded || mediaFailed) return@LaunchedEffect
        if (state.selected == null) {
            if (!automaticDelivery) state.requested = true
            state.selected = if (purpose != VerificationPurpose.EXPLICIT)
                media.singleOrNull { it.supported && it.shortName == "SMS" }
                    ?: media.singleOrNull { it.supported && it.shortName == preferred }
                    ?: media.singleOrNull { it.supported && it.shortName == "TOKEN" }
            else media.singleOrNull { it.supported && it.shortName == "TOKEN" }
                ?: media.singleOrNull { it.supported && it.shortName == preferred }
        }
        val chosen = state.selected ?: return@LaunchedEffect
        if (state.requested || chosen.shortName == "TOKEN" || chosen !in media) return@LaunchedEffect
        state.requested = true; state.sending = true
        val generation = state.generation
        // Listener startup suspends. Keep it outside this keyed effect: selected/requested
        // change above and must not cancel the one pending delivery before it reaches the bank.
        val key = scopeKey
        deliveryScope.launch {
            if (chosen.shortName == "SMS") smsConsent?.prepare(newRequest = true)
            if (!state.active || currentKey != key || state.scope != key || state.generation != generation) return@launch
            if (!canSend) { state.sending = false; state.requested = false; return@launch }
            send(chosen) { success ->
                if (state.active && currentKey == key && state.scope == key && state.generation == generation) {
                    state.sending = false
                    if (!success) state.message = message(R.string.msg_write_the_code_received_from_the_bank)
                }
            }
        }
    }
    return state
}

@Composable
fun BankCodeVerificationStatus(state: BankCodeVerification, media: List<BankTokenMedium>, enabled: Boolean, tagPrefix: String,
    autoSubmit: Boolean = false) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        TokenBscHelpButton(enabled = enabled)
        if (state.scope == null) return@Column
        if (media.isNotEmpty()) {
            LocalizedText(message(R.string.bank_verification_method), style = MaterialTheme.typography.titleSmall)
            media.forEach { medium ->
                OutlinedButton(onClick = { state.select(medium) }, enabled = enabled && medium.supported && !state.sending,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("$tagPrefix-token-send-${medium.shortName}")) {
                    LocalizedText(if (medium.shortName == "SMS") "SMS" else if (medium.shortName == "EMAIL") message(R.string.msg_email) else plainBankText(medium.label))
                }
            }
            if (media.any { !it.supported }) TextButton(onClick = { openOfficial(context, BANK_PORTAL) }, enabled = enabled,
                modifier = Modifier.testTag("$tagPrefix-official-channel")) { LocalizedText(message(R.string.msg_use_the_official_channel)) }
        }
        if (state.selected?.shortName == "SMS") LocalizedText(message(if (autoSubmit) R.string.sms_step_auto else R.string.sms_step_manual), color = Muted)
        val consent = LocalSmsConsent.current
        if (state.selected?.shortName == "SMS" && consent?.enabled == false) TextButton(onClick = {
            SmsAccessSettings(context).setAssistanceEnabled(true); consent.enabled = true
            scope.launch { consent.prepare(newRequest = true) }
        }, enabled = enabled, modifier = Modifier.testTag("$tagPrefix-enable-sms")) {
            LocalizedText(message(R.string.sms_assistance_enable))
        }
        state.selected?.takeIf { selected -> selected.shortName in setOf("SMS", "EMAIL") && media.any { it.shortName == selected.shortName && it.supported } }?.let { selected ->
            TextButton(onClick = { state.select(media.single { it.shortName == selected.shortName }) }, enabled = enabled && !state.sending,
                modifier = Modifier.testTag("$tagPrefix-resend")) { LocalizedText(message(R.string.sms_resend)) }
        }
        if (state.selected?.shortName == "TOKEN" && LocalTokenPresence.current != TokenPresence.ACTIVE) LocalizedText(message(R.string.token_bsc_code_help), color = Muted)
        if (state.sending) LocalizedText(message(R.string.msg_requesting_the_code_from_the_bank))
        state.message?.let { LocalizedText(it, color = Muted) }
    }
}
