package com.santacruz.modern.network

import java.net.URI
import java.net.URLEncoder
import java.nio.charset.StandardCharsets.UTF_8
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import java.util.Locale
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject

/** Client wire signing configuration; experimental shared sideload inputs are isolated by build variant. */
class ClientSigningConfiguration(val appId: String, signingSecret: String) {
    private val secret = signingSecret.toByteArray(UTF_8)
    init { require(appId.isNotBlank() && secret.isNotEmpty()) }
    internal fun keyFor(deviceId: String): ByteArray = secret + deviceId.toByteArray(UTF_8)
    override fun toString(): String = "ClientSigningConfiguration([redacted])"
}

enum class BankResponseType { JSON, PDF }

data class BankRequest(
    val method: String,
    val url: String,
    val body: String? = null,
    val headers: Map<String, String> = emptyMap(),
    val timeoutMillis: Int? = null,
    val responseType: BankResponseType = BankResponseType.JSON,
    val overallTimeoutMillis: Long? = null,
) {
    override fun toString(): String = "BankRequest($method, ${URI(url).path}, [redacted])"
}

object BankProtocol {
    const val ORIGIN = "https://mobile.bscenlinea.com.do:8443"
    const val API = "/wsapp/api/v1/"
    val json = Json { ignoreUnknownKeys = true }
    private val random = SecureRandom()

    /** Native JCA implementation of the bank wire signature, including exact compact JSON bytes. */
    fun authorization(
        configuration: ClientSigningConfiguration,
        deviceId: String,
        method: String,
        url: String,
        compactBody: String?,
        timestamp: Long = System.currentTimeMillis(),
        nonce: String = newNonce(),
    ): String {
        require(deviceId.isNotBlank() && nonce.matches(Regex("[A-Z0-9]+")))
        val uri = URI(url)
        require(uri.scheme == "https" && uri.host == "mobile.bscenlinea.com.do" && uri.port == 8443)
        require(uri.fragment == null && uri.userInfo == null)
        val verb = method.uppercase(Locale.ROOT)
        val body = if (verb == "GET") "{}" else compactBody ?: "{}"
        val digest = if (body == "{}") "" else Base64.getEncoder().encodeToString(
            MessageDigest.getInstance("MD5").digest(body.toByteArray(UTF_8)),
        )
        val path = (uri.rawPath.replace("//", "/") + (uri.rawQuery?.let { "?$it" } ?: ""))
            .lowercase(Locale.ROOT)
        val canonical = configuration.appId + verb + path + timestamp + nonce + digest
        val key = configuration.keyFor(deviceId)
        val signature = try {
            Mac.getInstance("HmacSHA256").run {
                init(SecretKeySpec(key, "HmacSHA256"))
                Base64.getEncoder().encodeToString(doFinal(canonical.toByteArray(UTF_8)))
            }
        } finally { key.fill(0) }
        return "hmacauth ${configuration.appId}:$signature:$timestamp:$nonce"
    }

    fun url(path: String, parameters: List<Pair<String, String>> = emptyList()): String {
        require(path.startsWith('/') && !path.contains("..") && !path.contains('?') && !path.contains('#'))
        val query = parameters.joinToString("&") { (key, value) ->
            URLEncoder.encode(key, UTF_8.name()) + "=" + URLEncoder.encode(value, UTF_8.name())
        }
        return ORIGIN + path + if (query.isEmpty()) "" else "?$query"
    }

    fun compact(body: JsonObject): String = json.encodeToString(JsonObject.serializer(), body)
    private fun newNonce(): String = buildString {
        val alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"
        repeat(24) { append(alphabet[random.nextInt(alphabet.length)]) }
    }
}
