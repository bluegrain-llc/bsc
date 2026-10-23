package com.santacruz.modern.network

import com.santacruz.modern.security.*
import java.io.IOException
import kotlinx.coroutines.*
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

class LiveTokenTest {
    private fun obj(text: String) = BankProtocol.json.parseToJsonElement(text).jsonObject
    private val owner = TokenAccount("fake-user", "customer-1", "device-1")
    private val seed = "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ"
    private inner class Api(val store: MemoryTokenStore = MemoryTokenStore()) {
        val paths = mutableListOf<String>()
        val bodies = mutableListOf<JsonObject?>()
        var epoch = 1L
        var account = owner
        var enroll: JsonElement = obj("""{"secretB32":"$seed","totpId":42,"requiresLiveProof":false}""")
        var proof: JsonElement = obj("""{"Code":"204","KeepChecking":true}""")
        var confirmation: JsonElement = obj("""{"Code":"0000","Data":{}}""")
        var fail: String? = null
        var afterRequest: (suspend (String) -> Unit)? = null
        var loginStatus: TokenLoginEnrollment? = null
        fun service(recovery: Boolean = false) = LiveTokenService({ method, path, body, params ->
            paths += path; bodies += body
            if (path.endsWith(fail ?: "never")) throw IOException("Fake timeout")
            afterRequest?.invoke(path)
            when (path.substringAfterLast('/')) {
                "GetContract" -> obj("""{"Contract":"<p>Fictional extra terms</p>"}""")
                "RecordSignedContract" -> obj("""{"Code":"0000","Data":{}}""")
                "getTemplateContractFilled" -> { assertEquals("GET", method); assertEquals(listOf("contractName" to "TOTP_CONTRACT"), params); obj("""{"Contract":"<p>Fake bank terms</p>"}""") }
                "TOTPEnroll" -> { assertEquals("POST", method); enroll }
                "TOTPEnrollmentConfirm", "TOTPDisable" -> confirmation
                "checkLiveProofStatus" -> { assertEquals(obj("{}"), body); proof }
                "GetCustomerAllowedMedias" -> obj("""{"Medias":[{"ShortName":"SMS","Label":"SMS","ContactInfos":[]},{"ShortName":"TOKEN","Label":"Token"}]}""")
                "askToken" -> obj("""{"__challengeId":"new-fake-id"}""")
                else -> error("Unexpected fake request")
            }
        }, { account }, { epoch }, store, { 59 }, loginEnrollment = if (recovery) ({ loginStatus }) else null)
    }
    @Test fun activationRequiresActualContractConsentAndConfirmsFreshGeneratedCode() = runTest {
        val api = Api(); val service = api.service()
        fails { service.enroll(true) }; assertTrue(api.paths.isEmpty())
        service.contract(); fails { service.enroll(false) }
        assertEquals(TokenState.Active, service.enroll(true))
        assertEquals(obj("""{"deviceId":"device-1","contractSigned":true}"""), api.bodies[1])
        assertEquals(obj("""{"TOTPId":42,"TOTPValue":"287082"}"""), api.bodies[2])
        assertEquals(TokenPhase.ACTIVE, api.store.read()!!.phase)
        assertEquals("287082" to 1, service.currentCode())
        fails { service.enroll(true) }; assertEquals(3, api.paths.size)
    }
    @Test fun activeRecordWithoutGenerationParametersCannotClaimActivation() = runTest {
        val api = Api()
        api.store.write(TokenRecord(owner, TokenPhase.ACTIVE))
        val service = api.service()
        assertEquals(TokenState.Unknown, service.snapshot())
        fails { service.disable() }
        assertTrue(api.paths.isEmpty())
        assertEquals(TokenPhase.ACTIVE, api.store.read()!!.phase)
    }
    @Test fun deliveryIdsRetainLogicalChallengeAndRenewalStopsAutomaticContinuation() = runTest {
        val api = Api().apply { enroll = obj("""{"Code":"SEC-0001","Data":{"__type":"CHALLENGE-TOKEN","__challengeId":"initial"}}""") }
        val service = api.service(); service.contract()
        val first = service.enroll(true) as TokenState.Challenge
        assertTrue(first.activation); assertTrue(first.automaticContinuation)
        val delivered = service.sendCode(service.media().first { it.shortName == "SMS" }) as TokenState.Challenge
        assertEquals(first.verificationKey, delivered.verificationKey)
        assertEquals("new-fake-id", delivered.data.tokenText("__challengeId"))
        val renewed = service.answer("042719") as TokenState.Challenge
        assertNotEquals(first.verificationKey, renewed.verificationKey)
        assertTrue(renewed.activation); assertFalse(renewed.automaticContinuation)
        val resent = service.sendCode(service.media().first { it.shortName == "SMS" }) as TokenState.Challenge
        assertEquals(renewed.verificationKey, resent.verificationKey)
        assertFalse(resent.automaticContinuation)
    }
    @Test fun identityProofMustBeApprovedByBankBeforeConfirmationAndCanResumeAfterLogin() = runTest {
        val api = Api().apply { enroll = obj("""{"secretB32":"$seed","totpId":"fake-id","requiresLiveProof":true,"liveProofLink":"https://verify.bank.example/session/fake"}""") }
        val original = api.service(); original.contract()
        assertTrue(original.enroll(true) is TokenState.Proof)
        assertEquals(TokenPhase.PROOF, api.store.value!!.phase)
        assertTrue(original.verificationUrl().startsWith("https://"))
        fails { original.confirm() }; fails { original.currentCode() }
        assertTrue(original.checkProof() is TokenState.Proof)
        assertFalse(api.paths.any { it.endsWith("TOTPEnrollmentConfirm") })
        api.epoch++
        fails { original.checkProof() }
        val resumed = api.service()
        assertFalse((resumed.snapshot() as TokenState.Proof).canOpen)
        api.proof = obj("""{"Code":"0000","Data":{"Code":"200"}}""")
        assertEquals(TokenState.Active, resumed.checkProof())
        assertEquals(1, api.paths.count { it.endsWith("TOTPEnroll") })
        assertEquals(1, api.paths.count { it.endsWith("TOTPEnrollmentConfirm") })
    }
    @Test fun stoppedProofRetainsBankMessageAndExplicitCheckCanStillConfirm() = runTest {
        val api = Api().apply {
            enroll = obj("""{"secretB32":"$seed","totpId":42,"requiresLiveProof":true,"liveProofLink":"https://verify.bank.example/"}""")
            proof = obj("""{"Code":"0000","Data":{"Code":"501","KeepChecking":false,"Message":"Verificación ficticia pendiente"}}""")
        }
        val service = api.service(); service.contract(); service.enroll(true)
        val stopped = service.checkProof() as TokenState.Proof
        assertFalse(stopped.keepChecking)
        assertEquals("Verificación ficticia pendiente", stopped.description)
        assertEquals(TokenPhase.PROOF, api.store.value!!.phase)
        assertFalse(api.paths.any { it.endsWith("TOTPEnrollmentConfirm") })
        api.proof = obj("""{"Code":"200"}""")
        assertEquals(TokenState.Active, service.checkProof())
        assertEquals(1, api.paths.count { it.endsWith("TOTPEnroll") })
        assertEquals(1, api.paths.count { it.endsWith("TOTPEnrollmentConfirm") })
        service.disable()
        val next = service.enroll(true) as TokenState.Proof
        assertNull(next.description)
        assertTrue(next.keepChecking)
    }
    @Test fun bankClientAndTokenManagementShareASingleAutomaticUnlinkAnswer() = runTest {
        val store = MemoryTokenStore().apply { write(TokenRecord(owner, TokenPhase.ACTIVE, TotpParameters(seed))) }
        val bodies = mutableListOf<JsonObject>()
        var generatedByClient = 0
        val client = MobileBankClient(ClientSigningConfiguration("fake-app", "fake-secret"), DeviceIdentity(owner.deviceId, "Pixel", "Google", "Android"), BankTransport { request ->
            val response = when {
                request.url.contains("initAnonymous") -> """{"Code":"0000","Data":{"Token":"fake-public"}}"""
                request.url.contains("/auth/api/auth/init/") -> """{"Code":"0000","Data":{"Token":"fake-private","isDeviceSecure":true,"customerId":"${owner.customerId}","IsPersonalUser":true}}"""
                request.url.endsWith("TOTPDisable") -> {
                    bodies += obj(request.body!!)
                    """{"Code":"SEC-0002","Data":{"__type":"SII-TOTP","__challengeId":"fake-renewed","opaque":"preserve"}}"""
                }
                else -> error("Unexpected fake request")
            }
            BankHttpResponse(200, response)
        }, tokenCode = { _, _, _ -> generatedByClient++; "042719" })
        client.login(owner.username, "fake-password")
        val service = LiveTokenService(client, store)
        assertTrue(service.disable() is TokenState.Challenge)
        assertEquals(2, bodies.size)
        assertEquals(0, generatedByClient)
        assertFalse(bodies.first().containsKey("challenge"))
        assertEquals("preserve", bodies.last()["challenge"]!!.jsonObject.tokenText("opaque"))
        assertEquals(TokenPhase.CHALLENGE, store.value!!.phase)
    }
    @Test fun unlinkChallengeForAnotherCustomerCannotUseLocalCode() = runTest {
        for (identity in listOf("\"customerId\":\"another-customer\"", "\"IsPersonalUser\":false")) {
            val api = Api(); val service = api.service(); service.contract(); service.enroll(true)
            api.confirmation = obj("""{"Code":"SEC-0002","Data":{"__type":"SII-TOTP","__challengeId":"fake-id",$identity}}""")
            assertTrue(service.disable() is TokenState.Challenge)
            assertFalse(service.canAnswerWithLocalToken())
            fails { service.answerWithLocalToken() }
            assertEquals(1, api.paths.count { it.endsWith("TOTPDisable") })
        }
    }
    @Test fun unknownConfirmationRetainsSeedAndBlocksAllAutomaticRetries() = runTest {
        val api = Api().apply { fail = "TOTPEnrollmentConfirm" }; val service = api.service(); service.contract()
        fails { service.enroll(true) }
        assertEquals(TokenPhase.CONFIRMING, api.store.value!!.phase)
        val restarted = api.service()
        assertEquals(TokenState.Unknown, restarted.snapshot())
        fails { restarted.confirm() }; fails { restarted.enroll(true) }; fails { restarted.currentCode() }
        assertEquals(1, api.paths.count { it.endsWith("TOTPEnrollmentConfirm") })
        fails { restarted.clearAfterBankReconciliation(false) }
        assertEquals(TokenState.Empty, restarted.clearAfterBankReconciliation(true))
    }
    @Test fun freshBankAbsenceAllowsOnlyConsentedReplacementOfTheSeedlessAttempt() = runTest {
        val api = Api()
        val original = TokenRecord(owner, TokenPhase.REQUESTING)
        api.store.write(original)
        api.loginStatus = TokenLoginEnrollment(false, original.localId to original.phase)
        val service = api.service(recovery = true)
        assertEquals(TokenState.Restartable, service.snapshot())
        fails { service.enroll(true) }; assertTrue(api.paths.isEmpty())
        service.contract()
        assertSame(original, api.store.value)
        fails { service.enroll(false) }; assertSame(original, api.store.value)
        assertEquals(TokenState.Active, service.enroll(true))
        assertNotEquals(original.localId, api.store.value!!.localId)
        assertEquals(1, api.paths.count { it.endsWith("TOTPEnroll") })
        assertEquals(1, api.paths.count { it.endsWith("TOTPEnrollmentConfirm") })
    }
    @Test fun staleMissingOrPositiveLoginStatusCannotReplaceTheAttemptOrAnExistingSeed() = runTest {
        for (enrolled in listOf(false, true, null)) {
            for (fresh in listOf(false, true)) {
                val api = Api()
                val original = TokenRecord(owner, TokenPhase.REQUESTING)
                api.store.write(original)
                api.loginStatus = TokenLoginEnrollment(enrolled, (if (fresh) original.localId else "older-attempt") to original.phase)
                val service = api.service(recovery = true)
                val expected = if (!fresh) TokenState.RecoveryLogin else when (enrolled) {
                    false -> TokenState.Restartable; true -> TokenState.BankEnrolled; null -> TokenState.Unknown
                }
                assertEquals(expected, service.snapshot())
                service.contract()
                if (!fresh || enrolled != false) { fails { service.enroll(true) }; assertSame(original, api.store.value) }
            }
        }
        for (phase in TokenPhase.entries) {
            val api = Api()
            val original = TokenRecord(owner, phase, TotpParameters(seed), JsonPrimitive(42))
            api.store.write(original)
            api.loginStatus = TokenLoginEnrollment(false, original.localId to original.phase)
            val service = api.service(recovery = true)
            assertNotEquals(TokenState.Restartable, service.snapshot())
            service.contract(); fails { service.enroll(true) }
            assertSame(original, api.store.value)
        }
    }
    @Test fun explicitConfirmationRecoveryUsesTheSameBankEnrollmentAfterFreshLogin() = runTest {
        val api = Api()
        val original = TokenRecord(owner, TokenPhase.CONFIRMING, TotpParameters(seed), JsonPrimitive(42))
        api.store.write(original)
        api.loginStatus = TokenLoginEnrollment(true, original.localId to original.phase)
        val service = api.service(recovery = true)
        assertEquals(TokenState.ConfirmationPending, service.snapshot())
        assertTrue(api.paths.isEmpty())
        assertEquals(TokenState.Active, service.resumeConfirmation())
        assertEquals(listOf(BankProtocol.API + "device/TOTPEnrollmentConfirm"), api.paths)
        assertEquals(obj("""{"TOTPId":42,"TOTPValue":"287082"}"""), api.bodies.single())
        assertSame(original.parameters, api.store.value!!.parameters)
        assertNotEquals(original.localId, api.store.value!!.localId)
    }
    @Test fun uncertainRecoveryConfirmationConsumesLoginEvidenceAndRetainsTheSecret() = runTest {
        val api = Api().apply { fail = "TOTPEnrollmentConfirm" }
        val original = TokenRecord(owner, TokenPhase.CONFIRMING, TotpParameters(seed), JsonPrimitive(42))
        api.store.write(original)
        api.loginStatus = TokenLoginEnrollment(false, original.localId to original.phase)
        fails { api.service(recovery = true).resumeConfirmation() }
        val interrupted = api.store.value!!
        assertEquals(TokenPhase.CONFIRMING, interrupted.phase)
        assertSame(original.parameters, interrupted.parameters)
        assertNotEquals(original.localId, interrupted.localId)
        val reopened = api.service(recovery = true)
        assertEquals(TokenState.RecoveryLogin, reopened.snapshot())
        fails { reopened.resumeConfirmation() }; fails { reopened.enroll(true) }
        assertEquals(1, api.paths.size)
        api.loginStatus = TokenLoginEnrollment(false, interrupted.localId to interrupted.phase)
        api.fail = null
        assertEquals(TokenState.Active, api.service(recovery = true).resumeConfirmation())
        assertEquals(2, api.paths.size)
    }
    @Test fun phaseChangesAndAccountSwitchesInvalidateFreshBankReconciliation() = runTest {
        val api = Api()
        val original = TokenRecord(owner, TokenPhase.REQUESTING)
        api.store.write(original)
        api.loginStatus = TokenLoginEnrollment(false, original.localId to original.phase)
        val service = api.service(recovery = true)
        api.store.write(original.withPhase(TokenPhase.CHALLENGE))
        assertEquals(TokenState.RecoveryLogin, service.snapshot())
        service.contract(); fails { service.enroll(true) }
        api.store.write(original)
        api.account = TokenAccount("another-user", "another-customer", "device-1")
        fails { service.enroll(true) }
        val other = api.service(recovery = true)
        assertEquals(TokenState.DifferentOwner, other.snapshot())
        other.contract(); fails { other.enroll(true) }
        assertSame(original, api.store.value)
        assertTrue(api.paths.none { it.endsWith("TOTPEnroll") })
    }
    @Test fun failedDurableStorageCannotSendEnrollmentOrClaimActivation() = runTest {
        val api = Api(); val service = api.service(); service.contract()
        api.store.failWritePhase = TokenPhase.REQUESTING
        fails { service.enroll(true) }; assertEquals(1, api.paths.size)
        api.store.failWritePhase = TokenPhase.ACTIVE
        fails { service.enroll(true) }
        assertEquals(TokenPhase.CONFIRMING, api.store.value!!.phase)
        assertEquals(TokenState.Unknown, api.service().snapshot())
    }
    @Test fun invalidIdentityLinksAndMalformedProofCannotActivateToken() = runTest {
        for (url in listOf("http://verify.bank.example/", "https://user@verify.bank.example/", "file:///tmp/token", "https://127.0.0.1/", "javascript:alert(1)")) {
            assertFalse(validProofUrl(url))
        }
        val api = Api().apply { enroll = obj("""{"secretB32":"$seed","totpId":42,"requiresLiveProof":true,"liveProofLink":"https://verify.bank.example/"}""") }
        val service = api.service(); service.contract(); service.enroll(true)
        api.proof = obj("""{"Code":"unexpected","KeepChecking":true}""")
        fails { service.checkProof() }
        assertEquals(TokenPhase.PROOF, api.store.value!!.phase)
        assertFalse(api.paths.any { it.endsWith("TOTPEnrollmentConfirm") })
        api.proof = obj("""{"Code":"500","KeepChecking":false}""")
        assertFalse((service.checkProof() as TokenState.Proof).keepChecking)
    }
    @Test fun challengeAnswersPreserveOriginalPayloadAndDistinctQuestionTokenFields() = runTest {
        val api = Api().apply { enroll = obj("""{"Code":"SEC-0002","Data":{"__type":"CHALLENGE-QUESTIONS-PLUS-TOKEN","__challengeId":"fake-question","__challengeIdExt":"fake-code","opaque":"preserve"}}""") }
        val service = api.service(); service.contract(); assertTrue(service.enroll(true) is TokenState.Challenge)
        val original = api.bodies.last()!!
        fails { service.answer("city", "not-numeric") }
        val media = service.media(); assertFalse(media.last().supported)
        fails { service.sendCode(media.last()) }
        service.sendCode(media.first())
        val required = (service.snapshot() as TokenState.Challenge).data
        assertEquals("new-fake-id", required.tokenText("__challengeId")); assertFalse(required.containsKey("__challengeIdExt"))
        api.enroll = obj("""{"secretB32":"$seed","totpId":42,"requiresLiveProof":false}""")
        assertEquals(TokenState.Active, service.answer("city", "042719"))
        val replay = api.bodies[api.paths.indexOfLast { it.endsWith("TOTPEnroll") }]!!
        assertEquals(original, JsonObject(replay.filterKeys { it != "challenge" }))
        val filled = replay["challenge"]!!.jsonObject
        assertEquals("city", filled.tokenText("__answerChallengeId")); assertEquals("042719", filled.tokenText("__answerChallengeIdExt"))
        assertEquals("preserve", filled.tokenText("opaque"))
    }
    @Test fun accountSwitchAndLateResponsesCannotInstallAnEnrollmentForAnotherSession() = runTest {
        val api = Api(); val service = api.service(); service.contract()
        api.afterRequest = { if (it.endsWith("TOTPEnroll")) api.epoch++ }
        fails { service.enroll(true) }
        assertEquals(TokenPhase.REQUESTING, api.store.value!!.phase)
        api.account = TokenAccount("other", "other-customer", "device-1")
        val other = api.service(); assertEquals(TokenState.DifferentOwner, other.snapshot())
        fails { other.clearAfterBankReconciliation(true) }; fails { other.enroll(true) }
    }
    @Test fun cancellationCannotPromoteALateSuccessfulResponse() = runTest {
        val api = Api(); val service = api.service(); service.contract()
        val started = CompletableDeferred<Unit>(); val release = CompletableDeferred<Unit>()
        api.afterRequest = { if (it.endsWith("TOTPEnroll")) withContext(NonCancellable) { started.complete(Unit); release.await() } }
        val job = launch { service.enroll(true) }
        started.await(); job.cancel(); release.complete(Unit); job.join()
        assertEquals(TokenPhase.REQUESTING, api.store.value!!.phase)
        assertFalse(api.paths.any { it.endsWith("TOTPEnrollmentConfirm") })
    }
    @Test fun unlinkRequiresConfirmedActiveTokenAndRetainsRecordOnUncertainOutcome() = runTest {
        val api = Api(); val service = api.service(); service.contract(); service.enroll(true)
        api.fail = "TOTPDisable"
        fails { service.disable() }
        assertEquals(TokenPhase.DISABLING, api.store.value!!.phase)
        fails { service.disable() }; fails { service.currentCode() }
        assertEquals(1, api.paths.count { it.endsWith("TOTPDisable") })
        assertEquals(obj("""{"TOTPValue":"287082"}"""), api.bodies.last())
        service.clearAfterBankReconciliation(true)
        assertNull(api.store.read())
    }
    @Test fun unlinkChallengeUsesStoredTokenOnceAndRenewalRequiresExplicitAction() = runTest {
        val api = Api(); val service = api.service(); service.contract(); service.enroll(true)
        api.confirmation = obj("""{"Code":"SEC-0002","Data":{"__type":"SII-TOTP","__challengeId":"fake-unlink","opaque":"preserve"}}""")
        assertTrue(service.disable() is TokenState.Challenge)
        assertEquals(2, api.paths.count { it.endsWith("TOTPDisable") })
        assertTrue(service.canAnswerWithLocalToken())
        api.confirmation = obj("""{"Code":"0000","Data":{}}""")
        assertEquals(TokenState.Empty, service.answerWithLocalToken())
        assertEquals(3, api.paths.count { it.endsWith("TOTPDisable") })
        assertNull(api.store.read())
    }
    @Test fun corruptVaultCanOnlyBeRemovedAfterExplicitBankReconciliation() = runTest {
        var cleared = false
        val corrupt = object : TokenStore {
            override fun read(): TokenRecord? { if (!cleared) error("Fake broken vault"); return null }
            override fun write(record: TokenRecord) = error("No write expected")
            override fun clear() { cleared = true }
        }
        val service = LiveTokenService({ _, _, _, _ -> error("No bank request expected") }, { owner }, { 1 }, corrupt)
        assertEquals(TokenState.Unknown, service.snapshot())
        fails { service.clearAfterBankReconciliation(false) }; assertFalse(cleared)
        assertEquals(TokenState.Empty, service.clearAfterBankReconciliation(true)); assertTrue(cleared)
    }
    @Test fun lateEnrollmentResponseCannotOverwriteANewerLocalEnrollment() = runTest {
        val api = Api(); val service = api.service(); service.contract()
        val newer = TokenRecord(owner, TokenPhase.ACTIVE, TotpParameters(seed), JsonPrimitive("new-enrollment"))
        api.afterRequest = { if (it.endsWith("TOTPEnroll")) api.store.write(newer) }
        fails { service.enroll(true) }
        assertSame(newer, api.store.read())
        assertFalse(api.paths.any { it.endsWith("TOTPEnrollmentConfirm") })
    }
    @Test fun staleChallengeCannotResumeAfterAnotherFlowReplacesTheRecord() = runTest {
        val api = Api().apply { enroll = obj("""{"Code":"SEC-0001","Data":{"__type":"SMS","__challengeId":"old"}}""") }
        val service = api.service(); service.contract(); service.enroll(true)
        val calls = api.paths.size
        val newer = TokenRecord(owner, TokenPhase.ACTIVE, TotpParameters(seed), JsonPrimitive("new-enrollment"))
        api.store.write(newer)
        fails { service.answer("123456") }
        assertEquals(TokenState.Active, service.snapshot())
        assertEquals(calls, api.paths.size)
        assertSame(newer, api.store.read())
    }
    @Test fun anOldIdentityPageCannotBeOpenedForAReplacementEnrollment() = runTest {
        val api = Api().apply { enroll = obj("""{"secretB32":"$seed","totpId":42,"requiresLiveProof":true,"liveProofLink":"https://verify.bank.example/old"}""") }
        val service = api.service(); service.contract(); service.enroll(true)
        assertTrue((service.snapshot() as TokenState.Proof).canOpen)
        api.store.write(TokenRecord(owner, TokenPhase.PROOF, TotpParameters(seed), JsonPrimitive("new-enrollment")))
        assertFalse((service.snapshot() as TokenState.Proof).canOpen)
        fails { service.verificationUrl() }
    }
    private suspend fun fails(action: suspend () -> Unit) {
        try { action(); fail("Expected a guarded failure") } catch (_: BankApiException) { } catch (_: IOException) { } catch (_: IllegalStateException) { }
    }
    @Test fun extraTokenContractRequiresReadingAndSignatureBeforeOriginalReplay() = runTest {
        val api = Api(); val service = api.service(); service.contract()
        val enrollment = api.enroll
        api.enroll = obj("""{"Code":"SEC-0003","Data":{"opaque":"token-contract","__type":"TOKEN"}}""")
        val required = service.enroll(true) as TokenState.Challenge
        assertTrue(required.contract); assertFalse(required.supported)
        fails { service.acceptChallengeContract() }
        assertEquals(2, api.paths.size)
        service.challengeContractTerms()
        api.enroll = enrollment
        assertEquals(TokenState.Active, service.acceptChallengeContract())
        val replayIndex = api.paths.indexOfLast { it.endsWith("TOTPEnroll") }
        assertEquals("token-contract", api.bodies[replayIndex]!!["challenge"]!!.jsonObject["opaque"]!!.jsonPrimitive.content)
        assertEquals(1, api.paths.count { it.endsWith("RecordSignedContract") })
    }

    @Test fun uncertainExtraContractSignatureKeepsDurableTokenGuard() = runTest {
        val api = Api(); val service = api.service(); service.contract()
        api.enroll = obj("""{"Code":"SEC-0003","Data":{"opaque":"token-contract"}}""")
        service.enroll(true); service.challengeContractTerms(); api.fail = "RecordSignedContract"
        fails { service.acceptChallengeContract() }
        assertEquals(TokenState.Unknown, service.snapshot())
        val requests = api.paths.size
        fails { service.acceptChallengeContract() }; fails { service.enroll(true) }
        assertEquals(requests, api.paths.size)
        assertNotNull(api.store.read())
    }

}
