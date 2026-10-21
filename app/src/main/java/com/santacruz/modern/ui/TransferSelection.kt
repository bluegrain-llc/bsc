package com.santacruz.modern.ui

import com.santacruz.modern.network.LiveParty
import com.santacruz.modern.network.LiveTransferKind
import com.santacruz.modern.network.LiveTransferOptions
import kotlinx.serialization.json.*
import java.util.Locale

/** Stable full bank identity. Presentation labels, balance changes and list order are not identity. */
internal fun transferPartyKey(party: LiveParty): String = buildJsonArray {
    add(transferNumber(party.number))
    add(transferCurrency(party.currency))
    for (field in listOf("payeeType", "typeShortName", "accountType", "bankCode", "bankId", "bankID", "type", "companyId", "id", "registrationId")) {
        add(party.raw[field] ?: JsonNull)
    }
}.toString()

internal fun transferNumber(value: String): String = value.trim().let { if (it.matches(Regex("[0-9]+"))) it.trimStart('0').ifEmpty { "0" } else it }

internal fun transferCurrency(value: String): String = when (val currency = value.trim().uppercase(Locale.ROOT)) {
    "RD$", "PESOS" -> "DOP"
    "US$", "DÓLARES", "DOLARES" -> "USD"
    else -> currency
}

internal fun uniqueTransferParty(parties: List<LiveParty>, key: String): LiveParty? =
    parties.filter { transferPartyKey(it) == key }.singleOrNull()

internal fun eligibleTransferPayers(options: LiveTransferOptions): List<LiveParty> = options.accounts.filter {
    it.normalizedType?.trim()?.uppercase(Locale.ROOT) != "REWARD"
}.filter { party -> uniqueTransferParty(options.accounts, transferPartyKey(party)) != null }

internal fun beneficiaryTransferKey(target: BeneficiaryTransferTarget, options: LiveTransferOptions): String? {
    if (options.kind != when (target.kind) {
        com.santacruz.modern.network.LiveBeneficiaryKind.SAME_BANK -> LiveTransferKind.SAME_BANK
        com.santacruz.modern.network.LiveBeneficiaryKind.OTHER_BANK -> LiveTransferKind.OTHER_BANK
    }) return null
    val matches = options.payees.filter { party ->
        transferNumber(party.number) == transferNumber(target.number) && transferCurrency(party.currency) in target.currencies.map(::transferCurrency) &&
            (target.bankCode == null || listOf("bankCode", "bankID", "bankId").any { (party.raw[it] as? JsonPrimitive)?.contentOrNull == target.bankCode }) &&
            (target.accountType == null || listOfNotNull((party.raw["typeShortName"] as? JsonPrimitive)?.contentOrNull, (party.raw["accountType"] as? JsonPrimitive)?.contentOrNull, (party.raw["type"] as? JsonPrimitive)?.contentOrNull).filterNot { it.uppercase(Locale.ROOT) in setOf("ACCOUNT", "BANK", "INTERBANKING") }.let { types ->
                types.isEmpty() || types.any { beneficiaryAccountType(it) == beneficiaryAccountType(target.accountType) }
            })
    }
    return matches.singleOrNull()?.let(::transferPartyKey)
}

private fun beneficiaryAccountType(value: String): String = when (val type = value.trim().uppercase(Locale.ROOT)) {
    "SAVING", "SAVINGS" -> "SAVINGS"
    "CREDITCARD", "CREDIT_CARD", "CC" -> "CREDIT_CARD"
    else -> type
}
