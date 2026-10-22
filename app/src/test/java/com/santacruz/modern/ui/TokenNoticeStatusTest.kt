package com.santacruz.modern.ui

import com.santacruz.modern.security.TokenAccount
import com.santacruz.modern.security.TokenPhase
import com.santacruz.modern.security.TokenRecord
import java.util.concurrent.CancellationException
import org.junit.Assert.*
import org.junit.Test

class TokenNoticeStatusTest {
    private val owner = TokenAccount("fictional-user", "fictional-customer", "fictional-device")

    @Test fun signedOutGuidanceDoesNotReadPrivateOwnerOrEnrollment() {
        assertEquals(TokenNoticeStatus.GUIDANCE, tokenNoticeStatus(false,
            owner = { error("Signed-out status must not inspect an owner") },
            readRecord = { error("Signed-out status must not read enrollment") }))
    }

    @Test fun readyRequiresActiveEnrollmentForTheExactOwnerAndDevice() {
        assertEquals(TokenNoticeStatus.READY, tokenNoticeStatus(true, { owner }, { TokenRecord(owner, TokenPhase.ACTIVE) }))
        val others = listOf(
            TokenAccount("other-user", owner.customerId, owner.deviceId),
            TokenAccount(owner.username, "other-customer", owner.deviceId),
            TokenAccount(owner.username, owner.customerId, "other-device"))
        for (other in others) assertEquals(TokenNoticeStatus.NEEDS_ATTENTION,
            tokenNoticeStatus(true, { owner }, { TokenRecord(other, TokenPhase.ACTIVE) }))
        for (phase in TokenPhase.entries.filterNot { it == TokenPhase.ACTIVE }) {
            assertEquals(phase.name, TokenNoticeStatus.NEEDS_ATTENTION,
                tokenNoticeStatus(true, { owner }, { TokenRecord(owner, phase) }))
        }
        assertEquals(TokenNoticeStatus.NEEDS_ATTENTION, tokenNoticeStatus(true, { owner }, { null }))
    }

    @Test fun unreadableEnrollmentOrUnavailableOwnerCannotClaimEnrollmentIsAbsent() {
        assertEquals(TokenNoticeStatus.UNAVAILABLE, tokenNoticeStatus(true, { owner }, { throw IllegalStateException("Unreadable fixture") }))
        assertEquals(TokenNoticeStatus.UNAVAILABLE, tokenNoticeStatus(true,
            { throw IllegalStateException("No trusted fixture owner") }, { error("Must not read without an owner") }))
        assertEquals(TokenNoticeStatus.UNAVAILABLE, tokenNoticeStatus(true, { null }, { error("Must not read without an owner") }))
        assertEquals(TokenNoticeStatus.UNAVAILABLE, tokenNoticeStatus(true,
            { throw com.santacruz.modern.network.BankApiException("TOKEN_LOGIN_REQUIRED", "Fictional token eligibility") },
            { error("Token eligibility must not become a global session failure") }))
    }

    @Test(expected = CancellationException::class)
    fun cancellationDoesNotBecomeAnEnrollmentStatus() {
        tokenNoticeStatus(true, { owner }, { throw CancellationException() })
    }

    @Test fun expiredBankSessionIsNotReportedAsUnavailableEnrollment() {
        val failure = com.santacruz.modern.network.BankApiException("SESSION_EXPIRED", "Fictional expired session")
        val actual = assertThrows(com.santacruz.modern.network.BankApiException::class.java) {
            tokenNoticeStatus(true, { throw failure }, { error("Must not inspect enrollment after session expiry") })
        }
        assertSame(failure, actual)
    }
}
