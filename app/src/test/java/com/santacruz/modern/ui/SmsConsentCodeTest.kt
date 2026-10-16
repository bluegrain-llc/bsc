package com.santacruz.modern.ui
import org.junit.Assert.*
import org.junit.Test
class SmsConsentCodeTest {
    @Test fun onlyAnUnambiguousStandaloneCodeCanFillTheCurrentField() {
        assertEquals("654321", extractSmsCode("Banco Santa Cruz: código 654321. No lo compartas."))
        assertEquals("654321", extractSmsCode("BSC: código 654321 / 654321"))
        assertNull(extractSmsCode("BSC: código 1250 o token 654321"))
        assertNull(extractSmsCode("Cuenta 1234567890123456"))
        assertNull(extractSmsCode("Otro banco: código 654321"))
        assertNull(extractSmsCode(null))
        assertNull(extractSmsCode("Sin código"))
    }
}
