package com.santacruz.modern.data

import com.santacruz.modern.R
import com.santacruz.modern.i18n.*
import kotlinx.serialization.json.*

class ScannedRecipient(
    val accountNumber: String,
    val kind: BeneficiaryKind? = null,
    val bankName: String = "",
    val currency: Currency? = null,
    val holder: String = "",
    val demo: Boolean? = null,
    val payment: RecipientPaymentRequest? = null,
) {
    override fun toString(): String = "ScannedRecipient([redacted])"
}

class RecipientPaymentRequest(val service: String, val amountMinor: Long) {
    init { requireMessage(service.isNotBlank() && service.length <= 100 && service.none { it.isISOControl() } && amountMinor > 0) { message(R.string.qr_request_invalid) } }
    override fun toString() = "RecipientPaymentRequest([redacted])"
}

/** Versioned account details and optional payment request. Codes never authorize a beneficiary write or transfer. */
object PaymentRecipientCode {
    private const val FORMAT = "santacruz-modern-recipient"
    private val keys = setOf("format", "version", "country", "bankKind", "bankName", "accountNumber", "currency", "holder", "demo")
    private fun invalid(): Nothing = throw MessageArgumentException(message(R.string.msg_code_not_supported_use_a_recipient_qr_from_this))
    private fun text(value: String, max: Int): String {
        requireMessage(value.length <= max && value.none { it.isISOControl() }) { message(R.string.msg_the_code_contains_invalid_text) }
        return value.trim()
    }
    private fun number(value: String): String {
        requireMessage(value.matches(Regex("[0-9]{6,34}"))) { message(R.string.msg_the_account_number_must_have_from_to_digits_retaining) }
        return value
    }
    fun encode(recipient: ScannedRecipient): String {
        val kind = requireNotNull(recipient.kind)
        val currency = requireNotNull(recipient.currency)
        val demo = requireNotNull(recipient.demo)
        val bank = if (kind == BeneficiaryKind.SAME_BANK) "Banco Santa Cruz" else text(recipient.bankName, 100).also { requireMessage(it.isNotBlank()) }
        return buildJsonObject {
            put("format", FORMAT); put("version", if (recipient.payment == null) 1 else 2); put("country", "DO")
            put("bankKind", kind.name); put("bankName", bank)
            put("accountNumber", number(recipient.accountNumber)); put("currency", currency.name)
            put("holder", text(recipient.holder, 100)); put("demo", demo)
            recipient.payment?.let { request -> put("payment", buildJsonObject {
                put("service", text(request.service, 100)); put("amountMinor", request.amountMinor)
            }) }
        }.toString()
    }
    fun decode(input: String, demoMode: Boolean): ScannedRecipient {
        val code = input.trim()
        requireMessage(code.isNotBlank() && code.length <= 2048) { message(R.string.msg_the_code_is_empty_or_too_long) }
        if (!code.startsWith("{")) {
            val digits = code.replace(" ", "").replace("-", "")
            if (Regex("[A-Za-z]{2}[0-9]{2}[A-Za-z0-9 ]+").matches(code)) {
                throw MessageArgumentException(message(R.string.msg_iban_codes_and_international_recipients_require_the_bank_s))
            }
            return ScannedRecipient(number(digits))
        }
        val json = try { Json.parseToJsonElement(code) as? JsonObject ?: invalid() }
            catch (_: Exception) { invalid() }
        val version = (json["version"] as? JsonPrimitive)?.takeIf { !it.isString }?.intOrNull ?: invalid()
        if (version !in 1..2 || json.keys != if (version == 1) keys else keys + "payment") invalid()
        fun string(key: String): String = (json[key] as? JsonPrimitive)?.takeIf { it.isString }?.content ?: invalid()
        if (string("format") != FORMAT) invalid()
        if (string("country") != "DO") throw MessageArgumentException(message(R.string.msg_international_recipients_are_not_available_use_the_bank_s))
        val kind = runCatching { BeneficiaryKind.valueOf(string("bankKind")) }.getOrElse { invalid() }
        val currency = runCatching { Currency.valueOf(string("currency")) }.getOrElse { invalid() }
        val demo = (json["demo"] as? JsonPrimitive)?.takeIf { !it.isString }?.booleanOrNull ?: invalid()
        requireMessage(demo == demoMode) { if (demo) message(R.string.msg_this_qr_uses_test_data_it_cannot_be_used) else message(R.string.msg_this_qr_contains_bank_details_use_your_bank_connection) }
        val bank = text(string("bankName"), 100)
        requireMessage(bank.isNotBlank() && (kind != BeneficiaryKind.SAME_BANK || bank == "Banco Santa Cruz")) { message(R.string.msg_the_qr_bank_does_not_correspond_to_the_type) }
        val payment = if (version == 2) {
            val data = json["payment"] as? JsonObject ?: invalid()
            if (data.keys != setOf("service", "amountMinor")) invalid()
            val service = (data["service"] as? JsonPrimitive)?.takeIf { it.isString }?.content ?: invalid()
            val amount = (data["amountMinor"] as? JsonPrimitive)?.takeIf { !it.isString }?.longOrNull ?: invalid()
            RecipientPaymentRequest(text(service, 100), amount)
        } else null
        return ScannedRecipient(number(string("accountNumber")), kind, bank, currency, text(string("holder"), 100), demo, payment)
    }
}
