package com.santacruz.modern.ui

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import android.provider.DocumentsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.santacruz.modern.R
import com.santacruz.modern.i18n.message
import kotlinx.coroutines.*

/** Retains only the explicitly requested export, never the banking session. */
class RecipientQrSaveModel(application: Application) : AndroidViewModel(application) {
    var pending by mutableStateOf<Bitmap?>(null)
        private set
    var saving by mutableStateOf(false)
        private set
    var saved by mutableStateOf(false)
    var savedAccountId by mutableStateOf<String?>(null)
        private set
    var error by mutableStateOf<CharSequence?>(null)
    private var pendingAccountId: String? = null
    private val resolver = application.contentResolver

    fun prepare(card: Bitmap, accountId: String? = null) { cancelPending(); pending = card; pendingAccountId = accountId; saved = false; error = null }
    fun cancelPending() { pending?.recycle(); pending = null; pendingAccountId = null }
    fun result(uri: Uri?) {
        val card = pending
        val accountId = pendingAccountId
        pending = null
        pendingAccountId = null
        if (uri == null) { card?.recycle(); return }
        saving = true
        // Enter cleanup before dispatch, including cancellation during Activity finish.
        viewModelScope.launch(start = CoroutineStart.UNDISPATCHED) {
            try {
                withContext(Dispatchers.IO) {
                    check(card != null)
                    resolver.openOutputStream(uri, "wt").use { stream ->
                        check(stream != null && card.compress(Bitmap.CompressFormat.PNG, 100, stream))
                    }
                    ensureActive()
                }
                savedAccountId = accountId
                saved = true
            } catch (failure: Exception) {
                withContext(NonCancellable + Dispatchers.IO) {
                    runCatching { DocumentsContract.deleteDocument(resolver, uri) }
                }
                if (failure is CancellationException) throw failure
                error = message(R.string.qr_save_failed)
            } finally { card?.recycle(); saving = false }
        }
    }
    override fun onCleared() { cancelPending() }
}

internal class RecipientQrSaver(val state: RecipientQrSaveModel, val picker: ActivityResultLauncher<String>)
internal val LocalRecipientQrSaver = staticCompositionLocalOf<RecipientQrSaver?> { null }

@Composable
internal fun rememberRecipientQrSaver(): RecipientQrSaver {
    val state: RecipientQrSaveModel = viewModel()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png"), state::result)
    return remember(state, picker) { RecipientQrSaver(state, picker) }
}

/** Keep result registration mounted even if recreation closes private banking UI. */
@Composable
fun RecipientQrSaveHost(content: @Composable () -> Unit) {
    val saver = rememberRecipientQrSaver()
    CompositionLocalProvider(LocalRecipientQrSaver provides saver) { content() }
    BankFeedbackHost(false, "", saver.state.error, 0, onErrorAcknowledged = { saver.state.error = null }) {}
}
