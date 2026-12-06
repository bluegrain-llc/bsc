package com.santacruz.modern.ui

import androidx.compose.runtime.Composable
import com.santacruz.modern.R
import com.santacruz.modern.data.Account
import com.santacruz.modern.data.Transaction
import com.santacruz.modern.i18n.*

/** History evidence only: never invent a payee, fee or settlement status. */
@Composable
fun TransactionReceipt(transaction: Transaction, account: Account, demo: Boolean,
    validate: () -> Unit = {}, destination: StatementDestination? = null) {
    val fields = buildList<Pair<CharSequence, CharSequence>> {
            add(message(R.string.history_receipt_account) to
                joinedText(accountDisplayName(account, demo = demo), " · •••• ${account.number.takeLast(4)}"))
            add(message(R.string.history_receipt_amount) to decimalText(java.math.BigDecimal.valueOf(transaction.amountMinor, 2), account.currency.name))
            // Live history keeps the exact bank date in detail, including its precision/time zone.
            add(message(R.string.history_receipt_date) to if (demo) dateText(transaction.timestamp, true) else transaction.detail)
            if (demo && transaction.detail.isNotBlank()) add(message(R.string.history_receipt_detail) to demoText(transaction.detail))
            if (transaction.reference.isNotBlank()) add(message(R.string.history_receipt_reference) to transaction.reference)
        }
    // Present ISO instants in the selected language with an explicit UTC zone. The PDF
    // retains the original bank timestamp, including its precision and zone spelling.
    val visibleDate = if (demo) null else runCatching {
        java.time.format.DateTimeFormatter.ofLocalizedDateTime(java.time.format.FormatStyle.MEDIUM)
            .withLocale(DisplayLocale.current).withZone(java.time.ZoneOffset.UTC)
            .format(java.time.Instant.parse(transaction.detail)) + " UTC"
    }.getOrNull()
    ReceiptPdf(message(R.string.history_receipt_title),
        if (demo) demoText(transaction.title) else transaction.title,
        fields, message(if (demo) R.string.history_receipt_demo_notice else R.string.history_receipt_notice),
        validate = validate, destination = destination, status = if (demo) null else message(R.string.history_receipt_status),
        emphasizedField = 0, displayFields = buildList {
            add(fields[1]); add(fields[0])
            add(message(R.string.history_receipt_detail) to if (demo) demoText(transaction.title) else transaction.title)
            add(fields[2].first to (visibleDate ?: fields[2].second))
            addAll(fields.drop(3))
        })
}
