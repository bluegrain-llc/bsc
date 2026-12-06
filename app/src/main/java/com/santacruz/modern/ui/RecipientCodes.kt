package com.santacruz.modern.ui

import com.santacruz.modern.R
import com.santacruz.modern.i18n.*
import android.content.ClipData
import android.content.Intent
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Close
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.core.content.FileProvider
import androidx.print.PrintHelper
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.android.gms.common.moduleinstall.InstallStatusListener
import com.google.android.gms.common.moduleinstall.ModuleInstall
import com.google.android.gms.common.moduleinstall.ModuleInstallRequest
import com.google.android.gms.common.moduleinstall.ModuleInstallStatusUpdate.InstallState
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.santacruz.modern.data.*
import java.io.File
import java.util.UUID

fun interface RecipientScanner {
    fun scan(onRead: (String) -> Unit, onCancelled: () -> Unit, onError: (CharSequence) -> Unit)
    fun cancel() {}
}

/** Download the on-device scanner before opening it; disposal cannot open a late camera UI. */
class GoogleRecipientScanner(context: android.content.Context) : RecipientScanner {
    private val scanner = GmsBarcodeScanning.getClient(context, GmsBarcodeScannerOptions.Builder().enableAutoZoom().build())
    private val modules = ModuleInstall.getClient(context)
    private val handler = Handler(Looper.getMainLooper())
    private var generation = 0
    private var listener: InstallStatusListener? = null
    private var timeout: Runnable? = null
    override fun cancel() {
        generation++
        timeout?.let(handler::removeCallbacks); timeout = null
        listener?.let { runCatching { modules.unregisterListener(it) } }; listener = null
    }
    override fun scan(onRead: (String) -> Unit, onCancelled: () -> Unit, onError: (CharSequence) -> Unit) {
        cancel()
        val current = generation
        var cameraStarted = false
        fun finish(action: () -> Unit) { if (generation == current) { cancel(); action() } }
        fun failed() = finish { onError(message(R.string.msg_failed_to_prepare_scanner_please_check_the_internet_and)) }
        fun openCamera() {
            if (generation != current || cameraStarted) return
            cameraStarted = true
            timeout?.let(handler::removeCallbacks); timeout = null
            listener?.let { runCatching { modules.unregisterListener(it) } }; listener = null
            runCatching {
                scanner.startScan()
                    .addOnSuccessListener { barcode -> finish {
                        barcode.rawValue?.let(onRead) ?: onError(message(R.string.msg_the_content_of_the_code_could_not_be_read))
                    } }
                    .addOnCanceledListener { finish(onCancelled) }
                    .addOnFailureListener { finish { onError(message(R.string.msg_failed_to_open_scanner_camera_please_try_again_or)) } }
            }.onFailure { failed() }
        }
        timeout = Runnable { failed() }.also { handler.postDelayed(it, 40_000) }
        runCatching {
            modules.areModulesAvailable(scanner).addOnSuccessListener { available ->
                if (generation != current) return@addOnSuccessListener
                if (available.areModulesAvailable()) openCamera()
                else {
                    val status = InstallStatusListener { update ->
                        if (generation == current) when (update.installState) {
                            InstallState.STATE_COMPLETED -> openCamera()
                            InstallState.STATE_FAILED, InstallState.STATE_CANCELED -> failed()
                        }
                    }
                    listener = status
                    runCatching {
                        modules.installModules(ModuleInstallRequest.newBuilder().addApi(scanner).setListener(status).build())
                            .addOnSuccessListener { if (it.areModulesAlreadyInstalled()) openCamera() }
                            .addOnFailureListener { failed() }
                    }.onFailure { failed() }
                }
            }.addOnFailureListener { failed() }
        }.onFailure { failed() }
    }
}

@Composable
fun RecipientScanScreen(demoMode: Boolean, onBack: () -> Unit, onRecipient: (ScannedRecipient) -> Unit,
    scannerFactory: ((android.content.Context) -> RecipientScanner)? = null, forTransfer: Boolean = false) {
    val context = LocalContext.current
    val scanner = remember(context, scannerFactory) {
        scannerFactory?.invoke(context) ?: GoogleRecipientScanner(context)
    }
    var active by remember(scanner) { mutableStateOf(true) }
    DisposableEffect(scanner) { onDispose { active = false; scanner.cancel() } }
    var raw by remember { mutableStateOf("") }
    var candidate by remember { mutableStateOf<ScannedRecipient?>(null) }
    var kind by remember { mutableStateOf<String?>(null) }
    var currency by remember { mutableStateOf("") }
    var bankName by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<CharSequence?>(null) }
    var scanning by remember(scanner) { mutableStateOf(false) }
    var manualEntry by remember { mutableStateOf(false) }
    fun read(code: String) {
        if (!active) return
        scanning = false
        runCatching { PaymentRecipientCode.decode(code, demoMode) }.onSuccess {
            candidate = it; raw = ""; kind = it.kind?.name; currency = it.currency?.name ?: ""; bankName = it.bankName; error = null
        }.onFailure { error = it.displayMessage ?: message(R.string.msg_unsupported_code) }
    }
    fun startScan() {
        if (!active || scanning) return
        scanning = true; error = null
        scanner.scan(::read,
            { if (active) scanning = false },
            { if (active) { scanning = false; manualEntry = true; error = it } })
    }
    LaunchedEffect(scanner) { startScan() }
    BackHandler { scanner.cancel(); onBack() }
    Page(if (candidate == null) message(R.string.msg_scan_qr) else message(R.string.msg_review_recipient), if (demoMode) message(R.string.msg_test_mode) else null, onBack) {
        val recipient = candidate
        if (recipient == null) {
            LocalizedText(message(R.string.msg_point_to_the_qr_or_barcode_of_the_account), color = Muted)
            LargeButton(if (scanning) message(R.string.msg_opening_camera) else message(R.string.msg_open_camera), ::startScan,
                Modifier.testTag("recipient-scan-camera"), enabled = !scanning)
            if (!manualEntry) TextButton(onClick = { manualEntry = true },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("recipient-scan-manual")) { LocalizedText(message(R.string.msg_enter_code_manually)) }
            if (manualEntry) {
                OutlinedTextField(raw, { raw = it; error = null }, Modifier.fillMaxWidth().testTag("recipient-scan-text"),
                    label = { LocalizedText(message(R.string.msg_account_code_or_number)) }, minLines = 2, maxLines = 5)
                LargeButton(message(R.string.msg_continue), { read(raw) }, Modifier.testTag("recipient-scan-read"), enabled = raw.isNotBlank() && !scanning)
            }
        } else {
            LocalizedText(message(if (forTransfer) R.string.home_scan_transfer_hint else R.string.msg_confirm_the_account_we_will_validate_it_in_beneficiaries), color = Muted)
            DetailLine(message(R.string.msg_destination_account), recipient.accountNumber)
            if (recipient.holder.isNotBlank()) DetailLine(message(R.string.msg_name), bankDisplayLabel(recipient.holder, recipient.accountNumber))
            recipient.payment?.let { request ->
                DetailLine(message(R.string.qr_service), bankDisplayLabel(request.service))
                DetailLine(message(R.string.msg_amount), Money.format(request.amountMinor, recipient.currency))
                LocalizedText(message(R.string.qr_payment_review), color = Muted)
            }
            ChoiceField(message(R.string.msg_bank), kind ?: "", listOf("SAME_BANK" to "Banco Santa Cruz", "OTHER_BANK" to message(R.string.msg_another_dominican_bank)), {
                if (it == "OTHER_BANK" && kind == "SAME_BANK") bankName = ""
                kind = it
            })
            if (kind == "OTHER_BANK") OutlinedTextField(bankName, { bankName = it }, Modifier.fillMaxWidth(),
                label = { LocalizedText(message(R.string.msg_bank_name_optional)) }, singleLine = true)
            if (recipient.payment != null) DetailLine(message(R.string.msg_currency), currency)
            else ChoiceField(message(R.string.msg_currency), currency, listOf("DOP" to message(R.string.msg_dominican_pesos_dop), "USD" to message(R.string.msg_us_dollars_usd)), { currency = it })
            LargeButton(message(if (forTransfer) R.string.home_continue_transfer else R.string.msg_continue_to_beneficiaries), {
                onRecipient(ScannedRecipient(recipient.accountNumber, BeneficiaryKind.valueOf(kind!!),
                    if (kind == "SAME_BANK") "Banco Santa Cruz" else bankName.trim(), Currency.valueOf(currency), recipient.holder, demoMode, recipient.payment))
            }, Modifier.testTag("recipient-scan-continue"), enabled = kind != null && currency.isNotBlank())
            TextButton(onClick = { candidate = null; error = null; startScan() }, modifier = Modifier.heightIn(min = 48.dp)) { LocalizedText(message(R.string.msg_scan_another_code)) }
        }
        ErrorBanner(error)
    }
}

@Composable
fun RecipientShareScreen(account: Account, demoMode: Boolean, onBack: () -> Unit, initialHolder: String = "",
    accountOnly: Boolean = false, sheetMode: Boolean = false) {
    val context = LocalContext.current
    var holder by remember { mutableStateOf(initialHolder) }
    var error by remember { mutableStateOf<CharSequence?>(null) }
    var paymentMode by remember(account) { mutableStateOf(false) }
    var service by remember(account) { mutableStateOf("") }
    var amount by remember(account) { mutableStateOf("") }
    val request = remember(service, amount, paymentMode) {
        if (!paymentMode) Result.success(null) else runCatching { RecipientPaymentRequest(service.trim(), Money.parseMinor(amount)) }
    }
    val encoded = remember(account.number, account.currency, demoMode, holder, request) {
        runCatching { PaymentRecipientCode.encode(ScannedRecipient(account.number, BeneficiaryKind.SAME_BANK,
            "Banco Santa Cruz", account.currency, holder, demoMode, request.getOrThrow())) }
    }
    val bitmap = remember(encoded) { encoded.getOrNull()?.let(::recipientQrBitmap) }
    val saver = LocalRecipientQrSaver.current ?: rememberRecipientQrSaver()
    fun cardLines() = buildList {
        add(message(if (paymentMode) R.string.qr_request_payment else R.string.qr_account_details).resolve(context))
        add("Banco Santa Cruz · ${account.currency.name}")
        if (account.name.isNotBlank()) add(account.name)
        add(account.number)
        if (holder.isNotBlank()) add(holder.trim())
        request.getOrNull()?.let { add(it.service); add(Money.format(it.amountMinor, account.currency)) }
        if (demoMode) add(message(R.string.msg_test_mode).resolve(context))
    }
    var editHolder by remember { mutableStateOf(initialHolder.isNotBlank()) }
    BackHandler(onBack = onBack)
    Column(Modifier.fillMaxSize().background(Ivory).testTag("recipient-share-viewport")
        .then(if (sheetMode) Modifier else Modifier.statusBarsPadding()).navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            LocalizedText(message(if (accountOnly) R.string.home_share_account else R.string.msg_my_qr),
                Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
            IconButton(onClick = onBack) { LocalizedIcon(if (sheetMode) Icons.Default.Close else Icons.AutoMirrored.Filled.ArrowBack, message(R.string.msg_back)) }
            if (demoMode) { Spacer(Modifier.weight(1f)); LocalizedText(message(R.string.msg_test_mode), style = MaterialTheme.typography.labelSmall, color = Muted) }
        }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).imePadding().padding(horizontal = 24.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
            if (!accountOnly) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = !paymentMode, onClick = { paymentMode = false; error = null },
                    label = { LocalizedText(message(R.string.qr_account_details)) }, modifier = Modifier.weight(1f).testTag("recipient-share-details-mode"))
                FilterChip(selected = paymentMode, onClick = { paymentMode = true; error = null },
                    label = { LocalizedText(message(R.string.qr_request_payment)) }, modifier = Modifier.weight(1f).testTag("recipient-share-payment-mode"))
            }
            if (paymentMode) {
                OutlinedTextField(service, { service = it; error = null }, Modifier.fillMaxWidth().testTag("recipient-share-service"),
                    label = { LocalizedText(message(R.string.qr_service)) }, singleLine = true)
                OutlinedTextField(amount, { amount = it; error = null }, Modifier.fillMaxWidth().testTag("recipient-share-amount"),
                    label = { LocalizedText(message(R.string.qr_amount_currency, account.currency.name)) }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
            }
            if (bitmap != null) Surface(shape = MaterialTheme.shapes.medium, color = Color.White,
                modifier = Modifier.widthIn(max = 344.dp).fillMaxWidth()) {
                Column(Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LocalizedText(message(R.string.msg_banco_santa_cruz, account.currency.name),
                        style = MaterialTheme.typography.titleMedium, color = Color.Black)
                    if (account.name.isNotBlank()) LocalizedText(account.name,
                        style = MaterialTheme.typography.bodyMedium, color = Color.Black,
                        modifier = Modifier.testTag("recipient-share-account-label"))
                    Image(bitmap.asImageBitmap(), localized(message(R.string.msg_qr_with_account_details_to_receive_money)),
                        Modifier.widthIn(max = 224.dp).fillMaxWidth().aspectRatio(1f).testTag("recipient-share-qr"))
                    LocalizedText(account.number, style = MaterialTheme.typography.titleMedium, color = Color.Black,
                        modifier = Modifier.testTag("recipient-share-account"))
                    if (holder.isNotBlank()) LocalizedText(holder, style = MaterialTheme.typography.bodyMedium, color = Color.Black)
                }
            }
            fun exportCard(): Pair<android.net.Uri, List<String>> {
                cleanupMovementExports(context)
                val file = File(File(context.cacheDir, "exports").apply { mkdirs() }, "destinatario-${UUID.randomUUID()}.png")
                val lines = cardLines()
                val card = recipientQrShareCard(bitmap!!, lines)
                try { file.outputStream().use { check(card.compress(Bitmap.CompressFormat.PNG, 100, it)) } } finally { card.recycle() }
                return FileProvider.getUriForFile(context, "${context.packageName}.exports", file) to lines
            }
            DocumentActions("recipient-share", bitmap != null && saver.state.pending == null && !saver.state.saving,
                onShare = {
                    error = null; saver.state.saved = false
                    try {
                        val (uri, lines) = exportCard()
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "image/png"; putExtra(Intent.EXTRA_STREAM, uri)
                            putExtra(Intent.EXTRA_TEXT, lines.joinToString("\n"))
                            clipData = ClipData.newUri(context.contentResolver, message(R.string.msg_account_qr).resolve(context), uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(intent, message(R.string.msg_share_account_qr).resolve(context)))
                    } catch (_: Exception) { error = message(R.string.msg_the_qr_could_not_be_shared_try_again) }
                },
                onPrint = {
                    error = null; saver.state.saved = false
                    var card: Bitmap? = null
                    try {
                        val printable = recipientQrShareCard(bitmap!!, cardLines())
                        card = printable
                        PrintHelper(context).apply { scaleMode = PrintHelper.SCALE_MODE_FIT }
                            .printBitmap(message(R.string.msg_account_qr).resolve(context), printable) { printable.recycle() }
                    } catch (_: Exception) { card?.recycle(); error = message(R.string.qr_print_failed) }
                },
                onDownload = {
                    error = null; saver.state.saved = false
                    try {
                        saver.state.prepare(recipientQrShareCard(bitmap!!, cardLines()), account.id)
                        saver.picker.launch("qr-${account.number.takeLast(4)}.png")
                    } catch (_: Exception) {
                        saver.state.cancelPending(); error = message(R.string.qr_save_failed)
                    }
                },
                onOpen = {
                    error = null
                    try {
                        val (uri, _) = exportCard()
                        context.startActivity(Intent(Intent.ACTION_VIEW).apply {
                            setDataAndType(uri, "image/png")
                            clipData = ClipData.newUri(context.contentResolver, message(R.string.msg_account_qr).resolve(context), uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        })
                    } catch (_: Exception) { error = message(R.string.home_qr_open_failed) }
                })
            if (accountOnly) LocalizedText(message(R.string.home_qr_sharing_hint), style = MaterialTheme.typography.bodySmall, color = Muted)
            if (saver.state.saved && saver.state.savedAccountId == account.id) LocalizedText(message(R.string.qr_saved), style = MaterialTheme.typography.bodySmall)
            if (!accountOnly && editHolder) OutlinedTextField(holder, { holder = it; error = null }, Modifier.fillMaxWidth().testTag("recipient-share-holder"),
                label = { LocalizedText(message(R.string.msg_owner_s_name_optional)) }, singleLine = true)
            else if (!accountOnly) TextButton(onClick = { editHolder = true }, modifier = Modifier.heightIn(min = 48.dp).testTag("recipient-share-edit-holder")) { LocalizedText(message(R.string.msg_add_owner_name)) }
            if (paymentMode) LocalizedText(message(R.string.qr_payment_review), color = Muted, style = MaterialTheme.typography.bodySmall)
            encoded.exceptionOrNull()?.takeIf { !paymentMode || service.isNotBlank() && amount.isNotBlank() }?.let { ErrorBanner(it.displayMessage ?: message(R.string.msg_invalid_data)) }
            ErrorBanner(error ?: saver.state.error)
        }
    }
}

private fun recipientQrBitmap(payload: String): Bitmap {
    val matrix = QRCodeWriter().encode(payload, BarcodeFormat.QR_CODE, 512, 512,
        mapOf(EncodeHintType.CHARACTER_SET to "UTF-8", EncodeHintType.MARGIN to 4))
    return Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888).apply {
        val pixels = IntArray(512 * 512) { index -> if (matrix[index % 512, index / 512]) android.graphics.Color.BLACK else android.graphics.Color.WHITE }
        setPixels(pixels, 0, 512, 0, 0, 512, 512)
    }
}

/** The exported image includes readable request details as well as its machine-readable QR. */
internal fun recipientQrShareCard(qr: Bitmap, lines: List<String>): Bitmap {
    val paint = android.text.TextPaint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.BLACK; textSize = 28f }
    val text = lines.joinToString("\n")
    val layout = android.text.StaticLayout.Builder.obtain(text, 0, text.length, paint, 576)
        .setLineSpacing(8f, 1f).setIncludePad(false).build()
    return Bitmap.createBitmap(640, 608 + layout.height, Bitmap.Config.ARGB_8888).apply {
        val canvas = android.graphics.Canvas(this)
        canvas.drawColor(android.graphics.Color.WHITE)
        canvas.drawBitmap(qr, 64f, 32f, null)
        canvas.save(); canvas.translate(32f, 576f); layout.draw(canvas); canvas.restore()
    }
}
