package com.santacruz.modern

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.core.app.ActivityOptionsCompat
import com.santacruz.modern.network.*
import com.santacruz.modern.ui.*
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.OutputStream

@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class StatementSavingScreenTest {
    private val effectDispatcher = StandardTestDispatcher()
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>(effectContext = effectDispatcher)
    @Before fun queueRecompositionOnMain() {
        // Match the other IO-backed fixtures: Compose 1.7's default unconfined
        // dispatcher can resume effects on a file worker. Drain queued work on
        // Android main, including resumptions with no pending frame awaiter.
        compose.registerIdlingResource(object : IdlingResource {
            override val isIdleNow: Boolean
                get() { effectDispatcher.scheduler.runCurrent(); return true }
        })
    }
    private class Picker : ActivityResultRegistry(), ActivityResultRegistryOwner {
        override val activityResultRegistry get() = this
        var code = 0
        var intent: Intent? = null
        override fun <I, O> onLaunch(requestCode: Int, contract: ActivityResultContract<I, O>, input: I, options: ActivityOptionsCompat?) {
            code = requestCode
            intent = contract.createIntent(androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().targetContext, input)
        }
        fun result(uri: Uri?) { dispatchResult(code, if (uri == null) Activity.RESULT_CANCELED else Activity.RESULT_OK, uri?.let { Intent().setData(it) }) }
    }
    private class Files : StatementDestination {
        val names = java.util.concurrent.CopyOnWriteArrayList<String>()
        val completed = java.util.concurrent.ConcurrentHashMap<Uri, ByteArray>()
        val deleted = java.util.concurrent.CopyOnWriteArrayList<Uri>()
        var failWrite = 0
        @Volatile var writes = 0
        var writeGate: java.util.concurrent.CountDownLatch? = null
        override fun createPdf(folder: Uri, name: String): Uri {
            names += name
            return Uri.parse("content://fictional-documents/${names.size}")
        }
        override fun write(uri: Uri, writer: (OutputStream) -> Unit) {
            writes++
            val stream = ByteArrayOutputStream()
            check(writeGate?.await(10, java.util.concurrent.TimeUnit.SECONDS) != false) { "Fixture write was not released" }
            writer(stream)
            completed[uri] = stream.toByteArray()
            if (writes == failWrite) error("Synthetic storage failure")
        }
        override fun delete(uri: Uri): Boolean { deleted += uri; completed.remove(uri); return true }
    }
    private fun launch(bank: StatementFakeBank, files: Files, picker: Picker): MobileBankClient {
        val client = bank.client()
        val account = runBlocking { client.login("fake-user", "fake-password"); client.accounts().single() }
        compose.setContent { CompositionLocalProvider(LocalActivityResultRegistryOwner provides picker) {
            SpanishTestTheme { LiveStatementsScreen(client, account, {}, files) }
        } }
        compose.waitUntil(5000) { compose.onAllNodesWithTag("statements-save-selected").fetchSemanticsNodes().isNotEmpty() }
        return client
    }
    private fun scroll(tag: String) { compose.onNodeWithTag("statements-period-list").performScrollToNode(hasTestTag(tag)) }
    private fun bulkBank() = StatementFakeBank().apply { periods = """[
        {"DateStart":"2026-09-01","DateEnd":"2026-09-30","ExportStatement":true},
        {"DateStart":"2026-08-01","DateEnd":"2026-08-31","ExportStatement":true},
        {"DateStart":"2026-07-01","DateEnd":"2026-07-31","ExportStatement":false}]""" }
    /** Explicit emulator harness chooses a disposable folder in Android's real system picker. */
    @Test fun realFolderPickerSavesExactPdfBytesThroughAndroidProvider() {
        org.junit.Assume.assumeTrue(androidx.test.platform.app.InstrumentationRegistry.getArguments().getString("statementStorageSmoke") == "true")
        val bank = bulkBank(); val client = bank.client()
        val account = runBlocking { client.login("fake-user", "fake-password"); client.accounts().single() }
        val context = compose.activity
        val androidFiles = AndroidStatementDestination(context)
        val created = java.util.concurrent.CopyOnWriteArrayList<Uri>()
        val destination = object : StatementDestination by androidFiles {
            override fun createPdf(folder: Uri, name: String) = androidFiles.createPdf(folder, name).also { created += it }
        }
        compose.setContent { SpanishTestTheme { LiveStatementsScreen(client, account, {}, destination) } }
        compose.waitUntil(5000) { compose.onAllNodesWithTag("statements-select-all").fetchSemanticsNodes().isNotEmpty() }
        scroll("statements-select-all"); compose.onNodeWithTag("statements-select-all").performClick()
        compose.onNodeWithTag("statements-save-selected").performClick()
        compose.waitUntil(90_000) { created.size == 2 }
        compose.waitForIdle()
        try { created.forEach { uri -> assertArrayEquals(statementFixture(), context.contentResolver.openInputStream(uri)!!.use { it.readBytes() }) } }
        finally { created.forEach { androidFiles.delete(it) } }
    }
    @Test fun bulkSelectionDoesNotDownloadUntilFolderChosenAndKeepsExactBytesAndNames() {
        val bank = bulkBank(); val files = Files(); val picker = Picker(); launch(bank, files, picker)
        scroll("statement-check-2"); compose.onNodeWithTag("statement-check-2").assertIsNotEnabled()
        scroll("statements-select-all"); compose.onNodeWithTag("statements-select-all").performClick()
        compose.onNodeWithTag("statements-save-selected").performClick()
        assertEquals(Intent.ACTION_OPEN_DOCUMENT_TREE, picker.intent!!.action)
        assertFalse(bank.calls.any { it.responseType == BankResponseType.PDF })
        compose.runOnIdle { picker.result(Uri.parse("content://fictional-documents/tree/folder")) }
        compose.waitUntil(10_000) {
            // Drive Compose/worker synchronization on every poll, including before
            // the second file exists; do not short-circuit the UI observation.
            val saving = compose.onAllNodesWithTag("statements-cancel-save").fetchSemanticsNodes().isNotEmpty()
            files.completed.size == 2 && !saving
        }
        compose.onNodeWithTag("statements-save-result").assertTextContains("2 de 2", substring = true)
        assertEquals(listOf("statement-1234-2026-Sep.pdf", "statement-1234-2026-Aug.pdf"), files.names)
        files.completed.values.forEach { assertArrayEquals(statementFixture(), it) }
        assertTrue(files.deleted.isEmpty())
        compose.onNodeWithTag("statements-save-selected").assertIsNotEnabled()
        assertEquals(2, bank.calls.count { it.responseType == BankResponseType.PDF })
    }
    @Test fun canceledFolderPickerDoesNotDownloadAndRefreshClearsChecks() {
        val bank = bulkBank(); val files = Files(); val picker = Picker(); launch(bank, files, picker)
        scroll("statement-check-0"); compose.onNodeWithTag("statement-check-0").performClick()
        scroll("statements-save-selected"); compose.onNodeWithTag("statements-save-selected").performClick()
        compose.runOnIdle { picker.result(null) }
        compose.onNodeWithTag("statements-refresh").performClick()
        compose.waitUntil(5000) { bank.calls.count { it.url.contains("StatementDates") } == 2 }
        compose.onNodeWithTag("statements-save-selected").assertIsNotEnabled()
        assertFalse(bank.calls.any { it.responseType == BankResponseType.PDF })
        assertEquals(0, files.writes)
    }
    @Test fun partialFailureRetainsCompletedFilesAndRemainingSelection() {
        val bank = bulkBank(); val files = Files().apply { failWrite = 2 }; val picker = Picker(); launch(bank, files, picker)
        scroll("statements-select-all"); compose.onNodeWithTag("statements-select-all").performClick()
        compose.onNodeWithTag("statements-save-selected").performClick()
        compose.runOnIdle { picker.result(Uri.parse("content://fictional-documents/tree/folder")) }
        compose.waitUntil(5000) { files.deleted.isNotEmpty() }
        assertEquals(1, files.completed.size)
        assertEquals(listOf(Uri.parse("content://fictional-documents/2")), files.deleted)
        compose.onNodeWithTag("statements-save-result").assertTextContains("1 de 2", substring = true)
    }
    @Test fun cancelStopsTheBatchAndRemovesItsIncompleteFile() {
        val bank = bulkBank(); val files = Files().apply { writeGate = java.util.concurrent.CountDownLatch(1) }
        val picker = Picker(); launch(bank, files, picker)
        scroll("statements-select-all"); compose.onNodeWithTag("statements-select-all").performClick()
        compose.onNodeWithTag("statements-save-selected").performClick()
        compose.runOnIdle { picker.result(Uri.parse("content://fictional-documents/tree/folder")) }
        compose.waitUntil(5000) { files.writes == 1 }
        compose.onNodeWithTag("statements-cancel-save").performClick()
        compose.runOnIdle { files.writeGate!!.countDown() }
        compose.waitUntil(5000) { files.deleted.isNotEmpty() }
        assertTrue(files.completed.isEmpty())
        assertEquals(1, bank.calls.count { it.responseType == BankResponseType.PDF })
    }
    @Test fun individualSaveRemovesOnlyItsPreviouslyCheckedPeriodBeforeABulkSave() {
        val bank = bulkBank(); val files = Files(); val picker = Picker(); launch(bank, files, picker)
        scroll("statements-select-all"); compose.onNodeWithTag("statements-select-all").performClick()
        scroll("statement-period-0"); compose.onNodeWithTag("statement-period-0").performClick()
        compose.waitUntil(5000) { compose.onAllNodesWithTag("statement-save").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("statement-save").performClick()
        compose.runOnIdle { picker.result(Uri.parse("content://fictional-documents/single")) }
        compose.waitUntil(5000) { compose.onAllNodesWithTag("statements-save-result").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("statements-back").performClick()
        scroll("statement-check-0"); compose.onNodeWithTag("statement-check-0").assertIsOff()
        scroll("statement-check-1"); compose.onNodeWithTag("statement-check-1").assertIsOn()
        compose.runOnIdle { picker.intent = null }
        scroll("statements-save-selected")
        compose.onNodeWithTag("statements-save-selected").performScrollTo().assertIsDisplayed().assertIsEnabled().performClick()
        assertEquals(Intent.ACTION_OPEN_DOCUMENT_TREE, picker.intent?.action)
        compose.runOnIdle { picker.result(Uri.parse("content://fictional-documents/tree/folder")) }
        compose.waitUntil(10_000) {
            // Drive Compose/worker synchronization on every poll, including before
            // the second file exists; do not short-circuit the UI observation.
            val saving = compose.onAllNodesWithTag("statements-cancel-save").fetchSemanticsNodes().isNotEmpty()
            files.completed.size == 2 && !saving
        }
        compose.onNodeWithTag("statements-save-result").assertTextContains("1 de 1", substring = true)
        assertEquals(listOf("statement-1234-2026-Aug.pdf"), files.names)
        assertEquals(2, bank.calls.count { it.responseType == BankResponseType.PDF })
        compose.onNodeWithTag("statements-save-selected").assertIsNotEnabled()
    }

    @Test fun individualSaveUsesPreviewWithoutRedownloadingAndExpiredPickerCannotWrite() {
        val bank = StatementFakeBank(); val files = Files(); val picker = Picker(); val client = launch(bank, files, picker)
        scroll("statement-period-0"); compose.onNodeWithTag("statement-period-0").performClick()
        compose.waitUntil(5000) { compose.onAllNodesWithTag("statement-save").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("statement-save").performClick()
        assertEquals(Intent.ACTION_CREATE_DOCUMENT, picker.intent!!.action)
        assertEquals("statement-1234-2026-Sep.pdf", picker.intent!!.getStringExtra(Intent.EXTRA_TITLE))
        compose.runOnIdle { picker.result(Uri.parse("content://fictional-documents/single")) }
        compose.waitUntil(5000) { compose.onAllNodesWithTag("statements-save-result").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("statements-save-result").assertTextContains("1 de 1", substring = true)
        assertArrayEquals(statementFixture(), files.completed.values.single())
        assertEquals(1, bank.calls.count { it.responseType == BankResponseType.PDF })
        compose.waitForIdle(); compose.onNodeWithTag("statement-save").performClick()
        runBlocking { client.signOut() }
        compose.runOnIdle { picker.result(Uri.parse("content://fictional-documents/expired")) }
        compose.waitUntil(5000) { files.deleted.contains(Uri.parse("content://fictional-documents/expired")) }
        assertEquals(1, files.writes)
    }
}
