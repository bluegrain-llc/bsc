package com.santacruz.modern.network

import java.io.IOException
import java.time.LocalDate
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class LiveCardOperationsTest {
    private fun obj(text: String) = BankProtocol.json.parseToJsonElement(text).jsonObject
    private val card get() = obj("""{"id":"fake-card","number":"4000000000001234","currency":"DOP","status":"Activo","action":"ACTIVATE|BLOCK","applyFor":"ACTIVATE|BLOCK","uses":[{"value":"LOCAL","description":"Uso local","active":false}]}""")
    private val country get() = obj("""{"ID":12,"iscode2":"XX","description":"País ficticio"}""")
    private inner class Api(val kind: CardOperation = CardOperation.STATUS, val guard: SubmissionGuard = MemorySubmissionGuard()) {
        var row = card
        var response: JsonObject? = null
        var failure: Exception? = null
        var update = true
        var failRead = false
        var gate: CompletableDeferred<Unit>? = null
        val writes = mutableListOf<Pair<String, JsonObject>>()
        val service = LiveCardOperations(kind, { _, path, body, _ ->
            when (path.substringAfterLast('/')) {
                kind.catalogue -> {
                    if (failRead) throw IOException("fictional read failure")
                    buildJsonObject { put("CreditCards", JsonArray(listOf(row))) }
                }
                "getCountries" -> JsonArray(listOf(country))
                "GetContract" -> obj("""{"Contract":"<p>Contrato ficticio</p>"}""")
                "RecordSignedContract" -> { writes += "sign" to body!!; obj("""{"Code":"0000","Data":{}}""") }
                kind.endpoint -> {
                    writes += kind.endpoint to body!!
                    gate?.await()
                    failure?.let { throw it }
                    if (response != null) response!! else {
                        if (update && kind == CardOperation.STATUS) {
                            val active = body["CreditCards"]!!.jsonArray.single().jsonObject["action"]!!.jsonPrimitive.content == "ACTIVATE"
                            row = JsonObject(row + ("uses" to JsonArray(listOf(JsonObject(row["uses"]!!.jsonArray.single().jsonObject + ("active" to JsonPrimitive(active)))))))
                        }
                        obj("""{"Code":"0000","Data":{},"Message":"Recibido"}""")
                    }
                }
                else -> error("Unexpected test route $path")
            }
        }, guard, today = { LocalDate.of(2026, 10, 15) })
        suspend fun review(): CardOperationReview {
            val selected = service.load().single()
            return service.review(selected, if (kind == CardOperation.STATUS) service.uses(selected).single() else null)
        }
    }
    @Test fun activationAndBlockingUseExactCatalogueIdentityAndVerifiedReadBack() = runTest {
        val api = Api()
        for (action in listOf("ACTIVATE", "BLOCK")) {
            val review = api.review()
            assertEquals(if (action == "ACTIVATE") 0 else 1, api.writes.size)
            assertTrue(api.service.submit(review.id) is CardOperationState.Completed)
            val row = api.writes.last().second["CreditCards"]!!.jsonArray.single().jsonObject
            assertEquals(action, row["action"]!!.jsonPrimitive.content)
            assertEquals("LOCAL", row["applyFor"]!!.jsonPrimitive.content)
            assertEquals(card["id"], row["id"])
            assertEquals(card["number"], row["number"])
            assertEquals(card["currency"], row["currency"])
            assertFalse(api.guard.isOutstanding())
            try { api.service.submit(review.id); fail("Stale review accepted") } catch (_: BankApiException) { }
        }
        assertEquals(2, api.writes.size)
    }
    @Test fun eligibilityAndIdentityCannotBeInventedFromMaskedDigits() = runTest {
        val api = Api(); val selected = api.service.load().single()
        val forged = JsonObject(selected + ("id" to JsonPrimitive("another-card")))
        try { api.service.review(forged, api.service.uses(forged).single()); fail("Forged identity accepted") } catch (_: BankApiException) { }
        api.row = JsonObject(card + ("action" to JsonPrimitive("BLOCK")))
        assertTrue(api.service.uses(api.service.load().single()).isEmpty())
        assertTrue(api.writes.isEmpty())
    }
    @Test fun challengePreservesReviewedBodyAndRequiresExplicitAnswer() = runTest {
        val api = Api(); val review = api.review()
        api.response = obj("""{"Code":"SEC-0001","Data":{"__type":"CHALLENGE-QUESTIONS-PLUS-TOKEN","__challengeId":"fake-challenge","opaque":"keep"}}""")
        val state = api.service.submit(review.id) as CardOperationState.Challenge
        assertTrue(state.challenge.supported); assertFalse(api.guard.isOutstanding())
        api.response = null
        assertTrue(api.service.answer("fictional answer", "123456") is CardOperationState.Completed)
        val sent = api.writes.last().second
        assertEquals(api.writes.first().second["CreditCards"], sent["CreditCards"])
        assertEquals("fictional answer", sent["challenge"]!!.jsonObject["__answerChallengeId"]!!.jsonPrimitive.content)
        assertEquals("123456", sent["challenge"]!!.jsonObject["__answerChallengeIdExt"]!!.jsonPrimitive.content)
        assertEquals("keep", sent["challenge"]!!.jsonObject["opaque"]!!.jsonPrimitive.content)
    }
    @Test fun timeoutMalformedSuccessAndMismatchedReadBackRetainGuard() = runTest {
        for (mode in 0..2) {
            val api = Api(); val review = api.review()
            if (mode == 0) api.failure = IOException("fictional timeout")
            if (mode == 1) api.response = obj("{}")
            if (mode == 2) api.update = false
            assertEquals(CardOperationState.Unknown, api.service.submit(review.id))
            assertTrue(api.guard.isOutstanding())
            try { api.service.review(card, api.service.uses(card).single()); fail("Unknown operation retried") } catch (_: BankApiException) { }
            try { api.service.acknowledgeReconciled(); fail("Stale read cleared guard") } catch (_: BankApiException) { }
            api.failRead = true
            try { api.service.load(); fail("Read succeeded") } catch (_: IOException) { }
            try { api.service.acknowledgeReconciled(); fail("Failed read cleared guard") } catch (_: BankApiException) { }
            api.failRead = false; api.service.load(); api.service.acknowledgeReconciled()
            assertFalse(api.guard.isOutstanding()); assertEquals(1, api.writes.size)
        }
    }
    @Test fun lossAndTheftRemainDistinctAcknowledgedReports() = runTest {
        for (kind in listOf(CardOperation.LOST, CardOperation.STOLEN)) {
            val api = Api(kind); val review = api.review()
            assertTrue(api.writes.isEmpty())
            assertTrue(api.service.submit(review.id) is CardOperationState.Completed)
            val row = api.writes.single().second["CreditCards"]!!.jsonArray.single().jsonObject
            assertEquals("BLOCK", row["action"]!!.jsonPrimitive.content)
            assertEquals(kind.name, row["applyFor"]!!.jsonPrimitive.content)
            assertEquals("processloststolen", api.writes.single().first)
        }
    }
    @Test fun travelUsesBankCountryIdentifiersAndCalendarDates() = runTest {
        val api = Api(CardOperation.TRAVEL); val selected = api.service.load().single(); val country = api.service.countries().single()
        val destination = CardDestination(country, LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 9), "+1 555 0100")
        try { api.service.review(selected, destinations = listOf(destination.copy(to = LocalDate.of(2026, 10, 1)))); fail("Reversed dates accepted") } catch (_: BankApiException) { }
        try { api.service.review(selected, destinations = listOf(destination.copy(country = JsonObject(country + ("ID" to JsonPrimitive(99)))))); fail("Forged country accepted") } catch (_: BankApiException) { }
        val review = api.service.review(selected, destinations = listOf(destination))
        assertTrue(api.service.submit(review.id) is CardOperationState.Completed)
        val body = api.writes.single().second
        assertEquals("", body["Reason"]!!.jsonPrimitive.content)
        val sent = body["CreditCards"]!!.jsonArray.single().jsonObject["countries"]!!.jsonArray.single().jsonObject
        assertEquals(12, sent["CountryId"]!!.jsonPrimitive.int)
        assertEquals("XX", sent["CountryCode"]!!.jsonPrimitive.content)
        assertEquals("2026/11/01", sent["DateFrom"]!!.jsonPrimitive.content)
        assertEquals("2026/11/09", sent["DateTo"]!!.jsonPrimitive.content)
    }
    @Test fun contractCannotBeSignedBeforeReadingAndPreservesChallenge() = runTest {
        val api = Api(); val review = api.review()
        api.response = obj("""{"Code":"SEC-0003","Data":{"opaque":"contract-proof"}}""")
        assertTrue(api.service.submit(review.id) is CardOperationState.Contract)
        try { api.service.acceptContract(); fail("Unseen terms accepted") } catch (_: BankApiException) { }
        assertEquals(1, api.writes.size)
        assertTrue(api.service.contractTerms().contains("Contrato"))
        api.response = null
        assertTrue(api.service.acceptContract() is CardOperationState.Completed)
        assertEquals(listOf("processactivateblock", "sign", "processactivateblock"), api.writes.map { it.first })
        assertEquals("contract-proof", api.writes.last().second["challenge"]!!.jsonObject["opaque"]!!.jsonPrimitive.content)
    }
    @Test fun logoutDuringSubmittedRequestCannotRestoreStateOrClearUncertainty() = runTest {
        val api = Api(); val review = api.review(); api.gate = CompletableDeferred()
        val job = launch { api.service.submit(review.id) }
        runCurrent(); api.service.clear(); api.gate!!.complete(Unit); job.join()
        assertEquals(CardOperationState.Unknown, api.service.snapshot())
        assertTrue(api.guard.isOutstanding()); assertEquals(1, api.writes.size)
    }
}
