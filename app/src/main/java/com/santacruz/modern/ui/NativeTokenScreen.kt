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
internal val LocalTokenProofLauncher = staticCompositionLocalOf<((String) -> Unit)?> { null }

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
    onSignIn: (() -> Unit)? = null,
    onSessionFailure: ((CharSequence) -> Unit)? = null) {
    val context = LocalContext.current
    val smsConsent = LocalSmsConsent.current
    val proofLauncher = LocalTokenProofLauncher.current
    val clock = LocalNativeTokenClock.current
    val scope = rememberCoroutineScope()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var foreground by remember { mutableStateOf(lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) }
    val setup = remember(client) { runCatching { client?.let { LiveTokenService(it, store) } } }
    val service = setup.getOrNull()
    val signInRequired = client != null && (setup.exceptionOrNull() as? BankApiException)?.code in setOf("TOKEN_LOGIN_REQUIRED", "SESSION_EXPIRED", "SESSION_CLOSED", "LOGIN_REQUIRED")
    val initial = remember(service) { runCatching { service?.snapshot() } }
    val offlineAvailable = remember(store) { runCatching { store.read()?.phase == TokenPhase.ACTIVE }.getOrDefault(false) }
    var status by remember { mutableStateOf<TokenState?>(initial.getOrNull()) }
    var error by remember { mutableStateOf<CharSequence?>(if (initial.isFailure) message(R.string.nt_request_failed) else null) }
    var busy by remember { mutableStateOf(false) }
    var revision by remember { mutableStateOf(0) }
    var contract by remember { mutableStateOf<String?>(null) }
    var contractAttempted by remember { mutableStateOf(false) }
    var proofOpened by remember { mutableStateOf(false) }
    var resumeRevision by remember { mutableIntStateOf(0) }
    var reconciled by remember { mutableStateOf(false) }
    var confirmDisable by remember { mutableStateOf(false) }
    val challenge = status as? TokenState.Challenge
    var primary by remember(challenge?.verificationKey) { mutableStateOf("") }
    var secondary by remember(challenge?.verificationKey) { mutableStateOf("") }
    var media by remember(challenge?.verificationKey) { mutableStateOf<List<BankTokenMedium>>(emptyList()) }
    var mediaLoaded by remember(challenge?.verificationKey) { mutableStateOf(false) }
    var mediaFailed by remember(challenge?.verificationKey) { mutableStateOf(false) }
    var offlineUnlocked by remember { mutableStateOf(false) }
    var cancelUnlock by remember { mutableStateOf<(() -> Unit)?>(null) }
    var unlockPending by remember { mutableStateOf(false) }
    var code by remember { mutableStateOf<String?>(null) }
    var remaining by remember { mutableStateOf(0) }
    var polling by remember { mutableStateOf(true) }
    var pollingRevision by remember { mutableStateOf(0) }
    DisposableEffect(lifecycle) {
        var paused = false
        val observer = LifecycleEventObserver { _, event ->
            foreground = lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
            if (event == Lifecycle.Event.ON_PAUSE) paused = true
            if (foreground && paused) { polling = true; resumeRevision++; paused = false }
            if (!foreground) { clearTokenClipboard(context); code = null; offlineUnlocked = false; cancelUnlock?.invoke(); cancelUnlock = null; unlockPending = false }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer); cancelUnlock?.invoke(); code = null; offlineUnlocked = false }
    }
    fun request(prepareSms: Boolean = false, action: suspend () -> Unit) {
        if (busy || !foreground) return
        busy = true; revision++; error = null
        scope.launch {
            try { if (prepareSms) smsConsent?.prepare(newRequest = true); action(); status = service?.snapshot() }
            catch (cancelled: CancellationException) { throw cancelled }
            catch (failure: Exception) {
                if (failure is BankApiException && failure.code in setOf("SESSION_EXPIRED", "SESSION_CLOSED", "LOGIN_REQUIRED", "TOKEN_SESSION_CHANGED")) {
                    smsConsent?.close()
                    onSessionFailure?.invoke(failure.displayMessage)
                }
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
    LaunchedEffect(service) {
        val failure = setup.exceptionOrNull() as? BankApiException
        if (failure?.code in setOf("SESSION_EXPIRED", "SESSION_CLOSED", "LOGIN_REQUIRED")) {
            smsConsent?.close()
            onSessionFailure?.invoke(failure!!.displayMessage)
        } else if (signInRequired && !offlineAvailable) onSignIn?.invoke()
    }
    LaunchedEffect(status, foreground) {
        if (status == TokenState.Empty && !contractAttempted && foreground) {
            contractAttempted = true
            request { contract = service!!.contract() }
        }
    }
    fun openProof() {
        proofOpened = true
        try {
            val url = service!!.verificationUrl()
            if (proofLauncher != null) proofLauncher(url) else context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }
        catch (_: Exception) { error = message(R.string.nt_request_failed); revision++ }
    }
    LaunchedEffect(status is TokenState.Proof, foreground) {
        if (foreground && status is TokenState.Proof && (status as TokenState.Proof).canOpen && !proofOpened) openProof()
    }
    // Browser return checks immediately, then checks remain bounded and bank-controlled.
    LaunchedEffect(foreground, polling, pollingRevision, resumeRevision, status is TokenState.Proof) {
        if (!foreground || !polling || status !is TokenState.Proof) return@LaunchedEffect
        if (resumeRevision > 0 && !busy) request(prepareSms = true) { service!!.checkProof() }
        repeat(12) {
            delay(10_000)
            if ((status as? TokenState.Proof)?.keepChecking != true || !foreground) { polling = false; return@LaunchedEffect }
            if (!busy) request(prepareSms = true) { service!!.checkProof() }
        }
        polling = false
    }
    LaunchedEffect(challenge?.verificationKey) {
        val current = challenge ?: return@LaunchedEffect
        if (current.supported && current.type !in setOf("QUESTIONS", "CHALLENGE-QUESTIONS", "SII-TOTP")) request {
            try { media = service!!.media(); mediaLoaded = true }
            catch (failure: Exception) { mediaFailed = true; throw failure }
        }
    }
    val smsVerification = rememberAutomaticBankCode(challenge?.takeIf { it.supported && it.type !in setOf("QUESTIONS", "CHALLENGE-QUESTIONS", "SII-TOTP") }?.verificationKey,
        !busy, media, mediaLoaded, directSms = challenge?.type == "SMS", mediaFailed = mediaFailed,
        purpose = if (challenge?.activation == true) VerificationPurpose.TOKEN_ACTIVATION else VerificationPurpose.EXPLICIT,
        automaticDelivery = challenge?.automaticContinuation != false,
        onSend = { medium, complete -> request {
            try { status = service!!.sendCode(medium); primary = ""; secondary = ""; complete(true) }
            catch (failure: Exception) { complete(false); throw failure }
        } })
    BackHandler(enabled = !busy) { onBack() }
    BankFeedbackHost(busy || unlockPending, message(R.string.nt_loading), error, revision) {
        Surface(color = Ivory, modifier = Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                Page(message(if (status == TokenState.Empty && contract != null) R.string.nt_contract else R.string.token_bsc_title), onBack = { if (!busy) onBack() }) {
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
                            if (contract != null) TokenActivationContract(contract!!, busy,
                                onAgree = { request(prepareSms = true) { status = service!!.enroll(true) } }, onDecline = onBack)
                            else TextButton(onClick = { request { contract = service!!.contract() } }, enabled = !busy,
                                modifier = Modifier.testTag("native-token-retry-contract")) { LocalizedText(message(R.string.nt_contract)) }
                        }
                        is TokenState.Proof -> {
                            LocalizedText(message(R.string.nt_proof), Modifier.testTag("native-token-proof"))
                            current.description?.let { LocalizedText(plainBankText(it), Modifier.testTag("native-token-proof-message")) }
                            if (!polling || !current.keepChecking) LocalizedText(message(R.string.nt_proof_paused), Modifier.testTag("native-token-proof-paused"))
                            if (!current.canOpen) LocalizedText(message(R.string.nt_proof_link_unavailable), Modifier.testTag("native-token-proof-link-unavailable"))
                            if (current.canOpen) LargeButton(message(R.string.nt_open_proof), {
                                openProof()
                            }, Modifier.testTag("native-token-open-proof"), enabled = !busy)
                            LargeButton(message(R.string.nt_check_proof), { polling = true; pollingRevision++; request(prepareSms = true) { status = service!!.checkProof() } },
                                Modifier.testTag("native-token-check-proof"), enabled = !busy)
                        }
                        TokenState.Ready -> LargeButton(message(R.string.nt_confirm), { request(prepareSms = true) { status = service!!.confirm() } }, enabled = !busy)
                        TokenState.Active -> TextButton(onClick = { confirmDisable = true }, enabled = !busy, modifier = Modifier.testTag("native-token-disable")) {
                            LocalizedText(message(R.string.nt_disable))
                        }
                        is TokenState.Challenge -> {
                            LocalizedText(plainText(current.description))
                            current.data.tokenText("__challengeContent")?.let { LocalizedText(plainText(it)) }
                            if (current.contract) {
                                var terms by remember(current.verificationKey) { mutableStateOf<String?>(null) }
                                LaunchedEffect(current.verificationKey) { request { terms = service!!.challengeContractTerms() } }
                                NativeBankContract(terms, busy, onLoad = { request { terms = service!!.challengeContractTerms() } },
                                    onAccept = { request(prepareSms = true) { status = service!!.acceptChallengeContract() } })
                            } else if (current.supported) {
                                if (service!!.canAnswerWithLocalToken()) LargeButton(message(R.string.msg_verify_with_the_bank), {
                                    request { status = service.answerWithLocalToken() }
                                }, enabled = !busy)
                                BankCodeVerificationStatus(smsVerification, media, !busy, "native-token")
                                OutlinedTextField(primary, { smsConsent?.invalidatePendingConsent(); primary = it }, Modifier.fillMaxWidth().testTag("native-token-answer").bankSmsAutofill(smsVerification.attempt,
                                    !busy && !smsVerification.sending && smsVerification.scope == current.verificationKey && !current.combined && smsVerification.selected?.shortName == "SMS", primary,
                                    onConsentFill = { value ->
                                        primary = value
                                        if (smsVerification.allowsAutomatic && current.activation && status === current && !busy) request(prepareSms = true) { status = service!!.answer(value) }
                                    }) { smsConsent?.invalidatePendingConsent(); primary = it },
                                    label = { LocalizedText(message(R.string.msg_bank_code_or_response)) }, visualTransformation = PasswordVisualTransformation(), singleLine = true)
                                if (current.combined) {
                                    current.data.tokenText("__challengeContentExt")?.let { LocalizedText(plainText(it)) }
                                    OutlinedTextField(secondary, { secondary = it }, Modifier.fillMaxWidth().testTag("native-token-answer-extra"),
                                        label = { LocalizedText(message(R.string.msg_bank_token_code)) }, visualTransformation = PasswordVisualTransformation(), singleLine = true)
                                }
                                LargeButton(message(R.string.msg_verify_with_the_bank), { request(prepareSms = true) {
                                    val first = primary; val second = if (current.combined) secondary else first
                                    primary = ""; secondary = ""; status = service!!.answer(first, second)
                                } }, Modifier.testTag("native-token-answer-submit"), enabled = !busy && primary.isNotBlank() && (!current.combined || secondary.isNotBlank()))
                                if (mediaFailed) TextButton(onClick = { request { media = service!!.media(); mediaLoaded = true; mediaFailed = false } }, enabled = !busy) { LocalizedText(message(R.string.bank_verification_method)) }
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
                        TextButton(onClick = { request { status = service!!.clearAfterBankReconciliation(reconciled); reconciled = false; contract = null; contractAttempted = false; proofOpened = false } }, enabled = reconciled && !busy) {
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
    DisposableEffect(context.applicationContext) { onDispose { clearTokenClipboard(context); smsConsent?.close() } }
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
