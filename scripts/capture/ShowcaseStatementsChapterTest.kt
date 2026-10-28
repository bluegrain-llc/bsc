package com.santacruz.modern

import android.app.Activity
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.core.app.ActivityOptionsCompat
import androidx.test.platform.app.InstrumentationRegistry
import com.santacruz.modern.data.Account
import com.santacruz.modern.network.*
import com.santacruz.modern.ui.LiveStatementsScreen
import com.santacruz.modern.ui.StatementDestination
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.OutputStream
import java.net.URI
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.abs
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

/** Capture-only statement UI. Android picker/chooser requests are intercepted, never drawn as fake UI. */
class ShowcaseStatementsChapterTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private var activeClient: MobileBankClient? = null

    private class StatementsChapterBank(private val bulk: Boolean) : BankTransport {
        val calls = CopyOnWriteArrayList<BankRequest>()
        val unexpected = CopyOnWriteArrayList<String>()
        override suspend fun execute(request: BankRequest): BankHttpResponse {
            calls += request
            val path = URI(request.url).path
            val body = when (request.method to path) {
                "POST" to "/auth/api/auth/initAnonymous" ->
                    """{"Code":"0000","Data":{"Token":"fictional-statements-public","SessionTimeout":30}}"""
                "POST" to "/auth/api/auth/init/" ->
                    """{"Code":"0000","Data":{"Token":"fictional-statements-private","isDeviceSecure":true,"SessionTimeout":30}}"""
                "GET" to "${BankProtocol.API}summary/summary/accounts" ->
                    """[{"accountNumber":"001234","accountCurrency":"DOP","accountType":"SAVINGS","alias":"Cuenta ficticia","availableBalance":100}]"""
                "GET" to "${BankProtocol.API}account/getStatementDates" -> {
                    check(Uri.parse(request.url).getQueryParameter("accountNumber") == "001234")
                    if (bulk) """[{"DateStart":"2026-09-01","DateEnd":"2026-09-30","ExportStatement":true},{"DateStart":"2026-08-01","DateEnd":"2026-08-31","ExportStatement":true},{"DateStart":"2026-07-01","DateEnd":"2026-07-31","ExportStatement":false}]"""
                    else """[{"DateStart":"2026-09-01","DateEnd":"2026-09-30","ExportStatement":true},{"DateStart":"2026-08-01","DateEnd":"2026-08-31","ExportStatement":false}]"""
                }
                "GET" to "${BankProtocol.API}account/getAccountStatementDownloadFile" -> {
                    val query = Uri.parse(request.url)
                    check(query.getQueryParameter("accountNumber") == "001234")
                    val range = query.getQueryParameter("startDate") to query.getQueryParameter("endDate")
                    check(range == ("2026-09-01" to "2026-09-30") ||
                        (bulk && range == ("2026-08-01" to "2026-08-31")))
                    check(request.responseType == BankResponseType.PDF)
                    return BankHttpResponse(200, "", fictionalPdf(), "application/pdf")
                }
                else -> {
                    unexpected += "${request.method} $path"
                    error("Unexpected statements capture route: ${request.method} $path")
                }
            }
            return BankHttpResponse(200, body)
        }
        fun client() = MobileBankClient(
            ClientSigningConfiguration("fictional-statements-app", "fictional-statements-secret"),
            DeviceIdentity("fictional-statements-device", "Pixel", "Google", "Android"), this,
            tokenCode = { _, _, _ -> null }, tokenRecoveryMarker = { null },
        )
        fun downloads() = calls.count { it.responseType == BankResponseType.PDF }
    }

    private class StatementsChapterPicker : ActivityResultRegistry(), ActivityResultRegistryOwner {
        override val activityResultRegistry get() = this
        var requestCode = 0
        var intent: Intent? = null
        override fun <I, O> onLaunch(code: Int, contract: ActivityResultContract<I, O>, input: I,
            options: ActivityOptionsCompat?) {
            requestCode = code
            intent = contract.createIntent(InstrumentationRegistry.getInstrumentation().targetContext, input)
        }
        fun result(uri: Uri?) {
            dispatchResult(requestCode, if (uri == null) Activity.RESULT_CANCELED else Activity.RESULT_OK,
                uri?.let { Intent().setData(it) })
        }
    }

    private class StatementsChapterFiles : StatementDestination {
        val names = CopyOnWriteArrayList<String>()
        val completed = ConcurrentHashMap<Uri, ByteArray>()
        val deleted = CopyOnWriteArrayList<Uri>()
        override fun createPdf(folder: Uri, name: String): Uri {
            check(folder == Uri.parse("content://fictional-statements/tree/capture"))
            names += name
            return Uri.parse("content://fictional-statements/document/${names.size}")
        }
        override fun write(uri: Uri, writer: (OutputStream) -> Unit) {
            val stream = ByteArrayOutputStream()
            writer(stream)
            completed[uri] = stream.toByteArray()
        }
        override fun delete(uri: Uri): Boolean {
            deleted += uri
            completed.remove(uri)
            return true
        }
    }

    private companion object {
        // One stable byte array is both the mock bank response and the expected
        // saved/shared document. Native PDF text follows the recording language.
        private val pdfBytes: ByteArray by lazy {
            val document = android.graphics.pdf.PdfDocument()
            val paint = android.graphics.Paint().apply {
                color = android.graphics.Color.BLACK
                textSize = 14f
                typeface = android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.NORMAL)
            }
            val pages = listOf(
                listOf("ESTADO DE CUENTA FICTICIO", "Cuenta ficticia 001234 — Septiembre 2026",
                    "Saldo inicial: DOP 100.00", "Compra ficticia: DOP 25.00", "Saldo final: DOP 75.00",
                    "SOLO DATOS DE PRUEBA — SIN OPERACIONES REALES"),
                listOf("ESTADO FICTICIO — SEGUNDA PÁGINA", "Esta página demuestra la navegación PDF nativa."),
            )
            pages.forEachIndexed { index, lines ->
                val page = document.startPage(android.graphics.pdf.PdfDocument.PageInfo.Builder(595, 842, index + 1).create())
                var y = 60f
                lines.forEach { text ->
                    var line = ""
                    ShowcaseLocale.text(text).split(" ").forEach { word ->
                        val next = if (line.isEmpty()) word else "$line $word"
                        if (paint.measureText(next) > 535f && line.isNotEmpty()) {
                            page.canvas.drawText(line, 28f, y, paint)
                            y += 22f
                            line = word
                        } else line = next
                    }
                    page.canvas.drawText(line, 28f, y, paint)
                    y += 34f
                }
                document.finishPage(page)
            }
            java.io.ByteArrayOutputStream().use { stream ->
                document.writeTo(stream)
                document.close()
                stream.toByteArray()
            }
        }
        fun fictionalPdf(): ByteArray = pdfBytes.copyOf()
    }

    private fun load(bank: StatementsChapterBank): Pair<MobileBankClient, Account> {
        val client = bank.client().also { activeClient = it }
        val account = runBlocking {
            client.login("fictional-statements-user", "fictional-statements-password")
            client.accounts().single()
        }
        // No login UI or recording events during authenticated fixture preparation.
        assertEquals(0, bank.downloads())
        assertFalse(bank.calls.any { URI(it.url).path.endsWith("getStatementDates") })
        return client to account
    }

    private fun waitFor(tag: String) = compose.waitUntil(10_000) {
        compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    }

    private fun readable(tag: String): Boolean {
        val node = compose.onNodeWithTag(tag)
        if (!node.isDisplayed()) return false
        val clipped = node.getBoundsInRoot()
        val full = node.getUnclippedBoundsInRoot()
        return abs(clipped.top.value - full.top.value) <= 1f &&
            abs(clipped.bottom.value - full.bottom.value) <= 1f
    }

    private fun reveal(tag: String, up: Boolean) {
        repeat(5) {
            if (readable(tag)) return
            compose.onNodeWithTag("statements-period-list").showcaseSwipe(up)
        }
        assertTrue("Statement capture control must be fully readable: $tag", readable(tag))
    }

    @After fun closeFixtureSession() { activeClient?.clearSession() }

    @Test fun cataloguePreviewPagesZoomAndExplicitShare() {
        val bank = StatementsChapterBank(bulk = false)
        val (client, account) = load(bank)
        val shared = AtomicReference<Intent?>()
        val wrapper = object : ContextWrapper(compose.activity) {
            override fun startActivity(intent: Intent) { shared.set(intent) }
        }
        compose.setContent {
            CompositionLocalProvider(LocalContext provides wrapper) {
                SpanishTestTheme { LiveStatementsScreen(client, account, {}) }
            }
        }
        waitFor("statement-period-0")
        compose.onNodeWithText("•••• 1234", substring = true).assertIsDisplayed()
        compose.onNodeWithTag("statements-save-selected").assertIsNotEnabled()
        showcaseBeat("statements-01-catalogue-privacy", 8000)
        reveal("statement-period-1", up = true)
        compose.onNodeWithTag("statement-period-1").assertIsNotEnabled()
        compose.onNodeWithTag("statement-check-1").assertIsNotEnabled()
        showcaseBeat("statements-01-unavailable-period", 6000)
        reveal("statement-period-0", up = false)
        assertEquals(0, bank.downloads())
        compose.onNodeWithTag("statement-period-0").showcaseClick()
        waitFor("statement-viewer")
        compose.onNodeWithTag("statement-page").assertTextEquals("Página 1 de 2")
        compose.onNodeWithTag("statement-previous").assertIsNotEnabled()
        compose.onNodeWithTag("statement-save").assertIsEnabled()
        assertNull(shared.get())
        showcaseBeat("statements-02-pdf-first-page", 8000)
        compose.onNodeWithTag("statement-next").showcaseClick()
        // Rendering runs on Dispatchers.IO. Fast rehearsal skips the pacing hold,
        // so wait for the real page result before asserting it or tapping Zoom.
        compose.waitUntil(10_000) {
            compose.onAllNodesWithText("Página 2 de 2").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("statement-page").assertTextEquals("Página 2 de 2")
        compose.onNodeWithTag("statement-next").assertIsNotEnabled()
        compose.onNodeWithTag("statement-zoom").showcaseClick()
        assertEquals(1, bank.downloads())
        compose.onNodeWithTag("statement-share").showcaseClick()
        compose.waitUntil(5000) { shared.get() != null }
        val chooser = shared.get()!!
        assertEquals(Intent.ACTION_CHOOSER, chooser.action)
        @Suppress("DEPRECATION") val send = chooser.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)!!
        assertEquals(Intent.ACTION_SEND, send.action)
        assertEquals("application/pdf", send.type)
        assertTrue(send.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
        assertEquals("statement-1234-2026-Sep.pdf", send.getStringExtra(Intent.EXTRA_TITLE))
        val uri = send.clipData!!.getItemAt(0).uri
        assertArrayEquals(fictionalPdf(), context.contentResolver.openInputStream(uri)!!.use { it.readBytes() })
        ShowcasePacing.log(JSONObject().put("type", "fixture-boundary").put("action", "statement-share")
            .put("detail", "Android chooser request intercepted; no recipient selected"))
        showcaseBeat("statements-02-explicit-share-request", 8000)
        val previews = File(context.cacheDir, "statement-previews").listFiles().orEmpty()
        assertTrue(previews.isNotEmpty())
        compose.onNodeWithTag("statements-back").showcaseClick()
        waitFor("statement-period-0")
        assertTrue(previews.none { it.exists() })
        assertEquals(1, bank.downloads())
        assertTrue(bank.unexpected.isEmpty())
    }

    @Test fun selectedPeriodsCancelThenSaveExactPdfsAfterFolderCallback() {
        val bank = StatementsChapterBank(bulk = true)
        val (client, account) = load(bank)
        val files = StatementsChapterFiles()
        val picker = StatementsChapterPicker()
        compose.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides picker) {
                SpanishTestTheme { LiveStatementsScreen(client, account, {}, files) }
            }
        }
        waitFor("statement-period-0")
        showcaseBeat("statements-03-selection-help", 6000)
        reveal("statement-check-2", up = true)
        compose.onNodeWithTag("statement-check-2").assertIsNotEnabled()
        compose.onNodeWithTag("statement-period-2").assertIsNotEnabled()
        reveal("statements-select-all", up = false)
        compose.onNodeWithTag("statements-select-all").showcaseClick()
        compose.onNodeWithTag("statements-save-selected").assertIsEnabled().assertTextEquals("Guardar selección (2)")
        assertEquals(0, bank.downloads())
        showcaseBeat("statements-03-selected-periods", 6000)
        compose.onNodeWithTag("statements-save-selected").showcaseClick()
        assertEquals(Intent.ACTION_OPEN_DOCUMENT_TREE, picker.intent!!.action)
        assertEquals(0, bank.downloads())
        ShowcasePacing.log(JSONObject().put("type", "fixture-boundary").put("action", "folder-picker")
            .put("detail", "Android folder picker intercepted; synthetic cancel callback"))
        compose.runOnIdle { picker.result(null) }
        compose.onNodeWithTag("statements-save-selected").assertIsEnabled().assertTextEquals("Guardar selección (2)")
        assertEquals(0, bank.downloads())
        assertTrue(files.completed.isEmpty())
        showcaseBeat("statements-03-cancel-keeps-selection", 5000)
        compose.onNodeWithTag("statements-save-selected").showcaseClick()
        assertEquals(Intent.ACTION_OPEN_DOCUMENT_TREE, picker.intent!!.action)
        assertEquals(0, bank.downloads())
        assertTrue(files.names.isEmpty())
        showcaseBeat("statements-03-before-simulated-folder-result", 5000)
        ShowcasePacing.log(JSONObject().put("type", "fixture-boundary").put("action", "folder-picker")
            .put("detail", "Synthetic folder callback and in-memory destination; no system picker UI"))
        compose.runOnIdle { picker.result(Uri.parse("content://fictional-statements/tree/capture")) }
        compose.waitUntil(10_000) {
            files.completed.size == 2 &&
                compose.onAllNodesWithTag("statements-cancel-save").fetchSemanticsNodes().isEmpty()
        }
        compose.onNodeWithTag("statements-save-result").assertTextContains("2 de 2", substring = true)
        compose.onNodeWithTag("statements-save-selected").assertIsNotEnabled().assertTextEquals("Guardar selección (0)")
        assertEquals(listOf("statement-1234-2026-Sep.pdf", "statement-1234-2026-Aug.pdf"), files.names.toList())
        files.completed.values.forEach { assertArrayEquals(fictionalPdf(), it) }
        assertTrue(files.deleted.isEmpty())
        assertEquals(2, bank.downloads())
        assertTrue(bank.unexpected.isEmpty())
        showcaseBeat("statements-03-save-result", 8000)
    }
}
