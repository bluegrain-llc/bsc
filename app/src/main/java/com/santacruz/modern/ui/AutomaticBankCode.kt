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
import kotlinx.coroutines.launch

/** Coordinates bank-offered delivery only. Code fields and verification stay explicit. */
class BankCodeVerification internal constructor() {
    internal var scope by mutableStateOf<String?>(null)
    internal var selected by mutableStateOf<BankTokenMedium?>(null)
    internal var requested by mutableStateOf(false)
    internal var sending by mutableStateOf(false)
    internal var generation = 0
    internal var active = true
    val manualEntry = true
    var message by mutableStateOf<CharSequence?>(null); internal set
    internal var pick: (BankTokenMedium) -> Unit = {}
    fun select(medium: BankTokenMedium) = pick(medium)
    fun useManualCode() { message = null }
    internal fun reset(key: String?) {
        generation++; scope = key; selected = null; requested = false; sending = false; message = null
    }
}

/** Never reads SMS or submits an answer. The user's Verify button owns submission. */
@Composable
fun rememberAutomaticBankCode(
    scopeKey: String?, enabled: Boolean, media: List<BankTokenMedium>, mediaLoaded: Boolean,
    directSms: Boolean = false, receivedSinceMillis: Long? = null, mediaFailed: Boolean = false,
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
    LaunchedEffect(scopeKey) { state.reset(scopeKey) }
    state.pick = { medium ->
        if (state.active && enabled && foreground && state.scope == scopeKey && medium in media && medium.supported && !state.sending) {
            smsConsent?.invalidatePendingConsent()
            state.generation++; state.selected = medium; state.requested = false; state.message = null
            if (medium.shortName in setOf("SMS", "EMAIL")) settings.setPreferredMedium(medium.shortName)
        }
    }
    LaunchedEffect(scopeKey, state.scope, mediaLoaded, media, preferred, enabled, foreground, state.selected, state.requested, mediaFailed) {
        if (scopeKey == null || state.scope != scopeKey || !enabled || !foreground || !mediaLoaded || mediaFailed) return@LaunchedEffect
        if (state.selected == null) {
            val chosen = media.singleOrNull { it.supported && it.shortName == "TOKEN" }
                ?: media.singleOrNull { it.supported && it.shortName == preferred }
            if (chosen != null) smsConsent?.invalidatePendingConsent()
            state.selected = chosen
            if (state.selected == null && media.isEmpty() && directSms) {
                state.selected = BankTokenMedium("SMS", "SMS"); state.requested = true
            }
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
fun BankCodeVerificationStatus(state: BankCodeVerification, media: List<BankTokenMedium>, enabled: Boolean, tagPrefix: String) {
    val context = LocalContext.current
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
        if (state.selected?.shortName == "SMS") LocalizedText(message(R.string.sms_autofill_help), color = Muted)
        if (state.selected?.shortName == "TOKEN") LocalizedText(message(R.string.token_bsc_code_help), color = Muted)
        if (state.sending) LocalizedText(message(R.string.msg_requesting_the_code_from_the_bank))
        state.message?.let { LocalizedText(it, color = Muted) }
    }
}
