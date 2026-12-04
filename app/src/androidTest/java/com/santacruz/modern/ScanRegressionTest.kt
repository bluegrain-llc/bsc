package com.santacruz.modern

import android.app.Application
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.santacruz.modern.data.*
import com.santacruz.modern.ui.*
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.io.OutputStream
import android.content.SharedPreferences
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.test.resetMain
import kotlin.coroutines.CoroutineContext

/** Fictional data only; no owner device or banking transport. */
class ScanRegressionTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private fun freshViewModels(): Pair<AppViewModel, AppViewModel> {
        val application = compose.activity.application as Application
        application.getSharedPreferences("santacruz_demo", 0).edit().clear().commit()
        return AppViewModel(application) to AppViewModel(application)
    }

    @Test fun whitespaceAroundSavedDemoAccountRetainsExactTransferContinuation() {
        lateinit var model: AppViewModel
        var continued: Beneficiary? = null
        compose.runOnIdle { model = freshViewModels().first }
        val recipient = ScannedRecipient(" 000099887766 ", BeneficiaryKind.SAME_BANK, "Banco Santa Cruz", Currency.DOP, "Persona ficticia", true)
        compose.setContent { SantaCruzTheme {
            BeneficiariesScreen(model, model.state!!, {}, initialRecipient = recipient, onTransfer = { continued = it })
        } }
        compose.onNodeWithTag("demo-beneficiary-save").performScrollTo().performClick()
        compose.waitUntil(30_000) { !model.busy && model.state!!.beneficiaries.any { it.accountNumber == recipient.accountNumber.trim() } }
        compose.onNodeWithTag("demo-beneficiary-transfer").performScrollTo().performClick()
        assertEquals(model.state!!.beneficiaries.single { it.accountNumber == recipient.accountNumber.trim() }, continued)
    }

    @Test fun earlierProfileSaveCannotConfirmEditsMadeWhilePersistenceWasPending() {
        val preferences = compose.activity.getSharedPreferences("santacruz_demo", 0)
        preferences.edit().clear().commit()
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)
        var blockSave = false
        val application = object : Application() {
            override fun getSharedPreferences(name: String, mode: Int): SharedPreferences = object : SharedPreferences by preferences {
                override fun edit(): SharedPreferences.Editor {
                    val editor = preferences.edit()
                    return object : SharedPreferences.Editor by editor {
                        override fun putString(key: String?, value: String?): SharedPreferences.Editor {
                            editor.putString(key, value)
                            return this
                        }
                        override fun commit(): Boolean {
                            if (blockSave) {
                                entered.countDown()
                                check(release.await(30, TimeUnit.SECONDS)) { "Fixture save was not released" }
                            }
                            return editor.commit()
                        }
                    }
                }
            }
        }
        lateinit var model: AppViewModel
        compose.runOnIdle { model = AppViewModel(application) }
        compose.setContent { SpanishTestTheme { ProfileScreen(model, model.state!!, {}) } }
        compose.onNodeWithTag("demo-profile-name").performTextReplacement("Primer nombre ficticio")
        compose.runOnIdle { blockSave = true }
        try {
            compose.onNodeWithTag("demo-profile-save").performScrollTo().performClick()
            assertTrue(entered.await(10, TimeUnit.SECONDS))
            compose.onNodeWithTag("demo-profile-name").performScrollTo().performTextReplacement("Cambio aún sin guardar")
        } finally { release.countDown() }
        compose.waitUntil(30_000) { !model.busy }
        assertNull(model.error)
        assertEquals("Primer nombre ficticio", model.state!!.profile.name)
        compose.onNodeWithTag("demo-profile-name").assertTextContains("Cambio aún sin guardar")
        compose.onNodeWithText("Tu perfil de prueba se guardó correctamente.").assertDoesNotExist()
        compose.onNodeWithTag("demo-profile-save").performScrollTo().performClick()
        compose.waitUntil(30_000) { !model.busy && model.state!!.profile.name == "Cambio aún sin guardar" }
        compose.onNodeWithText("Tu perfil de prueba se guardó correctamente.").assertExists()
    }

    @Test fun staleDemoViewModelCannotOverwriteAnotherActivitysTransfer() {
        lateinit var first: AppViewModel
        lateinit var second: AppViewModel
        compose.runOnIdle {
            val models = freshViewModels(); first = models.first; second = models.second
            assertTrue(second.stageTransfer("dop-savings", "dop-current", null, "1.00", "Fixture"))
            second.authorize("123456")
        }
        compose.waitUntil(30_000) { !second.busy && second.receipt != null }
        val transferred = second.state!!
        compose.runOnIdle {
            val profile = first.state!!.profile
            first.updateProfile("Persona de prueba", profile.email, profile.phone) {}
        }
        compose.waitUntil(30_000) { !first.busy }
        assertNull(first.error)
        assertEquals(transferred.accounts, first.state!!.accounts)
        assertEquals(transferred.transactions, first.state!!.transactions)
        assertEquals(transferred.receipts, first.state!!.receipts)
    }

    @Test fun clearingDemoPayeeDisablesTotalBalanceUntilAChoiceIsMade() {
        lateinit var model: AppViewModel
        lateinit var focus: FocusManager
        compose.runOnIdle { model = freshViewModels().first }
        compose.setContent { SantaCruzTheme {
            focus = LocalFocusManager.current
            PaymentsScreen(model, model.state!!, "dop-savings")
        } }
        compose.onNodeWithTag("demo-payment-total").performScrollTo().assertIsEnabled()
        compose.onNode(hasSetTextAction() and hasAnyAncestor(hasTestTag("demo-payment-recipient"))).performScrollTo().performTextInput("missing fixture")
        // End the Compose text-input session instead of asking Espresso's root view
        // to close a keyboard whose served view is the Compose host on API 36.
        compose.runOnIdle { focus.clearFocus(force = true) }
        compose.onNodeWithTag("demo-payment-total").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithTag("payment-next").assertIsNotEnabled()
        assertNull(model.pending)
    }

    @Test fun deletingTheNewDemoBeneficiaryRemovesItsTransferShortcut() {
        lateinit var model: AppViewModel
        compose.runOnIdle { model = freshViewModels().first }
        val recipient = ScannedRecipient("000099887766", BeneficiaryKind.SAME_BANK, "Banco Santa Cruz", Currency.DOP, "Persona ficticia", true)
        compose.setContent { SantaCruzTheme {
            BeneficiariesScreen(model, model.state!!, {}, initialRecipient = recipient, onTransfer = { fail("Deleted recipient continued") })
        } }
        compose.onNodeWithTag("demo-beneficiary-save").performScrollTo().performClick()
        compose.waitUntil(30_000) { !model.busy && model.state!!.beneficiaries.any { it.accountNumber == recipient.accountNumber } }
        compose.onNodeWithTag("demo-beneficiary-transfer").assertExists()
        val beneficiary = model.state!!.beneficiaries.single { it.accountNumber == recipient.accountNumber }
        compose.onNodeWithTag("demo-beneficiary-delete-${beneficiary.id}").performScrollTo().performClick()
        compose.onNodeWithTag("demo-beneficiary-confirm-delete").performClick()
        compose.waitUntil(30_000) { !model.busy && model.state!!.beneficiaries.none { it.id == beneficiary.id } }
        compose.onNodeWithTag("demo-beneficiary-transfer").assertDoesNotExist()
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test fun cancellationAfterStatementWriteStillRecordsCompletionAndKeepsTheFile() = runBlocking {
        val queued = CountDownLatch(1)
        val main = StandardTestDispatcher()
        val dispatchLock = Any()
        var draining = false
        val dispatcher = object : CoroutineDispatcher() {
            override fun dispatch(context: CoroutineContext, block: Runnable) {
                synchronized(dispatchLock) {
                    if (draining) Dispatchers.Default.dispatch(context, block)
                    else main.dispatch(context, block)
                }
                queued.countDown()
            }
        }
        val deleted = mutableListOf<Uri>()
        val uri = Uri.parse("content://fixture/completed-document")
        val destination = object : StatementDestination {
            override fun createPdf(folder: Uri, name: String) = uri
            override fun write(uri: Uri, writer: (OutputStream) -> Unit) {
                java.io.ByteArrayOutputStream().use(writer)
            }
            override fun delete(uri: Uri): Boolean { deleted += uri; return true }
        }
        var completed = 0
        var selected = true
        Dispatchers.setMain(dispatcher)
        var job: Job? = null
        try {
            job = launch(Dispatchers.Default) {
                saveStatementDocument(destination, uri, {}, onSaved = { completed++; selected = false }) { output, _ -> output.write(42) }
            }
            assertTrue("Completed save never queued its Main callback", queued.await(10, TimeUnit.SECONDS))
            job.cancel()
            main.scheduler.runCurrent()
            withTimeout(10_000) { job.join() }
            assertEquals(1, completed)
            assertFalse(selected)
            assertTrue(deleted.isEmpty())
        } finally {
            try {
                job?.cancel()
                // Future dispatches must not join a manual queue that was already drained.
                synchronized(dispatchLock) { draining = true }
                main.scheduler.runCurrent()
                withContext(NonCancellable) { withTimeout(10_000) { job?.join() } }
            } finally { Dispatchers.resetMain() }
        }
    }

    @Test fun cancellationDuringSuccessfulProviderCloseKeepsAndCountsTheStatement() = runBlocking {
        val closing = CountDownLatch(1)
        val finishClose = CountDownLatch(1)
        val uri = Uri.parse("content://fixture/closed-document")
        var completed = 0
        var retained: ByteArray? = null
        var deleted = false
        val destination = object : StatementDestination {
            override fun createPdf(folder: Uri, name: String) = uri
            override fun write(uri: Uri, writer: (OutputStream) -> Unit) {
                val stream = java.io.ByteArrayOutputStream()
                writer(stream)
                closing.countDown()
                check(finishClose.await(10, TimeUnit.SECONDS)) { "Fixture close was not released" }
                stream.close()
                retained = stream.toByteArray()
            }
            override fun delete(uri: Uri): Boolean { deleted = true; retained = null; return true }
        }
        val job = launch(Dispatchers.Default) {
            saveStatementDocument(destination, uri, {}, onSaved = { completed++ }) { output, _ -> output.write(42) }
        }
        try {
            assertTrue("Provider never began closing", closing.await(10, TimeUnit.SECONDS))
            job.cancel()
        } finally {
            finishClose.countDown()
            job.cancel()
            withContext(NonCancellable) { withTimeout(10_000) { job.join() } }
        }
        assertEquals(1, completed)
        assertArrayEquals(byteArrayOf(42), retained)
        assertFalse(deleted)
    }

    @Test fun expiredSessionAfterProviderCloseDeletesTheStatementWithoutCountingIt() = runBlocking {
        val uri = Uri.parse("content://fixture/expired-document")
        var valid = true
        var completed = false
        var deleted = false
        val destination = object : StatementDestination {
            override fun createPdf(folder: Uri, name: String) = uri
            override fun write(uri: Uri, writer: (OutputStream) -> Unit) {
                java.io.ByteArrayOutputStream().use(writer)
                valid = false
            }
            override fun delete(uri: Uri): Boolean { deleted = true; return true }
        }
        try {
            saveStatementDocument(destination, uri, { check(valid) { "Expired fictional session" } },
                onSaved = { completed = true }) { output, _ -> output.write(42) }
            fail("Expired session completed a save")
        } catch (expected: IllegalStateException) { assertEquals("Expired fictional session", expected.message) }
        assertTrue(deleted)
        assertFalse(completed)
    }

    @Test fun cancellationBeforeIoDispatchDeletesTheNewStatementDestination() = runBlocking {
        val deleted = mutableListOf<Uri>()
        val uri = Uri.parse("content://fixture/new-document")
        val destination = object : StatementDestination {
            override fun createPdf(folder: Uri, name: String) = uri
            override fun write(uri: Uri, writer: (OutputStream) -> Unit) { fail("Canceled write started") }
            override fun delete(uri: Uri): Boolean { deleted += uri; return true }
        }
        // Call directly from a coroutine whose cancellation occurs before the IO dispatch.
        val job = launch(start = CoroutineStart.UNDISPATCHED) {
            currentCoroutineContext().cancel()
            try { saveStatementDocument(destination, uri, {}) { _, _ -> fail("Canceled writer started") } }
            catch (_: CancellationException) { }
        }
        job.join()
        assertEquals(listOf(uri), deleted)
    }
}
