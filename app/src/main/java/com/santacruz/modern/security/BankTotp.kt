package com.santacruz.modern.security

import java.nio.ByteBuffer
import java.util.Locale
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.*

@Serializable
class TokenAccount(val username: String, val customerId: String, val deviceId: String) {
    fun matches(other: TokenAccount) = username == other.username && customerId == other.customerId && deviceId == other.deviceId
    override fun toString() = "TokenAccount([redacted])"
}

@Serializable
class TotpParameters(val secretB32: String, val digits: Int = 6, val algorithm: String = "sha1", val step: Int = 30, val keyEncoding: String = "raw") {
    init {
        require(keyEncoding in setOf("raw", "ascii", "hex"))
        require(digits in 6..8 && step in 15..120 && algorithm in setOf("sha1", "sha256", "sha512"))
        val bytes = decodeBase32(secretB32)
        try { require(bytes.size in 16..128) } finally { bytes.fill(0) }
    }
    fun code(epochSeconds: Long = System.currentTimeMillis() / 1000): String {
        require(epochSeconds >= 0)
        val decoded = decodeBase32(secretB32)
        // Apply bank wire-compatible key normalization using native JCA primitives.
        if (keyEncoding == "ascii") for (i in decoded.indices) decoded[i] = (decoded[i].toInt() and 127).toByte()
        val minimum = when (algorithm) { "sha1" -> 20; "sha256" -> 32; else -> 64 }
        val encodedLength = decoded.size * if (keyEncoding == "hex") 2 else 1
        val secret = if (keyEncoding != "raw" && encodedLength < minimum) {
            val length = minOf(minimum, decoded.size * (minimum - encodedLength))
            ByteArray(length) { decoded[it % decoded.size] }.also { decoded.fill(0) }
        } else decoded
        val name = when (algorithm) { "sha1" -> "HmacSHA1"; "sha256" -> "HmacSHA256"; else -> "HmacSHA512" }
        val digest = try {
            Mac.getInstance(name).run { init(SecretKeySpec(secret, name)); doFinal(ByteBuffer.allocate(8).putLong(epochSeconds / step).array()) }
        } finally { secret.fill(0) }
        try {
            val offset = digest.last().toInt() and 15
            val binary = ((digest[offset].toInt() and 127) shl 24) or ((digest[offset + 1].toInt() and 255) shl 16) or
                ((digest[offset + 2].toInt() and 255) shl 8) or (digest[offset + 3].toInt() and 255)
            val modulus = when (digits) { 6 -> 1_000_000; 7 -> 10_000_000; else -> 100_000_000 }
            return (binary % modulus).toString().padStart(digits, '0')
        } finally { digest.fill(0) }
    }
    fun remaining(epochSeconds: Long = System.currentTimeMillis() / 1000) = step - (epochSeconds % step).toInt()
    override fun toString() = "TotpParameters([redacted])"

    companion object {
        fun fromBank(data: JsonObject): TotpParameters {
            fun text(key: String) = (data[key] as? JsonPrimitive)?.contentOrNull
            // Enrollment supplies secretB32. Never guess a missing seed.
            val secret = text("secretB32") ?: error("Missing token seed")
            val digits = text("digits")?.toInt() ?: 6
            val step = text("step")?.toInt() ?: 30
            val algorithm = text("algorithm")?.lowercase(Locale.ROOT) ?: "sha1"
            // The bank wire mapping uses ASCII when encoding is absent;
            // an explicit encoding field selects hex key normalization.
            val encoding = if (text("encoding").isNullOrEmpty()) "ascii" else "hex"
            text("userType")?.let { require(it == "PERSONAL") }
            return TotpParameters(secret, digits, algorithm, step, encoding)
        }
    }
}

internal fun decodeBase32(value: String): ByteArray {
    require(value.length in 26..208)
    val normalized = value.uppercase(Locale.ROOT)
    val input = normalized.trimEnd('=')
    require(input.length % 8 in setOf(0, 2, 4, 5, 7))
    require(normalized == input || normalized.length % 8 == 0)
    val output = ByteArray(input.length * 5 / 8)
    var buffer = 0; var bits = 0; var index = 0
    for (char in input) {
        val digit = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567".indexOf(char)
        require(digit >= 0)
        buffer = (buffer shl 5) or digit; bits += 5
        if (bits >= 8) { bits -= 8; output[index++] = (buffer shr bits).toByte(); buffer = buffer and ((1 shl bits) - 1) }
    }
    require(buffer == 0)
    return output
}

enum class TokenPhase { REQUESTING, CHALLENGE, PROOF, READY, CONFIRMING, ACTIVE, DISABLING, UNKNOWN }

@Serializable
class TokenRecord(val account: TokenAccount, val phase: TokenPhase, val parameters: TotpParameters? = null, val totpId: JsonPrimitive? = null, val localId: String = java.util.UUID.randomUUID().toString()) {
    fun withPhase(phase: TokenPhase) = TokenRecord(account, phase, parameters, totpId, localId)
    fun sameRevision(other: TokenRecord) = localId == other.localId && phase == other.phase && account.matches(other.account)
    override fun toString() = "TokenRecord($phase, [redacted])"
}

interface TokenStore {
    fun read(): TokenRecord?
    fun write(record: TokenRecord)
    fun clear()
    fun compareAndSet(expected: TokenRecord?, replacement: TokenRecord?): Boolean = synchronized(this) {
        val current = try { read() } catch (failure: Exception) {
            if (failure is java.util.concurrent.CancellationException || expected != null || replacement != null) throw failure
            // compareAndSet(null, null) is explicit removal after bank reconciliation.
            clear(); return true
        }
        if (expected == null && current != null || expected != null && (current == null || !expected.sameRevision(current))) return false
        if (replacement == null) clear() else write(replacement)
        true
    }
}

/** A code is available only for an active enrollment of this exact app/device and owner. */
fun TokenStore.codeFor(username: String, customerId: String?, deviceId: String, epochSeconds: Long = System.currentTimeMillis() / 1000): String? {
    val record = read() ?: return null
    if (record.phase != TokenPhase.ACTIVE || record.account.username != username || record.account.deviceId != deviceId ||
        (customerId != null && record.account.customerId != customerId)) return null
    return record.parameters?.code(epochSeconds)
}
