package com.santacruz.modern.ui

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.android.gms.auth.api.phone.SmsRetriever
import com.google.android.gms.common.api.CommonStatusCodes
import com.google.android.gms.common.api.Status
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

private const val PENDING_CONSENT_MILLIS = 30_000L

/** One active, ephemeral field. No inbox, retained message, or background verification. */
internal class SmsConsentSession(val context: Context, private val startListener: (suspend () -> Unit)? = null) {
    var enabled by mutableStateOf(false)
    var listening = false
    var target by mutableStateOf<Any?>(null)
    var fill: ((String) -> Unit)? = null
    var pendingTarget: Any? = null
    var requestingConsent = false
    var pendingConsent by mutableStateOf<Intent?>(null); private set
    private var pendingField: Any? = null
    private var pendingAt = 0L
    internal var generation = 0; private set
    private var consumedTarget: Any? = null
    fun queueConsent(intent: Intent, now: Long = android.os.SystemClock.elapsedRealtime()) {
        if (!enabled || requestingConsent || (target != null && target === consumedTarget)) return
        pendingField = target
        pendingAt = now
        pendingConsent = intent
    }
    fun takePendingConsent(now: Long = android.os.SystemClock.elapsedRealtime()): Intent? {
        val intent = pendingConsent ?: return null
        if (!enabled || now - pendingAt !in 0L..PENDING_CONSENT_MILLIS) { clearPendingConsent(); return null }
        val field = target ?: return null
        // An early message may wait for its first field. A message for a replaced field is stale.
        if (pendingField != null && pendingField !== field) {
            pendingConsent = null; pendingField = null; return null
        }
        pendingConsent = null; pendingField = null; pendingTarget = field; requestingConsent = true
        return intent
    }
    fun expirePendingConsent(now: Long = android.os.SystemClock.elapsedRealtime()) { if (pendingConsent != null && now - pendingAt >= PENDING_CONSENT_MILLIS) clearPendingConsent() }
    private fun clearPendingConsent() { pendingConsent = null; pendingField = null }
    fun invalidatePendingConsent() { generation++; clearPendingConsent(); pendingTarget = null; consumedTarget = null }
    suspend fun prepare(newRequest: Boolean = false) {
        if (newRequest) invalidatePendingConsent()
        if (!enabled || listening || requestingConsent) return
        val expected = generation
        if (startListener != null) {
            try { startListener.invoke(); if (expected == generation && enabled) listening = true }
            catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
            catch (_: Exception) { /* Manual entry remains available. */ }
            return
        }
        withTimeoutOrNull(2_000) {
            suspendCancellableCoroutine<Unit> { continuation ->
                try { SmsRetriever.getClient(context).startSmsUserConsent(null)
                    .addOnSuccessListener { if (continuation.isActive) { if (expected == generation && enabled) listening = true; continuation.resume(Unit) } }
                    .addOnFailureListener { if (continuation.isActive) continuation.resume(Unit) }
                } catch (_: Exception) { if (continuation.isActive) continuation.resume(Unit) }
            }
        }
    }
    fun clear() { target = null; fill = null; pendingTarget = null }
    fun close() { clear(); invalidatePendingConsent(); listening = false }
    fun receive(message: String?) {
        val expected = pendingTarget
        pendingTarget = null; requestingConsent = false; listening = false
        if (!enabled || expected == null || expected !== target || expected === consumedTarget) return
        consumedTarget = expected
        extractSmsCode(message)?.let { fill?.invoke(it) }
    }
}

/** Ambiguous messages stay manual; never log or retain message text. */
internal fun extractSmsCode(message: String?): String? = message?.let {
    com.santacruz.modern.data.BankSmsCode.extract("", it)
}
internal val LocalSmsConsent = staticCompositionLocalOf<SmsConsentSession?> { null }

@Composable
internal fun SmsConsentProvider(content: @Composable () -> Unit) {
    if (LocalSmsConsent.current != null) { content(); return }
    val registry = androidx.activity.compose.LocalActivityResultRegistryOwner.current ?: generateSequence(androidx.compose.ui.platform.LocalView.current.context) {
        (it as? android.content.ContextWrapper)?.baseContext
    }.filterIsInstance<androidx.activity.result.ActivityResultRegistryOwner>().firstOrNull()
    if (registry == null) { content(); return }
    CompositionLocalProvider(androidx.activity.compose.LocalActivityResultRegistryOwner provides registry) { SmsConsentHost(content) }
}

@Composable
private fun SmsConsentHost(content: @Composable () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current.applicationContext
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val settings = remember(context) { SmsAccessSettings(context) }
    val session = remember(context) { SmsConsentSession(context) }
    var revision by remember { mutableIntStateOf(0) }
    var foreground by remember { mutableStateOf(lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) }
    session.enabled = remember(revision) { settings.assistanceEnabled() }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) session.receive(result.data?.getStringExtra(SmsRetriever.EXTRA_SMS_MESSAGE))
        else session.receive(null)
    }
    DisposableEffect(context, lifecycle) {
        val preferenceListener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> revision++ }
        settings.observe(preferenceListener)
        val lifecycleObserver = androidx.lifecycle.LifecycleEventObserver { _, _ -> foreground = lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) }
        lifecycle.addObserver(lifecycleObserver)
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                if (intent.action != SmsRetriever.SMS_RETRIEVED_ACTION) return
                @Suppress("DEPRECATION") val status = intent.getParcelableExtra<Status>(SmsRetriever.EXTRA_STATUS)
                val wasListening = session.listening
                session.listening = false
                if (!wasListening || status?.statusCode != CommonStatusCodes.SUCCESS || !session.enabled || session.requestingConsent) return
                @Suppress("DEPRECATION") val consent = intent.getParcelableExtra<Intent>(SmsRetriever.EXTRA_CONSENT_INTENT) ?: return
                session.queueConsent(consent)
            }
        }
        ContextCompat.registerReceiver(context, receiver, IntentFilter(SmsRetriever.SMS_RETRIEVED_ACTION), SmsRetriever.SEND_PERMISSION,
            null, ContextCompat.RECEIVER_EXPORTED)
        onDispose { context.unregisterReceiver(receiver); settings.stopObserving(preferenceListener); lifecycle.removeObserver(lifecycleObserver); session.enabled = false; session.close() }
    }
    LaunchedEffect(session.enabled) { if (!session.enabled) session.close() }
    LaunchedEffect(session.pendingConsent) {
        if (session.pendingConsent != null) { kotlinx.coroutines.delay(PENDING_CONSENT_MILLIS); session.expirePendingConsent() }
    }
    LaunchedEffect(session.pendingConsent, session.target, foreground, session.enabled) {
        if (session.enabled && foreground) session.takePendingConsent()?.let { consent ->
            try { launcher.launch(consent) } catch (_: Exception) { session.receive(null) }
        }
    }
    CompositionLocalProvider(LocalSmsConsent provides session, content = content)
}
