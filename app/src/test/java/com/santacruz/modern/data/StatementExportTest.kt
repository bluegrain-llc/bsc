package com.santacruz.modern.data

import org.junit.Assert.*
import org.junit.Test

class StatementExportTest {
    private val account = Account("a", "Ahorro, hogar", "00123456", Currency.DOP, 0)
    private fun transaction(title: String, amount: Long) = Transaction("t", "a", title, "", amount,
        TransactionKind.TRANSFER, 1700000000000L, "REF-1")

    @Test fun exportPreservesSignedCentsCurrencyAccountAndQuotedDescriptions() {
        val csv = StatementExport.csv(account, listOf(transaction("Pago \"agua\", mensual\nrecibo", -25001)), ExportOrigin.BANK)
        assertTrue(csv.startsWith("origen,cuenta,alias,moneda,fecha,descripcion,referencia,monto\r\n"))
        assertTrue(csv.contains("\"00123456\",\"Ahorro, hogar\",\"DOP\""))
        assertTrue(csv.contains("\"Pago \"\"agua\"\", mensual\nrecibo\""))
        assertTrue(csv.endsWith(",\"REF-1\",-250.01\r\n"))
        assertTrue(csv.contains("MOVIMIENTOS_BANCARIOS_CARGADOS"))
    }
    @Test fun demoExportCannotBeMistakenForBankData() {
        val csv = StatementExport.csv(account, listOf(transaction("Ingreso", 1)), ExportOrigin.DEMO)
        assertTrue(csv.contains("DATOS_FICTICIOS")); assertTrue(csv.endsWith(",0.01\r\n"))
        assertFalse(csv.contains("MOVIMIENTOS_BANCARIOS_CARGADOS"))
    }
    @Test fun untrustedTextCannotBecomeSpreadsheetFormulaButDebitRemainsNumeric() {
        for (title in listOf("=HYPERLINK(\"x\")", "+SUM(1,2)", "-bad", "@SUM(1,2)", "   =1+1", "\t=1+1")) {
            val csv = StatementExport.csv(account, listOf(transaction(title, -5)), ExportOrigin.BANK)
            assertTrue(csv.contains("\"'${title.replace("\"", "\"\"")}\""))
            assertTrue(csv.endsWith(",-0.05\r\n"))
        }
    }
    @Test fun exportRejectsAnotherAccountsMovementsInsteadOfMixingCurrencies() {
        val other = transaction("Otra cuenta", 100).copy(accountId = "b")
        try { StatementExport.csv(account, listOf(other), ExportOrigin.BANK); fail("Mixed accounts exported") }
        catch (_: IllegalArgumentException) { }
    }
}
