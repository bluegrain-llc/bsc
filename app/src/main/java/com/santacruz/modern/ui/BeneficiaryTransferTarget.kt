package com.santacruz.modern.ui

import com.santacruz.modern.network.LiveBeneficiaryKind
import com.santacruz.modern.network.LiveBeneficiaryOperation
import com.santacruz.modern.network.LiveBeneficiaryResult
import com.santacruz.modern.network.LiveBeneficiaryReview
import kotlinx.serialization.json.*

/** Memory-only recipient identity. A transfer still requires a uniquely matching fresh bank payee. */
data class BeneficiaryTransferTarget(
    val kind: LiveBeneficiaryKind,
    val number: String,
    val currencies: Set<String>,
    val bankCode: String? = null,
    val accountType: String? = null,
) {
    override fun toString(): String = "BeneficiaryTransferTarget($kind, [redacted])"
}

/** Read the staged registration body, never identifiers from a registration acknowledgment. */
internal fun beneficiaryTransferTarget(review: LiveBeneficiaryReview): BeneficiaryTransferTarget? {
    if (review.operation != LiveBeneficiaryOperation.ADD || !review.canSubmit || review.draft == null) return null
    val rows = when (val batch = review.body["PayeesInfoList"]) {
        null -> listOfNotNull(review.body["PayeesInfo"] as? JsonObject)
        is JsonArray -> batch.map { it as? JsonObject ?: return null }
        else -> return null
    }
    if (rows.isEmpty()) return null
    fun JsonObject.text(key: String) = (get(key) as? JsonPrimitive)?.contentOrNull?.takeIf(String::isNotBlank)
    val first = rows.first()
    val number = first.text("contractNumber")?.takeIf { it.matches(Regex("[0-9]{4,34}")) } ?: return null
    val bank = first.text("bankID")
    val type = first.text("type")
    if (rows.any { it.text("contractNumber") != number || it.text("bankID") != bank || it.text("type") != type }) return null
    val currencies = rows.map { it.text("currency") ?: return null }
    if (currencies.toSet().size != currencies.size) return null
    // Same-bank registration's bankID=0 is a builder sentinel, not a bank identity.
    val bankCode = bank?.takeUnless { review.kind == LiveBeneficiaryKind.SAME_BANK && it == "0" }
    return BeneficiaryTransferTarget(review.kind, number, currencies.toSet(), bankCode, type)
}

/** Partial, unknown and rejected writes cannot propose a recipient for a transfer. */
internal fun confirmedBeneficiaryTransferTarget(
    result: LiveBeneficiaryResult,
    staged: BeneficiaryTransferTarget?,
): BeneficiaryTransferTarget? = staged?.takeIf {
    result is LiveBeneficiaryResult.Completed && result.operation == LiveBeneficiaryOperation.ADD &&
        !result.partial && result.kind == it.kind
}
