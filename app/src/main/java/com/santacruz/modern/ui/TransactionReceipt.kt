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
    ReceiptPdf(message(R.string.history_receipt_title),
        if (demo) demoText(transaction.title) else transaction.title,
        buildList {
            add(message(R.string.history_receipt_account) to
                joinedText(accountDisplayName(account, demo = demo), " · •••• ${account.number.takeLast(4)}"))
            add(message(R.string.history_receipt_amount) to decimalText(java.math.BigDecimal.valueOf(transaction.amountMinor, 2), account.currency.name))
            // Live history keeps the exact bank date in detail, including its precision/time zone.
            add(message(R.string.history_receipt_date) to if (demo) dateText(transaction.timestamp, true) else transaction.detail)
            if (demo && transaction.detail.isNotBlank()) add(message(R.string.history_receipt_detail) to demoText(transaction.detail))
            if (transaction.reference.isNotBlank()) add(message(R.string.history_receipt_reference) to transaction.reference)
        }, message(if (demo) R.string.history_receipt_demo_notice else R.string.history_receipt_notice),
        validate = validate, destination = destination)
}
