package com.santacruz.modern.ui

import com.santacruz.modern.network.*
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

class BeneficiaryTransferTargetTest {
    private fun review(body: String) = LiveBeneficiaryReview(
        "fake-review", LiveBeneficiaryKind.OTHER_BANK, LiveBeneficiaryOperation.ADD,
        LiveBeneficiaryDraft(LiveBeneficiaryKind.OTHER_BANK, "0000123456"), null, null,
        Json.parseToJsonElement(body).jsonObject,
    )

    @Test fun stagedBodySuppliesExactIdentityAndAllSelectedCurrencies() {
        val target = beneficiaryTransferTarget(review("""{"PayeesInfoList":[
            {"contractNumber":"0000123456","currency":"DOP","bankID":45,"type":"CC"},
            {"contractNumber":"0000123456","currency":"USD","bankID":45,"type":"CC"}
        ]}"""))!!
        assertEquals("0000123456", target.number)
        assertEquals(setOf("DOP", "USD"), target.currencies)
        assertEquals("45", target.bankCode)
        assertEquals("CC", target.accountType)
        assertFalse(target.toString().contains("123456"))
        assertFalse(target.toString().contains("45"))
    }

    @Test fun acknowledgmentIdsNeverReplaceStagedIdentityAndOnlyFullAddMayContinue() {
        val target = BeneficiaryTransferTarget(LiveBeneficiaryKind.OTHER_BANK, "0000123456", setOf("DOP"), "45", "CA")
        val completed = LiveBeneficiaryResult.Completed(LiveBeneficiaryKind.OTHER_BANK,
            LiveBeneficiaryOperation.ADD, "0000", Json.parseToJsonElement("""{"id":"untrusted-result-id","number":"999999999"}"""))
        assertSame(target, confirmedBeneficiaryTransferTarget(completed, target))
        assertNull(confirmedBeneficiaryTransferTarget(completed.copy(partial = true), target))
        assertNull(confirmedBeneficiaryTransferTarget(completed.copy(operation = LiveBeneficiaryOperation.DELETE), target))
        assertNull(confirmedBeneficiaryTransferTarget(completed.copy(kind = LiveBeneficiaryKind.SAME_BANK), target))
        assertNull(confirmedBeneficiaryTransferTarget(completed, null))
        assertNull(confirmedBeneficiaryTransferTarget(LiveBeneficiaryResult.Unknown("Uncertain"), target))
        assertNull(confirmedBeneficiaryTransferTarget(LiveBeneficiaryResult.Rejected("NO", "Rejected"), target))
    }

    @Test fun sameBankBuilderSentinelIsNotATransferBankIdentity() {
        val review = review("""{"PayeesInfo":{"contractNumber":"0000123456","currency":"DOP","bankID":0,"type":"SAVING"}}""")
            .copy(kind = LiveBeneficiaryKind.SAME_BANK, draft = LiveBeneficiaryDraft(LiveBeneficiaryKind.SAME_BANK, "0000123456"))
        assertNull(beneficiaryTransferTarget(review)!!.bankCode)
    }

    @Test fun malformedOrAmbiguousStagedIdentitiesCannotContinue() {
        for (body in listOf(
            """{"PayeesInfoList":[]}""",
            """{"PayeesInfo":{"contractNumber":"••••1234","currency":"DOP"}}""",
            """{"PayeesInfo":{"contractNumber":"0000123456"}}""",
            """{"PayeesInfoList":[{"contractNumber":"0000123456","currency":"DOP","bankID":45},{"contractNumber":"0000123457","currency":"USD","bankID":45}]}""",
            """{"PayeesInfoList":[{"contractNumber":"0000123456","currency":"DOP","bankID":45},{"contractNumber":"0000123456","currency":"USD","bankID":46}]}""",
            """{"PayeesInfoList":[{"contractNumber":"0000123456","currency":"DOP"},{"contractNumber":"0000123456","currency":"DOP"}]}""",
        )) assertNull(body, beneficiaryTransferTarget(review(body)))
        val valid = review("""{"PayeesInfo":{"contractNumber":"0000123456","currency":"DOP"}}""")
        assertNull(beneficiaryTransferTarget(valid.copy(canSubmit = false)))
        assertNull(beneficiaryTransferTarget(valid.copy(operation = LiveBeneficiaryOperation.DELETE)))
        assertNull(beneficiaryTransferTarget(valid.copy(draft = null)))
    }
}
