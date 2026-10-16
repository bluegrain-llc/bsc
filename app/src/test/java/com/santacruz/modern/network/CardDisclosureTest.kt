package com.santacruz.modern.network
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
class CardDisclosureTest {
    @Test fun disclosureKeepsIdentifiersSeparateAndNeverReconstructsMaskedNumbers() {
        fun card(json: String) = parseCard(Json.parseToJsonElement(json).jsonObject, "wallet")
        val masked = card("""{"cardId":"fixture-id","plasticType":"DEBIT","maskedNumber":"****1234","number":"0011223344","nameOnCard":"ANA EJEMPLO"}""")
        assertEquals("fixture-id", masked.cardIdentifier)
        assertEquals("ANA EJEMPLO", masked.holderName)
        assertNull(masked.fullCardNumber)
        val full = card("""{"cardId":"fixture-id","cardNumber":"4111 1111 1111 1111"}""")
        assertEquals("4111111111111111", full.fullCardNumber)
        assertFalse(full.toString().contains("4111"))
        assertNull(card("""{"cardId":"fixture-id","cardNumber":"****1111"}""").fullCardNumber)
    }
}
