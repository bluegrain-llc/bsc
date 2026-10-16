package com.santacruz.modern.translation

import org.junit.Assert.*
import org.junit.Test

class ContractTranslationPartsTest {
    @Test fun longContractHasNoDroppedTextOrBrokenUnicode() {
        val source = "  Contrato ficticio\r\n\r\n" + "Obligación 123.45; ".repeat(300) + "\n" + "A".repeat(999) + "😀" + "B".repeat(1500) + "  \n"
        val parts = translationParts(source)
        assertEquals(source, parts.joinToString(""))
        assertTrue(parts.all { it.isBlank() || it.length <= 1000 })
        assertTrue(parts.none { it.last().isHighSurrogate() || it.first().isLowSurrogate() })
        assertTrue(parts.contains("\r\n\r\n"))
    }
}
