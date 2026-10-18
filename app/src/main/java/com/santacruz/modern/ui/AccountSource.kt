package com.santacruz.modern.ui

import com.santacruz.modern.data.Account
import com.santacruz.modern.network.LiveTransferOptions
import java.util.Locale

/** Resolve the complete account identifier to one current bank-offered payer, never a suffix or fallback. */
internal fun accountSourceIndex(account: Account?, options: LiveTransferOptions): Int? {
    if (account == null) return null
    fun number(value: String): String? = value.trim().takeIf { it.matches(Regex("[0-9]+")) }
        ?.trimStart('0')?.ifEmpty { "0" }
    val expected = number(account.number) ?: return null
    return options.accounts.withIndex().filter { (_, party) ->
        val currency = when (val code = party.currency.trim().uppercase(Locale.ROOT)) {
            "RD$", "PESOS" -> "DOP"
            "US$", "DÓLARES", "DOLARES" -> "USD"
            else -> code
        }
        number(party.number) == expected && currency == account.currency.name &&
            party.normalizedType?.trim()?.uppercase(Locale.ROOT) != "REWARD"
    }.singleOrNull()?.index
}
