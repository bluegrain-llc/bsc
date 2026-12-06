package com.santacruz.modern

import android.app.Activity
import android.content.ContextWrapper
import android.content.Intent
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Build
import android.os.ParcelFileDescriptor
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.*
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.core.app.ActivityOptionsCompat
import androidx.test.platform.app.InstrumentationRegistry
import com.santacruz.modern.i18n.*
import com.santacruz.modern.ui.*
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.OutputStream
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher

@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class ReceiptPdfTest {
    private val effectDispatcher = StandardTestDispatcher()
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>(effectContext = effectDispatcher)
    @Before fun queueRecompositionOnMain() {
        // IO snapshot notifications must not resume Compose 1.7 on their worker thread.
        // Espresso polls this on main, including work with no pending frame awaiter.
        compose.registerIdlingResource(object : IdlingResource {
            override val isIdleNow: Boolean
                get() { effectDispatcher.scheduler.runCurrent(); return true }
        })
    }
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private fun spanish(id: Int) = context.createConfigurationContext(
        android.content.res.Configuration(context.resources.configuration).apply { setLocale(java.util.Locale.forLanguageTag("es")) }
    ).getString(id)
    private class Picker : ActivityResultRegistry(), ActivityResultRegistryOwner {
        override val activityResultRegistry get() = this
        var code = 0
        var intent: Intent? = null
        override fun <I, O> onLaunch(requestCode: Int, contract: ActivityResultContract<I, O>, input: I, options: ActivityOptionsCompat?) {
            code = requestCode
            intent = contract.createIntent(InstrumentationRegistry.getInstrumentation().targetContext, input)
        }
        fun result(uri: Uri?) { dispatchResult(code, if (uri == null) Activity.RESULT_CANCELED else Activity.RESULT_OK, uri?.let { Intent().setData(it) }) }
    }
    private class Files : StatementDestination {
        var bytes: ByteArray? = null
        var writes = 0
        var fail = false
        var deleted: Uri? = null
        override fun createPdf(folder: Uri, name: String): Uri = error("No folder needed")
        override fun write(uri: Uri, writer: (OutputStream) -> Unit) {
            writes++
            val output = ByteArrayOutputStream()
            writer(output)
            bytes = output.toByteArray()
            if (fail) error("Fictional provider failure")
        }
        override fun delete(uri: Uri): Boolean { deleted = uri; bytes = null; return true }
    }
    private fun waitReady() = compose.waitUntil(15_000) {
        compose.onAllNodesWithTag("receipt-preview").fetchSemanticsNodes().isNotEmpty()
    }
    private fun text(bytes: ByteArray): Pair<Int, String> {
        val file = File.createTempFile("receipt-test-", ".pdf", context.cacheDir)
        try {
            file.writeBytes(bytes)
            val descriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            val renderer = PdfRenderer(descriptor)
            try {
                val result = buildString {
                    for (i in 0 until renderer.pageCount) renderer.openPage(i).use { page ->
                        assertEquals(595, page.width); assertEquals(842, page.height)
                        if (Build.VERSION.SDK_INT >= 35) page.textContents.forEach { append(it.text).append('\n') }
                    }
                }
                return renderer.pageCount to result
            } finally { renderer.close() }
        } finally { file.delete() }
    }
    @Test fun everyDemoHistoryEntryHasAReceiptIncludingIncomingAndSeededTransactions() {
        val state = com.santacruz.modern.data.DemoFixtures.state()
        var id by mutableStateOf(state.transactions.first().id)
        compose.setContent { SpanishTestTheme { key(id) { TransactionScreen(state, id, {}) } } }
        for (transaction in state.transactions) {
            compose.runOnIdle { id = transaction.id }
            compose.onNodeWithTag("transaction-receipt").performScrollTo().performClick()
            waitReady()
            compose.onNodeWithTag("receipt-preview").assertContentDescriptionContains(transaction.reference, substring = true)
            compose.onNodeWithTag("receipt-preview").assertContentDescriptionContains(spanish(R.string.history_receipt_demo_notice), substring = true)
        }
    }

    @Test fun historyReceiptWithoutReferenceKeepsBankDateAndDoesNotInventReference() {
        val account = com.santacruz.modern.data.Account("fictional", "Cuenta ficticia", "00123456", com.santacruz.modern.data.Currency.USD, 10000)
        val transaction = com.santacruz.modern.data.Transaction("entry", account.id, "Abono del banco — Марія", "2026-11-29", 1234,
            com.santacruz.modern.data.TransactionKind.CREDIT, 0, "")
        compose.setContent { SpanishTestTheme { Column(Modifier.verticalScroll(rememberScrollState())) {
            TransactionReceipt(transaction, account, demo = false)
        } } }
        compose.waitUntil(15_000) {
            compose.onAllNodesWithTag("receipt-save").fetchSemanticsNodes().any {
                !it.config.contains(androidx.compose.ui.semantics.SemanticsProperties.Disabled)
            }
        }
        compose.onNodeWithText("USD 12.34").assertExists()
        compose.onNodeWithText("2026-11-29").assertExists()
        compose.onNodeWithText("Abono del banco — Марія").assertExists()
        compose.onNodeWithText(spanish(R.string.history_receipt_reference)).assertDoesNotExist()
        listOf("share", "print", "save", "open").forEach {
            compose.onNodeWithTag("receipt-$it").assertExists().assertIsEnabled()
        }
    }

    @Test fun printButtonOpensAndroidPrintPreviewAndCancellationKeepsReceipt() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val activity = compose.activity
        compose.setContent { SpanishTestTheme { Column(Modifier.verticalScroll(rememberScrollState())) {
            ReceiptPdf("Fictional receipt", "Transfer", listOf("Reference" to "FAKE-PRINT"), "No real money moved.")
        } } }
        waitReady()
        try {
            compose.onNodeWithTag("receipt-print").performScrollTo().performClick()
            compose.waitUntil(15_000) { instrumentation.uiAutomation.rootInActiveWindow?.packageName == "com.android.printspooler" }
            instrumentation.uiAutomation.waitForIdle(500, 5000)
            val image = instrumentation.uiAutomation.takeScreenshot()
            try {
                val folder = File(context.getExternalFilesDir(null), "receipt-qa").apply { mkdirs() }
                File(folder, "android-print-preview.png").outputStream().use { image.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
            } finally { image.recycle() }
        } finally {
            if (instrumentation.uiAutomation.rootInActiveWindow?.packageName == "com.android.printspooler")
                assertTrue(instrumentation.uiAutomation.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK))
        }
        compose.waitUntil(15_000) {
            var focused = false
            instrumentation.runOnMainSync { focused = activity.hasWindowFocus() }
            focused
        }
        waitReady()
        compose.onNodeWithTag("receipt-preview").assertContentDescriptionContains("FAKE-PRINT", substring = true)
    }

    @Test fun printingWritesTheDisplayedPdfAndRejectsCancellationAndExpiredSession() {
        val bytes = receiptPdfBytes(ReceiptPdfContent("Fictional receipt", "Transfer", listOf("Reference" to "FAKE-PRINT"), "No real money moved."))
        val file = File.createTempFile("print-receipt-test-", ".pdf", context.cacheDir)
        var active = true
        try {
            fun write(signal: android.os.CancellationSignal) {
                val descriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_WRITE_ONLY or ParcelFileDescriptor.MODE_TRUNCATE)
                kotlinx.coroutines.runBlocking { writeReceiptForPrint(bytes, descriptor, signal) { check(active) } }
            }
            write(android.os.CancellationSignal())
            assertArrayEquals(bytes, file.readBytes())
            try { write(android.os.CancellationSignal().apply { cancel() }); fail("Canceled print must not write") }
            catch (_: android.os.OperationCanceledException) { }
            assertEquals(0L, file.length())
            active = false
            try { write(android.os.CancellationSignal()); fail("Expired session must not print") }
            catch (_: IllegalStateException) { }
            assertEquals(0L, file.length())
        } finally { file.delete() }
    }


    @Test fun longBankFieldsPaginateWithoutLosingFinalMemoOrPreciseTax() {
        val content = ReceiptPdfContent("Bank receipt", "Transfer", listOf(
            "Bank reference" to "FICTIONAL-REFERENCE",
            "Memo" to (1..220).joinToString("\n") { "Memo line $it — Марія / João" },
            "Electronic tax" to "DOP 0.12345",
            "Bank status" to "Pendiente de confirmación"
        ), "Unresolved result. Check your bank history before sending again.")
        val bytes = receiptPdfBytes(content)
        val (pages, value) = text(bytes)
        assertTrue(pages > 1)
        if (Build.VERSION.SDK_INT >= 35) {
            for (expected in listOf("FICTIONAL-REFERENCE", "Memo line 220", "DOP 0.12345", "Pendiente", "Unresolved result")) assertTrue("Missing $expected", value.contains(expected))
        }
        StatementPdfDocument.open(context, bytes).use { pdf ->
            val image = pdf.render(pages - 1)
            assertTrue(image.width > 0); image.recycle()
        }
    }
    @Test fun localizedPdfKeepsOriginalBankTextAndOutcomeWarningInAllSevenLanguages() {
        val folder = File(context.getExternalFilesDir(null), "receipt-qa").apply { mkdirs() }
        for (language in AppLanguage.supported.keys) {
            val display = context.createConfigurationContext(android.content.res.Configuration(context.resources.configuration).apply {
                setLocale(java.util.Locale.forLanguageTag(language))
            })
            fun label(id: Int) = display.getString(id)
            val content = ReceiptPdfContent(label(R.string.msg_bank_receipt), label(R.string.msg_transfer_27713), listOf(
                label(R.string.msg_bank_reference) to "FICTIONAL-2026-1234",
                label(R.string.msg_response_code_7039c) to "0000",
                label(R.string.msg_bank_date) to "2026-11-27 14:30",
                label(R.string.msg_origin_account) to "•••• 1234",
                label(R.string.msg_destination_account) to "•••• 5678",
                label(R.string.msg_recipient) to "María / Марія / João",
                label(R.string.msg_original_amount) to decimalText(java.math.BigDecimal("1234.56"), "DOP").resolve(display),
                label(R.string.msg_target_amount) to decimalText(java.math.BigDecimal("1234.56"), "DOP").resolve(display),
                label(R.string.msg_commission) to decimalText(java.math.BigDecimal.ZERO, "DOP").resolve(display),
                label(R.string.msg_electronic_tax) to decimalText(java.math.BigDecimal("0.12345"), "DOP").resolve(display),
                label(R.string.msg_bank_statement) to "Pendiente de confirmación",
                label(R.string.msg_concept) to "Factura ficticia / Тестовий платіж"
            ), label(R.string.msg_keep_the_reference_and_consult_your_movements_to_verify))
            val bytes = receiptPdfBytes(content)
            val (pages, value) = text(bytes)
            assertEquals("Ordinary receipt should fit one A4 page: $language", 1, pages)
            if (Build.VERSION.SDK_INT >= 35) {
                for (expected in listOf(content.title, "FICTIONAL-2026-1234", "Марія", "João", "Pendiente de confirmación", "Тестовий платіж")) {
                    assertTrue("Missing $expected in $language", value.contains(expected))
                }
            }
            File(folder, "receipt-$language.pdf").writeBytes(bytes)
            StatementPdfDocument.open(context, bytes).use { document ->
                val bitmap = document.render(0)
                try { File(folder, "receipt-$language.png").outputStream().use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) } }
                finally { bitmap.recycle() }
            }
        }
    }

    @Test fun saveAndShareUseTheSamePdfAttachmentAndCancelWritesNothing() {
        val picker = Picker(); val files = Files(); var shared: Intent? = null
        val wrapper = object : ContextWrapper(compose.activity) { override fun startActivity(intent: Intent) { shared = intent } }
        compose.setContent { CompositionLocalProvider(LocalActivityResultRegistryOwner provides picker, LocalContext provides wrapper) {
            SpanishTestTheme { Column(Modifier.verticalScroll(rememberScrollState())) {
                ReceiptPdf("Fictional receipt", "Transfer", listOf("Reference" to "DEMO-123", "Amount" to "DOP 12.34"), "No real money moved.", destination = files)
            } }
        } }
        waitReady()
        compose.onNodeWithTag("receipt-save").performScrollTo().performClick()
        assertEquals(Intent.ACTION_CREATE_DOCUMENT, picker.intent!!.action)
        assertEquals("application/pdf", picker.intent!!.type)
        compose.runOnIdle { picker.result(null) }
        assertEquals(0, files.writes)
        compose.onNodeWithTag("receipt-save").performClick()
        compose.runOnIdle { picker.result(Uri.parse("content://fictional/receipt")) }
        compose.waitUntil(5000) { files.bytes != null }
        compose.onNodeWithTag("receipt-share").performScrollTo().performClick()
        compose.waitUntil(5000) { shared != null }
        @Suppress("DEPRECATION") val send = shared!!.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)!!
        assertEquals("application/pdf", send.type)
        assertTrue(send.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
        val uri = send.clipData!!.getItemAt(0).uri
        @Suppress("DEPRECATION") assertEquals(uri, send.getParcelableExtra<Uri>(Intent.EXTRA_STREAM))
        assertArrayEquals(files.bytes, context.contentResolver.openInputStream(uri)!!.use { it.readBytes() })
        if (Build.VERSION.SDK_INT >= 35) assertTrue(text(files.bytes!!).second.contains("No real money moved."))
        context.contentResolver.delete(uri, null, null)
    }
    @Test fun pendingSaveKeepsOriginalSnapshotWhenDisplayLanguageChanges() {
        val picker = Picker(); val files = Files(); var title by mutableStateOf("Original receipt")
        compose.setContent { CompositionLocalProvider(LocalActivityResultRegistryOwner provides picker) { SpanishTestTheme {
            ReceiptPdf(title, "Transfer", listOf("Reference" to "FICTIONAL"), "No real money moved.", destination = files)
        } } }
        waitReady(); compose.onNodeWithTag("receipt-save").performClick()
        compose.runOnIdle { title = "Updated language receipt" }
        waitReady()
        compose.runOnIdle { picker.result(Uri.parse("content://fictional/snapshot")) }
        compose.waitUntil(5000) { files.bytes != null }
        if (Build.VERSION.SDK_INT >= 35) {
            val value = text(files.bytes!!).second
            assertTrue(value.contains("Original receipt")); assertFalse(value.contains("Updated language receipt"))
        }
    }
    @Test fun sessionClosureRejectsLatePickerResultAndDeletesNewDestination() {
        val picker = Picker(); val files = Files(); var active = true
        compose.setContent { CompositionLocalProvider(LocalActivityResultRegistryOwner provides picker) { SpanishTestTheme {
            ReceiptPdf("Bank receipt", "Transfer", listOf("Reference" to "FICTIONAL"), "Check bank history.", validate = { check(active) }, destination = files)
        } } }
        waitReady(); compose.onNodeWithTag("receipt-save").performClick()
        val uri = Uri.parse("content://fictional/expired")
        compose.runOnIdle { active = false; picker.result(uri) }
        compose.waitUntil(5000) { files.deleted == uri }
        assertEquals(0, files.writes); assertNull(files.bytes)
        compose.onNodeWithText(spanish(R.string.receipt_pdf_failed)).assertExists()
    }
    @Test fun providerFailureRemovesPartialCopyAndReportsOnlyLocalFailure() {
        val picker = Picker(); val files = Files().apply { fail = true }
        compose.setContent { CompositionLocalProvider(LocalActivityResultRegistryOwner provides picker) { SpanishTestTheme {
            ReceiptPdf("Unresolved receipt", "Transfer", listOf("Bank status" to "Pending"), "Check bank history.", destination = files)
        } } }
        waitReady(); compose.onNodeWithTag("receipt-save").performClick()
        val uri = Uri.parse("content://fictional/failed")
        compose.runOnIdle { picker.result(uri) }
        compose.waitUntil(5000) { files.deleted == uri }
        assertNull(files.bytes)
        compose.onNodeWithText(spanish(R.string.receipt_pdf_failed)).assertExists()
        compose.onNodeWithText(spanish(R.string.receipt_pdf_saved)).assertDoesNotExist()
    }
}
