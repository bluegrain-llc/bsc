package com.santacruz.modern

import androidx.core.content.FileProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.santacruz.modern.ui.*
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class StatementPdfTest {
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    @Test fun previewIsPrivateAndOnlyExplicitExportPreservesOriginalBankBytes() {
        val original = statementFixture()
        val doc = StatementPdfDocument.open(context, original)
        val other = StatementPdfDocument.open(context, original)
        val files = File(context.cacheDir, "statement-previews").listFiles().orEmpty()
        var exported: File? = null
        try {
            assertEquals(2, doc.pageCount)
            assertTrue(doc.canPreview)
            assertArrayEquals(original, doc.printBytes())
            val image = doc.render(1)
            assertTrue(image.width <= 2048 && image.height <= 3072); image.recycle()
            for (file in files) {
                try { FileProvider.getUriForFile(context, "${context.packageName}.exports", file); fail("Preview exposed before sharing") }
                catch (_: IllegalArgumentException) { }
            }
            val orphan = File(context.cacheDir, "statement-previews/abandoned.pdf").apply { writeBytes(original) }
            StatementPdfDocument.cleanup(context)
            assertFalse(orphan.exists()); assertTrue(files.all { it.exists() })
            exported = doc.export(context)
            assertArrayEquals(original, exported.readBytes())
            doc.close(); assertTrue(exported.exists())
            try { doc.printBytes(); fail("Closed preview printed") } catch (_: IllegalStateException) { }
            assertEquals(2, other.pageCount)
            exported.setLastModified(System.currentTimeMillis() - 2 * 24 * 60 * 60_000L)
            cleanupMovementExports(context); assertFalse(exported.exists())
        } finally { doc.close(); other.close(); exported?.delete() }
        assertTrue(files.none { it.exists() })
    }
    @Test fun damagedPdfDoesNotLeaveAPreviewFile() {
        val directory = File(context.cacheDir, "statement-previews")
        StatementPdfDocument.cleanup(context)
        try { StatementPdfDocument.open(context, "%PDF-1.4\nnot a valid document\n%%EOF".toByteArray()); fail("Broken PDF accepted") }
        catch (_: java.io.IOException) { } catch (_: IllegalArgumentException) { }
        assertTrue(directory.listFiles().orEmpty().isEmpty())
    }
    @Test fun passwordProtectedPdfIsRetainedForExplicitExport() {
        val original = statementFixture(true)
        StatementPdfDocument.open(context, original).use { document ->
            assertFalse(document.canPreview)
            assertArrayEquals(original, document.printBytes())
            val exported = document.export(context)
            try { assertArrayEquals(original, exported.readBytes()) } finally { exported.delete() }
        }
    }
}
