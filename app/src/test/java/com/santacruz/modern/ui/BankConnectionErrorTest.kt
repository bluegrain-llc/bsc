package com.santacruz.modern.ui

import com.santacruz.modern.i18n.spanish
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.security.cert.CertPathValidatorException
import java.security.cert.CertificateExpiredException
import javax.net.ssl.SSLHandshakeException
import org.junit.Assert.*
import org.junit.Test

class BankConnectionErrorTest {
    @Test fun expiredCertificateThroughAndroidHandshakeExplainsBankRenewal() {
        val error = SSLHandshakeException("private diagnostic").apply {
            initCause(CertPathValidatorException("private diagnostic", CertificateExpiredException()))
        }
        val message = bankConnectionError(error).spanish()
        assertTrue(message.contains("TLS_CERTIFICATE_EXPIRED"))
        assertTrue(message.contains("banco lo renueve"))
        assertFalse(message.contains("Comprueba tu conexión"))
        assertFalse(message.contains("private diagnostic"))
    }

    @Test fun expiredValidatorReasonDoesNotNeedExpiredExceptionCause() {
        val error = CertPathValidatorException("private diagnostic", null, null, -1,
            CertPathValidatorException.BasicReason.EXPIRED)
        assertTrue(bankConnectionError(error).spanish().contains("TLS_CERTIFICATE_EXPIRED"))
    }

    @Test fun otherTlsFailuresDoNotClaimCertificateExpiredOrExposeDetails() {
        val message = bankConnectionError(SSLHandshakeException("private diagnostic")).spanish()
        assertTrue(message.contains("TLS_CONNECTION_FAILED"))
        assertFalse(message.contains("ha vencido"))
        assertFalse(message.contains("private diagnostic"))
    }

    @Test fun dnsTimeoutAndOtherFailuresHaveDistinctSafeMessages() {
        assertTrue(bankConnectionError(UnknownHostException("private diagnostic")).spanish().contains("NETWORK_DNS"))
        assertTrue(bankConnectionError(IOException("private diagnostic", SocketTimeoutException())).spanish().contains("NETWORK_TIMEOUT"))
        assertFalse(bankConnectionError(IOException("private diagnostic")).spanish().contains("private diagnostic"))
    }
}
