package com.santacruz.modern.ui

import android.content.Context
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import com.santacruz.modern.R
import com.santacruz.modern.i18n.message
import com.santacruz.modern.i18n.resolve
import kotlinx.coroutines.*

/** Android's spooler receives the complete PDF and applies its selected page ranges. */
class ReceiptPrintAdapter(
    private val bytes: ByteArray,
    private val pageCount: Int,
    private val validate: () -> Unit,
    private val failureMessage: String,
) : PrintDocumentAdapter() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onLayout(oldAttributes: PrintAttributes?, newAttributes: PrintAttributes,
        cancellationSignal: CancellationSignal, callback: LayoutResultCallback, extras: Bundle?) {
        if (cancellationSignal.isCanceled) { callback.onLayoutCancelled(); return }
        try {
            validate()
            callback.onLayoutFinished(PrintDocumentInfo.Builder("receipt.pdf")
                .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT).setPageCount(pageCount).build(), oldAttributes != newAttributes)
        } catch (_: Exception) { callback.onLayoutFailed(failureMessage) }
    }

    override fun onWrite(pages: Array<out PageRange>, destination: ParcelFileDescriptor,
        cancellationSignal: CancellationSignal, callback: WriteResultCallback) {
        val job = scope.launch {
            try {
                writeReceiptForPrint(bytes, destination, cancellationSignal, validate)
                cancellationSignal.throwIfCanceled(); validate()
                callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
            } catch (_: CancellationException) { callback.onWriteCancelled() }
            catch (_: android.os.OperationCanceledException) { callback.onWriteCancelled() }
            catch (_: Exception) { callback.onWriteFailed(failureMessage) }
            finally { runCatching { destination.close() } }
        }
        cancellationSignal.setOnCancelListener { job.cancel() }
    }

    override fun onFinish() { scope.cancel() }
}

/** Owns and closes the spooler descriptor, including cancellation and validation failure. */
suspend fun writeReceiptForPrint(bytes: ByteArray, destination: ParcelFileDescriptor,
    cancellationSignal: CancellationSignal, validate: () -> Unit) {
    try {
        withContext(Dispatchers.IO) {
            ParcelFileDescriptor.AutoCloseOutputStream(destination).use { output ->
                bytes.inputStream().use { input ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        ensureActive(); cancellationSignal.throwIfCanceled(); validate()
                        val count = input.read(buffer)
                        if (count < 0) break
                        output.write(buffer, 0, count)
                    }
                }
            }
        }
    } finally { destination.close() }
}

fun printReceiptPdf(context: Context, bytes: ByteArray, pageCount: Int, title: String,
    failureMessage: String = message(R.string.receipt_print_failed).resolve(context), validate: () -> Unit) {
    validate()
    val manager = context.getSystemService(Context.PRINT_SERVICE) as PrintManager
    checkNotNull(manager.print(title, ReceiptPrintAdapter(bytes, pageCount, validate,
        failureMessage), PrintAttributes.Builder()
        .setMediaSize(PrintAttributes.MediaSize.ISO_A4).build()))
}
