package com.santacruz.modern

import androidx.test.platform.app.InstrumentationRegistry
import com.santacruz.modern.network.BankProtocol
import com.santacruz.modern.network.BankRequest
import com.santacruz.modern.network.HttpsBankTransport
import javax.net.ssl.HttpsURLConnection
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test

/** Explicit public connectivity probe. No signing headers, credentials, login or OTP requests. */
class BankTlsProbeTest {
    @Test fun publicEndpointConnectsWithScopedExpiryException() = runBlocking {
        assumeTrue(InstrumentationRegistry.getArguments().getString("publicBankTlsProbe") == "true")
        val hostnameVerifier = HttpsURLConnection.getDefaultHostnameVerifier()
        val socketFactory = HttpsURLConnection.getDefaultSSLSocketFactory()
        val response = HttpsBankTransport().execute(BankRequest("GET", BankProtocol.ORIGIN + "/", timeoutMillis = 15_000))
        assertTrue(response.status in 100..599)
        assertSame(hostnameVerifier, HttpsURLConnection.getDefaultHostnameVerifier())
        assertSame(socketFactory, HttpsURLConnection.getDefaultSSLSocketFactory())
    }
}
