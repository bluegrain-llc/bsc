package com.santacruz.modern.network

import com.santacruz.modern.i18n.spanish
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

class LiveCardAdministrationTest {
    private fun obj(text: String) = BankProtocol.json.parseToJsonElement(text).jsonObject
    private fun card(type: LiveCardType = LiveCardType.CREDIT) = LiveCard("visa:bank-card", type, "Visa", "1234", "ACTIVA", records = mapOf("visa" to obj("""{"AccountId":"bank-card","MaskedNumber":"****1234","opaqueCard":"preserve"}""")))
    private fun control(blocked: Boolean = false, sub: Boolean = false, name: String = "TCT_GLOBAL") = obj("""{"ControlName":"$name","ControlDescription":"Usos de tarjeta","ShouldDeclineAll":$blocked,"HasSubFunctions":$sub,"opaqueControl":"preserve"}""")
    private class Api(val guard: SubmissionGuard = MemorySubmissionGuard()) {
        var controls = JsonArray(listOf(BankProtocol.json.parseToJsonElement("""{"ControlName":"TCT_GLOBAL","ControlDescription":"Usos de tarjeta","ShouldDeclineAll":false,"HasSubFunctions":false,"opaqueControl":"preserve"}""")))
        var response: JsonObject? = null
        var fail: Exception? = null
        var failRefresh = false
        var updateState = true
        val bodies = mutableListOf<JsonObject>()
        var reads = 0
        val service = LiveCardAdministration({ method, path, body, parameters ->
            when (path.substringAfterLast('/')) {
                "getGlobalControlByCard" -> {
                    assertEquals("GET", method); assertEquals(listOf("accountId" to "bank-card"), parameters)
                    reads++
                    if (failRefresh && bodies.isNotEmpty()) throw IOException("fake read failure")
                    controls
                }
                "changeCreditCardControl" -> {
                    assertEquals("POST", method); assertTrue(parameters.isEmpty())
                    bodies += body!!
                    fail?.let { throw it }
                    response ?: run {
                        if (updateState) controls = JsonArray(body["Creditcards"]!!.jsonArray.single().jsonObject["Actions"]!!.jsonArray.toList())
                        BankProtocol.json.parseToJsonElement("""{"Code":"0000","Data":{}}""")
                    }
                }
                else -> error("Unexpected fake administration route $path")
            }
        }, guard)
        suspend fun review(): CardControlReview = service.review(service.load(LiveCard("visa:bank-card", LiveCardType.CREDIT, "Visa", "1234", "ACTIVA", records = mapOf("visa" to BankProtocol.json.parseToJsonElement("""{"AccountId":"bank-card","opaqueCard":"preserve"}""").jsonObject))).single())
    }
    @Test fun confirmationUsesOriginalActionsPayloadAndReadBackBeforeSuccess() = runTest {
        val api = Api(); val review = api.review()
        assertTrue(api.bodies.isEmpty())
        assertEquals("Suspender el uso de esta tarjeta, según la configuración del banco.", review.consequence.spanish())
        assertTrue(api.service.submit(review.id) is CardAdministrationResult.Confirmed)
        assertEquals(true, api.service.currentControls().single().blocked)
        assertEquals(2, api.reads)
        assertFalse(api.guard.isOutstanding())
        val sent = api.bodies.single()["Creditcards"]!!.jsonArray.single().jsonObject
        assertEquals("bank-card", sent["AccountId"]!!.jsonPrimitive.content)
        assertEquals("preserve", sent["opaqueCard"]!!.jsonPrimitive.content)
        val action = sent["Actions"]!!.jsonArray.single().jsonObject
        assertTrue(action["ShouldDeclineAll"]!!.jsonPrimitive.boolean)
        assertEquals("preserve", action["opaqueControl"]!!.jsonPrimitive.content)
        assertFalse(api.bodies.single().containsKey("CreditCards"))
        try { api.service.submit(review.id); fail("repeated old review submitted") } catch (_: BankApiException) { }
        assertEquals(1, api.bodies.size)
    }
    @Test fun eachSupportedScalarUsageControlCanSuspendAndEnableWithConfirmation() = runTest {
        for (name in listOf("TCT_GLOBAL", "TCT_ATM_WITHDRAW", "TCT_AUTO_PAY", "TCT_CROSS_BORDER", "TCT_E_COMMERCE", "TCT_CONTACTLESS", "TCT_CROSS_BORDERx")) {
            for (blocked in listOf(false, true)) {
                val api = Api(); api.controls = JsonArray(listOf(control(blocked = blocked, name = name)))
                val review = api.review()
                assertEquals(!blocked, review.block)
                assertTrue(name, api.service.submit(review.id) is CardAdministrationResult.Confirmed)
                assertFalse(api.guard.isOutstanding())
            }
        }
    }
    @Test fun debitAndUnknownControlsCannotReachCreditWriteEndpoint() = runTest {
        val api = Api()
        try { api.service.load(card(LiveCardType.DEBIT)); fail("debit called credit service") } catch (e: BankApiException) { assertEquals("OFFICIAL_CHANNEL", e.code) }
        assertEquals(0, api.reads)
        api.controls = JsonArray(listOf(control(name = "UNPROVEN")))
        val unproven = api.service.load(card()).single()
        try { api.service.review(unproven); fail("endpoint existence enabled action") } catch (_: BankApiException) { }
        api.controls = JsonArray(listOf(control(sub = true)))
        val nested = api.service.load(card()).single()
        try { api.service.review(nested); fail("nested control enabled without protocol") } catch (_: BankApiException) { }
        assertTrue(api.bodies.isEmpty())
    }
    @Test fun scalarAndCombinedChallengesRetainOpaqueDataAndRequireExplicitAnswer() = runTest {
        for (type in listOf("SMS", "CHALLENGE-QUESTIONS-PLUS-TOKEN")) {
            val api = Api(); val review = api.review()
            api.response = obj("""{"Code":"SEC-0001","Message":"Verifica","Data":{"__type":"$type","__challengeId":"bank-question","__challengeIdExt":"bank-token","opaque":"keep"}}""")
            val challenge = api.service.submit(review.id) as CardAdministrationResult.Challenge
            assertTrue(challenge.supported); assertFalse(api.guard.isOutstanding()); assertEquals(1, api.bodies.size)
            api.response = null
            assertTrue(api.service.answer("fictitious-answer", "654321") is CardAdministrationResult.Confirmed)
            val answered = api.bodies.last()["challenge"]!!.jsonObject
            assertEquals("keep", answered["opaque"]!!.jsonPrimitive.content)
            assertEquals("fictitious-answer", answered["__answerChallengeId"]!!.jsonPrimitive.content)
            assertEquals("654321", answered["__answerChallengeIdExt"]!!.jsonPrimitive.content)
        }
    }
    @Test fun totpChallengePreservesCardChangeAndRequiresExplicitTokenAnswer() = runTest {
        val api = Api(); val review = api.review()
        api.response = obj("""{"Code":"SEC-0001","Data":{"__type":"SII-TOTP","__challengeId":"fake-token-id","opaque":"keep"}}""")
        assertTrue((api.service.submit(review.id) as CardAdministrationResult.Challenge).supported)
        assertEquals(1, api.bodies.size)
        api.response = null
        assertTrue(api.service.answer("042719") is CardAdministrationResult.Confirmed)
        val answered = api.bodies.last()["challenge"]!!.jsonObject
        assertEquals("042719", answered["__answerChallengeId"]!!.jsonPrimitive.content)
        assertEquals("042719", answered["__answerChallengeIdExt"]!!.jsonPrimitive.content)
        assertEquals("keep", answered["opaque"]!!.jsonPrimitive.content)
        assertEquals(api.bodies.first(), JsonObject(api.bodies.last().filterKeys { it != "challenge" }))
    }
    @Test fun unsupportedChallengeAndUnreadContractCannotReplayOrClaimSuccess() = runTest {
        for (code in listOf("SEC-0001", "SEC-0003")) {
            val api = Api(); val review = api.review()
            api.response = obj("""{"Code":"$code","Data":{"__type":"UNPROVEN","__challengeId":"bank-id","terms":"opaque"}}""")
            val result = api.service.submit(review.id)
            if (code == "SEC-0003") assertTrue(result is CardAdministrationResult.Contract)
            else assertFalse((result as CardAdministrationResult.Challenge).supported)
            try { api.service.answer("123456"); fail("unsupported challenge replayed") } catch (_: BankApiException) { }
            assertEquals(1, api.bodies.size)
            assertFalse(api.guard.isOutstanding())
        }
    }
    @Test fun explicitRejectionResolvesOnlyCardMarker() = runTest {
        val money = MemorySubmissionGuard(); money.begin()
        val beneficiary = MemorySubmissionGuard(); beneficiary.begin()
        val api = Api(); val review = api.review()
        api.fail = BankApiException("DECLINED", "No permitido")
        assertTrue(api.service.submit(review.id) is CardAdministrationResult.Rejected)
        assertFalse(api.guard.isOutstanding()); assertTrue(money.isOutstanding()); assertTrue(beneficiary.isOutstanding())
    }
    @Test fun timeoutFailureMismatchAndRefreshFailurePreserveGuardAndProhibitRetries() = runTest {
        for (mode in listOf("timeout", "server", "mismatch", "refresh")) {
            val api = Api(); val review = api.review()
            when (mode) {
                "timeout" -> api.fail = IOException("fake timeout")
                "server" -> api.fail = BankApiException("HTTP_500", "error", 500)
                "mismatch" -> api.updateState = false
                "refresh" -> api.failRefresh = true
            }
            assertTrue(mode, api.service.submit(review.id) is CardAdministrationResult.Unknown)
            assertTrue(api.guard.isOutstanding())
            try { api.service.submit(review.id); fail("automatic retry possible") } catch (_: BankApiException) { }
            api.service.clear()
            assertTrue(api.service.snapshot() is CardAdministrationResult.Unknown)
            assertEquals(1, api.bodies.size)
        }
    }
    @Test fun reconciliationRequiresFreshReadAndExplicitOwnerAcknowledgment() = runTest {
        val api = Api(); val review = api.review(); api.fail = IOException("fake")
        api.service.submit(review.id)
        try { api.service.acknowledgeReconciled(); fail("missing status read accepted") } catch (_: BankApiException) { }
        api.fail = null
        api.service.load(card())
        assertTrue(api.guard.isOutstanding())
        api.service.acknowledgeReconciled()
        assertFalse(api.guard.isOutstanding())
        assertTrue(api.service.snapshot() is CardAdministrationResult.Idle)
    }
    @Test fun logoutDuringSubmittedRequestCannotRestorePrivateStateAndKeepsUncertainty() = runTest {
        val guard = MemorySubmissionGuard()
        val gate = CompletableDeferred<Unit>()
        val started = CompletableDeferred<Unit>()
        var writes = 0
        val service = LiveCardAdministration({ method, _, _, _ ->
            if (method == "GET") JsonArray(listOf(control())) else {
                writes++; started.complete(Unit); gate.await(); obj("""{"Code":"0000","Data":{}}""")
            }
        }, guard)
        val review = service.review(service.load(card()).single())
        val job = launch { try { service.submit(review.id) } catch (_: CancellationException) { } }
        started.await(); service.clear(); gate.complete(Unit); job.join()
        assertTrue(guard.isOutstanding()); assertTrue(service.snapshot() is CardAdministrationResult.Unknown)
        assertEquals(1, writes)
    }
    @Test fun nestedControlsUseAllowlistedReadAndVerifyTheSameChild() = runTest {
        val parent = obj("""{"ControlName":"TCT_TRANSACTIONS","ControlDescription":"Transacciones","HasSubFunctions":true,"FunctionName":"getTransactionControlByCard","ShouldDeclineAll":false}""")
        var child = obj("""{"ControlName":"BANK_CHILD","ControlDescription":"Uso definido por el banco","ShouldDeclineAll":false,"opaque":"preserve"}""")
        val bodies = mutableListOf<JsonObject>()
        val service = LiveCardAdministration({ _, path, body, parameters ->
            when (path.substringAfterLast('/')) {
                "getGlobalControlByCard" -> JsonArray(listOf(parent))
                "getTransactionControlByCard" -> { assertEquals(listOf("accountId" to "bank-card"), parameters); JsonArray(listOf(child)) }
                "changeCreditCardControl" -> {
                    bodies += body!!
                    child = body["Creditcards"]!!.jsonArray.single().jsonObject["Actions"]!!.jsonArray.single().jsonObject
                    obj("""{"Code":"0000","Data":{}}""")
                }
                else -> error("Unproven function invoked")
            }
        })
        val options = service.load(card()); assertEquals(2, options.size)
        val review = service.review(options.last())
        assertTrue(service.submit(review.id) is CardAdministrationResult.Confirmed)
        assertEquals("preserve", child["opaque"]!!.jsonPrimitive.content)
        assertFalse(child["PreviousShouldDeclineAll"]!!.jsonPrimitive.boolean)
        assertTrue(child["ShouldDeclineAll"]!!.jsonPrimitive.boolean)
        assertEquals(1, bodies.size)
    }
    @Test fun nestedServerFunctionCannotBecomeAnArbitraryRequestPath() = runTest {
        val routes = mutableListOf<String>()
        val service = LiveCardAdministration({ _, path, _, _ ->
            routes += path
            JsonArray(listOf(obj("""{"ControlName":"UNKNOWN","ControlDescription":"Unknown","HasSubFunctions":true,"FunctionName":"deleteEverything","ShouldDeclineAll":false}""")))
        })
        val options = service.load(card())
        try { service.review(options.single()); fail("Unknown route offered") } catch (_: BankApiException) { }
        assertEquals(listOf(BankProtocol.API + "cab/getGlobalControlByCard"), routes)
    }
    @Test fun cardContractRequiresReadAndExplicitSignatureBeforeReplay() = runTest {
        var blocked = false
        val paths = mutableListOf<String>()
        val bodies = mutableListOf<JsonObject>()
        val service = LiveCardAdministration({ _, path, body, _ ->
            paths += path.substringAfterLast('/')
            when (path.substringAfterLast('/')) {
                "getGlobalControlByCard" -> JsonArray(listOf(control(blocked)))
                "GetContract" -> obj("""{"Contract":"<p>Fictional terms</p>"}""")
                "RecordSignedContract" -> obj("""{"Code":"0000","Data":{}}""")
                "changeCreditCardControl" -> {
                    bodies += body!!
                    if (bodies.size == 1) obj("""{"Code":"SEC-0003","Data":{"opaque":"keep-contract"}}""")
                    else { blocked = true; obj("""{"Code":"0000","Data":{}}""") }
                }
                else -> error("Unexpected route")
            }
        })
        val review = service.review(service.load(card()).single())
        assertTrue(service.submit(review.id) is CardAdministrationResult.Contract)
        try { service.acceptContract(); fail("Unseen contract signed") } catch (_: BankApiException) { }
        assertEquals(1, bodies.size)
        service.contractTerms()
        assertTrue(service.acceptContract() is CardAdministrationResult.Confirmed)
        assertEquals("keep-contract", bodies.last()["challenge"]!!.jsonObject["opaque"]!!.jsonPrimitive.content)
        assertEquals(1, paths.count { it == "RecordSignedContract" })
    }

    @Test fun failedOptionalNestedReadDoesNotDiscardSuccessfulScalarControls() = runTest {
        val parent = obj("""{"ControlName":"TCT_TRANSACTIONS","ControlDescription":"Transacciones","HasSubFunctions":true,"FunctionName":"getTransactionControlByCard","ShouldDeclineAll":false}""")
        var blocked = false
        val service = LiveCardAdministration({ _, path, _, _ -> when (path.substringAfterLast('/')) {
            "getGlobalControlByCard" -> JsonArray(listOf(control(blocked), parent))
            "getTransactionControlByCard" -> throw IOException("fake optional failure")
            "changeCreditCardControl" -> { blocked = true; obj("""{"Code":"0000","Data":{}}""") }
            else -> error("Unexpected test route")
        } })
        val controls = service.load(card()); assertEquals(2, controls.size)
        val review = service.review(controls.first())
        assertTrue(service.submit(review.id) is CardAdministrationResult.Confirmed)
        assertTrue(service.currentControls().first().blocked!!)
    }

}
