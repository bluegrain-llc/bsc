package com.santacruz.modern.network

import com.santacruz.modern.i18n.MessageIOException
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.net.URL
import javax.net.ssl.HttpsURLConnection
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

/** Exercises production transport code with an in-process connection, never the bank. */
class HttpsBankTransportTest {
    internal class Connection(val status: Int, bytes: ByteArray) : HttpsURLConnection(URL(BankProtocol.ORIGIN)) {
        var streamClosed = false
        val input = object : ByteArrayInputStream(bytes) {
            override fun close() { streamClosed = true; super.close() }
        }
        val sent = ByteArrayOutputStream()
        var disconnected = false
        var responseFailure: java.io.IOException? = null
        override fun getResponseCode(): Int { responseFailure?.let { throw it }; return status }
        override fun getInputStream() = input
        override fun getErrorStream() = input
        override fun getOutputStream() = sent
        override fun getContentType() = "application/json"
        override fun getHeaderField(name: String?) = if (name == "Location") "https://untrusted.example/collect" else null
        override fun connect() = Unit
        override fun disconnect() { disconnected = true }
        override fun usingProxy() = false
        override fun getCipherSuite() = "TLS_FAKE_TEST_ONLY"
        override fun getLocalCertificates(): Array<java.security.cert.Certificate>? = null
        override fun getServerCertificates(): Array<java.security.cert.Certificate> = emptyArray()
    }

    @Test fun jsonResponseLimitCountsUtf8BytesAndClosesSuccessAndErrorStreams() = runBlocking {
        val limit = 4 * 1024 * 1024
        for (status in listOf(200, 400)) for (size in listOf(limit, limit + 1)) {
            // Multibyte UTF-8 distinguishes a byte limit from a character limit.
            val bytes = "é".repeat(limit / 2).toByteArray() + if (size > limit) byteArrayOf(32) else byteArrayOf()
            val connection = Connection(status, bytes)
            val transport = HttpsBankTransport { connection }
            try {
                val response = transport.execute(BankRequest("GET", BankProtocol.ORIGIN + "/fixture"))
                assertEquals(limit, size)
                assertEquals(status, response.status)
                assertArrayEquals(bytes, response.body.toByteArray())
            } catch (expected: MessageIOException) {
                assertEquals(limit + 1, size)
            }
            assertTrue(connection.streamClosed)
            assertTrue(connection.disconnected)
        }
    }

    @Test fun redirectsNeverOpenAnotherConnectionOrForwardPrivateHeaders() = runBlocking {
        for (status in listOf(301, 302, 303, 307, 308)) {
            val connection = Connection(status, "{}".toByteArray())
            var opens = 0
            val transport = HttpsBankTransport { url ->
                opens++
                assertEquals(BankProtocol.ORIGIN + "/fixture", url.toString())
                connection
            }
            val response = transport.execute(BankRequest("POST", BankProtocol.ORIGIN + "/fixture",
                "{\"fixture\":true}", mapOf("Authorization" to "synthetic-authorization")))
            assertEquals(status, response.status)
            assertFalse(connection.instanceFollowRedirects)
            assertEquals(1, opens)
            assertEquals("synthetic-authorization", connection.getRequestProperty("Authorization"))
            assertEquals("{\"fixture\":true}", connection.sent.toString("UTF-8"))
            assertTrue(connection.disconnected)
        }
    }

    @Test fun unapprovedOriginsAreRejectedBeforeOpeningAConnection() = runBlocking {
        var opens = 0
        val transport = HttpsBankTransport { opens++; error("Must not connect") }
        for (url in listOf("http://mobile.bscenlinea.com.do:8443/test", "https://untrusted.example:8443/test", "https://mobile.bscenlinea.com.do/test")) {
            try { transport.execute(BankRequest("GET", url)); fail("Unapproved origin accepted") }
            catch (_: IllegalArgumentException) { }
        }
        assertEquals(0, opens)
    }
}
