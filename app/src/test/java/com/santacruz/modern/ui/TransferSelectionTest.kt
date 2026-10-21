package com.santacruz.modern.ui

import com.santacruz.modern.network.*
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

class TransferSelectionTest {
    private fun party(number: String, currency: String = "DOP", bank: String? = null, type: String? = null, balance: Int = 10): LiveParty = LiveParty(buildJsonObject {
        put("number", number); put("currency", currency); put("availableBalance", balance)
        bank?.let { put("bankID", it) }; type?.let { put("type", it) }
    })
    private fun options(vararg payees: LiveParty) = LiveTransferOptions(LiveTransferKind.OTHER_BANK, emptyList(), payees.toList(), buildJsonObject {})

    @Test fun selectionMatchesCurrentFullIdentityAcrossReorderingAndBalanceRefresh() {
        val selected = party("000123456", "RD$", "17", "CA")
        val refreshed = party("123456", "DOP", "17", "CA", 20)
        val other = party("999123456", "DOP", "17", "CA")
        assertSame(refreshed, uniqueTransferParty(listOf(other, refreshed), transferPartyKey(selected)))
        assertNull(uniqueTransferParty(listOf(other), transferPartyKey(selected)))
        assertNull(uniqueTransferParty(listOf(refreshed, refreshed), transferPartyKey(selected)))
        assertNull(uniqueTransferParty(listOf(party("123456", "DOP", "18", "CA")), transferPartyKey(selected)))
    }

    @Test fun beneficiaryPreselectionRequiresUniqueFullNumberCurrencyAndBankIdentity() {
        val target = BeneficiaryTransferTarget(LiveBeneficiaryKind.OTHER_BANK, "000123456", setOf("RD$"), "17", "CA")
        val sameSuffix = party("999123456", bank = "17", type = "CA")
        val wrongBank = party("123456", bank = "18", type = "CA")
        val exact = party("123456", bank = "17", type = "CA")
        assertEquals(transferPartyKey(exact), beneficiaryTransferKey(target, options(sameSuffix, wrongBank, exact)))
        assertNull(beneficiaryTransferKey(target, options(sameSuffix, wrongBank)))
        assertNull(beneficiaryTransferKey(target, options(exact, exact)))
        assertNull(beneficiaryTransferKey(target.copy(currencies = setOf("USD")), options(exact)))
    }

    @Test fun solePayerEligibilityExcludesRewardsAndAmbiguousBankRecords() {
        val normal = party("123456")
        val reward = LiveParty(buildJsonObject { put("number", "555555"); put("currency", "DOP"); put("payeeType", "REWARD") })
        val context = LiveTransferOptions(LiveTransferKind.OWN, listOf(normal, reward), emptyList(), buildJsonObject {})
        assertEquals(listOf(normal), eligibleTransferPayers(context))
        assertTrue(eligibleTransferPayers(context.copy(accounts = listOf(normal, normal, reward))).isEmpty())
    }
}
