package com.santacruz.modern.ui

import com.santacruz.modern.R
import com.santacruz.modern.i18n.*
import android.content.ClipData
import android.content.Intent
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Print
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
import kotlinx.coroutines.*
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
    scannerFactory: ((android.content.Context) -> RecipientScanner)? = null) {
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
            LocalizedText(message(R.string.msg_confirm_the_account_we_will_validate_it_in_beneficiaries), color = Muted)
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
            LargeButton(message(R.string.msg_continue_to_beneficiaries), {
                onRecipient(ScannedRecipient(recipient.accountNumber, BeneficiaryKind.valueOf(kind!!),
                    if (kind == "SAME_BANK") "Banco Santa Cruz" else bankName.trim(), Currency.valueOf(currency), recipient.holder, demoMode, recipient.payment))
            }, Modifier.testTag("recipient-scan-continue"), enabled = kind != null && currency.isNotBlank())
            TextButton(onClick = { candidate = null; error = null; startScan() }, modifier = Modifier.heightIn(min = 48.dp)) { LocalizedText(message(R.string.msg_scan_another_code)) }
        }
        ErrorBanner(error)
    }
}

@Composable
fun RecipientShareScreen(account: Account, demoMode: Boolean, onBack: () -> Unit, initialHolder: String = "") {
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
    val scope = rememberCoroutineScope()
    var pendingSave by remember { mutableStateOf<Bitmap?>(null) }
    var saving by remember { mutableStateOf(false) }
    var saved by remember { mutableStateOf(false) }
    DisposableEffect(Unit) { onDispose { pendingSave?.recycle(); pendingSave = null } }
    fun cardLines() = buildList {
        add(message(if (paymentMode) R.string.qr_request_payment else R.string.qr_account_details).resolve(context))
        add("Banco Santa Cruz · ${account.currency.name}")
        add(account.number)
        if (holder.isNotBlank()) add(holder.trim())
        request.getOrNull()?.let { add(it.service); add(Money.format(it.amountMinor, account.currency)) }
        if (demoMode) add(message(R.string.msg_test_mode).resolve(context))
    }
    val savePicker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { uri ->
        val card = pendingSave; pendingSave = null
        if (uri == null || card == null) card?.recycle()
        else {
            saving = true
            scope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        try {
                            context.contentResolver.openOutputStream(uri, "wt").use { stream ->
                                check(stream != null && card.compress(Bitmap.CompressFormat.PNG, 100, stream))
                            }
                        } catch (failure: Exception) {
                            runCatching { android.provider.DocumentsContract.deleteDocument(context.contentResolver, uri) }
                            throw failure
                        }
                    }
                    saved = true
                } catch (cancelled: CancellationException) { throw cancelled }
                catch (_: Exception) { error = message(R.string.qr_save_failed) }
                finally { card.recycle(); saving = false }
            }
        }
    }
    var editHolder by remember { mutableStateOf(initialHolder.isNotBlank()) }
    BackHandler(onBack = onBack)
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { LocalizedIcon(Icons.AutoMirrored.Filled.ArrowBack, message(R.string.msg_back)) }
            LocalizedText(message(R.string.msg_my_qr), style = MaterialTheme.typography.titleLarge)
            if (demoMode) { Spacer(Modifier.weight(1f)); LocalizedText(message(R.string.msg_test_mode), style = MaterialTheme.typography.labelSmall, color = Muted) }
        }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).imePadding().padding(horizontal = 24.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
            if (bitmap != null) Surface(shape = RoundedCornerShape(24.dp), color = Color.White,
                modifier = Modifier.widthIn(max = 344.dp).fillMaxWidth()) {
                Image(bitmap.asImageBitmap(), localized(message(R.string.msg_qr_with_account_details_to_receive_money)),
                    Modifier.padding(12.dp).fillMaxWidth().aspectRatio(1f).testTag("recipient-share-qr"))
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                LocalizedText(account.number, style = MaterialTheme.typography.titleMedium, modifier = Modifier.testTag("recipient-share-account"))
                LocalizedText(message(R.string.msg_banco_santa_cruz, account.currency.name), style = MaterialTheme.typography.bodyMedium, color = Muted)
            }
            Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(17.dp), color = Color.Transparent) {
                Row(Modifier.height(IntrinsicSize.Min)) {
                    Button(onClick = {
                        error = null; saved = false
                        try {
                            cleanupMovementExports(context)
                            val file = File(File(context.cacheDir, "exports").apply { mkdirs() }, "destinatario-${UUID.randomUUID()}.png")
                            val lines = cardLines()
                            val card = recipientQrShareCard(bitmap!!, lines)
                            try { file.outputStream().use { check(card.compress(Bitmap.CompressFormat.PNG, 100, it)) } } finally { card.recycle() }
                            val uri = FileProvider.getUriForFile(context, "${context.packageName}.exports", file)
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "image/png"; putExtra(Intent.EXTRA_STREAM, uri)
                                putExtra(Intent.EXTRA_TEXT, lines.joinToString("\n"))
                                clipData = ClipData.newUri(context.contentResolver, message(if (paymentMode) R.string.qr_request_payment else R.string.msg_account_qr).resolve(context), uri)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(Intent.createChooser(intent, message(if (paymentMode) R.string.qr_request_payment else R.string.msg_share_account_qr).resolve(context)))
                        } catch (_: Exception) { error = message(R.string.msg_the_qr_could_not_be_shared_try_again) }
                    }, modifier = Modifier.weight(1f).heightIn(min = 54.dp).testTag("recipient-share-send"),
                        shape = RectangleShape, enabled = bitmap != null, contentPadding = PaddingValues(12.dp)) {
                        LocalizedText(message(R.string.msg_share_qr))
                    }
                    VerticalDivider(Modifier.fillMaxHeight(), color = MaterialTheme.colorScheme.onPrimary.copy(alpha = .3f))
                    Button(onClick = {
                        error = null; saved = false
                        try {
                            pendingSave = recipientQrShareCard(bitmap!!, cardLines())
                            savePicker.launch("qr-${account.number.takeLast(4)}.png")
                        } catch (_: Exception) {
                            pendingSave?.recycle(); pendingSave = null
                            error = message(R.string.qr_save_failed)
                        }
                    }, modifier = Modifier.width(56.dp).fillMaxHeight().testTag("recipient-share-save"),
                        shape = RectangleShape, contentPadding = PaddingValues(0.dp),
                        enabled = bitmap != null && pendingSave == null && !saving) {
                        LocalizedIcon(Icons.Default.Download, message(R.string.qr_save), Modifier.size(24.dp))
                    }
                    VerticalDivider(Modifier.fillMaxHeight(), color = MaterialTheme.colorScheme.onPrimary.copy(alpha = .3f))
                    Button(onClick = {
                        error = null; saved = false
                        var card: Bitmap? = null
                        try {
                            val printable = recipientQrShareCard(bitmap!!, cardLines())
                            card = printable
                            PrintHelper(context).apply { scaleMode = PrintHelper.SCALE_MODE_FIT }
                                .printBitmap(message(R.string.msg_account_qr).resolve(context), printable) { printable.recycle() }
                        } catch (_: Exception) { card?.recycle(); error = message(R.string.qr_print_failed) }
                    }, modifier = Modifier.width(56.dp).fillMaxHeight().testTag("recipient-share-print"),
                        shape = RectangleShape, contentPadding = PaddingValues(0.dp), enabled = bitmap != null) {
                        LocalizedIcon(Icons.Default.Print, message(R.string.qr_print), Modifier.size(24.dp))
                    }
                }
            }
            if (saved) LocalizedText(message(R.string.qr_saved), style = MaterialTheme.typography.bodySmall)
            if (editHolder) OutlinedTextField(holder, { holder = it; error = null }, Modifier.fillMaxWidth().testTag("recipient-share-holder"),
                label = { LocalizedText(message(R.string.msg_owner_s_name_optional)) }, singleLine = true)
            else TextButton(onClick = { editHolder = true }, modifier = Modifier.heightIn(min = 48.dp).testTag("recipient-share-edit-holder")) { LocalizedText(message(R.string.msg_add_owner_name)) }
            LocalizedText(message(if (paymentMode) R.string.qr_payment_review else R.string.msg_share_this_qr_to_receive_transfers), color = Muted, style = MaterialTheme.typography.bodySmall)
            encoded.exceptionOrNull()?.takeIf { !paymentMode || service.isNotBlank() && amount.isNotBlank() }?.let { ErrorBanner(it.displayMessage ?: message(R.string.msg_invalid_data)) }
            ErrorBanner(error)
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
