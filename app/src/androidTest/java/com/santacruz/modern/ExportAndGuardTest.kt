package com.santacruz.modern

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import androidx.core.content.FileProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.santacruz.modern.network.PersistentSubmissionGuard
import com.santacruz.modern.network.BankApiException
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class ExportAndGuardTest {
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    @Test fun moneyMarkerSurvivesIndependentAdministrativeReconciliationAndRecreation() {
        val preferences = context.getSharedPreferences("santacruz_submission_safety", 0)
        preferences.edit().clear().commit()
        val money = PersistentSubmissionGuard(context)
        val admin = PersistentSubmissionGuard(context, "beneficiaries")
        val cards = PersistentSubmissionGuard(context, "cards")
        try {
            val moneyMarker = money.begin()
            assertFalse(admin.isOutstanding())
            cards.begin()
            admin.begin(); admin.acknowledgeReconciled()
            assertTrue(PersistentSubmissionGuard(context, "cards").isOutstanding())
            cards.acknowledgeReconciled()
            assertTrue(PersistentSubmissionGuard(context).isOutstanding())
            assertFalse(PersistentSubmissionGuard(context, "beneficiaries").isOutstanding())
            money.resolve(moneyMarker)
            assertFalse(money.isOutstanding())
        } finally { preferences.edit().clear().commit() }
    }
    /** Strong partial-success model: delegate commit changes memory/disk, then the wrapper reports failure.
     * This is controlled fault injection, not a claim that every Android disk failure commits to disk. */
    private class AfterRemovalFailureContext(base: Context) : ContextWrapper(base) {
        override fun getApplicationContext(): Context = this
        override fun getSharedPreferences(name: String, mode: Int): SharedPreferences {
            val actual = baseContext.applicationContext.getSharedPreferences(name, mode)
            if (name != "santacruz_submission_safety") return actual
            return object : SharedPreferences by actual {
                override fun edit(): SharedPreferences.Editor {
                    val editor = actual.edit()
                    var removesMarker = false
                    return object : SharedPreferences.Editor by editor {
                        override fun remove(key: String?): SharedPreferences.Editor {
                            if (key?.startsWith("outstanding_operation") == true) removesMarker = true
                            editor.remove(key)
                            return this
                        }
                        override fun commit(): Boolean {
                            val committed = editor.commit()
                            return if (removesMarker) false else committed
                        }
                    }
                }
            }
        }
    }

    private fun verifyAfterMemoryRemovalFailure(scope: String, reconciliation: Boolean) {
        val healthy = PersistentSubmissionGuard(context, scope)
        val other = PersistentSubmissionGuard(context, "${scope}_other")
        healthy.acknowledgeReconciled(); other.acknowledgeReconciled()
        try {
            val faultyContext = AfterRemovalFailureContext(context)
            val guard = PersistentSubmissionGuard(faultyContext, scope)
            val originalMarker = guard.begin()
            val otherMarker = other.begin()
            try {
                if (reconciliation) guard.acknowledgeReconciled() else guard.resolve(originalMarker)
                fail("The simulated failed removal must report a storage error")
            } catch (failure: BankApiException) { assertEquals("SAFETY_STORAGE", failure.code) }
            val recreated = PersistentSubmissionGuard(faultyContext, scope)
            assertEquals("Current and recreated guards must retain protection after memory changed",
                listOf(true, true), listOf(guard.isOutstanding(), recreated.isOutstanding()))
            assertTrue(other.isOutstanding())
            try {
                recreated.begin()
                fail("An unresolved operation must block a new marker")
            } catch (failure: BankApiException) { assertEquals("UNKNOWN_OUTCOME", failure.code) }
            // Resolving with the original opaque value proves restoration did not invent another marker.
            healthy.resolve(originalMarker)
            assertFalse(guard.isOutstanding())
            assertFalse(recreated.isOutstanding())
            assertTrue(other.isOutstanding())
            other.resolve(otherMarker)
            assertFalse(other.isOutstanding())
        } finally {
            healthy.acknowledgeReconciled(); other.acknowledgeReconciled()
        }
    }

    @Test fun failedReconciliationRemovalKeepsOpaqueMarkerAfterPreferenceMemoryChanges() =
        verifyAfterMemoryRemovalFailure("guard_memory_ack", reconciliation = true)

    @Test fun failedResolvedRemovalKeepsOpaqueMarkerAfterPreferenceMemoryChanges() =
        verifyAfterMemoryRemovalFailure("guard_memory_resolve", reconciliation = false)

    @Test fun staleExportsAreRemovedWhileFreshFilesAndSavedDocumentsSurvive() {
        val directory = File(context.cacheDir, "exports").apply { mkdirs() }
        // A stand-in for a document provider's persistent directory, outside export cache.
        val savedDirectory = File(context.filesDir, "cleanup-provider-fixture").apply { mkdirs() }
        val now = System.currentTimeMillis()
        val files = mutableListOf<File>()
        try {
            for (extension in listOf("csv", "png", "pdf")) {
                for ((prefix, parent, age) in listOf(
                    Triple("stale", directory, 25 * 60 * 60 * 1000L),
                    Triple("fresh", directory, 60 * 60 * 1000L),
                    Triple("saved", savedDirectory, 25 * 60 * 60 * 1000L),
                )) {
                    val file = File(parent, "cleanup-$prefix.$extension").apply { writeText("synthetic $extension") }
                    files += file
                    assertTrue(file.setLastModified(now - age))
                }
            }
            com.santacruz.modern.ui.cleanupMovementExports(context)
            files.forEach { file ->
                if (file.name.startsWith("cleanup-stale")) assertFalse(file.exists())
                else assertEquals("synthetic ${file.extension}", file.readText())
            }
        } finally { files.forEach { it.delete() }; savedDirectory.delete() }
    }

    @Test fun cleanupPreservesDocumentsSavedThroughAndroidsDownloadProvider() {
        org.junit.Assume.assumeTrue(android.os.Build.VERSION.SDK_INT >= 29)
        val resolver = context.contentResolver
        val values = android.content.ContentValues().apply {
            put(android.provider.MediaStore.Downloads.DISPLAY_NAME, "bsc-cleanup-${java.util.UUID.randomUUID()}.pdf")
            put(android.provider.MediaStore.Downloads.MIME_TYPE, "application/pdf")
            put(android.provider.MediaStore.Downloads.RELATIVE_PATH, "Download/bsc-test")
            put(android.provider.MediaStore.Downloads.IS_PENDING, 1)
        }
        val uri = resolver.insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)!!
        val bytes = "%PDF-1.4 synthetic saved document".toByteArray()
        try {
            resolver.openOutputStream(uri)!!.use { it.write(bytes) }
            resolver.update(uri, android.content.ContentValues().apply {
                put(android.provider.MediaStore.Downloads.IS_PENDING, 0)
            }, null, null)
            com.santacruz.modern.ui.cleanupMovementExports(context)
            assertArrayEquals(bytes, resolver.openInputStream(uri)!!.use { it.readBytes() })
        } finally { resolver.delete(uri, null, null) }
    }

    @Test fun exportProviderReadsOnlyExplicitExportCacheAndRejectsOtherPrivateFiles() {
        val directory = File(context.cacheDir, "exports").apply { mkdirs() }
        val export = File(directory, "provider-test.csv").apply { writeText("moneda,monto\r\nDOP,-2.50\r\n") }
        val other = File(context.filesDir, "private-test.txt").apply { writeText("not an export") }
        try {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.exports", export)
            assertEquals("content", uri.scheme)
            assertEquals(export.readText(), context.contentResolver.openInputStream(uri)!!.bufferedReader().use { it.readText() })
            try { FileProvider.getUriForFile(context, "${context.packageName}.exports", other); fail("Private file exposed") }
            catch (_: IllegalArgumentException) { }
        } finally { export.delete(); other.delete() }
    }
}
