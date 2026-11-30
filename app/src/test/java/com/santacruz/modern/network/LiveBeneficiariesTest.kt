package com.santacruz.modern.network

import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

/** Fixtures reproduce source-proven shapes, never actual customer data or a real bank session. */
class LiveBeneficiariesTest {
    @Test
    fun listsUseManagementRoutesAndKeepRawRecipientObjects() = runBlocking {
        val api = FakeApi()
        val service = api.service()
        val same = service.list(LiveBeneficiaryKind.SAME_BANK)
        val other = service.list(LiveBeneficiaryKind.OTHER_BANK)
        assertEquals(bankRow(), same.single().raw)
        assertEquals(otherRow(), other.single().raw)
        assertEquals("900001", same.single().number)
        assertEquals("Persona bancaria", same.single().name)
        assertEquals(listOf("category" to "BANK"), api.calls.first().parameters)
        assertEquals(BankProtocol.API + "payee/getBankPayeesList", api.calls.first().path)
        assertEquals(BankProtocol.API + "payee/getInterbankingPayees/list", api.calls.last().path)
        assertTrue(api.calls.all { it.method == "GET" && it.body == null })
    }

    @Test
    fun catalogRoutesKeepDedicatedBankIdentifiersAndPackagedDocumentRules() = runBlocking {
        val api = FakeApi()
        val service = api.service()
        val same = service.options(LiveBeneficiaryKind.SAME_BANK)
        assertTrue(same.banks.isEmpty())
        assertEquals(listOf("groupName" to "BANK"), api.calls.first().parameters)
        assertEquals(BankProtocol.API + "payee/getCompanyServices", api.calls.first().path)
        val other = service.options(LiveBeneficiaryKind.OTHER_BANK)
        assertEquals("45", other.banks.single()["bankID"].toString())
        assertEquals(listOf("bankType" to "ALL"), api.calls[2].parameters)
        assertEquals(listOf("getBankList", "getAccountTypeListTransfers", "getCurrencyList"), api.calls.drop(2).map { it.path.substringAfterLast('/') })
        assertEquals(listOf("RNC", "CEDULA", "PASAPORTE", "CEDULA_EXT", "PASAPORTE_EXT"), other.identificationTypes.map { it["value"]!!.jsonPrimitive.content })
        assertEquals(11, other.identificationTypes.single { it["value"]!!.jsonPrimitive.content == "CEDULA" }["minLength"]!!.jsonPrimitive.int)
    }

    @Test
    fun sameBankValidationIsExplicitUsesActualEndpointAndStagesReviewOnly() = runBlocking {
        val api = FakeApi()
        val service = api.service()
        service.options(LiveBeneficiaryKind.SAME_BANK)
        assertTrue(api.calls.none { it.path.endsWith("validatePayee") })
        val review = (service.validate(sameDraft()) as LiveBeneficiaryResult.Review).review
        val call = api.calls.last()
        assertEquals(BankProtocol.API + "payee/validatePayee", call.path)
        assertEquals("POST", call.method)
        assertEquals(buildJsonObject { put("PayeesInfo", buildJsonObject {
            put("payeeType", "BANK"); put("companyID", 0); put("contractNumber", "1234567890"); put("currency", "null")
        }) }, call.body)
        assertEquals("Persona verificada", review.draft!!.customerName)
        assertEquals(api.bankValidation, review.validated)
        assertTrue(review.canSubmit)
        assertTrue(api.calls.none { it.path.endsWith("addPayee") || it.path.endsWith("addPayees") })
    }

    @Test
    fun singleBankAddUsesReviewedBodyWithoutInventingRegistrationIdOrListEntry() = runBlocking {
        val api = FakeApi()
        val service = api.service()
        service.options(LiveBeneficiaryKind.SAME_BANK)
        val listed = service.list(LiveBeneficiaryKind.SAME_BANK)
        val draft = sameDraft().copy(alias = "Mi destinatario", sendNotification = true, notificationInfo = "recipient@example.test", comment = "Nota registrada")
        val review = (service.validate(draft) as LiveBeneficiaryResult.Review).review
        val info = review.body["PayeesInfo"]!!.jsonObject
        assertEquals("0", info["bankID"].toString())
        assertEquals("0", info["companyID"].toString())
        assertEquals("BANK", info["payeeType"]!!.jsonPrimitive.content)
        assertEquals("SAVING", info["type"]!!.jsonPrimitive.content)
        assertEquals("undefined", info["SearchInfo"]!!.jsonPrimitive.content)
        assertEquals("Persona verificada", info["customerName"]!!.jsonPrimitive.content)
        assertEquals("1", info["sendNotification"].toString())
        assertEquals("recipient@example.test", info["notificationInfo"]!!.jsonPrimitive.content)
        assertEquals(setOf("country", "city", "state", "zipCode", "phoneNumber", "swiftCode", "nationality", "address"), review.body["payeeAddress"]!!.jsonObject.keys)
        assertFalse(review.body.containsKey("PayeeAddress"))
        val completed = service.submit(review.id) as LiveBeneficiaryResult.Completed
        assertEquals(JsonObject(emptyMap()), completed.raw)
        assertEquals(LiveBeneficiaryOperation.ADD, completed.operation)
        assertFalse(completed.partial)
        assertEquals(review.body, api.calls.last().body)
        assertEquals(BankProtocol.API + "payee/addPayee", api.calls.last().path)
        assertEquals(completed, service.submit(review.id))
        assertEquals(1, api.calls.count { it.path.endsWith("addPayee") })
        assertEquals(listed, service.list(LiveBeneficiaryKind.SAME_BANK))
    }

    @Test
    fun sameBankCardRequiresExplicitCurrencyChoiceAndUsesBatchContract() = runBlocking {
        val api = FakeApi().apply { bankValidation = validatedBank(card = true) }
        val service = api.service()
        service.options(LiveBeneficiaryKind.SAME_BANK)
        val initial = (service.validate(sameDraft()) as LiveBeneficiaryResult.Review).review
        assertFalse(initial.canSubmit)
        expectError("CURRENCY_REQUIRED") { service.submit(initial.id) }
        assertEquals(listOf("DOP", "USD"), initial.availableCurrencies.map { it["shortName"]!!.jsonPrimitive.content })
        val selected = service.selectCurrencies(initial.id, initial.availableCurrencies)
        assertNotEquals(initial.id, selected.id)
        assertEquals(initial.validated, selected.validated)
        expectError("NO_REVIEW") { service.submit(initial.id) }
        assertTrue(selected.canSubmit)
        assertTrue(selected.body.containsKey("PayeeAddress"))
        assertFalse(selected.body.containsKey("payeeAddress"))
        val entries = selected.body["PayeesInfoList"]!!.jsonArray.map { it.jsonObject }
        assertEquals(listOf("DOP", "USD"), entries.map { it["currency"]!!.jsonPrimitive.content })
        assertTrue(entries.all { it["companyID"].toString() == "99" && !it.containsKey("SearchInfo") })
        assertEquals(1, api.calls.count { it.path.endsWith("validatePayee") })
        val completed = service.submit(selected.id) as LiveBeneficiaryResult.Completed
        assertEquals(2, completed.raw.jsonArray.size)
        assertEquals(BankProtocol.API + "payee/addPayees", api.calls.last().path)
    }

    @Test
    fun revalidatedCardCurrenciesUseTheSameRowsAsTheirReviewCheckboxes() = runBlocking {
        val api = FakeApi().apply { bankValidation = validatedBank(card = true) }
        val service = api.service()
        val options = service.options(LiveBeneficiaryKind.SAME_BANK)
        val review = (service.validate(sameDraft().copy(currencies = listOf(options.currencies.first()))) as LiveBeneficiaryResult.Review).review
        assertEquals(listOf(review.availableCurrencies.first()), review.draft!!.currencies)
        val usdOnly = service.selectCurrencies(review.id, listOf(review.availableCurrencies.last()))
        val entries = usdOnly.body["PayeesInfoList"]!!.jsonArray
        assertEquals(listOf("USD"), entries.map { it.jsonObject["currency"]!!.jsonPrimitive.content })
    }

    @Test
    fun otherBankPassportReviewDoesNotPretendAccountWasValidated() = runBlocking {
        val api = FakeApi()
        val service = api.service()
        val options = service.options(LiveBeneficiaryKind.OTHER_BANK)
        val review = (service.validate(otherDraft(options)) as LiveBeneficiaryResult.Review).review
        assertNull(review.validated)
        assertTrue(api.calls.none { it.path.endsWith("validatePayee") || it.path.endsWith("validatePayeeMobile") || it.path.endsWith("validateDocumentNumber") })
        val info = review.body["PayeesInfoList"]!!.jsonArray.single().jsonObject
        assertEquals("INTERBANKING", info["payeeType"]!!.jsonPrimitive.content)
        assertEquals("45", info["bankID"].toString())
        assertEquals("333", info["companyID"].toString())
        assertEquals("SAVING", info["type"]!!.jsonPrimitive.content)
        assertEquals("", info["typeName"]!!.jsonPrimitive.content)
        assertEquals("Persona ingresada", info["customerName"]!!.jsonPrimitive.content)
        assertEquals("Persona ingresada", info["alias"]!!.jsonPrimitive.content)
        assertEquals("DEMODODO", review.body["PayeeAddress"]!!.jsonObject["swiftCode"]!!.jsonPrimitive.content)
        service.submit(review.id)
        assertEquals(BankProtocol.API + "payee/addPayees", api.calls.last().path)
        assertEquals(review.body, api.calls.last().body)
    }

    @Test
    fun cedulaValidationUsesOnlyIntendedDocumentAndActualReturnedName() = runBlocking {
        val api = FakeApi()
        val service = api.service()
        val options = service.options(LiveBeneficiaryKind.OTHER_BANK)
        val draft = otherDraft(options).copy(identificationType = "CEDULA", identificationNumber = "00123456789", customerName = "Unverified typed name")
        val review = (service.validate(draft) as LiveBeneficiaryResult.Review).review
        assertEquals(BankProtocol.API + "payee/validateDocumentNumber", api.calls.last().path)
        assertEquals(buildJsonObject { put("documentType", "CEDULA"); put("documentNumber", "00123456789") }, api.calls.last().body)
        assertEquals("Nombre del documento", review.draft!!.customerName)
        assertEquals(api.documentResponse.jsonObject["Data"], review.validated)
        assertTrue(api.calls.none { it.path.endsWith("validatePayee") || it.path.endsWith("addPayees") })
    }

    @Test
    fun explicitDocumentRejectionIsNotTurnedIntoSuccessByInvalidoSubstring() = runBlocking {
        val api = FakeApi().apply { documentResponse = buildJsonObject { put("Success", false); put("Message", "Documento invalido"); put("Data", buildJsonObject { put("FullName", "Untrusted returned name") }) } }
        val service = api.service()
        val options = service.options(LiveBeneficiaryKind.OTHER_BANK)
        val result = service.validate(otherDraft(options).copy(identificationType = "CEDULA", identificationNumber = "00123456789")) as LiveBeneficiaryResult.Rejected
        assertEquals("BANK_ERROR", result.code)
        assertTrue(api.calls.none { it.path.endsWith("addPayees") })
    }

    @Test
    fun messageOnlyDocumentWrapperRetainsActualBankNameRatherThanManualName() = runBlocking {
        val identity = buildJsonObject { put("FullName", "Nombre del banco en Data"); put("opaqueIdentity", "preserve") }
        val api = FakeApi().apply { documentResponse = buildJsonObject { put("Message", "Documento valido"); put("Data", identity) } }
        val service = api.service()
        val options = service.options(LiveBeneficiaryKind.OTHER_BANK)
        val review = (service.validate(otherDraft(options).copy(identificationType = "CEDULA", identificationNumber = "00123456789", customerName = "Different manually typed name")) as LiveBeneficiaryResult.Review).review
        assertEquals("Nombre del banco en Data", review.draft!!.customerName)
        assertEquals(identity, review.validated)
        assertEquals("Nombre del banco en Data", review.body["PayeesInfoList"]!!.jsonArray.single().jsonObject["customerName"]!!.jsonPrimitive.content)
    }

    @Test
    fun messageOnlyInvalidDocumentIsRejectedEvenWhenItContainsNestedIdentity() = runBlocking {
        for (message in listOf("Documento invalido", "Documento inválido", "Documento no válido")) {
            val api = FakeApi().apply { documentResponse = buildJsonObject { put("Message", message); put("Data", buildJsonObject { put("FullName", "Do not accept this name") }) } }
            val service = api.service()
            val options = service.options(LiveBeneficiaryKind.OTHER_BANK)
            val result = service.validate(otherDraft(options).copy(identificationType = "CEDULA", identificationNumber = "00123456789")) as LiveBeneficiaryResult.Rejected
            assertEquals("INVALID_DOCUMENT", result.code)
            assertTrue(api.calls.none { it.path.endsWith("addPayees") })
        }
    }

    @Test
    fun forgedCatalogRowsWrongDocumentDuplicateCurrencyAndUnsupportedEurAreRejected() = runBlocking {
        val api = FakeApi()
        val service = api.service()
        val options = service.options(LiveBeneficiaryKind.OTHER_BANK)
        val valid = otherDraft(options)
        expectError("INVALID_BANK_OPTIONS") { service.validate(valid.copy(bank = JsonObject(valid.bank!! + ("bankID" to JsonPrimitive(77))))) }
        expectError("INVALID_DOCUMENT") { service.validate(valid.copy(identificationType = "CEDULA", identificationNumber = "123")) }
        expectError("INVALID_CURRENCY") { service.validate(valid.copy(currencies = listOf(options.currencies[0], options.currencies[0]))) }
        expectError("INVALID_CURRENCY") { service.validate(valid.copy(accountType = options.accountTypes[1], currencies = listOf(options.currencies[2]))) }
        expectError("INVALID_EMAIL") { service.validate(valid.copy(sendNotification = true, notificationInfo = "invalid email")) }
        assertTrue(api.calls.none { it.method == "POST" })
    }

    @Test
    fun malformedBankValidationNeverStagesAnAdd() = runBlocking {
        val api = FakeApi().apply { bankValidation = JsonObject(emptyMap()) }
        val service = api.service()
        service.options(LiveBeneficiaryKind.SAME_BANK)
        assertEquals("INVALID_RESPONSE", (service.validate(sameDraft()) as LiveBeneficiaryResult.Rejected).code)
        expectError("NO_REVIEW") { service.submit("invented-review") }
        assertTrue(api.calls.none { it.path.endsWith("addPayee") })
    }

    @Test
    fun deleteRequiresListedRawRecipientAndExplicitReviewUsingNumberNotAddResultId() = runBlocking {
        val api = FakeApi()
        val service = api.service()
        val recipient = service.list(LiveBeneficiaryKind.OTHER_BANK).single()
        val forged = recipient.copy(raw = JsonObject(recipient.raw + ("number" to JsonPrimitive("another-person"))))
        expectError("STALE_BENEFICIARY") { service.reviewDelete(forged) }
        val review = service.reviewDelete(recipient)
        assertEquals(buildJsonObject { put("payeeID", "900002"); put("payeeType", "INTERBANKING") }, review.body)
        assertTrue(api.calls.none { it.path.endsWith("deletePayee") })
        val complete = service.submit(review.id) as LiveBeneficiaryResult.Completed
        assertEquals(LiveBeneficiaryOperation.DELETE, complete.operation)
        assertEquals(JsonObject(emptyMap()), complete.raw)
        assertEquals(review.body, api.calls.last().body)
        assertEquals(complete, service.submit(review.id))
        assertEquals(1, api.calls.count { it.path.endsWith("deletePayee") })
    }

    @Test
    fun positionalBatchErrorsRemainActualRawAcknowledgmentsIncludingPartialResults() = runBlocking {
        val api = FakeApi().apply { bankValidation = validatedBank(card = true) }
        val service = api.service()
        service.options(LiveBeneficiaryKind.SAME_BANK)
        val first = (service.validate(sameDraft()) as LiveBeneficiaryResult.Review).review
        val review = service.selectCurrencies(first.id, first.availableCurrencies)
        val response = buildJsonArray {
            add(buildJsonObject { put("errorCode", "0000"); put("errorDescription", "Solicitud recibida"); put("requestNumber", "bank-real-shaped-request"); put("payeeId", "server-created-id") })
            add(buildJsonObject { put("errorCode", "ALREADY_EXISTS"); put("errorDescription", "Beneficiario existente") })
        }
        api.mutationResponses.add(response)
        val completed = service.submit(review.id) as LiveBeneficiaryResult.Completed
        assertTrue(completed.partial)
        assertEquals(response, completed.raw)
        assertEquals("server-created-id", completed.raw.jsonArray.first().jsonObject["payeeId"]!!.jsonPrimitive.content)
    }

    @Test
    fun batchRejectionClearsGuardAndNeverInventsSuccess() = runBlocking {
        val guard = MemorySubmissionGuard()
        val api = FakeApi()
        val service = api.service(guard)
        val options = service.options(LiveBeneficiaryKind.OTHER_BANK)
        val review = (service.validate(otherDraft(options)) as LiveBeneficiaryResult.Review).review
        val error = buildJsonArray { add(buildJsonObject { put("errorCode", "ALREADY_EXISTS"); put("errorDescription", "Ya está registrado") }) }
        api.mutationResponses.add(error)
        val result = service.submit(review.id) as LiveBeneficiaryResult.Rejected
        assertEquals("ALREADY_EXISTS", result.code)
        assertEquals(error, result.raw)
        assertFalse(guard.isOutstanding())
    }

    @Test
    fun writeTimeoutAndServer500RemainUnknownWithNoRetryUntilFreshListAndExplicitCheck() = runBlocking {
        for (failure in listOf(IOException("lost response"), BankApiException("W9914", "Server error", httpStatus = 500), BankApiException("SESSION_CLOSED", "Closed after response"))) {
            val guard = MemorySubmissionGuard()
            val api = FakeApi().apply { failMutation = failure }
            val service = api.service(guard)
            service.options(LiveBeneficiaryKind.SAME_BANK)
            val review = (service.validate(sameDraft()) as LiveBeneficiaryResult.Review).review
            assertTrue(service.submit(review.id) is LiveBeneficiaryResult.Unknown)
            assertTrue(guard.isOutstanding())
            expectError("RECONCILIATION_REQUIRED") { service.submit(review.id) }
            expectError("BENEFICIARY_RELOAD_REQUIRED") { service.acknowledgeReconciled() }
            service.list(LiveBeneficiaryKind.SAME_BANK)
            assertTrue(guard.isOutstanding())
            service.acknowledgeReconciled()
            assertFalse(guard.isOutstanding())
            assertEquals(1, api.calls.count { it.path.endsWith("addPayee") })
        }
    }

    @Test
    fun durableUnknownAcrossRecreationRequiresBothListsSinceKindWasNotPersisted() = runBlocking {
        val guard = MemorySubmissionGuard()
        val api = FakeApi().apply { failMutation = IOException("response lost") }
        val service = api.service(guard)
        val recipient = service.list(LiveBeneficiaryKind.OTHER_BANK).single()
        service.submit(service.reviewDelete(recipient).id)
        service.cancel()
        val recreated = api.service(guard)
        assertTrue(recreated.snapshot() is LiveBeneficiaryResult.Unknown)
        recreated.list(LiveBeneficiaryKind.OTHER_BANK)
        expectError("BENEFICIARY_RELOAD_REQUIRED") { recreated.acknowledgeReconciled() }
        recreated.list(LiveBeneficiaryKind.SAME_BANK)
        recreated.acknowledgeReconciled()
        assertFalse(guard.isOutstanding())
        assertEquals(1, api.calls.count { it.path.endsWith("deletePayee") })
    }

    @Test
    fun missingBatchEntriesAndMalformedWriteResponsesAreUnknown() = runBlocking {
        for (response in listOf(JsonArray(emptyList()), buildJsonArray { add(buildJsonObject { put("requestNumber", "missing-status") }) })) {
            val guard = MemorySubmissionGuard()
            val api = FakeApi().apply { mutationResponses.add(response) }
            val service = api.service(guard)
            val options = service.options(LiveBeneficiaryKind.OTHER_BANK)
            val review = (service.validate(otherDraft(options)) as LiveBeneficiaryResult.Review).review
            assertTrue(service.submit(review.id) is LiveBeneficiaryResult.Unknown)
            assertTrue(guard.isOutstanding())
        }
    }

    @Test
    fun failedGuardWritePreventsRegistrationAndCleanupFailurePreservesBankAcknowledgment() = runBlocking {
        val memory = MemorySubmissionGuard()
        var failBegin = true
        val guard = object : SubmissionGuard {
            override fun isOutstanding() = memory.isOutstanding()
            override fun begin(): String = if (failBegin) throw BankApiException("SAFETY_STORAGE", "Cannot store marker") else memory.begin()
            override fun resolve(marker: String) { throw BankApiException("SAFETY_STORAGE", "Cannot clear marker") }
            override fun acknowledgeReconciled() = memory.acknowledgeReconciled()
        }
        val api = FakeApi()
        val service = api.service(guard)
        service.options(LiveBeneficiaryKind.SAME_BANK)
        var review = (service.validate(sameDraft()) as LiveBeneficiaryResult.Review).review
        assertEquals("SAFETY_STORAGE", (service.submit(review.id) as LiveBeneficiaryResult.Rejected).code)
        assertTrue(api.calls.none { it.path.endsWith("addPayee") })
        failBegin = false
        review = (service.validate(sameDraft()) as LiveBeneficiaryResult.Review).review
        val unknown = service.submit(review.id) as LiveBeneficiaryResult.Unknown
        assertEquals(JsonObject(emptyMap()), unknown.bankResponse)
        assertTrue(guard.isOutstanding())
    }

    @Test
    fun validationChallengeReplaysValidationAndNeverRegistersUntilReviewed() = runBlocking {
        val api = FakeApi().apply { bankValidation = envelope(challenge(), "SEC-0001") }
        val service = api.service()
        service.options(LiveBeneficiaryKind.SAME_BANK)
        assertFalse((service.validate(sameDraft()) as LiveBeneficiaryResult.Challenge).write)
        val original = api.calls.last().body!!
        api.bankValidation = validatedBank()
        val review = service.answerChallenge("347921") as LiveBeneficiaryResult.Review
        assertEquals(original, JsonObject(api.calls.last().body!!.filterKeys { it != "challenge" }))
        assertTrue(api.calls.none { it.path.endsWith("addPayee") })
        service.submit(review.review.id)
        assertEquals(1, api.calls.count { it.path.endsWith("addPayee") })
    }

    @Test
    fun combinedWriteChallengeUsesSeparateQuestionAndOtpFieldsAndExactReviewedRequest() = runBlocking {
        val api = FakeApi()
        val service = api.service()
        val recipient = service.list(LiveBeneficiaryKind.OTHER_BANK).single()
        val review = service.reviewDelete(recipient)
        val challenge = challenge("CHALLENGE-QUESTIONS-PLUS-TOKEN")
        api.mutationResponses.add(envelope(challenge, "SEC-0002"))
        assertTrue((service.submit(review.id) as LiveBeneficiaryResult.Challenge).supported)
        expectError("COMBINED_ANSWER_REQUIRED") { service.answerChallenge("Owner answer") }
        expectError("TOKEN_REQUIRED") { service.answerChallenge("Owner answer", "bad otp") }
        val completed = service.answerChallenge("Owner answer", "637192") as LiveBeneficiaryResult.Completed
        assertEquals(LiveBeneficiaryOperation.DELETE, completed.operation)
        assertEquals(review.body, JsonObject(api.calls.last().body!!.filterKeys { it != "challenge" }))
        assertEquals(JsonObject(challenge + mapOf("__answerChallengeId" to JsonPrimitive("Owner answer"), "__answerChallengeIdExt" to JsonPrimitive("637192"))), api.calls.last().body!!["challenge"])
        assertEquals(2, api.calls.count { it.path.endsWith("deletePayee") })
    }

    @Test
    fun combinedTokenAcceptsSourceProvenOneToSixDigitsWithoutConflatingAnswers() = runBlocking {
        for (token in listOf("7", "17293", "637192")) {
            val api = FakeApi()
            val service = api.service()
            val recipient = service.list(LiveBeneficiaryKind.SAME_BANK).single()
            val review = service.reviewDelete(recipient)
            api.mutationResponses.add(envelope(challenge("CHALLENGE-QUESTIONS-PLUS-TOKEN"), "SEC-0002"))
            service.submit(review.id)
            assertTrue(service.answerChallenge("Independent owner answer", token) is LiveBeneficiaryResult.Completed)
            val sent = api.calls.last().body!!["challenge"]!!.jsonObject
            assertEquals("Independent owner answer", sent["__answerChallengeId"]!!.jsonPrimitive.content)
            assertEquals(token, sent["__answerChallengeIdExt"]!!.jsonPrimitive.content)
        }
    }

    @Test
    fun totpBeneficiaryAnswerPreservesReviewedWriteWithoutDelivery() = runBlocking {
        val api = FakeApi(); val service = api.service()
        val review = service.reviewDelete(service.list(LiveBeneficiaryKind.SAME_BANK).single())
        val data = challenge("SII-TOTP")
        api.mutationResponses.add(envelope(data, "SEC-0001"))
        assertTrue((service.submit(review.id) as LiveBeneficiaryResult.Challenge).supported)
        assertTrue(service.supportedMedia().isEmpty())
        expectError("TOKEN_MEDIA_UNSUPPORTED") { service.requestToken(BankTokenMedium("TOKEN", "Token BSC")) }
        assertTrue(service.answerChallenge("042719") is LiveBeneficiaryResult.Completed)
        assertEquals(review.body, JsonObject(api.calls.last().body!!.filterKeys { it != "challenge" }))
        assertEquals(JsonObject(data + mapOf("__answerChallengeId" to JsonPrimitive("042719"), "__answerChallengeIdExt" to JsonPrimitive("042719"))), api.calls.last().body!!["challenge"])
        assertTrue(api.calls.none { it.path.endsWith("askToken") || it.path.endsWith("GetCustomerAllowedMedias") })
    }
    @Test
    fun tokenDeliveryIsExplicitUsesBeneficiaryStateAndRefreshesOnlyOpaqueIds() = runBlocking {
        for (kind in LiveBeneficiaryKind.entries) {
            val api = FakeApi()
            val service = api.service()
            val recipient = service.list(kind).single()
            val review = service.reviewDelete(recipient)
            api.mutationResponses.add(envelope(challenge(), "SEC-0001"))
            service.submit(review.id)
            assertTrue(api.calls.none { it.path.endsWith("askToken") })
            val offered = service.supportedMedia()
            val motive = if (kind == LiveBeneficiaryKind.SAME_BANK) "EDIT_BENEFICIARY" else "EDIT_EXTERNAL_BENEFICIARY"
            assertEquals(listOf("motive" to motive), api.calls.last().parameters)
            expectError("INVALID_TOKEN_MEDIA") { service.requestToken(BankTokenMedium("OTHER", "Forged")) }
            service.requestToken(offered.single())
            assertEquals(motive, api.calls.last().body!!["motive"]!!.jsonPrimitive.content)
            assertEquals("CHALLENGE-TOKEN", api.calls.last().body!!["mechanismType"]!!.jsonPrimitive.content)
            val current = service.snapshot() as LiveBeneficiaryResult.Challenge
            assertEquals("new-bank-id", current.data["__challengeId"]!!.jsonPrimitive.content)
            assertFalse(current.data.containsKey("__challengeIdExt"))
            assertEquals("preserve", current.data["opaque"]!!.jsonPrimitive.content)
            assertEquals(1, api.calls.count { it.path.endsWith("deletePayee") })
        }
    }

    @Test
    fun bankContractRequiresActualTermsAndAcknowledgedRecordBeforeWriteReplay() = runBlocking {
        val api = FakeApi()
        val service = api.service()
        val recipient = service.list(LiveBeneficiaryKind.SAME_BANK).single()
        val review = service.reviewDelete(recipient)
        val proof = buildJsonObject { put("contractId", "server-owned-contract"); put("nonce", "opaque-contract-proof") }
        api.mutationResponses.add(envelope(proof, "SEC-0003"))
        service.submit(review.id)
        expectError("CONTRACT_REQUIRED") { service.acceptContract() }
        assertTrue(api.calls.none { it.path.endsWith("RecordSignedContract") })
        assertEquals("<p>Términos reales del banco de prueba</p>", service.contractTerms())
        assertTrue(service.acceptContract() is LiveBeneficiaryResult.Completed)
        assertEquals(proof, api.calls.last().body!!["challenge"])
        assertEquals(1, api.calls.count { it.path.endsWith("RecordSignedContract") })
        assertEquals(2, api.calls.count { it.path.endsWith("deletePayee") })
    }

    @Test
    fun cancelledWriteCannotRestoreSuccessAndKeepsUnknownMarker() = runBlocking {
        val entered = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val guard = MemorySubmissionGuard()
        val api = FakeApi().apply { beforeMutation = { entered.complete(Unit); release.await() } }
        val service = api.service(guard)
        val recipient = service.list(LiveBeneficiaryKind.SAME_BANK).single()
        val review = service.reviewDelete(recipient)
        val result = async { service.submit(review.id) }
        entered.await()
        service.cancel()
        release.complete(Unit)
        assertTrue(result.await() is LiveBeneficiaryResult.Unknown)
        assertTrue(guard.isOutstanding())
        assertEquals(1, api.calls.count { it.path.endsWith("deletePayee") })
    }

    private suspend fun expectError(code: String, action: suspend () -> Unit) {
        try { action(); fail("Expected $code") }
        catch (error: BankApiException) { assertEquals(code, error.code) }
    }

    private fun sameDraft() = LiveBeneficiaryDraft(LiveBeneficiaryKind.SAME_BANK, "1234567890")
    private fun otherDraft(options: LiveBeneficiaryOptions) = LiveBeneficiaryDraft(
        LiveBeneficiaryKind.OTHER_BANK, "1234567890", bank = options.banks.single(), accountType = options.accountTypes.first(),
        currencies = listOf(options.currencies.first()), identificationType = "PASAPORTE", identificationNumber = "AB123456", customerName = "Persona ingresada",
    )

    private class FakeApi {
        data class Call(val method: String, val path: String, val body: JsonObject?, val parameters: List<Pair<String, String>>)
        val calls = mutableListOf<Call>()
        var bankValidation: JsonElement = validatedBank()
        var documentResponse: JsonElement = envelope(buildJsonObject { put("FullName", "Nombre del documento"); put("opaqueDocumentField", "keep-bank-response") })
        var failMutation: Exception? = null
        var beforeMutation: (suspend () -> Unit)? = null
        val mutationResponses = ArrayDeque<JsonElement>()
        fun service(guard: SubmissionGuard = MemorySubmissionGuard()) = LiveBeneficiaryService({ method, path, body, parameters ->
            calls.add(Call(method, path, body, parameters))
            when (path.substringAfterLast('/')) {
                "getBankPayeesList" -> JsonArray(listOf(bankRow()))
                "list" -> JsonArray(listOf(otherRow()))
                "getCompanyServices" -> buildJsonObject { put("CompaniesServices", types()) }
                "getAccountTypeListTransfers" -> types()
                "getBankList" -> buildJsonArray { add(buildJsonObject { put("bankID", 45); put("label", "Banco de prueba"); put("bic", "DEMODODO") }) }
                "getCurrencyList" -> buildJsonArray { for (code in listOf("DOP", "USD", "EUR")) add(buildJsonObject { put("shortName", code); put("label", "Moneda $code") }) }
                "validatePayee" -> bankValidation
                "validateDocumentNumber" -> documentResponse
                "addPayee", "addPayees", "deletePayee" -> {
                    beforeMutation?.invoke()
                    failMutation?.let { throw it }
                    if (mutationResponses.isNotEmpty()) mutationResponses.removeFirst()
                    else if (path.endsWith("addPayees")) buildJsonArray {
                        repeat(body!!["PayeesInfoList"]!!.jsonArray.size) { index -> add(buildJsonObject { put("errorCode", "0000"); put("errorDescription", "Solicitud recibida"); put("requestNumber", "bank-request-$index"); put("payeeId", "created-id-$index") }) }
                    } else JsonObject(emptyMap())
                }
                "GetCustomerAllowedMedias" -> buildJsonObject { put("Medias", buildJsonArray { add(buildJsonObject { put("ShortName", "SMS"); put("Label", "SMS del banco"); put("ContactInfos", JsonArray(emptyList())) }) }) }
                "askToken" -> buildJsonObject { put("__challengeId", "new-bank-id") }
                "GetContract" -> buildJsonObject { put("Contract", "<p>Términos reales del banco de prueba</p>") }
                "RecordSignedContract" -> envelope(JsonObject(emptyMap()))
                else -> error("Unexpected mock route: $path")
            }
        }, guard)
    }

    companion object {
        private fun types() = buildJsonArray {
            add(buildJsonObject { put("ID", 333); put("shortName", "SAVING"); put("name", "Ahorro") })
            add(buildJsonObject { put("ID", 444); put("shortName", "CC"); put("name", "Tarjeta") })
        }
        private fun bankRow() = buildJsonObject { put("number", "900001"); put("payeeType", "BANK"); put("customerName", "Persona bancaria"); put("alias", "Alias bancario"); put("currency", "DOP"); put("maskedNumber", "•••• 0001"); put("status", "Disponible"); put("opaque", "keep-bank-row") }
        private fun otherRow() = buildJsonObject { put("number", "900002"); put("payeeType", "INTERBANKING"); put("customerName", "Otra persona bancaria"); put("currency", "USD"); put("bankName", "Banco de prueba"); put("maskedNumber", "•••• 0002"); put("opaque", "keep-other-row") }
        private fun validatedBank(card: Boolean = false) = buildJsonObject {
            put("PayeesInfo", buildJsonObject {
                put("customerName", "Persona verificada"); put("identificationType", "CEDULA"); put("identificationNumber", "00123456789")
                put("type", if (card) "CREDITCARD" else "SAVING"); put("typeName", if (card) "Tarjeta" else "Cuenta de ahorro"); put("currency", "DOP")
                if (card) { put("companyID", 99); put("Currencies", buildJsonArray { for (code in listOf("DOP", "USD")) add(buildJsonObject { put("currency", code); put("currencyLabel", "Moneda $code") }) }) }
            })
            put("opaqueValidation", "preserve-original-response")
        }
        private fun challenge(type: String = "CHALLENGE-TOKEN") = buildJsonObject {
            put("__type", type); put("__challengeId", "old-bank-id"); put("__challengeIdExt", "old-bank-ext-id")
            put("__challengeContent", "Respuesta o código solicitado por el banco"); put("__challengeContentExt", "Token bancario"); put("opaque", "preserve")
        }
        private fun envelope(data: JsonElement, code: String = "0000") = buildJsonObject { put("Code", code); put("Success", code == "0000"); put("Message", "Respuesta del banco"); put("Data", data) }
    }
}
