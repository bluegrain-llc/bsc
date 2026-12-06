package com.santacruz.modern.ui

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.santacruz.modern.R
import com.santacruz.modern.data.Account
import com.santacruz.modern.i18n.*
import com.santacruz.modern.network.*
import kotlinx.coroutines.*

/** No statement or file request occurs until the owner opens this account's statement screen. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LiveStatementsScreen(client: MobileBankClient, account: Account, onBack: () -> Unit,
    destination: StatementDestination? = null, onSessionFailure: ((Exception) -> Unit)? = null) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val output = remember(context, destination) { destination ?: AndroidStatementDestination(context) }
    var checked by remember(account) { mutableStateOf<Set<BankStatementPeriod>>(emptySet()) }
    var pickerOpen by remember { mutableStateOf(false) }
    var pendingSave by remember { mutableStateOf<Pair<BankStatementPeriod, StatementPdfDocument>?>(null) }
    var pendingBatch by remember { mutableStateOf<List<BankStatementPeriod>>(emptyList()) }
    var saving by remember { mutableStateOf(false) }
    var saveOutcome by remember { mutableStateOf<CharSequence?>(null) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var foreground by remember { mutableStateOf(lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) }
    var periods by remember(account) { mutableStateOf<List<BankStatementPeriod>>(emptyList()) }
    var loaded by remember(account) { mutableStateOf(false) }
    var selected by remember(account) { mutableStateOf<BankStatementPeriod?>(null) }
    var document by remember { mutableStateOf<StatementPdfDocument?>(null) }
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    var page by remember { mutableStateOf(0) }
    var zoom by remember { mutableStateOf(1f) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<CharSequence?>(null) }
    var label by remember { mutableStateOf<CharSequence>(message(R.string.st_loading)) }
    var revision by remember { mutableStateOf(0) }
    var requestGeneration by remember { mutableStateOf(0) }
    var pdfJob by remember { mutableStateOf<Job?>(null) }
    fun closeDocument() {
        requestGeneration++; pdfJob?.cancel(); busy = false; bitmap = null
        val previous = document; document = null; selected = null
        previous?.close()
    }
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, _ -> foreground = lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer); pdfJob?.cancel(); document?.close() }
    }
    fun handleFailure(failure: Exception, fallback: CharSequence) {
        if (isSessionFailure(failure)) {
            closeDocument()
            checked = emptySet(); periods = emptyList(); loaded = false
            pendingSave = null; pendingBatch = emptyList()
            saving = false; pickerOpen = false
            if (onSessionFailure != null) { onSessionFailure(failure); return }
        }
        error = if (failure is BankApiException) plainText(failure.displayMessage) else fallback
    }
    fun request(progress: CharSequence, failureMessage: CharSequence? = null, action: suspend () -> Unit) {
        if (busy) return
        busy = true; label = progress; revision++; error = null
        val generation = ++requestGeneration
        pdfJob = scope.launch {
            try { action() }
            catch (cancelled: CancellationException) { throw cancelled }
            catch (failure: Exception) {
                handleFailure(failure, failureMessage ?: message(if (saving) R.string.st_save_failed else R.string.st_download_failed))
            } finally { if (generation == requestGeneration) { busy = false; saving = false } }
        }
    }
    val savePicker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        pickerOpen = false
        val pending = pendingSave; pendingSave = null
        if (uri != null) request(message(R.string.st_saving)) {
            saving = true; saveOutcome = null
            if (pending == null) { withContext(Dispatchers.IO) { output.delete(uri) }; return@request }
            saveStatementDocument(output, uri, { client.validateStatement(account, pending.first) },
                onSaved = { checked = checked - pending.first; saveOutcome = message(R.string.st_saved, 1, 1) }) { stream, validate -> pending.second.writeTo(stream, validate) }
        }
    }
    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { folder ->
        pickerOpen = false
        val batch = pendingBatch; pendingBatch = emptyList()
        if (folder != null && batch.isNotEmpty()) request(message(R.string.st_saving)) {
            saving = true; saveOutcome = null
            var completed = 0
            try {
                // Validate every selection before making the first download or destination file.
                batch.forEach { client.validateStatement(account, it) }
                for ((index, offered) in batch.withIndex()) {
                    label = message(R.string.st_saving_progress, index + 1, batch.size)
                    val bytes = client.statementPdf(account, offered)
                    try {
                        withContext(Dispatchers.IO) {
                            currentCoroutineContext().ensureActive(); client.validateStatement(account, offered)
                            val uri = output.createPdf(folder, statementFileName(account.number, offered.end))
                            saveStatementDocument(output, uri, { client.validateStatement(account, offered) },
                                onSaved = { completed++; checked = checked - offered }) { stream, validate ->
                                var offset = 0
                                while (offset < bytes.size) {
                                    validate()
                                    val count = minOf(64 * 1024, bytes.size - offset)
                                    stream.write(bytes, offset, count); offset += count
                                }
                            }
                        }
                    } finally { bytes.fill(0) }
                }
            } finally { saveOutcome = message(R.string.st_saved, completed, batch.size) }
        }
    }
    fun refresh() { request(message(R.string.st_loading)) {
        periods = emptyList(); checked = emptySet(); saveOutcome = null; loaded = false
        periods = client.statementPeriods(account); loaded = true
    } }
    // Refresh uses the same request job, so clear the prior document outside that job.
    fun loadPeriods() { closeDocument(); refresh() }
    LaunchedEffect(account) { loadPeriods() }
    fun showPage(index: Int) {
        val current = document ?: return
        val period = selected ?: return
        request(message(R.string.st_rendering)) {
            client.validateStatement(account, period)
            val rendered = withContext(Dispatchers.IO) { current.render(index) }
            currentCoroutineContext().ensureActive(); client.validateStatement(account, period)
            bitmap = rendered; page = index; zoom = 1f
        }
    }
    fun download(period: BankStatementPeriod) {
        closeDocument()
        request(message(R.string.st_downloading)) {
            val bytes = client.statementPdf(account, period)
            var created: StatementPdfDocument? = null
            try {
                withContext(Dispatchers.IO) { created = StatementPdfDocument.open(context, bytes) }
                val preview = created!!
                val firstPage = if (preview.canPreview) withContext(Dispatchers.IO) { preview.render(0) } else null
                currentCoroutineContext().ensureActive(); client.validateStatement(account, period)
                document = preview; selected = period; bitmap = firstPage; page = 0; zoom = 1f; created = null
            } finally { bytes.fill(0); created?.close() }
        }
    }
    LaunchedEffect(document, foreground) {
        val period = selected ?: return@LaunchedEffect
        while (document != null) {
            try { client.validateStatement(account, period) }
            catch (failure: BankApiException) {
                closeDocument()
                if (isSessionFailure(failure)) handleFailure(failure, message(R.string.st_refresh_required))
                else error = message(R.string.st_refresh_required)
                revision++; return@LaunchedEffect
            }
            delay(1000)
        }
    }
    fun exportDocument(preview: StatementPdfDocument, period: BankStatementPeriod, open: Boolean) {
        request(message(R.string.document_preparing)) {
            client.validateStatement(account, period)
            var file: java.io.File? = null
            try {
                withContext(Dispatchers.IO) { file = preview.export(context) }
                currentCoroutineContext().ensureActive(); client.validateStatement(account, period)
                if (open) openStatementPdf(context, file!!, statementFileName(account.number, period.end))
                else shareStatementPdf(context, file!!, statementFileName(account.number, period.end))
                file = null
            } finally { file?.delete() }
        }
    }
    BackHandler { if (document != null) { closeDocument(); busy = false } else onBack() }
    BankFeedbackHost(busy && !saving, label, error, revision) {
        Surface(color = Ivory, modifier = Modifier.fillMaxSize()) {
            ForestStatusBar(forestNavigationBar = true)
            Column(Modifier.fillMaxSize().background(BrandSurface).statusBarsPadding().navigationBarsPadding()) {
                TaskHeader(message(R.string.st_title),
                    { if (document != null) { closeDocument(); busy = false } else onBack() },
                    backModifier = Modifier.testTag("statements-back"), titleStyle = MaterialTheme.typography.headlineLarge.copy(fontSize = 24.sp))
                Column(Modifier.fillMaxSize().background(Ivory).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (document == null) LocalizedText(joinedText(accountDisplayName(account), " · •••• ", account.number.takeLast(4), " · ", account.currency.name),
                        style = MaterialTheme.typography.bodySmall, color = Muted)
                saveOutcome?.let { LocalizedText(it, Modifier.testTag("statements-save-result"), style = MaterialTheme.typography.bodyMedium) }
                val preview = document
                val period = selected
                if (preview == null || period == null) {
                    LazyColumn(Modifier.weight(1f).testTag("statements-period-list"), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        item {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(onClick = ::loadPeriods, enabled = !busy && !pickerOpen, modifier = Modifier.testTag("statements-refresh")) { LocalizedText(message(R.string.st_refresh)) }
                                TextButton(onClick = { checked = if (checked.size == periods.count { it.downloadable }) emptySet() else periods.filter { it.downloadable }.toSet() },
                                    enabled = !busy && !pickerOpen && periods.any { it.downloadable }, modifier = Modifier.testTag("statements-select-all")) {
                                    LocalizedText(message(if (checked.isNotEmpty() && checked.size == periods.count { it.downloadable }) R.string.st_clear_selection else R.string.st_select_all))
                                }
                            }

                        }
                        if (loaded && periods.isEmpty()) item { LocalizedText(message(R.string.st_empty), Modifier.testTag("statements-empty")) }
                        itemsIndexed(periods) { index, offered ->
                            Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                                val selectionLabel = localized(message(R.string.st_select_period, displayDate(offered.start.toString()), displayDate(offered.end.toString())))
                                Checkbox(checked = offered in checked, onCheckedChange = { if (it) checked = checked + offered else checked = checked - offered },
                                    enabled = offered.downloadable && !busy && !pickerOpen, modifier = Modifier.testTag("statement-check-$index").semantics { contentDescription = selectionLabel })
                            OutlinedButton(onClick = { download(offered) }, enabled = offered.downloadable && !busy && !pickerOpen,
                                modifier = Modifier.weight(1f).testTag("statement-period-$index"),
                                shape = MaterialTheme.shapes.medium) {
                                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                                    LocalizedIcon(androidx.compose.material.icons.Icons.Default.PictureAsPdf, null, Modifier.size(24.dp))
                                    Column(Modifier.weight(1f)) {
                                    LocalizedText(message(R.string.st_period, displayDate(offered.start.toString()), displayDate(offered.end.toString())))
                                    LocalizedText(message(if (offered.downloadable) R.string.st_open else R.string.st_unavailable), style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                            }
                        }
                        item {
                            LocalizedText(message(R.string.st_privacy), style = MaterialTheme.typography.bodySmall, color = Muted)
                            Button(onClick = {
                                pendingBatch = periods.filter { it in checked }; pickerOpen = true
                                try { folderPicker.launch(null) } catch (_: Exception) { pickerOpen = false; pendingBatch = emptyList(); error = message(R.string.st_save_failed); revision++ }
                            }, enabled = checked.isNotEmpty() && !busy && !pickerOpen, modifier = Modifier.fillMaxWidth().testTag("statements-save-selected")) {
                                LocalizedText(message(R.string.st_save_selected, checked.size))
                            }
                            LocalizedText(message(R.string.st_save_help), style = MaterialTheme.typography.bodySmall, color = Muted)
                        }
                    }
                } else {
                    Surface(color = MaterialTheme.colorScheme.surface, shape = MaterialTheme.shapes.small, border = androidx.compose.foundation.BorderStroke(1.dp, Border)) {
                        Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                            LocalizedIcon(androidx.compose.material.icons.Icons.Default.PictureAsPdf, null, Modifier.size(28.dp))
                            Column(Modifier.weight(1f)) {
                                LocalizedText(message(R.string.st_period, displayDate(period.start.toString()), displayDate(period.end.toString())), style = MaterialTheme.typography.titleSmall)
                                LocalizedText(joinedText(accountDisplayName(account), " · •••• ", account.number.takeLast(4)), style = MaterialTheme.typography.bodySmall, color = Muted)
                            }
                            LocalizedText(android.text.format.Formatter.formatShortFileSize(context, preview.byteCount), style = MaterialTheme.typography.bodySmall, color = Muted)
                        }
                    }
                    if (!preview.canPreview) LocalizedText(message(R.string.st_preview_unavailable), Modifier.testTag("statement-preview-unavailable"))
                    BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().border(1.dp, Border, MaterialTheme.shapes.small).clipToBounds().background(MaterialTheme.colorScheme.surface).testTag("statement-viewer")) {
                        val width = maxWidth
                        val rendered = bitmap
                        if (foreground && rendered != null) Box(Modifier.fillMaxSize().horizontalScroll(rememberScrollState()).verticalScroll(rememberScrollState())) {
                            Image(rendered.asImageBitmap(), message(R.string.st_page, page + 1, preview.pageCount).resolve(context),
                                Modifier.width(width * zoom).aspectRatio(rendered.width.toFloat() / rendered.height).testTag("statement-image"))
                        }
                    }
                    if (preview.canPreview) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        if (preview.pageCount > 1) IconButton(onClick = { showPage(page - 1) }, enabled = page > 0 && !busy,
                            modifier = Modifier.size(48.dp).testTag("statement-previous")) {
                            LocalizedIcon(Icons.AutoMirrored.Outlined.ArrowBack, message(R.string.st_previous))
                        }
                        LocalizedText(message(R.string.st_page, page + 1, preview.pageCount),
                            Modifier.weight(1f).padding(vertical = 12.dp).testTag("statement-page"),
                            style = MaterialTheme.typography.bodySmall, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                        if (preview.pageCount > 1) IconButton(onClick = { showPage(page + 1) }, enabled = page + 1 < preview.pageCount && !busy,
                            modifier = Modifier.size(48.dp).testTag("statement-next")) {
                            LocalizedIcon(Icons.AutoMirrored.Outlined.ArrowForward, message(R.string.st_next))
                        }
                        FilledTonalIconButton(onClick = { zoom = (zoom - .5f).coerceAtLeast(1f) }, enabled = zoom > 1f && !busy,
                            modifier = Modifier.size(48.dp)) { LocalizedIcon(Icons.Outlined.Remove, message(R.string.st_zoom_out)) }
                        FilledTonalIconButton(onClick = { zoom = (zoom + .5f).coerceAtMost(3f) }, enabled = zoom < 3f && !busy,
                            modifier = Modifier.size(48.dp).testTag("statement-zoom")) { LocalizedIcon(Icons.Outlined.Add, message(R.string.st_zoom_in)) }
                    }
                    DocumentActions("statement", !busy && !pickerOpen && foreground,
                        onShare = { exportDocument(preview, period, open = false) },
                        onPrint = { request(message(R.string.document_preparing), message(R.string.document_print_failed)) {
                            client.validateStatement(account, period)
                            val bytes = withContext(Dispatchers.IO) { preview.printBytes() }
                            currentCoroutineContext().ensureActive(); client.validateStatement(account, period)
                            printReceiptPdf(context, bytes, preview.pageCount.takeIf { it > 0 } ?: android.print.PrintDocumentInfo.PAGE_COUNT_UNKNOWN,
                                statementFileName(account.number, period.end), failureMessage = message(R.string.document_print_failed).resolve(context)) { client.validateStatement(account, period) }
                        } },
                        onDownload = {
                            pendingSave = period to preview; pickerOpen = true
                            try { savePicker.launch(statementFileName(account.number, period.end)) }
                            catch (_: Exception) { pendingSave = null; pickerOpen = false; error = message(R.string.st_save_failed); revision++ }
                        }, onOpen = { exportDocument(preview, period, open = true) })

                }
            }
        }
    }
    if (saving && busy) AlertDialog(onDismissRequest = {}, title = { LocalizedText(message(R.string.st_saving)) },
        text = { Column(verticalArrangement = Arrangement.spacedBy(12.dp)) { CircularProgressIndicator(); LocalizedText(label) } },
        confirmButton = { TextButton(onClick = { pdfJob?.cancel() }, modifier = Modifier.testTag("statements-cancel-save")) { LocalizedText(message(R.string.msg_cancel)) } })

    }
}
