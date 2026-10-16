package com.santacruz.modern

import androidx.test.platform.app.InstrumentationRegistry
import com.santacruz.modern.i18n.*
import org.junit.Assert.*
import org.junit.Test

/** Tests the Android HTML parser with synthetic bank prose, never personal data. */
class BankHtmlTest {
    private fun text(value: String) = plainBankText(value).toString()

    @Test fun rawAndEscapedTemplatesKeepParagraphsWithoutMarkup() {
        val raw = "<p>Contrato &amp; condiciones</p><p>No autoriza pagos.<br>Conserve una copia.</p>"
        val expected = "Contrato & condiciones\n\nNo autoriza pagos.\nConserve una copia."
        assertEquals(expected, text(raw))
        fun escape(value: String) = value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
        assertEquals(expected, text(escape(raw)))
        assertEquals(expected, text(escape(escape(raw))))
        assertEquals("Código requerido", text("&#60;b&#62;Código requerido&#60;/b&#62;"))
    }

    @Test fun documentMetadataIsHiddenAndTableValuesRemainSeparated() {
        val result = text("<html><head><title>Plantilla</title><style>p { padding-inline-start: 8px; }</style></head>" +
            "<body><!-- internal --><p>Condiciones</p><script>run()</script>" +
            "<table><tr><td>Comisión</td><td>RD$ 0</td></tr><tr><td>Plazo</td><td>30 días</td></tr></table></body></html>")
        assertEquals("Condiciones\n\nComisión · RD$ 0\nPlazo · 30 días", result)
    }

    @Test fun plainTextWhitespaceComparisonsAndLiteralAngleBracketsSurvive() {
        val plain = "  Primera línea\nSegunda línea: 2 < 5 y 9 > 3\n<cliente@example.test>  "
        assertEquals(plain, text(plain))
        assertEquals("A & B\nC < 5", text("A &amp; B\nC &lt; 5"))
        assertEquals("Use <b> como texto", text("<p>Use &lt;b&gt; como texto</p>"))
        assertEquals("\n\n", text("\n\n"))
    }

    @Test fun joinedBankMessagesRetainResourceResolutionAndSeparators() {
        val resource = message(R.string.nt_request_failed)
        val plural = pluralMessage(R.plurals.movement_count, 2, 2)
        assertSame(resource, plainBankText(resource))
        assertSame(plural, plainBankText(plural))
        val combined = joinedText(resource, "\n\n", joinedText("&lt;b&gt;Banco: rechazo&lt;/b&gt;", " (FAKE)"))
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals(resource.resolve(context) + "\n\nBanco: rechazo (FAKE)", plainBankText(combined).resolve(context))
    }
}
