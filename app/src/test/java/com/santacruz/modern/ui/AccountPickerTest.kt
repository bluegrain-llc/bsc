package com.santacruz.modern.ui

import com.santacruz.modern.i18n.spanish
import com.santacruz.modern.data.Account
import com.santacruz.modern.data.Currency
import com.santacruz.modern.network.LiveParty
import com.santacruz.modern.network.LiveAccountProduct
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.*
import org.junit.Test

class AccountPickerTest {
    @Test fun repeatedRecipientNameIsCollapsedOnlyForDisplay() {
        listOf("Dino chiti/Dino chiti", "Dino chiti / Dino chiti").forEach { name ->
            val party = LiveParty(buildJsonObject {
                put("number", "00099887766"); put("currency", "DOP"); put("customerName", name)
            })
            assertEquals("Dino chiti", liveAccountOption("2", party, own = false).title.spanish())
            assertEquals(name, party.raw["customerName"]!!.toString().trim('"'))
        }
        listOf("Dino chiti/Another holder", "AC/DC", "Dino chiti/", "/Dino chiti", "Dino chiti").forEach { name ->
            assertEquals(name, recipientDisplayName(name))
        }
    }

    @Test fun ownAccountShowsShortTypeMaskedDigitsCurrencyAndAvailableMoney() {
        val party = LiveParty(buildJsonObject {
            put("number", "001234567890"); put("currency", "USD"); put("typeName", "Cuenta de ahorro")
            put("alias", "Mi reserva"); put("availableBalance", "1234.56")
        })
        val option = liveAccountOption("7", party, own = true)
        assertEquals("Ahorros · •••• 567890", option.title.spanish())
        assertTrue(option.detail.spanish().contains("USD"))
        assertTrue(option.detail.spanish().contains("1,234.56"))
        assertFalse(option.title.spanish().contains(party.number))
        assertEquals(listOf(option), filterAccountOptions(listOf(option), "reserva 7890 usd"))
        assertFalse(liveAccountOption("7", party, own = true, hideBalance = true).detail.spanish().contains("1,234.56"))
    }

    @Test fun beneficiaryUsesNameBankCurrencyAndMaskedNumberWithAccentInsensitiveSearch() {
        val party = LiveParty(buildJsonObject {
            put("number", "00099887766"); put("currency", "DOP"); put("customerName", "María Pérez")
            put("alias", "Alquiler"); put("bankName", "Banco Popular")
        })
        val option = liveAccountOption("2", party, own = false)
        assertEquals("María Pérez", option.title.spanish())
        assertEquals("Banco Popular · •••• 887766 · RD$", option.detail.spanish())
        assertEquals(listOf(option), filterAccountOptions(listOf(option), "maria 7766 rd popular"))
        assertEquals(listOf(option), filterAccountOptions(listOf(option), "alquiler dop"))
        assertTrue(filterAccountOptions(listOf(option), "maria USD").isEmpty())
    }

    @Test fun missingOrMalformedBalanceNeverInventsMoney() {
        val party = LiveParty(buildJsonObject {
            put("number", "123456789"); put("currency", "DOP"); put("typeShortName", "CHECKING")
            put("availableBalance", "bad balance")
        })
        assertEquals("RD$", liveAccountOption("1", party, own = true).detail.spanish())
        val demo = ownAccountOption("demo", Account("demo", "Cuenta corriente", "123456789", Currency.DOP, 0))
        assertEquals("Corriente · •••• 456789", demo.title.spanish())
        assertTrue(demo.detail.spanish().contains("0.00"))
    }

    @Test fun summaryBalanceRequiresUniqueFullNumberCurrencyAndAvailableAmount() {
        val party = LiveParty(buildJsonObject { put("number", "123456789"); put("currency", "USD") })
        fun product(number: String = party.number, currency: Currency = Currency.USD, available: Boolean = true) = LiveAccountProduct(
            Account(number, "Reserva", number, currency, 45678),
            buildJsonObject { put("accountType", "SAVINGS"); put(if (available) "availableBalance" else "currentBalance", "456.78") },
        )
        val match = liveAccountOption("1", party, own = true, products = listOf(product()))
        assertEquals("Ahorros · •••• 456789", match.title.spanish())
        assertTrue(match.detail.spanish().contains("456.78"))
        listOf(listOf(product(number = "999456789")), listOf(product(currency = Currency.DOP)),
            listOf(product(), product()), listOf(product(available = false))).forEach { products ->
            assertFalse(liveAccountOption("1", party, own = true, products = products).detail.spanish().contains("456.78"))
        }
    }

    @Test fun bankMaskIsRetainedForNonnumericPaymentIdentifiers() {
        val party = LiveParty(buildJsonObject {
            put("number", "card-profile"); put("currency", "USD"); put("alias", "Mi tarjeta"); put("maskedNumber", "****1122")
        })
        assertEquals("•••• 1122 · USD", liveAccountOption("1", party, own = false).detail.spanish())
    }
    @Test fun missingAccountTypeKeepsTheFallbackLabelUntilDisplay() {
        val party = LiveParty(buildJsonObject { put("number", "001234567890"); put("currency", "DOP") })
        val option = liveAccountOption("1", party, own = true)
        assertEquals("Cuenta · •••• 567890", option.title.spanish())
        assertFalse(option.title.spanish().contains("ResourceText"))
    }

}
