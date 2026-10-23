package com.santacruz.modern.network

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/** Allowlisted token steps and numeric/protocol result identifiers only; never payloads. */
internal fun tokenRequestStep(path: String): String? = when (path) {
    PROOF_PATH -> "proof"
    BankProtocol.API + "device/TOTPEnroll" -> "enroll"
    BankProtocol.API + "device/TOTPEnrollmentConfirm" -> "confirm"
    else -> null
}

internal fun tokenResponseDiagnostic(path: String, response: BankHttpResponse): String? {
    val step = tokenRequestStep(path) ?: return null
    fun code(value: JsonObject?): String {
        val text = (value?.get("Code") as? JsonPrimitive)?.contentOrNull ?: return "missing"
        return if (text.matches(Regex("(?:[0-9]{1,6}|SEC-[0-9]{4})"))) text else "other"
    }
    val envelope = runCatching { BankProtocol.json.parseToJsonElement(response.body) as? JsonObject }.getOrNull()
    val status = response.status.takeIf { it in 100..599 }?.toString() ?: "other"
    return "step=$step stage=response http=$status code=${code(envelope)} nestedCode=${code(envelope?.get("Data") as? JsonObject)}"
}
