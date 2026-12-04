package com.santacruz.modern.network

import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

/** Synthetic contracts only; no bank connections or original-app code/assets. */
class LiveTaxesTest {
    private class Api {
        val calls = mutableListOf<Triple<String, String, JsonObject?>>()
        var assessment = assessment()
        var quotePatch = JsonObject(emptyMap())
        var submission: JsonElement = json("""{"transactionID":"fictional-tax-receipt"}""")
        var failSubmission = false
        var gate: CompletableDeferred<Unit>? = null
        val guard = MemorySubmissionGuard()
        val service = LivePaymentService({ method, path, body, parameters ->
            assertTrue(parameters.isEmpty())
            val route = path.substringAfterLast('/')
            calls += Triple(method, route, body)
            when (route) {
                "getPayTaxInfo" -> context()
                "getTaxBalance" -> { gate?.await(); assessment }
                "checkTransaction" -> JsonObject(body!! + json("""{"commissionAmount":"2.75","electronicTaxAmount":"1.87575","currencyFrom":"DOP","currencyTo":"DOP"}""").jsonObject + quotePatch)
                "submitTransaction" -> if (failSubmission) throw IOException("synthetic timeout") else submission
                else -> error("Unexpected fake route: $route")
            }
        }, guard)
    }

    @Test fun catalogueUsesCompaniesAndValidationDoesNotQuoteOrSend() = runBlocking {
        val api = Api()
        val options = api.service.options(LiveTransferKind.TAX)
        assertTrue(options.payees.isEmpty())
        assertEquals(1, options.accounts.size) // Reward accounts excluded.
        val company = options.taxCompanies.single()
        assertEquals("Referencia ficticia", company.referenceLabel)
        val assessment = api.service.taxBalance(company, "00012345")
        assertEquals(125050L, assessment.amountMinor)
        assertEquals("canonical-tax-77", assessment.contractNumber)
        assertEquals("Contribuyente ficticio", assessment.customerName)
        assertEquals(listOf("getPayTaxInfo", "getTaxBalance"), api.calls.map { it.second })
        assertEquals("POST", api.calls.last().first)
        assertEquals(json("""{"PayeesInfo":{"payeeType":"BILLER","companyID":17,"contractNumber":"00012345","currency":"DOP"}}"""), api.calls.last().third)
        assertEquals(LivePaymentResult.Idle, api.service.snapshot())
        assertFalse(api.guard.isOutstanding())
    }

    @Test fun taxPreflightAndSubmissionKeepValidatedIdentityFixedAmountAndPreciseCosts() = runBlocking {
        val api = Api()
        val draft = draft(api)
        val quote = (api.service.preflight(draft) as LivePaymentResult.Review).quote
        val preflight = api.calls.last().third!!
        assertEquals(json("""{"transactionType":"PAYTAX","accountFrom":100001,"amountFrom":1250.50,"payeeID":0,"payeeNumber":"canonical-tax-77","payeeType":"GL","payeeCurrency":"DOP","amountTo":1250.50,"intertradeNumber":"","actionName":"PAYTAX","companyServiceID":"17","contractNumber":"00012345"}"""), preflight)
        assertFalse(api.calls.any { it.second == "submitTransaction" })
        assertTrue(api.service.submit(quote.id) is LivePaymentResult.Completed)
        val submitted = api.calls.last().third!!
        assertEquals(quote.payeeInfo, submitted["payeeInfo"])
        assertEquals("1.87575", submitted["transactionInfo"]!!.jsonObject["electronicTaxAmount"]!!.jsonPrimitive.content)
        assertEquals("17", submitted["payeeInfo"]!!.jsonObject["companyServiceID"]!!.jsonPrimitive.content)
        assertFalse(api.guard.isOutstanding())
    }

    @Test fun changedAmountForgedAssessmentOrClearedValidationCannotQuote() = runBlocking {
        for (change in listOf<(LiveTransferDraft) -> LiveTransferDraft>(
            { it.copy(amountMinor = 1) }, { it.copy(amountToMinor = 1) },
            { it.copy(taxAssessment = it.taxAssessment!!.copy(reference = "99999999")) },
            { it.copy(payee = LiveParty(JsonObject(it.payee.raw + ("payeeNumber" to JsonPrimitive("other-tax"))))) },
        )) {
            val api = Api()
            rejected { api.service.preflight(change(draft(api))) }
            assertFalse(api.calls.any { it.second == "checkTransaction" })
        }
        val api = Api()
        val draft = draft(api)
        api.service.clearTaxAssessment()
        rejected { api.service.preflight(draft) }
        assertFalse(api.calls.any { it.second == "checkTransaction" })
    }

    @Test fun invalidReferencesAndUnlistedOrAlteredCompaniesNeverReachLookup() = runBlocking {
        val api = Api()
        val company = api.service.options(LiveTransferKind.TAX).taxCompanies.single()
        for (reference in listOf("", "123", "1234567890123", "abcd1234", "1234 567", "1234\n567")) {
            rejected { api.service.taxBalance(company, reference) }
        }
        rejected { api.service.taxBalance(company.copy(currency = "USD"), "00012345") }
        rejected { api.service.taxBalance(company.copy(raw = JsonObject(company.raw + ("id" to JsonPrimitive(18)))), "00012345") }
        assertEquals(1, api.calls.size)
    }

    @Test fun malformedOrNonpositiveAssessmentClearsPreviousValidation() = runBlocking {
        for (patch in listOf("""{"balance":0}""", """{"balance":-1}""", """{"balance":"NaN"}""",
            """{"balance":"1.001"}""", """{"balance":"92233720368547758.08"}""", """{"contractNumber":""}""", """{"currency":""}""",
            """{"contractNumber":false}""", """{"currency":true}""", """{"balance":true}""")) {
            val api = Api()
            val draft = draft(api)
            api.assessment = buildJsonObject { put("PayeesInfo", JsonObject(assessment()["PayeesInfo"]!!.jsonObject + json(patch).jsonObject)) }
            rejected { api.service.taxBalance(draft.taxAssessment!!.company, "00012345") }
            rejected { api.service.preflight(draft) }
            assertFalse(api.calls.any { it.second == "checkTransaction" })
        }
    }

    @Test fun bankCannotReplaceTaxCompanyRecipientCurrencyOrAmountInQuote() = runBlocking {
        for (patch in listOf("""{"companyServiceID":18}""", """{"payeeNumber":"other-tax"}""",
            """{"payeeID":17}""", """{"payeeType":"ACCOUNT"}""", """{"payeeCurrency":"USD"}""",
            """{"amountTo":"1.00"}""", """{"transactionType":"PAYSERVICE"}""")) {
            val api = Api().apply { quotePatch = json(patch).jsonObject }
            assertTrue(api.service.preflight(draft(api)) is LivePaymentResult.Rejected)
            assertFalse(api.calls.any { it.second == "submitTransaction" })
        }
    }

    @Test fun submissionChallengeReplaysOnlyTheReviewedTaxEnvelope() = runBlocking {
        val api = Api()
        val quote = (api.service.preflight(draft(api)) as LivePaymentResult.Review).quote
        api.submission = json("""{"Code":"SEC-0001","Data":{"__type":"SII-TOTP","__challengeId":"fictional-tax-challenge"}}""")
        assertTrue(api.service.submit(quote.id) is LivePaymentResult.Challenge)
        val original = api.calls.last().third!!
        api.submission = json("""{"transactionID":"fictional-tax-receipt"}""")
        assertTrue(api.service.answerChallenge("654321") is LivePaymentResult.Completed)
        val replay = api.calls.last().third!!
        assertEquals(original["transactionInfo"], replay["transactionInfo"])
        assertEquals(original["payeeInfo"], replay["payeeInfo"])
    }

    @Test fun unknownTaxPaymentBlocksFurtherMoneyUntilReconciliation() = runBlocking {
        val api = Api()
        val quote = (api.service.preflight(draft(api)) as LivePaymentResult.Review).quote
        api.failSubmission = true
        assertTrue(api.service.submit(quote.id) is LivePaymentResult.Unknown)
        assertTrue(api.guard.isOutstanding())
        api.service.cancel()
        assertTrue(api.service.snapshot() is LivePaymentResult.Unknown)
        rejected { api.service.submit(quote.id) }
        assertEquals(1, api.calls.count { it.second == "submitTransaction" })
    }

    @Test fun cancellationRejectsLateTaxValidation() = runBlocking {
        withTimeout(5_000) {
            val api = Api()
            val company = api.service.options(LiveTransferKind.TAX).taxCompanies.single()
            api.gate = CompletableDeferred()
            val request = async { rejected { api.service.taxBalance(company, "00012345") } }
            try {
                while (api.calls.none { it.second == "getTaxBalance" }) kotlinx.coroutines.yield()
                api.service.cancel()
            } finally { api.gate!!.complete(Unit) }
            request.await()
            assertEquals(LivePaymentResult.Idle, api.service.snapshot())
        }
    }

    private suspend fun draft(api: Api): LiveTransferDraft {
        val options = api.service.options(LiveTransferKind.TAX)
        val assessment = api.service.taxBalance(options.taxCompanies.single(), "00012345")
        return LiveTransferDraft(LiveTransferKind.TAX, options.accounts.single(), assessment.payee, assessment.amountMinor, taxAssessment = assessment)
    }

    private suspend fun rejected(action: suspend () -> Unit) {
        try { action(); fail("Expected rejected tax input") } catch (_: BankApiException) { }
    }

    companion object {
        private fun json(value: String) = Json.parseToJsonElement(value)
        private fun context() = json("""{"Accounts":[{"number":"100001","currency":"DOP","alias":"Cuenta ficticia"},{"number":"900009","currency":"DOP","typeShortName":"REWARD"}],"Companies":[{"id":"17","name":"Entidad fiscal ficticia","shortName":"DEMO","currency":"DOP","nicLabel":"Referencia ficticia","minDigits":8,"maxDigits":12,"allowLetters":false}]}""")
        private fun assessment() = json("""{"PayeesInfo":{"contractNumber":"canonical-tax-77","currency":"DOP","balance":"1250.50","customerName":"Contribuyente ficticio","dueDate":"2026/12/31"}}""").jsonObject
    }
}
