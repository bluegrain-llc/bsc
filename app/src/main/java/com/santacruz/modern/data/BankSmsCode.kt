package com.santacruz.modern.data

import java.text.Normalizer
import java.util.Locale

/** Conservative local suggestion only: SMS sender names are not proof of bank identity. */
object BankSmsCode {
    private fun normalized(value: String): String = Normalizer.normalize(value, Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "").lowercase(Locale.ROOT)

    fun extract(sender: String, body: String): String? {
        val address = normalized(sender).replace(Regex("[^a-z0-9]"), "")
        val text = normalized(body)
        val bankSender = address in setOf("bsc", "bancosantacruz", "santacruz", "bscenlinea")
        val bankBody = Regex("\\b(?:banco\\s+)?santa\\s+cruz\\b|\\bbsc\\b").containsMatchIn(text)
        if (!bankSender && !bankBody) return null
        if (!Regex("\\b(codigo|clave|token|otp|code)\\b").containsMatchIn(text)) return null
        val labeled = Regex("\\b(?:codigo|clave|token|otp|code)\\b(?:\\s+(?:de|del|la|el|verificacion|seguridad|acceso|autorizacion|activacion|validacion|autenticacion|temporal|unico|es|bsc|is|your|security|authentication)){0,8}\\s*[:=\\-]?\\s*[\\[({]?\\s*(\\d{4,6})(?![\\p{L}\\p{N}_]|[.,]\\d)")
            .findAll(text).map { it.groupValues[1] }.distinct().toList()
        if (labeled.size == 1) return labeled.single()
        if (labeled.size > 1) return null
        // Multiple numeric candidates can be account numbers, amounts or phone numbers.
        val candidates = Regex("(?<![\\p{L}\\p{N}_.,])\\d{4,6}(?![\\p{L}\\p{N}_]|[.,]\\d)").findAll(text).map { it.value }.toList()
        return candidates.singleOrNull()
    }
}
