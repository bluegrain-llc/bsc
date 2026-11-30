package com.santacruz.modern.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BankSmsCodeTest {
    @Test fun recognizesBankNameAndSpanishAccents() {
        assertEquals("042719", BankSmsCode.extract("8080", "Banco Santa Cruz: tu código de verificación es 042719."))
        assertEquals("1234", BankSmsCode.extract("BSC", "Su clave es 1234"))
        assertEquals("456789", BankSmsCode.extract("SantaCruz", "Tu token: 456789"))
    }

    @Test fun ignoresOtherBanksAndOrdinaryNotifications() {
        assertNull(BankSmsCode.extract("OtherBank", "Tu código es 123456"))
        assertNull(BankSmsCode.extract("BSC", "Compra por RD$ 1234.56"))
        assertNull(BankSmsCode.extract("BSC", "Código de transacción para compra RD$ 1234.56"))
    }

    @Test fun rejectsAmbiguousAndUnsupportedCodes() {
        assertNull(BankSmsCode.extract("BSC", "Código 123456 o token 654321"))
        assertNull(BankSmsCode.extract("BSC", "Código pendiente para 123456 y 654321"))
        assertNull(BankSmsCode.extract("BSC", "Código 1234567"))
        assertNull(BankSmsCode.extract("BSC", "Código 123"))
        assertNull(BankSmsCode.extract("BSC", "Código pendiente"))
    }

    @Test fun rejectsNumericFragmentsOfAlphanumericCodes() {
        for (code in listOf("AB1234CD", "123456A", "A123456", "1234_", "é123456", "123456é")) {
            assertNull(code, BankSmsCode.extract("BSC", "Código $code"))
            assertNull(code, BankSmsCode.extract("BSC", "Código pendiente: [$code]"))
        }
        assertEquals("123456", BankSmsCode.extract("BSC", "Código [123456]."))
    }

    @Test fun labeledCodeIsDistinctFromAccountOrPhoneNumbers() {
        assertEquals("123456", BankSmsCode.extract("BSC", "Código 123456 para cuenta 654321"))
        assertEquals("042719", BankSmsCode.extract("BSC", "Tu código de verificación es 042719. Ayuda: 8095551234. Cuenta 654321."))
        assertNull(BankSmsCode.extract("OtherBank", "Tu código de verificación es 042719. Cuenta 654321."))
    }
}
