package com.santacruz.modern.network

import com.santacruz.modern.R
import com.santacruz.modern.i18n.*
import java.io.IOException
import java.io.ByteArrayOutputStream
import java.net.URL
import javax.net.ssl.HttpsURLConnection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class BankHttpResponse(val status: Int, val body: String, val bytes: ByteArray? = null, val contentType: String? = null) {
    override fun toString(): String = "BankHttpResponse($status, [redacted])"
}

fun interface BankTransport { suspend fun execute(request: BankRequest): BankHttpResponse }

/** Scoped TLS policy and platform hostname checks; redirects cannot forward private headers. */
class HttpsBankTransport internal constructor(
    private val openConnection: (URL) -> HttpsURLConnection,
) : BankTransport {
    constructor() : this({ it.openConnection() as HttpsURLConnection })
    override suspend fun execute(request: BankRequest): BankHttpResponse = withContext(Dispatchers.IO) {
        val url = URL(request.url)
        require(url.protocol == "https" && url.host == "mobile.bscenlinea.com.do" && url.port == 8443)
        val connection = openConnection(url)
        try {
            connection.sslSocketFactory = BankTls.socketFactory
            connection.requestMethod = request.method
            connection.instanceFollowRedirects = false
            val timeout = request.timeoutMillis?.also { require(it in 1..30_000) }
            connection.connectTimeout = timeout?.coerceAtMost(20_000) ?: 20_000
            connection.readTimeout = timeout?.coerceAtMost(30_000) ?: 30_000
            connection.useCaches = false
            connection.setRequestProperty("Accept", if (request.responseType == BankResponseType.PDF) "application/pdf, application/json" else "application/json")
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            request.headers.forEach { (key, value) -> connection.setRequestProperty(key, value) }
            request.body?.let { body ->
                connection.doOutput = true
                val bytes = body.toByteArray(Charsets.UTF_8)
                connection.setFixedLengthStreamingMode(bytes.size)
                connection.outputStream.use { it.write(bytes) }
            }
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val limit = if (request.responseType == BankResponseType.PDF) MAX_STATEMENT_PDF_BYTES else 4 * 1024 * 1024
            val bytes = stream?.use { input ->
                val output = ByteArrayOutputStream()
                val buffer = ByteArray(8192)
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    if (output.size() + count > limit) {
                        throw MessageIOException(message(R.string.msg_bank_response_too_big))
                    }
                    output.write(buffer, 0, count)
                }
                output.toByteArray()
            } ?: ByteArray(0)
            val contentType = connection.contentType
            if (request.responseType == BankResponseType.PDF) {
                // Keep binary documents out of String decoding and diagnostic representations.
                BankHttpResponse(status, "", bytes, contentType)
            } else BankHttpResponse(status, bytes.toString(Charsets.UTF_8), contentType = contentType)
        } finally { connection.disconnect() }
    }
}
