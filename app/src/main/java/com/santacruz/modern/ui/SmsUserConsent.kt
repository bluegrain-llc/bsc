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

/** One active, ephemeral field. No inbox, retained message, or background verification. */
internal class SmsConsentSession(val context: Context, private val startListener: (suspend () -> Unit)? = null) {
    var enabled = false
    var listening = false
    var target: Any? = null
    var fill: ((String) -> Unit)? = null
    var pendingTarget: Any? = null
    var requestingConsent = false
    suspend fun prepare() {
        if (!enabled || listening || requestingConsent) return
        if (startListener != null) { startListener.invoke(); listening = true; return }
        withTimeoutOrNull(2_000) {
            suspendCancellableCoroutine<Unit> { continuation ->
                SmsRetriever.getClient(context).startSmsUserConsent(null)
                    .addOnSuccessListener { if (continuation.isActive) { listening = true; continuation.resume(Unit) } }
                    .addOnFailureListener { if (continuation.isActive) continuation.resume(Unit) }
            }
        }
    }
    fun clear() { target = null; fill = null; pendingTarget = null }
    fun receive(message: String?) {
        val expected = pendingTarget
        pendingTarget = null; requestingConsent = false; listening = false
        if (!enabled || expected == null || expected !== target) return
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
    val context = androidx.compose.ui.platform.LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val settings = remember(context) { SmsAccessSettings(context) }
    val session = remember(context) { SmsConsentSession(context) }
    var revision by remember { mutableIntStateOf(0) }
    session.enabled = remember(revision) { settings.assistanceEnabled() }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) session.receive(result.data?.getStringExtra(SmsRetriever.EXTRA_SMS_MESSAGE))
        else session.receive(null)
    }
    DisposableEffect(context, lifecycle) {
        val preferenceListener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> revision++ }
        settings.observe(preferenceListener)
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                if (intent.action != SmsRetriever.SMS_RETRIEVED_ACTION) return
                @Suppress("DEPRECATION") val status = intent.getParcelableExtra<Status>(SmsRetriever.EXTRA_STATUS)
                session.listening = false
                if (status?.statusCode != CommonStatusCodes.SUCCESS || !session.enabled || session.target == null || session.requestingConsent ||
                    !lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) return
                @Suppress("DEPRECATION") val consent = intent.getParcelableExtra<Intent>(SmsRetriever.EXTRA_CONSENT_INTENT) ?: return
                session.pendingTarget = session.target
                session.requestingConsent = true
                try { launcher.launch(consent) } catch (_: Exception) { session.receive(null) }
            }
        }
        ContextCompat.registerReceiver(context, receiver, IntentFilter(SmsRetriever.SMS_RETRIEVED_ACTION), SmsRetriever.SEND_PERMISSION,
            null, ContextCompat.RECEIVER_EXPORTED)
        onDispose { context.unregisterReceiver(receiver); settings.stopObserving(preferenceListener); session.enabled = false; session.clear() }
    }
    LaunchedEffect(session.enabled) { if (session.enabled) session.prepare() else session.clear() }
    CompositionLocalProvider(LocalSmsConsent provides session, content = content)
}
