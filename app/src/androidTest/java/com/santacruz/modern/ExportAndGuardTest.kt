package com.santacruz.modern

import androidx.core.content.FileProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.santacruz.modern.network.PersistentSubmissionGuard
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
