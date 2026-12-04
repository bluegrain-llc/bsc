package com.santacruz.modern.network

import com.santacruz.modern.R
import com.santacruz.modern.i18n.message
import java.math.BigDecimal
import java.math.BigInteger
import kotlinx.serialization.json.*

/** Authority and reference constraints supplied by getPayTaxInfo, kept only for this session. */
data class LiveTaxCompany(val raw: JsonObject, val id: String, val name: String, val currency: String,
    val referenceLabel: String?, val minLength: Int, val maxLength: Int, val allowLetters: Boolean) {
    fun accepts(reference: String): Boolean = reference.length in minLength..maxLength &&
        reference.none { it.isISOControl() || it.isWhitespace() } &&
        (allowLetters || reference.all { it in '0'..'9' })
    override fun toString() = "LiveTaxCompany([redacted])"
}

data class LiveTaxAssessment(val company: LiveTaxCompany, val reference: String, val raw: JsonObject,
    val contractNumber: String, val currency: String, val amountMinor: Long,
    val customerName: String?, val dueDate: String?) {
    // Native adapter for the existing reviewed-payment pipeline. This is an ad-hoc GL
    // destination (payeeID=0), not a fabricated registered bank payee.
    val payee: LiveParty = LiveParty(buildJsonObject {
        put("number", "0"); put("payeeNumber", contractNumber); put("payeeType", "GL")
        put("currency", currency); put("alias", company.name)
        customerName?.let { put("name", it) }
    })
    override fun toString() = "LiveTaxAssessment([redacted])"
}

internal fun readLiveTaxCompany(raw: JsonObject): LiveTaxCompany {
    fun text(key: String) = raw.taxText(key)
    val id = text("id")?.takeIf { it.matches(Regex("[0-9]{1,34}")) && BigInteger(it).signum() > 0 } ?: throw invalidTaxResponse()
    val min = text("minDigits")?.toIntOrNull()?.takeIf { it > 0 } ?: throw invalidTaxResponse()
    val max = text("maxDigits")?.toIntOrNull()?.takeIf { it >= min && it <= 1024 } ?: throw invalidTaxResponse()
    val letters = (raw["allowLetters"] as? JsonPrimitive)?.booleanOrNull ?: throw invalidTaxResponse()
    return LiveTaxCompany(raw, id, text("name") ?: throw invalidTaxResponse(), text("currency") ?: throw invalidTaxResponse(),
        text("nicLabel"), min, max, letters)
}

internal fun readLiveTaxAssessment(company: LiveTaxCompany, reference: String, response: JsonObject): LiveTaxAssessment {
    val info = response["PayeesInfo"] as? JsonObject ?: throw invalidTaxResponse()
    fun text(key: String) = info.taxText(key)
    val amount = try { BigDecimal(text("balance") ?: throw invalidTaxResponse()).movePointRight(2).longValueExact().also {
        if (it <= 0) throw invalidTaxResponse()
    } } catch (_: Exception) { throw invalidTaxResponse() }
    return LiveTaxAssessment(company, reference, info, text("contractNumber") ?: throw invalidTaxResponse(),
        text("currency") ?: throw invalidTaxResponse(), amount, text("customerName"), text("dueDate"))
}

private fun JsonObject.taxText(key: String): String? = (this[key] as? JsonPrimitive)
    ?.takeUnless { it is JsonNull || (!it.isString && it.booleanOrNull != null) }
    ?.contentOrNull?.takeIf { it.isNotBlank() }

private fun invalidTaxResponse() = BankApiException("INVALID_RESPONSE", message(R.string.tax_invalid_response))
