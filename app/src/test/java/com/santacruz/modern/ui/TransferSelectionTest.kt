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
    @Test fun registeredAccountMatchesFreshBankRecordIdButRetainsBothIdentities() {
        val target = BeneficiaryTransferTarget(LiveBeneficiaryKind.SAME_BANK, "0000123456", setOf("DOP"), accountType = "SAVING")
        val fresh = LiveParty(buildJsonObject {
            put("number", "700707"); put("payeeNumber", "123456"); put("currency", "DOP")
            put("payeeType", "BANK"); put("typeShortName", "SAVINGS")
        })
        val context = LiveTransferOptions(LiveTransferKind.SAME_BANK, emptyList(), listOf(fresh), buildJsonObject {})
        assertEquals(transferPartyKey(fresh), beneficiaryTransferKey(target, context))
        val reassigned = LiveParty(JsonObject(fresh.raw + ("payeeNumber" to JsonPrimitive("99123456"))))
        assertNotEquals(transferPartyKey(fresh), transferPartyKey(reassigned))
        assertNull(beneficiaryTransferKey(target, context.copy(payees = listOf(reassigned))))
    }

    @Test fun payerRemappingAcceptsUniqueFullAccountAndCompatibleMetadataEnrichment() {
        val previous = party("000123456", "RD$")
        val fresh = LiveParty(JsonObject(party("123456", "DOP", "17").raw + mapOf(
            "typeShortName" to JsonPrimitive("SAVINGS"), "id" to JsonPrimitive("31"))))
        assertSame(fresh, remapTransferPayer(previous, listOf(party("99123456"), fresh)))
        assertNull(remapTransferPayer(previous, listOf(party("123456", "USD"))))
        assertNull(remapTransferPayer(previous, listOf(party("99123456"))))
    }

    @Test fun payerRemappingRejectsConflictingKnownBankTypeAndRecordIdentities() {
        val previous = LiveParty(JsonObject(party("123456", bank = "17").raw + mapOf(
            "typeShortName" to JsonPrimitive("SAVINGS"), "id" to JsonPrimitive("31"),
            "accountId" to JsonPrimitive("41"), "registrationId" to JsonPrimitive("51"),
            "companyId" to JsonPrimitive("61"), "payeeNumber" to JsonPrimitive("123456"))))
        for ((field, value) in listOf("bankID" to "18", "typeShortName" to "CHECKING", "id" to "32",
            "accountId" to "42", "registrationId" to "52", "companyId" to "62", "payeeNumber" to "99123456")) {
            val conflict = LiveParty(JsonObject(previous.raw + (field to JsonPrimitive(value))))
            assertNull(field, remapTransferPayer(previous, listOf(conflict)))
        }
        val changedIdAlias = LiveParty(JsonObject(previous.raw - "id" + ("Id" to JsonPrimitive("32"))))
        assertNull(remapTransferPayer(previous, listOf(changedIdAlias)))
        val reward = LiveParty(JsonObject(party("123456").raw + ("typeShortName" to JsonPrimitive("REWARD"))))
        assertNull(remapTransferPayer(party("123456"), listOf(reward)))
        val conflictingBank = LiveParty(JsonObject(party("00123456", bank = "1").raw + ("bankCode" to JsonPrimitive("2"))))
        val conflictingType = LiveParty(JsonObject(party("00123456").raw + mapOf(
            "typeShortName" to JsonPrimitive("SAVINGS"), "accountType" to JsonPrimitive("CHECKING"))))
        assertEquals("Conflicting prior bank/type metadata cannot be erased by an incomplete offer",
            listOf<LiveParty?>(null, null), listOf(conflictingBank, conflictingType).map {
                remapTransferPayer(it, listOf(party("123456")))
            })
    }

    @Test fun payerRemappingRejectsAmbiguityEvenWhenOneCandidateRetainsTheOldStrictKey() {
        val previous = party("123456")
        val enriched = LiveParty(JsonObject(previous.raw + ("typeShortName" to JsonPrimitive("SAVINGS"))))
        assertSame(previous, uniqueTransferParty(listOf(previous, enriched), transferPartyKey(previous)))
        assertNull(remapTransferPayer(previous, listOf(previous, enriched)))
        assertNull(remapTransferPayer(previous, listOf(previous, previous)))
    }

    @Test fun unavailableRetainedPayerNeverUsesSoleOtherAccountAndCanRecoverOnFreshRead() {
        val previous = party("123456", "RD$", "17", "SAVINGS")
        assertNull(remapTransferPayer(previous, listOf(party("99123456"))))
        val recovered = party("000123456", "DOP", "17", "SAVINGS", 99)
        assertSame(recovered, remapTransferPayer(previous, listOf(recovered)))
    }

    @Test fun payerIdentityRetainsKnownBankTypeAndIdsThroughOmittedMetadata() {
        for ((field, known, conflict) in listOf(Triple("bankID", "17", "18"), Triple("typeShortName", "SAVINGS", "CHECKING"),
            Triple("id", "31", "32"), Triple("accountId", "41", "42"), Triple("registrationId", "51", "52"))) {
            val initial = LiveParty(JsonObject(party("00123456").raw + (field to JsonPrimitive(known))))
            val missing = party("123456", balance = 25)
            val identity = TransferPayerIdentity.from(initial)
            assertSame(field, missing, identity.resolve(listOf(missing)))
            val retained = checkNotNull(identity.enrichedBy(missing))
            val changed = LiveParty(JsonObject(missing.raw + (field to JsonPrimitive(conflict))))
            assertNull(field, retained.resolve(listOf(changed)))
            val compatible = LiveParty(JsonObject(missing.raw + (field to JsonPrimitive(known))))
            assertSame(field, compatible, retained.resolve(listOf(compatible)))
        }
    }

    @Test fun payerIdentityAccumulatesNewEvidenceWhileReturningActualCurrentBankRecords() {
        val initial = party("00123456")
        val enriched = LiveParty(JsonObject(initial.raw + mapOf("bankID" to JsonPrimitive("17"),
            "typeShortName" to JsonPrimitive("SAVINGS"), "id" to JsonPrimitive("31"))))
        val richer = checkNotNull(TransferPayerIdentity.from(initial).enrichedBy(enriched))
        val missing = party("123456", balance = 75)
        assertSame(missing, richer.resolve(listOf(missing)))
        val retained = checkNotNull(richer.enrichedBy(missing))
        val conflict = LiveParty(JsonObject(missing.raw + ("typeShortName" to JsonPrimitive("CHECKING"))))
        assertNull(retained.resolve(listOf(conflict)))
        assertNull(retained.enrichedBy(conflict))
        assertEquals("TransferPayerIdentity([redacted])", retained.toString())
        assertSame(conflict, TransferPayerIdentity.from(conflict).resolve(listOf(conflict)))
    }

    @Test fun payerTypeCodeAndDescriptiveNameDoNotConflictWithTheSameBankRecord() {
        val payer = LiveParty(JsonObject(party("00123456").raw + mapOf(
            "accountType" to JsonPrimitive("1"), "typeShortName" to JsonPrimitive("SAVINGS"))))
        assertSame(payer, TransferPayerIdentity.from(payer).resolve(listOf(payer)))
        val fresh = LiveParty(JsonObject(payer.raw + ("availableBalance" to JsonPrimitive(99))))
        assertSame(fresh, remapTransferPayer(payer, listOf(fresh)))
        assertNull(remapTransferPayer(payer, listOf(fresh, fresh)))
    }

    @Test fun unfamiliarPayerTypeCodesRemainFieldSpecificAndSurviveMissingMetadata() {
        val payer = LiveParty(JsonObject(party("123456").raw + mapOf(
            "accountType" to JsonPrimitive("1"), "typeShortName" to JsonPrimitive("SAVINGS"))))
        val missing = party("00123456")
        val retained = checkNotNull(TransferPayerIdentity.from(missing).enrichedBy(payer))
            .enrichedBy(missing)!!
        assertSame(payer, retained.resolve(listOf(payer)))
        assertNull(retained.resolve(listOf(LiveParty(JsonObject(payer.raw + ("accountType" to JsonPrimitive("2")))))))
        assertNull(retained.resolve(listOf(LiveParty(JsonObject(payer.raw + ("typeShortName" to JsonPrimitive("CHECKING")))))))
    }

}
