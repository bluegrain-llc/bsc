package com.santacruz.modern.ui

import com.santacruz.modern.data.Account
import com.santacruz.modern.data.Currency
import com.santacruz.modern.network.*
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

class AccountSourceTest {
    private val selected = Account("selected", "Chosen account", "000123456", Currency.DOP, 100000)
    private fun party(number: String = "123456", currency: String = "DOP", type: String = "SAVINGS") =
        LiveParty(buildJsonObject { put("number", number); put("currency", currency); put("typeShortName", type) })
    private fun options(vararg parties: LiveParty) = LiveTransferOptions(LiveTransferKind.OWN, parties.toList(), emptyList(), buildJsonObject {})

    @Test fun matchesFullAccountAndCurrencyInsteadOfFirstPayerOrSuffix() {
        assertEquals(2, accountSourceIndex(selected, options(party("987654"), party(currency = "USD"), party())))
        assertNull(accountSourceIndex(selected, options(party("456"), party("99123456"))))
    }
    @Test fun bankFormattingDoesNotRequireReselectingTheAccount() {
        assertEquals(0, accountSourceIndex(selected, options(party(" 00123456 ", "RD$"))))
        assertEquals(0, accountSourceIndex(selected.copy(currency = Currency.USD), options(party(currency = "US$"))))
    }
    @Test fun missingAmbiguousOrRewardFundingNeverSelectsAnotherAccount() {
        assertNull(accountSourceIndex(null, options(party())))
        assertNull(accountSourceIndex(selected, options(party("987654"))))
        assertNull(accountSourceIndex(selected, options(party(), party("00123456"))))
        assertNull(accountSourceIndex(selected, options(party(type = "REWARD"))))
        assertNull(accountSourceIndex(selected.copy(number = "****3456"), options(party())))
    }
}
