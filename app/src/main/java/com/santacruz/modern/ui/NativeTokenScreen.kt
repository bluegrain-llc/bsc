package com.santacruz.modern.ui

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PersistableBundle
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.santacruz.modern.R
import com.santacruz.modern.i18n.*
import com.santacruz.modern.network.*
import com.santacruz.modern.security.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch

internal val LocalNativeTokenAction = staticCompositionLocalOf<(() -> Unit)?> { null }

/** Clock seam keeps expiry tests deterministic without changing the device clock. */
internal class NativeTokenClock(
    val elapsedMillis: () -> Long = { android.os.SystemClock.elapsedRealtime() },
    val epochSeconds: () -> Long = { System.currentTimeMillis() / 1000 },
)
internal val LocalNativeTokenClock = staticCompositionLocalOf { NativeTokenClock() }

/** A bank session manages enrollment; biometric unlock permits offline code viewing only. */
@Composable
fun NativeTokenScreen(client: MobileBankClient?, onBack: () -> Unit,
    store: TokenStore = rememberTokenStore(),
    unlock: ((onSuccess: () -> Unit, onError: () -> Unit) -> (() -> Unit))? = null,
    onSignIn: (() -> Unit)? = null) {
    val context = LocalContext.current
    val clock = LocalNativeTokenClock.current
    val scope = rememberCoroutineScope()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var foreground by remember { mutableStateOf(lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) }
    val setup = remember(client) { runCatching { client?.let { LiveTokenService(it, store) } } }
    val service = setup.getOrNull()
    val initial = remember(service) { runCatching { service?.snapshot() } }
    val offlineAvailable = remember(store) { runCatching { store.read()?.phase == TokenPhase.ACTIVE }.getOrDefault(false) }
    var status by remember { mutableStateOf<TokenState?>(initial.getOrNull()) }
    var error by remember { mutableStateOf<CharSequence?>(if (initial.isFailure) message(R.string.nt_request_failed) else null) }
    var busy by remember { mutableStateOf(false) }
    var revision by remember { mutableStateOf(0) }
    var contract by remember { mutableStateOf<String?>(null) }
    var readingContract by remember { mutableStateOf(false) }
    var contractRead by remember { mutableStateOf(false) }
    var agreed by remember { mutableStateOf(false) }
    var reconciled by remember { mutableStateOf(false) }
    var confirmDisable by remember { mutableStateOf(false) }
    var primary by remember { mutableStateOf("") }
    var secondary by remember { mutableStateOf("") }
    var media by remember { mutableStateOf<List<BankTokenMedium>>(emptyList()) }
    var offlineUnlocked by remember { mutableStateOf(false) }
    var cancelUnlock by remember { mutableStateOf<(() -> Unit)?>(null) }
    var unlockPending by remember { mutableStateOf(false) }
    var code by remember { mutableStateOf<String?>(null) }
    var remaining by remember { mutableStateOf(0) }
    var polling by remember { mutableStateOf(true) }
    var pollingRevision by remember { mutableStateOf(0) }
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, _ ->
            foreground = lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
            if (foreground) polling = true
            if (!foreground) { clearTokenClipboard(context); code = null; offlineUnlocked = false; cancelUnlock?.invoke(); cancelUnlock = null; unlockPending = false }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer); cancelUnlock?.invoke(); code = null; offlineUnlocked = false }
    }
    fun request(action: suspend () -> Unit) {
        if (busy || !foreground) return
        busy = true; revision++; error = null
        scope.launch {
            try { action(); status = service?.snapshot() }
            catch (cancelled: CancellationException) { throw cancelled }
            catch (failure: Exception) {
                val general = message(R.string.nt_request_failed)
                val bankMessage = (failure as? BankApiException)?.displayMessage?.takeUnless { it == general }
                error = if (bankMessage == null) general else joinedText(general, "\n\n", plainText(bankMessage))
                polling = false; status = runCatching { service?.snapshot() }.getOrNull()
            }
            finally { busy = false }
        }
    }
    LaunchedEffect(code) { clearTokenClipboard(context) }
    LaunchedEffect(status, foreground, offlineUnlocked, busy) {
        code = null
        if (busy || !foreground || (status != TokenState.Active && !offlineUnlocked)) return@LaunchedEffect
        val deadline = clock.elapsedMillis() + 60_000
        try {
            while (foreground && (service != null || clock.elapsedMillis() < deadline)) {
                val value = withContext(Dispatchers.IO) { if (service != null) service.currentCode() else {
                    val stored = store.read()?.takeIf { it.phase == TokenPhase.ACTIVE } ?: error("No active token")
                    val parameters = stored.parameters ?: error("Missing token")
                    val now = clock.epochSeconds()
                    parameters.code(now) to parameters.remaining(now)
                } }
                code = value.first; remaining = value.second
                delay(500)
            }
        } catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) { error = message(R.string.nt_request_failed) }
        finally { code = null; offlineUnlocked = false }
    }
    // Poll only while this screen is visible, and stop after two minutes or any failed request.
    LaunchedEffect(foreground, polling, pollingRevision, status is TokenState.Proof) {
        if (!foreground || !polling || status !is TokenState.Proof) return@LaunchedEffect
        repeat(12) {
            delay(10_000)
            if ((status as? TokenState.Proof)?.keepChecking != true || !foreground) { polling = false; return@LaunchedEffect }
            if (!busy) request { service!!.checkProof() }
        }
        polling = false
    }
    BackHandler(enabled = !busy) { if (readingContract) readingContract = false else onBack() }
    BankFeedbackHost(busy || unlockPending, message(R.string.nt_loading), error, revision) {
        Surface(color = Ivory, modifier = Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                if (readingContract) {
                    Page(message(R.string.nt_contract), onBack = { readingContract = false }) {
                        TokenContractContent(contract.orEmpty())
                        LargeButton(message(R.string.msg_back), { readingContract = false }, Modifier.testTag("native-token-contract-back"))
                    }
                } else Page(message(R.string.token_bsc_title), onBack = { if (!busy) onBack() }) {
                    if (status != TokenState.Active && !offlineUnlocked) LocalizedText(message(R.string.nt_intro))
                    if (service == null) {
                        if (!offlineUnlocked) LocalizedText(message(R.string.nt_signin))
                        if (!offlineUnlocked && onSignIn != null) LargeButton(message(R.string.nt_signin_action), onSignIn,
                            Modifier.testTag("native-token-signin"), enabled = !unlockPending)
                        if (code == null && offlineAvailable) LargeButton(message(R.string.nt_unlock), {
                            unlockPending = true; revision++; error = null
                            val success = { if (foreground) offlineUnlocked = true; unlockPending = false; Unit }
                            val failure = { unlockPending = false; error = message(R.string.nt_unlock_failed); Unit }
                            cancelUnlock = unlock?.invoke(success, failure) ?: unlockTokenDisplay(context, success, failure)
                        }, Modifier.testTag("native-token-unlock"), enabled = !unlockPending)
                    }
                    if (code != null) {
                        LocalizedText(message(R.string.nt_active), style = MaterialTheme.typography.titleLarge)
                        Text(code!!, Modifier.testTag("native-token-code"), style = MaterialTheme.typography.displaySmall.copy(fontFamily = FontFamily.Monospace))
                        LocalizedText(message(R.string.nt_expires, (remaining / 60).toString().padStart(2, '0') + ":" + (remaining % 60).toString().padStart(2, '0')))
                        TextButton(onClick = { code?.let { copyTokenCode(context, it) } }, modifier = Modifier.testTag("native-token-copy")) {
                            LocalizedText(message(R.string.nt_copy))
                        }
                    }
                    when (val current = status) {
                        TokenState.Empty -> {
                            TextButton(onClick = { request { contract = service!!.contract(); contractRead = true; readingContract = true } },
                                enabled = !busy, modifier = Modifier.testTag("native-token-read-contract")) { LocalizedText(message(R.string.nt_contract)) }
                            Row {
                                Checkbox(agreed, { agreed = it }, enabled = contractRead && contract != null && !busy, modifier = Modifier.testTag("native-token-consent"))
                                LocalizedText(message(R.string.nt_accept), Modifier.weight(1f))
                            }
                            LargeButton(message(R.string.nt_start), { request { status = service!!.enroll(agreed) } },
                                Modifier.testTag("native-token-enroll"), enabled = agreed && contractRead && !busy)
                        }
                        is TokenState.Proof -> {
                            LocalizedText(message(R.string.nt_proof), Modifier.testTag("native-token-proof"))
                            current.description?.let { LocalizedText(plainBankText(it), Modifier.testTag("native-token-proof-message")) }
                            if (!polling || !current.keepChecking) LocalizedText(message(R.string.nt_proof_paused), Modifier.testTag("native-token-proof-paused"))
                            if (!current.canOpen) LocalizedText(message(R.string.nt_proof_link_unavailable), Modifier.testTag("native-token-proof-link-unavailable"))
                            if (current.canOpen) LargeButton(message(R.string.nt_open_proof), {
                                try { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(service!!.verificationUrl()))) }
                                catch (_: Exception) { error = message(R.string.nt_request_failed); revision++ }
                            }, Modifier.testTag("native-token-open-proof"), enabled = !busy)
                            LargeButton(message(R.string.nt_check_proof), { polling = true; pollingRevision++; request { status = service!!.checkProof() } },
                                Modifier.testTag("native-token-check-proof"), enabled = !busy)
                        }
                        TokenState.Ready -> LargeButton(message(R.string.nt_confirm), { request { status = service!!.confirm() } }, enabled = !busy)
                        TokenState.Active -> TextButton(onClick = { confirmDisable = true }, enabled = !busy, modifier = Modifier.testTag("native-token-disable")) {
                            LocalizedText(message(R.string.nt_disable))
                        }
                        is TokenState.Challenge -> {
                            LocalizedText(plainText(current.description))
                            current.data.tokenText("__challengeContent")?.let { LocalizedText(plainText(it)) }
                            if (current.contract) {
                                var terms by remember(current) { mutableStateOf<String?>(null) }
                                NativeBankContract(terms, busy, onLoad = { request { terms = service!!.challengeContractTerms() } },
                                    onAccept = { request { status = service!!.acceptChallengeContract() } })
                            } else if (current.supported) {
                                if (service!!.canAnswerWithLocalToken()) LargeButton(message(R.string.msg_verify_with_the_bank), {
                                    request { status = service.answerWithLocalToken() }
                                }, enabled = !busy)
                                OutlinedTextField(primary, { primary = it }, Modifier.fillMaxWidth().testTag("native-token-answer").bankSmsAutofill(current.data, !busy && !current.combined && current.data.tokenText("__type") == "SMS", primary) { primary = it },
                                    label = { LocalizedText(message(R.string.msg_bank_code_or_response)) }, visualTransformation = PasswordVisualTransformation(), singleLine = true)
                                if (current.combined) {
                                    current.data.tokenText("__challengeContentExt")?.let { LocalizedText(plainText(it)) }
                                    OutlinedTextField(secondary, { secondary = it }, Modifier.fillMaxWidth().testTag("native-token-answer-extra"),
                                        label = { LocalizedText(message(R.string.msg_bank_token_code)) }, visualTransformation = PasswordVisualTransformation(), singleLine = true)
                                }
                                LargeButton(message(R.string.msg_verify_with_the_bank), { request {
                                    val first = primary; val second = if (current.combined) secondary else first
                                    primary = ""; secondary = ""; media = emptyList(); status = service!!.answer(first, second)
                                } }, Modifier.testTag("native-token-answer-submit"), enabled = !busy && primary.isNotBlank() && (!current.combined || secondary.isNotBlank()))
                                TextButton(onClick = { request { media = service!!.media() } }, enabled = !busy) { LocalizedText(message(R.string.bank_verification_method)) }
                                media.forEach { medium -> TextButton(onClick = { request { status = service!!.sendCode(medium) } }, enabled = medium.supported && !busy) { LocalizedText(plainBankText(medium.label)) } }
                            } else LocalizedText(message(R.string.nt_unsupported))
                        }
                        TokenState.Unknown -> LocalizedText(message(R.string.nt_unknown), Modifier.testTag("native-token-unknown"))
                        TokenState.DifferentOwner -> LocalizedText(message(R.string.nt_wrong_owner))
                        null -> Unit
                    }
                    if (status == TokenState.Unknown || status is TokenState.Proof || status is TokenState.Challenge) {
                        Row {
                            Checkbox(reconciled, { reconciled = it }, enabled = !busy)
                            LocalizedText(message(R.string.nt_reconciled), Modifier.weight(1f))
                        }
                        TextButton(onClick = { request { status = service!!.clearAfterBankReconciliation(reconciled); reconciled = false; agreed = false; contract = null; contractRead = false } }, enabled = reconciled && !busy) {
                            LocalizedText(message(R.string.nt_clear))
                        }
                    }
                }
            }
        }
    }
    if (confirmDisable) AlertDialog(onDismissRequest = { confirmDisable = false }, title = { LocalizedText(message(R.string.nt_disable)) },
        text = { LocalizedText(message(R.string.nt_disable_confirm)) },
        confirmButton = { TextButton(onClick = { confirmDisable = false; request { status = service!!.disable() } }, modifier = Modifier.testTag("native-token-disable-confirm")) { LocalizedText(message(R.string.nt_disable)) } },
        dismissButton = { TextButton(onClick = { confirmDisable = false }) { LocalizedText(message(R.string.msg_cancel)) } })
    DisposableEffect(context) { onDispose { clearTokenClipboard(context) } }
}

@Composable private fun rememberTokenStore(): TokenStore {
    val context = LocalContext.current.applicationContext
    return remember(context) { EncryptedTokenStore(context) }
}

private tailrec fun Context.tokenActivity(): FragmentActivity? = when (this) {
    is FragmentActivity -> this
    is ContextWrapper -> if (baseContext !== this) baseContext.tokenActivity() else null
    else -> null
}
private fun unlockTokenDisplay(context: Context, success: () -> Unit, failure: () -> Unit): () -> Unit {
    val activity = context.tokenActivity()
    if (activity == null || BiometricManager.from(context).canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG) != BiometricManager.BIOMETRIC_SUCCESS) {
        failure(); return {}
    }
    var active = true
    val prompt = BiometricPrompt(activity, ContextCompat.getMainExecutor(context), object : BiometricPrompt.AuthenticationCallback() {
        override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
            if (active && activity.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) { active = false; success() }
        }
        override fun onAuthenticationError(errorCode: Int, errString: CharSequence) { if (active) { active = false; failure() } }
    })
    prompt.authenticate(BiometricPrompt.PromptInfo.Builder().setTitle(message(R.string.nt_unlock).resolve(context))
        .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG).setNegativeButtonText(message(R.string.msg_cancel).resolve(context)).build())
    return { active = false; prompt.cancelAuthentication() }
}
private fun copyTokenCode(context: Context, code: String) {
    val clip = ClipData.newPlainText("santacruz-token-code", code)
    if (Build.VERSION.SDK_INT >= 33) clip.description.extras = PersistableBundle().apply { putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true) }
    context.getSystemService(ClipboardManager::class.java).setPrimaryClip(clip)
}
private fun clearTokenClipboard(context: Context) {
    val clipboard = context.getSystemService(ClipboardManager::class.java)
    if (clipboard.primaryClipDescription?.label == "santacruz-token-code") {
        if (Build.VERSION.SDK_INT >= 28) clipboard.clearPrimaryClip() else clipboard.setPrimaryClip(ClipData.newPlainText("", ""))
    }
}
