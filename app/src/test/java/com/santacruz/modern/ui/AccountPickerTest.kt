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
        assertEquals("****1122 · USD", liveAccountOption("1", party, own = false).detail.spanish())
    }
    @Test fun missingAccountTypeKeepsTheFallbackLabelUntilDisplay() {
        val party = LiveParty(buildJsonObject { put("number", "001234567890"); put("currency", "DOP") })
        val option = liveAccountOption("1", party, own = true)
        assertEquals("Cuenta · •••• 567890", option.title.spanish())
        assertFalse(option.title.spanish().contains("ResourceText"))
    }

    @Test fun recipientDisplayAndSearchUseActualAccountInsteadOfRegistrationId() {
        val party = LiveParty(buildJsonObject {
            put("number", "700707"); put("payeeNumber", "001234567890"); put("currency", "DOP")
            put("customerName", "María Pérez")
        })
        val option = liveAccountOption("recipient", party, own = false, sameBank = true)
        assertEquals("Banco Santa Cruz · •••• 567890 · RD$", option.detail.spanish())
        assertEquals(listOf(option), filterAccountOptions(listOf(option), "001234567890"))
        assertTrue(filterAccountOptions(listOf(option), "700707").isEmpty())
        val bankMasked = LiveParty(buildJsonObject {
            party.raw.forEach { (key, value) -> put(key, value) }
            put("maskedNumber", "XX-XX-7890")
        })
        assertEquals("Banco Santa Cruz · XX-XX-7890 · RD$", liveAccountOption("masked", bankMasked, own = false, sameBank = true).detail.spanish())
    }

    @Test fun explicitCardContextCapsPanAndOverlongBankMaskToFourDigits() {
        fun card(mask: String? = null) = LiveParty(buildJsonObject {
            put("number", "700707"); put("payeeNumber", "5555444433332222"); put("currency", "USD")
            put("customerName", "Tarjeta ficticia")
            mask?.let { put("maskedNumber", it) }
        })
        for (party in listOf(card(), card("****4433332222"))) {
            val option = liveAccountOption("card", party, own = false, card = true)
            assertEquals("•••• 2222 · USD", option.detail.spanish())
            assertFalse(option.detail.spanish().contains("332222"))
            assertEquals("5555444433332222", party.raw["payeeNumber"]!!.toString().trim('"'))
            assertEquals("700707", party.number)
        }
    }

    @Test fun reportedCardTypesAndLinkedCardProductsCapSuffixWhileDepositsKeepSix() {
        for ((field, type) in listOf("payeeType" to "CREDIT_CARD", "typeShortName" to "CREDITCARD", "accountType" to "CREDITCARD", "type" to "CC")) {
            val party = LiveParty(buildJsonObject {
                put("number", "700707"); put("payeeNumber", "5555444433332222"); put("currency", "USD")
                put("payeeType", "BANK"); put(field, type)
                put("maskedNumber", "****4433332222")
            })
            assertEquals("•••• 2222 · USD", liveAccountOption("card", party, own = false).detail.spanish())
        }
        val party = LiveParty(buildJsonObject { put("number", "5555444433332222"); put("currency", "USD") })
        val product = LiveAccountProduct(Account("card", "Tarjeta ficticia", party.number, Currency.USD, 10000),
            buildJsonObject { put("accountType", "CREDITCARD") })
        assertTrue(liveAccountOption("card", party, own = true, products = listOf(product)).title.spanish().endsWith("•••• 2222"))
        val deposit = LiveParty(buildJsonObject { put("number", "001234567890"); put("currency", "DOP"); put("typeShortName", "SAVINGS") })
        assertEquals("Ahorros · •••• 567890", liveAccountOption("deposit", deposit, own = true).title.spanish())
        assertEquals("•••• 567890 · RD$", liveAccountOption("deposit", deposit, own = false).detail.spanish())
    }

    @Test fun recipientBankMasksCannotExposePlainOrOverlongAccountNumbers() {
        for ((mask, display) in listOf("XX-XX-7890" to "XX-XX-7890", "****567890" to "****567890",
            "001234567890" to "•••• 567890", "****001234567890" to "•••• 567890")) {
            val party = LiveParty(buildJsonObject {
                put("number", "700707"); put("payeeNumber", "001234567890"); put("currency", "DOP")
                put("maskedNumber", mask)
            })
            val option = liveAccountOption("recipient", party, own = false)
            assertEquals("$display · RD$", option.detail.spanish())
            assertFalse(option.detail.spanish().contains("001234567890"))
            assertEquals(mask, party.raw["maskedNumber"]!!.toString().trim('"'))
        }
    }

    @Test fun passiveSummariesBoundBankMasksAndFallbackLabelsWhilePreservingKnownNames() {
        fun source(mask: String? = null, labelKey: String? = null) = LiveParty(buildJsonObject {
            put("number", "001234567890"); put("currency", "DOP")
            mask?.let { put("maskedNumber", it) }; labelKey?.let { put(it, "Banco: nombre / original") }
        })
        for (mask in listOf("001234567890", "****001234567890")) {
            val unnamed = source(mask)
            assertEquals("•••• 567890 · •••• 567890 · DOP", livePartySummary(unnamed))
            assertFalse(livePartySummary(unnamed).contains("001234567890"))
            assertEquals(mask, unnamed.raw["maskedNumber"]!!.toString().trim('"'))
            for (label in listOf("alias", "name")) {
                assertEquals("Banco: nombre / original · •••• 567890 · DOP", livePartySummary(source(mask, label)))
            }
        }
        assertEquals("Banco: nombre / original · •••• 7890 · DOP", livePartySummary(source(labelKey = "alias")))
    }

    @Test fun passiveCardRecipientSummaryCapsExplicitAndBankReportedCardsToFourDigits() {
        fun recipient(type: String? = null) = LiveParty(buildJsonObject {
            put("number", "700707"); put("payeeNumber", "5555444433332222"); put("currency", "USD")
            put("maskedNumber", "****33332222"); type?.let { put("payeeType", it) }
        })
        assertEquals("•••• 2222 · •••• 2222 · USD", livePartySummary(recipient(), own = false, card = true))
        assertEquals("•••• 2222 · •••• 2222 · USD", livePartySummary(recipient("CREDIT_CARD"), own = false))
        val named = LiveParty(buildJsonObject {
            recipient("CREDIT_CARD").raw.forEach { (key, value) -> put(key, value) }
            put("alias", "Tarjeta: nombre original")
        })
        assertEquals("Tarjeta: nombre original · •••• 2222 · USD", livePartySummary(named, own = false))
        assertEquals("5555444433332222", named.raw["payeeNumber"]!!.toString().trim('"'))
    }

}
