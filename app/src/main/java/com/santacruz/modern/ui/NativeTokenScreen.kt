package com.santacruz.modern.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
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
import kotlinx.coroutines.launch

internal val LocalNativeTokenAction = staticCompositionLocalOf<(() -> Unit)?> { null }
internal val LocalTokenProofLauncher = staticCompositionLocalOf<((String) -> Unit)?> { null }

/** Enrollment has a clear completion state; existing tokens are managed only from Settings. */
@Composable
fun NativeTokenScreen(client: MobileBankClient?, onBack: () -> Unit,
    store: TokenStore = rememberTokenStore(),
    management: Boolean = false,
    onSignIn: (() -> Unit)? = null,
    onSessionFailure: ((CharSequence) -> Unit)? = null) {
    val context = LocalContext.current
    val smsConsent = LocalSmsConsent.current
    val proofLauncher = LocalTokenProofLauncher.current
    val scope = rememberCoroutineScope()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var foreground by remember { mutableStateOf(lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) }
    val setup = remember(client) { runCatching { client?.let { LiveTokenService(it, store) } } }
    val service = setup.getOrNull()
    val signedIn = client?.hasTrustedSession() == true
    val signInRequired = client != null && !signedIn && (setup.exceptionOrNull() as? BankApiException)?.code in setOf("TOKEN_LOGIN_REQUIRED", "SESSION_EXPIRED", "SESSION_CLOSED", "LOGIN_REQUIRED")
    val initial = remember(service) { runCatching { service?.snapshot() } }
    val localActive = remember(store) { tokenPresence(store::read) == TokenPresence.ACTIVE }
    var status by remember { mutableStateOf<TokenState?>(initial.getOrNull()) }
    var error by remember { mutableStateOf<CharSequence?>(if (initial.isFailure) message(R.string.nt_request_failed) else null) }
    var busy by remember { mutableStateOf(false) }
    var revision by remember { mutableStateOf(0) }
    var contract by remember { mutableStateOf<String?>(null) }
    var contractAttempted by remember { mutableStateOf(false) }
    var proofOpened by remember { mutableStateOf(false) }
    var resumeRevision by remember { mutableIntStateOf(0) }
    var confirmDisable by remember { mutableStateOf(false) }
    var revoking by remember { mutableStateOf(false) }
    var revoked by remember { mutableStateOf(false) }
    val challenge = status as? TokenState.Challenge
    var primary by remember(challenge?.verificationKey) { mutableStateOf("") }
    var secondary by remember(challenge?.verificationKey) { mutableStateOf("") }
    var media by remember(challenge?.verificationKey) { mutableStateOf<List<BankTokenMedium>>(emptyList()) }
    var mediaLoaded by remember(challenge?.verificationKey) { mutableStateOf(false) }
    var mediaFailed by remember(challenge?.verificationKey) { mutableStateOf(false) }
    var polling by remember { mutableStateOf(true) }
    var pollingRevision by remember { mutableStateOf(0) }
    DisposableEffect(lifecycle) {
        var paused = false
        val observer = LifecycleEventObserver { _, event ->
            foreground = lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
            if (event == Lifecycle.Event.ON_PAUSE) paused = true
            if (foreground && paused) { polling = true; resumeRevision++; paused = false }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    fun request(prepareSms: Boolean = false, action: suspend () -> Unit) {
        if (busy || !foreground) return
        busy = true; revision++; error = null
        scope.launch {
            try {
                if (prepareSms) smsConsent?.prepare(newRequest = true)
                action(); status = service?.snapshot()
                if (revoking && status == TokenState.Empty) revoked = true
            }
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
    LaunchedEffect(service) {
        val failure = setup.exceptionOrNull() as? BankApiException
        if (failure?.code in setOf("SESSION_EXPIRED", "SESSION_CLOSED", "LOGIN_REQUIRED")) {
            smsConsent?.close()
            onSessionFailure?.invoke(failure!!.displayMessage)
        } else if (signInRequired && !localActive) onSignIn?.invoke()
    }
    LaunchedEffect(status, foreground) {
        if (status in setOf(TokenState.Empty, TokenState.Restartable) && !management && !contractAttempted && foreground) {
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
        if ((resumeRevision > 0 || initial.getOrNull() is TokenState.Proof) && !busy) request(prepareSms = true) { service!!.checkProof() }
        repeat(12) {
            delay(10_000)
            if ((status as? TokenState.Proof)?.keepChecking != true || !foreground) { polling = false; return@LaunchedEffect }
            if (!busy) request(prepareSms = true) { service!!.checkProof() }
        }
        polling = false
    }
    LaunchedEffect(challenge?.verificationKey, foreground, busy) {
        if (!foreground || busy || mediaLoaded || mediaFailed) return@LaunchedEffect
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
    var revokePrompted by remember { mutableStateOf(false) }
    LaunchedEffect(status, management) {
        if (management && status == TokenState.Active && !revokePrompted) {
            revokePrompted = true
            confirmDisable = true
        }
    }
    BackHandler(enabled = !busy) { onBack() }
    BankFeedbackHost(busy, message(R.string.nt_loading), error, revision) {
        Surface(color = Ivory, modifier = Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                Page(message(when {
                    status in setOf(TokenState.Empty, TokenState.Restartable) && contract != null -> R.string.nt_contract
                    status in setOf(TokenState.Unknown, TokenState.ConfirmationPending, TokenState.BankEnrolled, TokenState.RecoveryLogin) -> R.string.nt_state_uncertain
                    else -> R.string.token_bsc_title
                }), onBack = { if (!busy) onBack() }) {
                    if (status == TokenState.Restartable) LocalizedText(message(R.string.nt_bank_no_enrollment), Modifier.testTag("native-token-bank-not-enrolled"))
                    if (status == TokenState.Empty && !management) LocalizedText(message(R.string.nt_intro))
                    if (service == null) {
                        if (signedIn) LocalizedText(message(R.string.nt_unsupported), Modifier.testTag("native-token-ineligible"))
                        else if (localActive) {
                            LocalizedText(message(R.string.nt_active), Modifier.testTag("native-token-active"), style = MaterialTheme.typography.titleLarge, color = Forest)
                        } else LocalizedText(message(R.string.nt_signin))
                        if (onSignIn != null && !signedIn) LargeButton(message(if (localActive) R.string.nt_signin_revoke else R.string.nt_signin_action), onSignIn,
                            Modifier.testTag("native-token-signin"))
                    }
                    when (val current = status) {
                        TokenState.Empty, TokenState.Restartable -> {
                            if (management) {
                                LocalizedText(message(if (revoked) R.string.nt_revoked else R.string.nt_not_active),
                                    Modifier.testTag(if (revoked) "native-token-revoked" else "native-token-inactive"), style = MaterialTheme.typography.titleLarge)
                                LargeButton(message(R.string.nt_done), onBack, Modifier.testTag("native-token-done"))
                            } else if (contract != null) TokenActivationContract(contract!!, busy,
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
                        TokenState.Active -> {
                            LocalizedIcon(androidx.compose.material.icons.Icons.Default.CheckCircle, null,
                                modifier = Modifier.size(48.dp), tint = Forest)
                            LocalizedText(message(if (management) R.string.nt_active else R.string.nt_activation_complete),
                                Modifier.testTag("native-token-active"), style = MaterialTheme.typography.titleLarge, color = Forest)
                            if (!management) LocalizedText(message(R.string.nt_automatic))
                            if (management) TextButton(onClick = { confirmDisable = true }, enabled = !busy, modifier = Modifier.heightIn(min = 48.dp).testTag("native-token-disable")) {
                                LocalizedText(message(R.string.nt_disable), color = MaterialTheme.colorScheme.error)
                            } else LargeButton(message(R.string.nt_done), onBack, Modifier.testTag("native-token-done"))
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
                                CompositionLocalProvider(LocalTokenPresence provides TokenPresence.CHECKING) {
                                    BankCodeVerificationStatus(smsVerification, media, !busy, "native-token", autoSubmit = current.activation && !current.combined && smsVerification.allowsAutomatic)
                                }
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
                        TokenState.Unknown, TokenState.RecoveryLogin, TokenState.BankEnrolled, TokenState.ConfirmationPending -> {
                            LocalizedText(message(when (current) {
                                TokenState.RecoveryLogin -> R.string.nt_recovery_login
                                TokenState.BankEnrolled -> R.string.nt_recovery_bank_linked
                                TokenState.ConfirmationPending -> R.string.nt_recovery_confirm
                                else -> R.string.nt_unknown
                            }), Modifier.testTag("native-token-unknown"))
                            if (current == TokenState.ConfirmationPending) LargeButton(message(R.string.nt_confirm), {
                                request(prepareSms = true) { status = service!!.resumeConfirmation() }
                            }, Modifier.testTag("native-token-resume-confirm"), enabled = !busy)
                            LargeButton(message(R.string.nt_done), onBack, Modifier.testTag("native-token-done"), enabled = !busy)
                        }
                        TokenState.DifferentOwner -> LocalizedText(message(R.string.nt_wrong_owner))
                        null -> Unit
                    }
                }
            }
        }
    }
    if (confirmDisable) AlertDialog(onDismissRequest = { confirmDisable = false }, title = { LocalizedText(message(R.string.nt_disable)) },
        text = { LocalizedText(message(R.string.nt_disable_confirm)) },
        confirmButton = { TextButton(onClick = { confirmDisable = false; request { revoking = true; status = service!!.disable() } }, modifier = Modifier.testTag("native-token-disable-confirm")) { LocalizedText(message(R.string.nt_disable)) } },
        dismissButton = { TextButton(onClick = { confirmDisable = false }) { LocalizedText(message(R.string.msg_cancel)) } })
    DisposableEffect(context.applicationContext) { onDispose { smsConsent?.close() } }
}

@Composable private fun rememberTokenStore(): TokenStore {
    val context = LocalContext.current.applicationContext
    return remember(context) { EncryptedTokenStore(context) }
}
