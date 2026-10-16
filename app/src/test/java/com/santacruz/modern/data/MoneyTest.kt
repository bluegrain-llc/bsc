package com.santacruz.modern.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class MoneyTest {
    @Test
    fun parsesDecimalSeparatorsWithoutLosingMinorUnits() {
        assertEquals(125_050L, Money.parseMinor("1250.50"))
        assertEquals(125_050L, Money.parseMinor(" 1250,50 "))
        assertEquals(125_000L, Money.parseMinor("1250"))
        assertEquals(125_010L, Money.parseMinor("1250.1"))
        assertEquals(1L, Money.parseMinor("0.01"))
        assertEquals(120L, Money.parseMinor("0001.20"))
    }

    @Test
    fun rejectsZeroNegativeAmbiguousAndOverpreciseAmounts() {
        listOf("0", "0.00", "-1", "+1", "1.001", "1,250.50", "1.250,50", "1,250", ".50", "1.", "NaN", "1e3", "", "1 250", "١٢").forEach(::reject)
    }

    @Test
    fun rejectsOverflowAndAcceptsLongMaximumExactly() {
        assertEquals(Long.MAX_VALUE, Money.parseMinor("92233720368547758.07"))
        reject("92233720368547758.08")
        reject("92233720368547759")
        reject("99999999999999999999999999999999999")
    }

    @Test
    fun formatsCurrencyAndLongWithoutFloatingPointRounding() {
        assertEquals("RD$ 184,250.75", Money.format(18_425_075L, Currency.DOP))
        assertEquals("US$ 3,280.50", Money.format(328_050L, Currency.USD))
        assertEquals("0.01", Money.format(1L))
        assertEquals("-0.01", Money.format(-1L))
        assertEquals("92,233,720,368,547,758.07", Money.format(Long.MAX_VALUE))
    }

    private fun reject(input: String) {
        try {
            Money.parseMinor(input)
            fail("Expected invalid amount: $input")
        } catch (error: BankException) {
            assertTrue(error.message.orEmpty().isNotBlank())
        }
    }
}
