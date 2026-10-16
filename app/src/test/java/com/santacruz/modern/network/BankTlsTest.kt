package com.santacruz.modern.network

import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLHandshakeException
import java.security.cert.CertificateExpiredException
import org.junit.Assert.*
import org.junit.Test

class BankTlsTest {
    @Test fun transportUsesPlatformTrustAndHostnameVerification() = kotlinx.coroutines.runBlocking {
        val connection = HttpsBankTransportTest.Connection(200, "{}".toByteArray())
        HttpsBankTransport { connection }.execute(BankRequest("GET", BankProtocol.ORIGIN + "/fixture"))
        assertSame(HttpsURLConnection.getDefaultSSLSocketFactory(), connection.sslSocketFactory)
        assertSame(HttpsURLConnection.getDefaultHostnameVerifier(), connection.hostnameVerifier)
    }

    @Test fun expiredCertificateFailureClosesConnectionWithoutRetry() = kotlinx.coroutines.runBlocking {
        val failure = SSLHandshakeException("Synthetic expired certificate").apply { initCause(CertificateExpiredException()) }
        val connection = HttpsBankTransportTest.Connection(200, byteArrayOf()).apply { responseFailure = failure }
        var attempts = 0
        try {
            HttpsBankTransport { attempts++; connection }.execute(BankRequest("GET", BankProtocol.ORIGIN + "/fixture"))
            fail("TLS failure accepted")
        } catch (actual: SSLHandshakeException) { assertEquals(failure.message, actual.message); assertTrue(generateSequence<Throwable>(actual) { it.cause }.any { it is CertificateExpiredException }) }
        assertEquals(1, attempts)
        assertTrue(connection.disconnected)
    }
}
