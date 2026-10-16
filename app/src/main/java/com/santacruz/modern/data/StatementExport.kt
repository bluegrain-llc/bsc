package com.santacruz.modern.data

import java.math.BigDecimal
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

enum class ExportOrigin { DEMO, BANK }

/** A client-generated export of selected loaded movements, never an official statement. */
object StatementExport {
    fun csv(account: Account, transactions: List<Transaction>, origin: ExportOrigin): String {
        require(transactions.all { it.accountId == account.id }) { "Export contains another account's movements" }
        val header = "origen,cuenta,alias,moneda,fecha,descripcion,referencia,monto\r\n"
        return buildString {
            append(header)
            for (row in transactions) {
                val text = listOf(
                    if (origin == ExportOrigin.DEMO) "DATOS_FICTICIOS" else "MOVIMIENTOS_BANCARIOS_CARGADOS",
                    account.number, account.name, account.currency.name,
                    Instant.ofEpochMilli(row.timestamp).atZone(ZoneId.of("America/Santo_Domingo"))
                        .format(DateTimeFormatter.ISO_OFFSET_DATE_TIME),
                    row.title, row.reference,
                )
                append(text.joinToString(",", transform = ::safeText))
                append(',').append(BigDecimal.valueOf(row.amountMinor, 2).toPlainString()).append("\r\n")
            }
        }
    }

    private fun safeText(value: String): String {
        // Quoting alone doesn't stop spreadsheet formula execution in description/alias fields.
        val first = value.trimStart().firstOrNull()
        val safe = if (first in setOf('=', '+', '-', '@') || value.firstOrNull() in setOf('\t', '\r', '\n')) "'$value" else value
        return "\"${safe.replace("\"", "\"\"")}\""
    }
}
