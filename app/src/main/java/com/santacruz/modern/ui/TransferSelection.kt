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
    add(transferNumber((party.raw["payeeNumber"] as? JsonPrimitive)?.contentOrNull ?: party.number))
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

/** Memory-only identity evidence; the matched current LiveParty alone supplies bank request fields. */
internal class TransferPayerIdentity private constructor(
    private val number: String,
    private val currency: String,
    private val known: Map<String, Set<String>>,
) {
    override fun toString(): String = "TransferPayerIdentity([redacted])"

    private fun accepts(offered: LiveParty): Boolean {
        val current = payerMetadata(offered)
        return transferNumber(offered.number) == number && transferCurrency(offered.currency) == currency &&
            known.values.all { it.size <= 1 } && current.values.all { it.size <= 1 } &&
            "REWARD" !in current.getValue("type") && known.all { (field, values) ->
                val present = current.getValue(field)
                values.isEmpty() || present.isEmpty() || values == present
            }
    }

    fun resolve(candidates: List<LiveParty>): LiveParty? = candidates.filter(::accepts).singleOrNull()

    fun enrichedBy(offered: LiveParty): TransferPayerIdentity? {
        if (!accepts(offered)) return null
        val current = payerMetadata(offered)
        return TransferPayerIdentity(number, currency, known.mapValues { (field, values) -> values + current.getValue(field) })
    }

    companion object {
        fun from(party: LiveParty) = TransferPayerIdentity(transferNumber(party.number), transferCurrency(party.currency), payerMetadata(party))
    }
}

private fun payerMetadata(party: LiveParty): Map<String, Set<String>> {
    fun text(key: String) = (party.raw[key] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf(String::isNotEmpty)
    return buildMap {
        put("bank", listOf("bankCode", "bankId", "bankID").mapNotNull { text(it)?.let(::transferNumber) }.toSet())
        put("type", listOf("payeeType", "typeShortName", "accountType", "type").mapNotNull { text(it)?.let(::beneficiaryAccountType) }
            .filterNot { it in setOf("ACCOUNT", "BANK", "INTERBANKING") }.toSet())
        for (fields in listOf(listOf("id", "Id"), listOf("registrationId", "registrationID"),
            listOf("accountId", "accountID"), listOf("companyId", "companyID"), listOf("payeeNumber"))) {
            put(fields.first(), fields.mapNotNull { text(it)?.let(::transferNumber) }.toSet())
        }
    }
}

/** Reuse only a unique current bank payer with the same full account and compatible known metadata. */
internal fun remapTransferPayer(previous: LiveParty, candidates: List<LiveParty>): LiveParty? =
    TransferPayerIdentity.from(previous).resolve(candidates)

internal fun beneficiaryTransferKey(target: BeneficiaryTransferTarget, options: LiveTransferOptions): String? {
    if (options.kind != when (target.kind) {
        com.santacruz.modern.network.LiveBeneficiaryKind.SAME_BANK -> LiveTransferKind.SAME_BANK
        com.santacruz.modern.network.LiveBeneficiaryKind.OTHER_BANK -> LiveTransferKind.OTHER_BANK
    }) return null
    val matches = options.payees.filter { party ->
        transferNumber((party.raw["payeeNumber"] as? JsonPrimitive)?.contentOrNull ?: party.number) == transferNumber(target.number) && transferCurrency(party.currency) in target.currencies.map(::transferCurrency) &&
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
