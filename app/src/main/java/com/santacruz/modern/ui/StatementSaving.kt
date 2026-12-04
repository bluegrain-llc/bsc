package com.santacruz.modern.ui

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import java.io.OutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/** Only the destination returned by Android's picker is used; no storage permission is requested. */
interface StatementDestination {
    fun createPdf(folder: Uri, name: String): Uri
    fun write(uri: Uri, writer: (OutputStream) -> Unit)
    fun delete(uri: Uri): Boolean
}

class AndroidStatementDestination(context: Context) : StatementDestination {
    private val resolver = context.contentResolver
    override fun createPdf(folder: Uri, name: String): Uri {
        val parent = DocumentsContract.buildDocumentUriUsingTree(folder, DocumentsContract.getTreeDocumentId(folder))
        return DocumentsContract.createDocument(resolver, parent, "application/pdf", name) ?: error("No document created")
    }
    override fun write(uri: Uri, writer: (OutputStream) -> Unit) {
        (resolver.openOutputStream(uri, "w") ?: error("No document stream")).use(writer)
    }
    override fun delete(uri: Uri): Boolean = runCatching { DocumentsContract.deleteDocument(resolver, uri) }.getOrDefault(false)
}

/** On failure delete only the newly created destination, never a completed or existing PDF. */
internal suspend fun saveStatementDocument(destination: StatementDestination, uri: Uri, validate: () -> Unit,
    onSaved: (() -> Unit)? = null,
    writer: (OutputStream, () -> Unit) -> Unit) {
    var saved = false
    try {
        withContext(Dispatchers.IO) {
            val coroutine = currentCoroutineContext()
            fun checkCurrent() { coroutine.ensureActive(); validate() }
            checkCurrent()
            destination.write(uri) { output -> writer(output, ::checkCurrent); checkCurrent() }
            // Closing may commit the provider's file after Cancel; session validity still applies.
            validate()
            saved = true
            // A completed write must be counted even when cancellation wins the return to Main.
            if (onSaved != null) withContext(NonCancellable + Dispatchers.Main.immediate) { onSaved() }
        }
    } catch (failure: Exception) {
        if (!saved) withContext(NonCancellable + Dispatchers.IO) { runCatching { destination.delete(uri) } }
        throw failure
    }
}
