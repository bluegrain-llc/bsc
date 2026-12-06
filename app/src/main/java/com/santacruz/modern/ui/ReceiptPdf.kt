package com.santacruz.modern.ui

import android.graphics.Color
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Print
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.santacruz.modern.R
import com.santacruz.modern.i18n.*
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID
import kotlinx.coroutines.*

/** Resolved at display time. Values are actual bank/user text or explicitly fictional demo data. */
data class ReceiptPdfContent(val title: String, val subtitle: String, val fields: List<Pair<String, String>>, val notice: String) {
    override fun toString() = "ReceiptPdfContent([redacted])"
}

/** A4, selectable text, wrapped values and page breaks even inside long bank/user fields. */
fun receiptPdfBytes(content: ReceiptPdfContent): ByteArray {
    val pdf = PdfDocument()
    val green = Color.rgb(17, 65, 54)
    val muted = Color.rgb(81, 96, 90)
    val paint = TextPaint(android.graphics.Paint.ANTI_ALIAS_FLAG)
    var page: PdfDocument.Page? = null
    var y = 0f
    fun startPage() {
        page = pdf.startPage(PdfDocument.PageInfo.Builder(595, 842, pdf.pages.size + 1).create())
        val canvas = page!!.canvas
        paint.color = green
        canvas.drawRect(0f, 0f, 595f, 12f, paint)
        paint.textSize = 10f; paint.typeface = Typeface.create("sans-serif", Typeface.BOLD)
        canvas.drawText("Santa Cruz Modern", 40f, 40f, paint)
        y = 66f
    }
    fun finishPage() {
        paint.color = muted; paint.textSize = 9f; paint.typeface = Typeface.DEFAULT
        page!!.canvas.drawText("${pdf.pages.size + 1}", 548f, 815f, paint)
        pdf.finishPage(page!!); page = null
    }
    fun layout(value: String, size: Float, color: Int, bold: Boolean, width: Int): StaticLayout {
        val textPaint = TextPaint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            textSize = size; this.color = color
            typeface = Typeface.create("sans-serif", if (bold) Typeface.BOLD else Typeface.NORMAL)
        }
        return StaticLayout.Builder.obtain(value, 0, value.length, textPaint, width)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL).setIncludePad(false).setLineSpacing(3f, 1f).build()
    }
    fun text(value: String, size: Float, color: Int, bold: Boolean = false, x: Int = 40, width: Int = 515) {
        val layout = layout(value, size, color, bold, width)
        var first = 0
        while (first < layout.lineCount) {
            val top = layout.getLineTop(first)
            var end = first
            while (end < layout.lineCount && y + layout.getLineBottom(end) - top <= 778f) end++
            if (end == first) { finishPage(); startPage(); continue }
            val height = layout.getLineBottom(end - 1) - top
            val canvas = page!!.canvas
            canvas.save()
            canvas.clipRect(x.toFloat(), y, (x + width).toFloat(), y + height)
            canvas.translate(x.toFloat(), y - top)
            layout.draw(canvas)
            canvas.restore()
            y += height
            first = end
            if (first < layout.lineCount) { finishPage(); startPage() }
        }
    }
    try {
        startPage()
        text(content.title, 24f, green, bold = true); y += 10
        text(content.subtitle, 11f, muted); y += 20
        // Put the qualification before the evidence, including on exported uncertain/demo receipts.
        text(content.notice, 11f, green, bold = true); y += 22
        for ((label, value) in content.fields) {
            val labelLayout = layout(label, 10f, muted, true, 150)
            val height = maxOf(labelLayout.height, layout(value, 12f, Color.BLACK, false, 345).height)
            if (y > 722f || (height < 650 && y + height + 22 > 778f)) { finishPage(); startPage() }
            paint.color = Color.rgb(218, 227, 221)
            page!!.canvas.drawRect(40f, y, 555f, y + 1, paint); y += 10
            val top = y
            val initialPage = page
            page!!.canvas.save()
            page!!.canvas.translate(40f, y)
            labelLayout.draw(page!!.canvas)
            page!!.canvas.restore()
            text(value, 12f, Color.rgb(24, 35, 30), x = 210, width = 345)
            if (page === initialPage) y = maxOf(y, top + labelLayout.height)
            y += 12
        }
        finishPage()
        return ByteArrayOutputStream().use { output -> pdf.writeTo(output); output.toByteArray() }
    } finally {
        page?.let { pdf.finishPage(it) }
        pdf.close()
    }
}

/** Only explicit sharing creates a FileProvider-visible copy. No reference/account data in filenames. */
fun exportReceiptPdf(context: android.content.Context, bytes: ByteArray): File {
    cleanupMovementExports(context)
    val directory = File(context.cacheDir, "exports").apply { check(mkdirs() || isDirectory) }
    val file = File(directory, "receipt-${UUID.randomUUID()}.pdf")
    try { file.writeBytes(bytes); return file }
    catch (failure: Exception) { file.delete(); throw failure }
}

private data class PreparedReceipt(val bytes: ByteArray, val pages: Int)
private data class PendingReceiptSave(val pdf: PreparedReceipt, val validate: () -> Unit)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReceiptPdf(title: CharSequence, subtitle: CharSequence, fields: List<Pair<CharSequence, CharSequence>>,
    notice: CharSequence, validate: () -> Unit = {}, destination: StatementDestination? = null, status: CharSequence? = null,
    displayFields: List<Pair<CharSequence, CharSequence>> = fields, emphasizedField: Int? = null) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val output = remember(context, destination) { destination ?: AndroidStatementDestination(context) }
    val content = ReceiptPdfContent(localized(title), localized(subtitle), fields.map { localized(it.first) to localized(it.second) }, localized(notice))
    var error by remember(content) { mutableStateOf(false) }
    var printError by remember(content) { mutableStateOf(false) }
    var saved by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var pending by remember { mutableStateOf<PendingReceiptSave?>(null) }
    val currentValidation by rememberUpdatedState(validate)
    val prepared by produceState<PreparedReceipt?>(null, content) {
        value = null
        try {
            value = withContext(Dispatchers.Default) {
                val bytes = receiptPdfBytes(content)
                StatementPdfDocument.open(context, bytes).use { PreparedReceipt(bytes, it.pageCount) }
            }
        } catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) { error = true }
    }
    var page by remember(content) { mutableIntStateOf(0) }
    var zoom by remember { mutableStateOf(false) }
    val bitmap by produceState<android.graphics.Bitmap?>(null, prepared, page) {
        value = null
        val pdf = prepared ?: return@produceState
        try { value = withContext(Dispatchers.IO) { StatementPdfDocument.open(context, pdf.bytes).use { it.render(page) } } }
        catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) { error = true }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        val request = pending; pending = null
        if (uri != null) {
            busy = true; saved = false; error = false
            scope.launch {
                try {
                    if (request == null) {
                        withContext(Dispatchers.IO) { output.delete(uri) }
                        return@launch
                    }
                    saveStatementDocument(output, uri, { request.validate(); currentValidation() }) { stream, checkCurrent ->
                        request.pdf.bytes.inputStream().use { input ->
                            val buffer = ByteArray(64 * 1024)
                            while (true) {
                                checkCurrent()
                                val count = input.read(buffer)
                                if (count < 0) break
                                stream.write(buffer, 0, count)
                            }
                        }
                    }
                    saved = true
                } catch (cancelled: CancellationException) { throw cancelled }
                catch (_: Exception) { error = true }
                finally { busy = false }
            }
        }
    }
    Column(Modifier.fillMaxWidth().testTag("receipt-pdf"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (status != null) Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = MaterialTheme.shapes.small) {
            Column(Modifier.fillMaxWidth().heightIn(min = 128.dp).padding(20.dp),
                horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center) {
                LocalizedIcon(Icons.Default.ReceiptLong, null, Modifier.size(48.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
                Spacer(Modifier.height(12.dp))
                LocalizedText(status, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
            }
        }
        if (status == null) LocalizedText(subtitle, style = MaterialTheme.typography.titleMedium)
        Surface(color = MaterialTheme.colorScheme.surface, shape = MaterialTheme.shapes.medium, border = androidx.compose.foundation.BorderStroke(1.dp, Border)) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp)) {
                displayFields.forEachIndexed { index, (label, value) ->
                    if (index > 0) HorizontalDivider(color = Border)
                    ReviewLine(label, value, if (status == null) 7.dp else 14.dp,
                        emphasized = index == emphasizedField,
                        valueStyle = if (index == emphasizedField) MaterialTheme.typography.headlineLarge else MaterialTheme.typography.bodyLarge)
                }
            }
        }
        LocalizedText(notice, style = MaterialTheme.typography.bodySmall, color = Muted)
        if (status != null) Spacer(Modifier.height(32.dp))
        fun exportDocument(open: Boolean) {
            val pdf = prepared ?: return
            busy = true; error = false
            scope.launch {
                var file: File? = null
                try {
                    currentValidation()
                    withContext(Dispatchers.IO) { file = exportReceiptPdf(context, pdf.bytes) }
                    currentCoroutineContext().ensureActive(); currentValidation()
                    if (open) openStatementPdf(context, file!!, "receipt.pdf")
                    else shareStatementPdf(context, file!!, "receipt.pdf")
                    file = null
                } catch (cancelled: CancellationException) { throw cancelled }
                catch (_: Exception) { error = true }
                finally { file?.delete(); busy = false }
            }
        }
        DocumentActions("receipt", prepared != null && !busy && pending == null,
            onShare = { exportDocument(false) },
            onPrint = {
                prepared?.let { pdf ->
                    try {
                        printError = false
                        printReceiptPdf(context, pdf.bytes, pdf.pages, content.title, validate = currentValidation)
                    } catch (_: Exception) { printError = true }
                }
            },
            onDownload = {
                prepared?.let { pdf ->
                    try {
                        currentValidation(); pending = PendingReceiptSave(pdf, currentValidation)
                        picker.launch("receipt.pdf")
                    } catch (_: Exception) { pending = null; error = true }
                }
            }, onOpen = { exportDocument(true) })
        if (printError) ErrorBanner(message(R.string.receipt_print_failed))
        if (error) ErrorBanner(message(R.string.receipt_pdf_failed))
        if (saved) InfoBanner(message(R.string.receipt_pdf_saved))
        if (prepared == null && !error) CircularProgressIndicator(Modifier.size(28.dp))
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (status == null) prepared?.let { pdf ->
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (pdf.pages > 1) {
                    TextButton(onClick = { page-- }, enabled = page > 0, modifier = Modifier.testTag("receipt-previous")) { LocalizedText(message(R.string.receipt_pdf_previous)) }
                    LocalizedText(message(R.string.receipt_pdf_page, page + 1, pdf.pages), Modifier.padding(vertical = 12.dp).testTag("receipt-page"))
                    TextButton(onClick = { page++ }, enabled = page + 1 < pdf.pages, modifier = Modifier.testTag("receipt-next")) { LocalizedText(message(R.string.receipt_pdf_next)) }
                }
                TextButton(onClick = { zoom = !zoom }) { LocalizedText(message(R.string.receipt_pdf_zoom, if (zoom) 100 else 200)) }
            }
        }
        if (status == null) bitmap?.let { image ->
            BoxWithConstraints(Modifier.fillMaxWidth().heightIn(max = 144.dp).verticalScroll(rememberScrollState())) {
                val width = maxWidth * if (zoom) 2 else 1
                Box(Modifier.horizontalScroll(rememberScrollState())) {
                    Image(image.asImageBitmap(), contentDescription = buildString {
                        append(content.title).append('\n').append(content.subtitle).append('\n').append(content.notice)
                        content.fields.forEach { (label, value) -> append('\n').append(label).append(": ").append(value) }
                    }, modifier = Modifier.width(width).aspectRatio(image.width.toFloat() / image.height).testTag("receipt-preview"))
                }
            }
        }
    }
}
