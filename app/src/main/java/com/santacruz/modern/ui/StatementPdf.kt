package com.santacruz.modern.ui

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.core.content.FileProvider
import com.santacruz.modern.R
import com.santacruz.modern.i18n.message
import com.santacruz.modern.i18n.resolve
import com.santacruz.modern.network.requireStatementPdf
import java.io.File
import java.util.UUID
import kotlin.math.min
import kotlin.math.roundToInt

/** One private preview. The renderer owns its descriptor; pages are always closed before it. */
class StatementPdfDocument private constructor(private val file: File, private val renderer: PdfRenderer?) : AutoCloseable {
    private var closed = false
    val byteCount: Long get() = file.length()
    val pageCount: Int = renderer?.pageCount ?: 0
    val canPreview: Boolean = pageCount in 1..200
    /** Original bytes for Android printing; never a rendered or translated reconstruction. */
    @Synchronized internal fun printBytes(): ByteArray { check(!closed); return file.readBytes() }
    init { require(renderer == null || pageCount > 0) }
    @Synchronized fun render(index: Int): Bitmap {
        check(!closed); require(canPreview && index in 0 until pageCount)
        return renderer!!.openPage(index).use { page ->
            require(page.width > 0 && page.height > 0)
            val scale = min(2048.0 / page.width, 3072.0 / page.height)
            val bitmap = Bitmap.createBitmap((page.width * scale).roundToInt().coerceAtLeast(1),
                (page.height * scale).roundToInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
            bitmap.eraseColor(Color.WHITE)
            try { page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY); bitmap }
            catch (failure: Exception) { bitmap.recycle(); throw failure }
        }
    }
    /** Only an explicit share action puts a copy in the FileProvider export directory. */
    @Synchronized fun export(context: Context): File {
        check(!closed)
        cleanupMovementExports(context)
        val directory = File(context.cacheDir, "exports").apply { check(mkdirs() || isDirectory) }
        val output = File(directory, "estado-${UUID.randomUUID()}.pdf")
        try { file.copyTo(output); return output }
        catch (failure: Exception) { output.delete(); throw failure }
    }
    /** Save the unchanged bank PDF without another network request, including protected PDFs. */
    fun writeTo(output: java.io.OutputStream, validate: () -> Unit) {
        val source = synchronized(this) { check(!closed); file.inputStream() }
        source.use { input ->
            val buffer = ByteArray(64 * 1024)
            try {
                while (true) {
                    validate()
                    val count = input.read(buffer)
                    if (count < 0) break
                    output.write(buffer, 0, count)
                }
            } finally { buffer.fill(0) }
        }
    }
    @Synchronized override fun close() {
        if (closed) return
        closed = true
        try { renderer?.close() } finally { removePreview(file) }
    }
    override fun toString() = "StatementPdfDocument([redacted])"
    companion object {
        private val lock = Any()
        private val active = mutableSetOf<String>()
        fun open(context: Context, bytes: ByteArray): StatementPdfDocument {
            requireStatementPdf(bytes, "application/pdf")
            val file = synchronized(lock) {
                cleanup(context)
                val directory = File(context.cacheDir, "statement-previews").apply { check(mkdirs() || isDirectory) }
                File.createTempFile("statement-", ".pdf", directory).also { active += it.absolutePath }
            }
            var descriptor: ParcelFileDescriptor? = null
            var renderer: PdfRenderer? = null
            try {
                file.writeBytes(bytes)
                descriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
                renderer = try { PdfRenderer(descriptor) }
                catch (_: SecurityException) { descriptor.close(); null }
                return StatementPdfDocument(file, renderer)
            } catch (failure: Exception) {
                try { if (renderer != null) renderer.close() else descriptor?.close() } finally { removePreview(file) }
                throw failure
            }
        }
        fun cleanup(context: Context) = synchronized(lock) {
            File(context.cacheDir, "statement-previews").listFiles()?.filter { it.isFile && it.absolutePath !in active }?.forEach { it.delete() }
        }
        private fun removePreview(file: File) = synchronized(lock) { file.delete(); active -= file.absolutePath; Unit }
    }
}

fun shareStatementPdf(context: Context, file: File, displayName: String) {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.exports", file, displayName)
    val title = message(R.string.st_share).resolve(context)
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "application/pdf"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_TITLE, displayName)
        clipData = ClipData.newUri(context.contentResolver, title, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, title))
}

/** Grant only the selected external reader temporary access to this explicit export. */
fun openStatementPdf(context: Context, file: File, displayName: String) {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.exports", file, displayName)
    val title = message(R.string.document_open).resolve(context)
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, "application/pdf")
        clipData = ClipData.newUri(context.contentResolver, title, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, title))
}
