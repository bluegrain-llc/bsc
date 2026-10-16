package com.santacruz.modern.data

import com.google.zxing.*
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

class PaymentRecipientCodeTest {
    private fun recipient(kind: BeneficiaryKind = BeneficiaryKind.SAME_BANK, demo: Boolean = false) =
        ScannedRecipient("0000123456", kind, if (kind == BeneficiaryKind.SAME_BANK) "Banco Santa Cruz" else "Otro banco dominicano",
            Currency.USD, "Persona de prueba", demo)
    private fun reject(code: String, demoMode: Boolean = false) {
        try { PaymentRecipientCode.decode(code, demoMode); fail("Invalid recipient code accepted") }
        catch (_: IllegalArgumentException) { }
    }
    @Test fun roundTripRetainsSameBankAccountLeadingZerosAndCurrency() {
        val actual = PaymentRecipientCode.decode(PaymentRecipientCode.encode(recipient()), false)
        assertEquals("0000123456", actual.accountNumber)
        assertEquals(BeneficiaryKind.SAME_BANK, actual.kind)
        assertEquals(Currency.USD, actual.currency)
        assertEquals("Persona de prueba", actual.holder)
        assertFalse(actual.toString().contains("0000123456"))
    }
    @Test fun otherBankKeepsRoutingSeparate() {
        val actual = PaymentRecipientCode.decode(PaymentRecipientCode.encode(recipient(BeneficiaryKind.OTHER_BANK)), false)
        assertEquals(BeneficiaryKind.OTHER_BANK, actual.kind)
        assertEquals("Otro banco dominicano", actual.bankName)
    }
    @Test fun plainBarcodeDoesNotInventBankOrCurrency() {
        val actual = PaymentRecipientCode.decode("0000-123456", false)
        assertEquals("0000123456", actual.accountNumber)
        assertNull(actual.kind)
        assertNull(actual.currency)
        assertEquals("", actual.bankName)
    }
    @Test fun demoAndRealCodesCannotCrossModes() {
        reject(PaymentRecipientCode.encode(recipient(demo = true)))
        reject(PaymentRecipientCode.encode(recipient()), true)
        assertTrue(PaymentRecipientCode.decode(PaymentRecipientCode.encode(recipient(demo = true)), true).demo!!)
    }
    @Test fun unsupportedCountryCannotFallBackToDomesticRouting() {
        val original = Json.parseToJsonElement(PaymentRecipientCode.encode(recipient())).jsonObject
        reject(JsonObject(original + ("country" to JsonPrimitive("US"))).toString())
        reject("US120000123456789")
    }
    @Test fun loginSecretsUnknownFieldsAndUrlsAreRejected() {
        reject("""{"username":"fake-user","password":"fake-password"}""")
        val original = Json.parseToJsonElement(PaymentRecipientCode.encode(recipient())).jsonObject
        reject(JsonObject(original + ("password" to JsonPrimitive("fake-password"))).toString())
        reject("https://example.invalid/recipient/12345678")
    }
    @Test fun numericJsonAccountsAndUnknownVersionsAreRejected() {
        val original = Json.parseToJsonElement(PaymentRecipientCode.encode(recipient())).jsonObject
        reject(JsonObject(original + ("accountNumber" to JsonPrimitive(123456))).toString())
        reject(JsonObject(original + ("version" to JsonPrimitive(99))).toString())
    }
    @Test fun malformedOversizedAndShortCodesAreRejected() {
        reject("{")
        reject("1".repeat(2049))
        reject("12345")
        reject("12AB3456")
    }
    @Test fun paymentRequestRoundTripPreservesServiceAndExactHundredths() {
        val base = recipient()
        val code = PaymentRecipientCode.encode(ScannedRecipient(base.accountNumber, base.kind, base.bankName,
            base.currency, base.holder, base.demo, RecipientPaymentRequest("Servicio ficticio", 12345)))
        val actual = PaymentRecipientCode.decode(code, false)
        assertEquals(2, Json.parseToJsonElement(code).jsonObject["version"]!!.jsonPrimitive.int)
        assertEquals("Servicio ficticio", actual.payment!!.service)
        assertEquals(12345L, actual.payment!!.amountMinor)
        assertEquals(Currency.USD, actual.currency)
        assertNull(PaymentRecipientCode.decode(PaymentRecipientCode.encode(base), false).payment)
        reject(code, true)
    }
    @Test fun paymentRequestRejectsUnknownFieldsInvalidMoneyAndMissingPurpose() {
        val original = Json.parseToJsonElement(PaymentRecipientCode.encode(recipient())).jsonObject
        for (payment in listOf(
            """{"service":"Test","amountMinor":0}""", """{"service":"Test","amountMinor":-10}""",
            """{"service":"Test","amountMinor":12.34}""", """{"service":"Test","amountMinor":"100"}""",
            """{"service":"","amountMinor":100}""", """{"service":"Test","amountMinor":100,"password":"fake"}""")) {
            reject(JsonObject(original + mapOf("version" to JsonPrimitive(2), "payment" to Json.parseToJsonElement(payment))).toString())
        }
        reject(JsonObject(original + ("version" to JsonPrimitive(2))).toString())
    }
    @Test fun qrCanBeDecodedByStandardReaderAndPreservesRecipientPayload() {
        val payload = PaymentRecipientCode.encode(recipient())
        val matrix = QRCodeWriter().encode(payload, BarcodeFormat.QR_CODE, 512, 512,
            mapOf(EncodeHintType.CHARACTER_SET to "UTF-8"))
        val source = object : LuminanceSource(512, 512) {
            override fun getRow(y: Int, row: ByteArray?): ByteArray = (row?.takeIf { it.size >= 512 } ?: ByteArray(512)).also {
                for (x in 0 until 512) it[x] = if (matrix[x, y]) 0 else 255.toByte()
            }
            override fun getMatrix() = ByteArray(512 * 512) { if (matrix[it % 512, it / 512]) 0 else 255.toByte() }
        }
        val decoded = MultiFormatReader().decode(BinaryBitmap(HybridBinarizer(source)))
        assertEquals(payload, decoded.text)
        assertEquals("0000123456", PaymentRecipientCode.decode(decoded.text, false).accountNumber)
    }
}
