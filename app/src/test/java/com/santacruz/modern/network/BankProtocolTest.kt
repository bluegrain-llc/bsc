package com.santacruz.modern.network

import org.junit.Assert.*
import org.junit.Test

class BankProtocolTest {
    private val config = ClientSigningConfiguration("test-app", "test-secret")
    private fun sign(method: String, path: String, body: String?) = BankProtocol.authorization(
        config, "test-device", method, BankProtocol.ORIGIN + path, body, 1700000000123L, "TESTNONCE01",
    )

    // Independent Python hashlib/hmac vectors, not implementation-generated expected values.
    @Test fun getSignsLowercasePathAndEncodedQueryWithoutBodyDigest() {
        assertEquals("hmacauth test-app:kmHaC12rb2ReMVB8DsdEbj6rzunuIe2imXErqcWYQZc=:1700000000123:TESTNONCE01",
            sign("GET", "/wsapp/api/v1/home/getFAQ?search=Hola+Mundo", null))
    }
    @Test fun postSignsExactJsonBytesAndConcatenatedUtf8SecretDeviceKey() {
        assertEquals("hmacauth test-app:Vs2Uio4hSfQ1pTuxV0N8r3l9hzTAuhX7vKhvGVR82oo=:1700000000123:TESTNONCE01",
            sign("POST", "/auth/api/auth/init/", "{\"UserName\":\"ANA\",\"Password\":\"fictitious\"}"))
    }
    @Test fun emptyObjectSkipsBodyDigest() {
        assertEquals("hmacauth test-app:LcYOW4ktGFf5N/Nt3/fm9Xb534/lz7HnAloyAI2HX70=:1700000000123:TESTNONCE01",
            sign("POST", "/auth/api/auth/checkInsecureLogin", "{}"))
    }
    @Test fun queryUsesInsertionOrderAndFormEncoding() {
        assertEquals(BankProtocol.ORIGIN + "/wsapp/api/v1/account/searchTransactions?accountNumber=00001&pageNumber=0&search=Jos%C3%A9+%26+Ana",
            BankProtocol.url("/wsapp/api/v1/account/searchTransactions", listOf("accountNumber" to "00001", "pageNumber" to "0", "search" to "José & Ana")))
    }
    @Test fun signingRejectsForeignHostAndCredentialBearingUrls() {
        for (url in listOf("https://example.com:8443/auth/api/auth/init/", "http://mobile.bscenlinea.com.do:8443/", "https://user:pass@mobile.bscenlinea.com.do:8443/")) {
            try { BankProtocol.authorization(config, "device", "GET", url, null); fail("Foreign URL accepted") }
            catch (_: IllegalArgumentException) { }
        }
    }
    @Test fun objectsNeverExposeCredentialsInToString() {
        assertFalse(config.toString().contains("test-secret"))
        val request = BankRequest("POST", BankProtocol.ORIGIN + "/auth/api/auth/init/", "password-body", mapOf("Authorization" to "secret"))
        assertFalse(request.toString().contains("password-body"))
        assertFalse(request.toString().contains("secret"))
    }
}
