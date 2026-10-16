package com.santacruz.modern.data

import com.santacruz.modern.R
import com.santacruz.modern.i18n.*
import java.math.BigDecimal
import java.text.NumberFormat
import java.util.Locale

/** Monetary values enter the domain as integer hundredths, never floating point. */
object Money {
    private val inputPattern = Regex("^[0-9]+(?:[.,][0-9]{1,2})?$")

    /** Accepts either decimal separator; grouping separators are intentionally excluded. */
    fun parseMinor(input: String): Long {
        val value = input.trim()
        if (!inputPattern.matches(value)) {
            throw BankException(message(R.string.msg_write_a_valid_amount_without_thousands_separators_and_with))
        }
        val parts = value.split('.', ',')
        val whole = parts[0].toLongOrNull()
            ?: throw BankException(message(R.string.msg_the_amount_is_too_large))
        val cents = parts.getOrNull(1)?.padEnd(2, '0')?.toLong() ?: 0L
        val amount = try {
            Math.addExact(Math.multiplyExact(whole, 100L), cents)
        } catch (cause: ArithmeticException) {
            throw BankException(message(R.string.msg_the_amount_is_too_large), cause)
        }
        if (amount <= 0L) throw BankException(message(R.string.msg_the_amount_must_be_greater_than_zero))
        return amount
    }

    /** Currency prefix stays explicit; amounts in DOP and USD are never combined. */
    fun format(amountMinor: Long, currency: Currency? = null, locale: Locale = DisplayLocale.current): String {
        val number = NumberFormat.getNumberInstance(locale).apply {
            minimumFractionDigits = 2
            maximumFractionDigits = 2
        }.format(BigDecimal.valueOf(amountMinor, 2))
        return when (currency) {
            Currency.DOP -> "RD$ $number"
            Currency.USD -> "US$ $number"
            null -> number
        }
    }
}

class BankException(override val displayMessage: CharSequence, cause: Throwable? = null) : Exception(displayMessage.toString(), cause), MessageFailure
