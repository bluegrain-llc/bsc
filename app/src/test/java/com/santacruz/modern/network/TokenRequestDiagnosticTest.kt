package com.santacruz.modern.network

import org.junit.Assert.*
import org.junit.Test

class TokenRequestDiagnosticTest {
    @Test fun diagnosticContainsOnlyAllowedStepsStatusAndResultCodes() {
        val response = BankHttpResponse(500,
            """{"Code":"9999","Message":"secret-message","Token":"secret-session","Data":{"Code":"501","secretB32":"secret-seed"}}""")
        assertEquals("step=proof stage=response http=500 code=9999 nestedCode=501",
            tokenResponseDiagnostic(PROOF_PATH, response))
        assertNull(tokenResponseDiagnostic(BankProtocol.API + "payments/submitTransaction", response))
        assertEquals("confirm", tokenRequestStep(BankProtocol.API + "device/TOTPEnrollmentConfirm"))
    }
    @Test fun arbitraryValuesAndMalformedPayloadsNeverEnterDiagnostics() {
        assertEquals("step=proof stage=response http=other code=other nestedCode=other",
            tokenResponseDiagnostic(PROOF_PATH, BankHttpResponse(-1,
                """{"Code":"secret-session","Data":{"Code":"secret-seed"}}""")))
        assertEquals("step=proof stage=response http=200 code=missing nestedCode=missing",
            tokenResponseDiagnostic(PROOF_PATH, BankHttpResponse(200, "secret-not-json")))
    }
}
