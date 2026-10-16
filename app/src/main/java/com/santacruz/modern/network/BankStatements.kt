package com.santacruz.modern.network

import com.santacruz.modern.R
import com.santacruz.modern.i18n.message
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import kotlinx.serialization.json.*

/** Offered by one authenticated account/date-list read; callers cannot construct download ranges. */
class BankStatementPeriod internal constructor(val start: LocalDate, val end: LocalDate, val downloadable: Boolean) {
    override fun toString() = "BankStatementPeriod([redacted])"
}

internal const val MAX_STATEMENT_PDF_BYTES = 16 * 1024 * 1024
internal const val STATEMENT_DOWNLOAD_PATH = BankProtocol.API + "account/getAccountStatementDownloadFile"
internal val STATEMENT_ACCOUNT_TYPES = setOf("SAVINGS", "CHECKING", "CREDITCARD")

internal fun statementPeriods(data: JsonElement): List<BankStatementPeriod> {
    val array = data as? JsonArray ?: throw statementError()
    if (array.size > 600) throw statementError()
    val result = array.mapNotNull { element ->
        val row = element as? JsonObject ?: throw statementError()
        // Original selector excludes a post-cutoff/open period, even if it has dates.
        val postDue = row["PostDueDate"]
        val noPostDue = postDue == null || postDue is JsonNull ||
            (postDue is JsonPrimitive && (postDue.booleanOrNull == false || postDue.content == "" || (!postDue.isString && postDue.content == "0")))
        if (!noPostDue) return@mapNotNull null
        val start = statementDate((row["DateStart"] as? JsonPrimitive)?.contentOrNull ?: throw statementError())
        val end = statementDate((row["DateEnd"] as? JsonPrimitive)?.contentOrNull ?: throw statementError())
        if (end < start) throw statementError()
        val available = (row["ExportStatement"] as? JsonPrimitive)?.booleanOrNull == true
        BankStatementPeriod(start, end, available)
    }
    if (result.map { it.start to it.end }.distinct().size != result.size) throw statementError()
    return result
}

/** Bank date-only values stay date-only; timestamps use Dominican banking calendar dates. */
internal fun statementDate(value: String): LocalDate {
    runCatching { LocalDate.parse(value) }.getOrNull()?.let { return it }
    runCatching { OffsetDateTime.parse(value).atZoneSameInstant(ZoneId.of("America/Santo_Domingo")).toLocalDate() }.getOrNull()?.let { return it }
    runCatching { LocalDateTime.parse(value).toLocalDate() }.getOrNull()?.let { return it }
    throw statementError()
}

internal fun requireStatementPdf(bytes: ByteArray, contentType: String?) {
    val mime = contentType?.substringBefore(';')?.trim()?.lowercase(java.util.Locale.ROOT)
    if (mime !in setOf(null, "", "application/pdf", "application/octet-stream") || bytes.size !in 12..MAX_STATEMENT_PDF_BYTES ||
        !bytes.take(5).toByteArray().contentEquals("%PDF-".toByteArray(Charsets.US_ASCII)) ||
        !bytes.takeLast(2048).toByteArray().toString(Charsets.ISO_8859_1).contains("%%EOF")) throw statementError()
}

internal fun statementError() = BankApiException("INVALID_STATEMENT", message(R.string.st_invalid_pdf))

/** Stable recipient-facing filename; private cache files retain unique names for each share. */
internal fun statementFileName(accountNumber: String, periodEnd: LocalDate): String {
    val lastFour = accountNumber.takeLast(4).takeIf { it.matches(Regex("[0-9]{4}")) } ?: "account"
    val month = periodEnd.format(java.time.format.DateTimeFormatter.ofPattern("uuuu-MMM", java.util.Locale.ENGLISH))
    return "statement-$lastFour-$month.pdf"
}
