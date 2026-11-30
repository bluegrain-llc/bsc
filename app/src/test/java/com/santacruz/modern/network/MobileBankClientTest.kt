package com.santacruz.modern.network

import com.santacruz.modern.data.Currency
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.*
import java.io.IOException
import org.junit.Assert.*
import org.junit.Test

class MobileBankClientTest {
    @Test fun proofRejectionReportsOnlySanitizedMetadataBeforeThrowing() = runTest {
        val transport = FakeTransport(anon,
            response("""{"Code":"0000","Data":{"Token":"private-fake-token","isDeviceSecure":true,"customerId":"fake-customer","IsPersonalUser":true}}"""),
            response("""{"Code":"9999","Message":"Fake internal error","Token":"never-log-this"}""", 500))
        val diagnostics = mutableListOf<String>()
        val bank = MobileBankClient(ClientSigningConfiguration("fake-app", "fake-secret"),
            DeviceIdentity("fake-device", "Pixel", "Google", "Android"), transport,
            onTokenRequestDiagnostic = { diagnostics += it })
        bank.login("fake-user", "fake-password")
        try { bank.tokenRequester()("POST", PROOF_PATH, buildJsonObject {}, emptyList()); fail("Expected rejection") }
        catch (failure: BankApiException) { assertEquals("9999", failure.code); assertEquals(500, failure.httpStatus) }
        assertEquals(listOf("step=proof stage=send", "step=proof stage=response http=500 code=9999 nestedCode=missing"), diagnostics)
    }
    @Test fun diagnosticSinkFailureCannotChangeTheBankResultOrCauseARetry() = runTest {
        val transport = FakeTransport(anon,
            response("""{"Code":"0000","Data":{"Token":"private-fake-token","isDeviceSecure":true,"customerId":"fake-customer","IsPersonalUser":true}}"""),
            response("""{"Code":"204","KeepChecking":false}"""))
        var observations = 0
        val bank = MobileBankClient(ClientSigningConfiguration("fake-app", "fake-secret"),
            DeviceIdentity("fake-device", "Pixel", "Google", "Android"), transport,
            onTokenRequestDiagnostic = { observations++; error("Fake diagnostic sink failure") })
        bank.login("fake-user", "fake-password")
        val result = bank.tokenRequester()("POST", PROOF_PATH, buildJsonObject {}, emptyList()).jsonObject
        assertEquals("204", result["Code"]!!.jsonPrimitive.content)
        assertEquals(2, observations)
        assertEquals(3, transport.requests.size)
    }
    @Test fun proofCheckUsesPrivateSessionAndOfficialCompleteDeadline() = runTest {
        val transport = FakeTransport(anon, response("""{"Code":"0000","Data":{"Token":"private-fake-token","isDeviceSecure":true,"customerId":"fake-customer","IsPersonalUser":true}}"""), response("""{"Code":"204","KeepChecking":false}"""))
        val bank = client(transport)
        bank.login("fake-user", "fake-password")
        bank.tokenRequester()("POST", PROOF_PATH, buildJsonObject {}, emptyList())
        val request = transport.requests.last()
        assertEquals("POST", request.method)
        assertEquals(BankProtocol.ORIGIN + PROOF_PATH, request.url)
        assertEquals("{}", request.body)
        assertEquals("private-fake-token", request.headers["X-SII-Authorization"])
        assertEquals(120_000, request.timeoutMillis)
        assertEquals(120_000L, request.overallTimeoutMillis)
        assertTrue(transport.requests.dropLast(1).all { it.overallTimeoutMillis == null && it.timeoutMillis == null })
    }
    @Test fun tokenEnrollmentStatusIsBoundToTheMarkerBeforeLoginAndClearedWithSession() = runTest {
        val phase = com.santacruz.modern.security.TokenPhase.REQUESTING
        var marker = "before-login" to phase
        var reads = 0
        val responses = FakeTransport(anon, response("""{"Code":"0000","Data":{"Token":"fake-private","isDeviceSecure":true,"customerId":"fake-customer","hasTotpEnrolled":false}}"""))
        val transport = BankTransport { request ->
            if (request.url.contains("/auth/api/auth/init/")) marker = "new-attempt" to phase
            responses.execute(request)
        }
        val bank = MobileBankClient(ClientSigningConfiguration("fake-app", "fake-secret"),
            DeviceIdentity("fake-device", "Pixel", "Google", "Android"), transport,
            tokenRecoveryMarker = { reads++; marker })
        bank.login("fake-user", "fake-password")
        val evidence = bank.tokenEnrollmentFromLogin()!!
        assertEquals(false, evidence.enrolled)
        assertEquals("before-login" to phase, evidence.marker)
        assertEquals(1, reads)
        bank.clearSession()
        try { bank.tokenEnrollmentFromLogin(); fail("Closed session exposed reconciliation") }
        catch (_: BankApiException) { }
    }
    @Test fun missingTokenEnrollmentFlagNeverMeansNoTokenIsEnrolled() = runTest {
        val transport = FakeTransport(anon, response("""{"Code":"0000","Data":{"Token":"fake-private","isDeviceSecure":true,"customerId":"fake-customer"}}"""))
        val bank = client(transport)
        bank.login("fake-user", "fake-password")
        assertNull(bank.tokenEnrollmentFromLogin()!!.enrolled)
    }
    private class FakeTransport(vararg responses: BankHttpResponse) : BankTransport {
        val responses = ArrayDeque(responses.toList())
        val requests = mutableListOf<BankRequest>()
        override suspend fun execute(request: BankRequest): BankHttpResponse {
            requests += request
            return responses.removeFirst()
        }
    }
    private fun response(body: String, status: Int = 200) = BankHttpResponse(status, body)
    private val anon = response("""{"Code":"0000","Success":false,"Data":{"Token":"anonymous-fake-token"}}""")
    private val login = response("""{"Code":"0000","Success":false,"Data":{"Token":"private-fake-token","AuthSuccess":true,"isDeviceSecure":true}}""")
    private fun client(transport: BankTransport, clock: () -> Long = { System.nanoTime() / 1_000_000 }) = MobileBankClient(ClientSigningConfiguration("fake-app", "fake-secret"),
        DeviceIdentity("fake-device", "Pixel", "Google", "Android", "15"), transport, clock)

    @Test fun totpLoginReplaysOnlyExplicitCodeAndPreservesOpaqueChallenge() = runTest {
        val data = BankProtocol.json.parseToJsonElement("""{"Token":"pending-fake","__type":"SII-TOTP","__challengeId":"fake-id","opaque":{"keep":true}}""").jsonObject
        val transport = FakeTransport(anon, response("""{"Code":"SEC-0001","Data":$data}"""), login)
        val bank = client(transport)
        assertTrue((bank.login("fake-user", "fake-password") as LoginResult.Challenge).metadata!!.supported)
        assertTrue(bank.supportedMedia().isEmpty())
        assertEquals(2, transport.requests.size)
        assertTrue(bank.answerChallenge("042719") is LoginResult.Authenticated)
        val replay = BankProtocol.json.parseToJsonElement(transport.requests.last().body!!).jsonObject
        assertEquals(JsonObject(data + mapOf("__answerChallengeId" to JsonPrimitive("042719"), "__answerChallengeIdExt" to JsonPrimitive("042719"))), replay["challenge"])
        assertEquals(transport.requests[1].url, transport.requests.last().url)
        assertTrue(transport.requests.none { it.url.endsWith("askToken") })
    }
    @Test fun generatedTokenChoiceCannotCallDeliveryEndpoint() = runTest {
        val transport = FakeTransport(anon, response("""{"Code":"SEC-0001","Data":{"Token":"pending-fake","isDeviceSecure":false,"Medias":[{"ShortName":"TOKEN","Label":"Token BSC"}],"__type":"CHALLENGE-TOKEN","__challengeId":"fake-id"}}"""))
        val bank = client(transport)
        bank.login("fake-user", "fake-password")
        val token = bank.supportedMedia().single()
        assertTrue(token.supported)
        try { bank.requestToken(token); fail("Generated token delivery requested") }
        catch (failure: BankApiException) { assertEquals("TOKEN_MEDIA_UNSUPPORTED", failure.code) }
        assertEquals(2, transport.requests.size)
    }
    @Test fun enrolledTokenUsesProvisionalSessionForExactLoginReplay() = runTest {
        val challenge = """{"Code":"SEC-0001","Data":{"Token":"provisional-fake-token","__type":"SII-TOTP","__challengeId":"fake-id","opaque":{"preserve":true}}}"""
        val transport = FakeTransport(anon, response(challenge), login)
        var generated = 0
        val bank = MobileBankClient(ClientSigningConfiguration("fake-app", "fake-secret"), DeviceIdentity("fake-device", "Pixel", "Google", "Android"), transport,
            tokenCode = { user, customer, device -> assertEquals("test-user", user); assertNull(customer); assertEquals("fake-device", device); generated++; "042719" })
        assertTrue(bank.login("test-user", "test-password") is LoginResult.Authenticated)
        assertEquals(3, transport.requests.size); assertEquals(1, generated)
        val original = BankProtocol.json.parseToJsonElement(transport.requests[1].body!!).jsonObject
        val replay = BankProtocol.json.parseToJsonElement(transport.requests[2].body!!).jsonObject
        assertEquals(original, JsonObject(replay.filterKeys { it != "challenge" }))
        assertEquals("anonymous-fake-token", transport.requests[1].headers["X-SII-Authorization"])
        assertEquals("provisional-fake-token", transport.requests[2].headers["X-SII-Authorization"])
        val filled = replay["challenge"]!!.jsonObject
        assertEquals("042719", filled["__answerChallengeId"]!!.jsonPrimitive.content)
        assertEquals("042719", filled["__answerChallengeIdExt"]!!.jsonPrimitive.content)
        assertEquals("fake-id", filled["__challengeId"]!!.jsonPrimitive.content)
        assertEquals("{\"preserve\":true}", filled["opaque"].toString())
        assertTrue(transport.requests.none { it.url.endsWith("askToken") })
    }
    @Test fun automaticProvisionalTokenSurvivesRenewalForManualContinuation() = runTest {
        val initial = response("""{"Code":"SEC-0001","Data":{"Token":"provisional-fake","__type":"SII-TOTP","__challengeId":"first"}}""")
        val renewed = response("""{"Code":"SEC-0002","Data":{"__type":"SII-TOTP","__challengeId":"renewed"}}""")
        val transport = FakeTransport(anon, initial, renewed, login)
        var generated = 0
        val bank = MobileBankClient(ClientSigningConfiguration("fake-app", "fake-secret"), DeviceIdentity("fake-device", "Pixel", "Google", "Android"), transport,
            tokenCode = { _, _, _ -> generated++; "042719" })
        assertTrue(bank.login("test-user", "test-password") is LoginResult.Challenge)
        assertTrue(bank.answerChallenge("123456") is LoginResult.Authenticated)
        assertEquals(1, generated)
        assertEquals(listOf("provisional-fake", "provisional-fake"), transport.requests.drop(2).map { it.headers["X-SII-Authorization"] })
    }

    @Test fun renewedTotpChallengeNeverLoopsOrAutomaticallyRetriesManualAnswer() = runTest {
        val challenge = response("""{"Code":"SEC-0002","Data":{"__type":"SII-TOTP","__challengeId":"renewed"}}""")
        val transport = FakeTransport(anon, challenge, challenge, challenge)
        var generated = 0
        val bank = MobileBankClient(ClientSigningConfiguration("fake-app", "fake-secret"), DeviceIdentity("fake-device", "Pixel", "Google", "Android"), transport,
            tokenCode = { _, _, _ -> generated++; "042719" })
        assertTrue(bank.login("test-user", "test-password") is LoginResult.Challenge)
        assertEquals(3, transport.requests.size); assertEquals(1, generated)
        assertTrue(bank.answerChallenge("123456") is LoginResult.Challenge)
        assertEquals(4, transport.requests.size); assertEquals(1, generated)
    }
    @Test fun unreadableSeedFallsBackToManualChallengeWithoutAnotherRequest() = runTest {
        val transport = FakeTransport(anon, response("""{"Code":"SEC-0001","Data":{"__type":"SII-TOTP","__challengeId":"fake-id"}}"""))
        val bank = MobileBankClient(ClientSigningConfiguration("fake-app", "fake-secret"), DeviceIdentity("fake-device", "Pixel", "Google", "Android"), transport,
            tokenCode = { _, _, _ -> error("Synthetic unavailable keystore") })
        assertTrue(bank.login("test-user", "test-password") is LoginResult.Challenge)
        assertEquals(2, transport.requests.size)
    }
    @Test fun canceledLoginCannotAutomaticallyAnswerALateTotpChallenge() = runTest {
        val entered = CompletableDeferred<Unit>(); val release = CompletableDeferred<Unit>()
        var calls = 0; var generated = 0
        val bank = MobileBankClient(ClientSigningConfiguration("fake-app", "fake-secret"), DeviceIdentity("fake-device", "Pixel", "Google", "Android"), BankTransport {
            calls++
            if (calls == 1) anon else {
                kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) { entered.complete(Unit); release.await() }
                response("""{"Code":"SEC-0001","Data":{"__type":"SII-TOTP","__challengeId":"late"}}""")
            }
        }, tokenCode = { _, _, _ -> generated++; "042719" })
        val login = launch { bank.login("test-user", "test-password") }
        entered.await(); login.cancel(); release.complete(Unit); login.join()
        assertEquals(2, calls); assertEquals(0, generated)
    }
    @Test fun tokenEnrollmentRequesterCannotSwitchToANewerLoginSession() = runTest {
        val authenticated = response("""{"Code":"0000","Data":{"Token":"fake-session","isDeviceSecure":true,"customerId":"fake-customer","IsPersonalUser":true}}""")
        val transport = FakeTransport(anon, authenticated, anon, authenticated)
        val bank = client(transport); bank.login("first-user", "password")
        val old = bank.tokenRequester()
        bank.login("second-user", "password")
        try { old("POST", BankProtocol.API + "device/TOTPEnroll", buildJsonObject { put("contractSigned", true) }, emptyList()); fail("Old flow used newer session") }
        catch (error: BankApiException) { assertEquals("TOKEN_SESSION_CHANGED", error.code) }
        assertEquals(4, transport.requests.size)
    }
    @Test fun privateTotpAuthorizationRequiresMatchingBankCustomer() = runTest {
        for (customer in listOf<String?>(null, "wrong-customer")) {
            val field = if (customer == null) "" else ",\"customerId\":\"$customer\""
            val authenticated = response("""{"Code":"0000","Data":{"Token":"fake-session","isDeviceSecure":true$field}}""")
            val challenge = response("""{"Code":"SEC-0001","Data":{"__type":"SII-TOTP","__challengeId":"fake-id","customerId":"correct-customer"}}""")
            val transport = FakeTransport(anon, authenticated, challenge)
            var generated = 0
            val bank = MobileBankClient(ClientSigningConfiguration("fake-app", "fake-secret"), DeviceIdentity("fake-device", "Pixel", "Google", "Android"), transport,
                tokenCode = { _, _, _ -> generated++; "042719" })
            bank.login("test-user", "test-password")
            bank.businessRequest("POST", BankProtocol.API + "payments/submitTransaction", buildJsonObject { put("fake", true) })
            assertEquals(3, transport.requests.size); assertEquals(0, generated)
        }
    }

    @Test fun observedSuccessFalseDoesNotRejectCode0000Token() = runTest {
        val transport = FakeTransport(anon, login)
        val result = client(transport).login("test-user", "test-password")
        assertTrue(result is LoginResult.Authenticated)
        assertEquals("anonymous-fake-token", transport.requests[1].headers["X-SII-Authorization"])
        val body = BankProtocol.json.parseToJsonElement(transport.requests[1].body!!).jsonObject
        assertEquals("fake-device", body["deviceID"]!!.jsonPrimitive.content)
        assertFalse(body.containsKey("DeviceID"))
        assertFalse((result as LoginResult.Authenticated).metadata.containsKey("Token"))
    }
    @Test fun faqConsumesRawObjectWithoutAuthenticationFallback() = runTest {
        val transport = FakeTransport(anon, response("""{"groups":[],"faqs":[{"question":"Consulta","answer":"<p>Respuesta</p>","groupName":"APP"}]}"""))
        val rows = client(transport).faqs()
        assertEquals("Consulta", rows.single().question)
        assertEquals("anonymous-fake-token", transport.requests.last().headers["X-SII-Authorization"])
        assertEquals("GET", transport.requests.last().method)
    }
    @Test fun otpReplaysExactOriginalEndpointPreservesOpaqueBankChallenge() = runTest {
        val challenge = response("""{"Code":"SEC-0001","Message":"SMS","Data":{"__type":"SMS","__challengeId":"bank-id","opaque":"preserve"}}""")
        val transport = FakeTransport(anon, challenge, login)
        val client = client(transport)
        assertTrue(client.login("test-user", "test-password") is LoginResult.Challenge)
        assertTrue(client.answerChallenge("987654") is LoginResult.Authenticated)
        assertEquals(transport.requests[1].url, transport.requests[2].url)
        val body = BankProtocol.json.parseToJsonElement(transport.requests[2].body!!).jsonObject
        val data = body["challenge"]!!.jsonObject
        assertEquals("preserve", data["opaque"]!!.jsonPrimitive.content)
        assertEquals("987654", data["__answerChallengeId"]!!.jsonPrimitive.content)
        assertEquals("987654", data["__answerChallengeIdExt"]!!.jsonPrimitive.content)
        assertNotEquals(transport.requests[1].headers["Authorization"], transport.requests[2].headers["Authorization"])
    }
    @Test fun unreadContractCannotBeAcceptedImplicitly() = runTest {
        val transport = FakeTransport(anon, response("""{"Code":"SEC-0003","Data":{"__type":"CONTRACT"}}"""))
        val client = client(transport)
        client.login("test-user", "test-password")
        try { client.answerChallenge("1"); fail("Contract accepted silently") }
        catch (error: BankApiException) { assertEquals("CONTRACT_REQUIRED", error.code) }
        assertEquals(2, transport.requests.size)
    }
    @Test fun actualAccountArrayUsesAvailableBalanceAndSeparateCurrency() = runTest {
        val transport = FakeTransport(anon, login, response("""[{"accountNumber":"0123","alias":"Ahorro","accountCurrency":"DOP","currentBalance":5000,"availableBalance":1250.50},{"accountNumber":"0456","productName":"USD","accountCurrency":"USD","availableBalance":"75.01"}]"""))
        val client = client(transport); client.login("test-user", "test-password")
        val accounts = client.accounts()
        assertEquals(125050L, accounts[0].balanceMinor)
        assertEquals(Currency.USD, accounts[1].currency)
        assertEquals(7501L, accounts[1].balanceMinor)
        assertEquals("private-fake-token", transport.requests.last().headers["X-SII-Authorization"])
    }
    @Test fun failedAccountReadNeverSeedsDemo() = runTest {
        val transport = FakeTransport(anon, login, response("""{"Code":"W9914","Message":"No disponible","Data":null}""", 500))
        val client = client(transport); client.login("test-user", "test-password")
        try { client.accounts(); fail("Failed live read silently succeeded") }
        catch (error: BankApiException) { assertEquals("W9914", error.code) }
        assertEquals(3, transport.requests.size)
    }
    @Test fun expiredSessionBlocksFurtherAccountReads() = runTest {
        val transport = FakeTransport(anon, login, response("{}", 401))
        val client = client(transport); client.login("test-user", "test-password")
        try { client.accounts(); fail("401 accepted") } catch (_: BankApiException) { }
        try { client.accounts(); fail("Expired token reused") }
        catch (error: BankApiException) { assertEquals("LOGIN_REQUIRED", error.code) }
        assertEquals(3, transport.requests.size)
    }
    @Test fun pendingDeviceNeverBecomesPrivateSessionBeforeBankApproval() = runTest {
        val transport = FakeTransport(anon, response("""{"Code":"0000","Data":{"Token":"pending-fake-token","mustValidateInsecureLogin":true,"isDeviceSecure":true}}"""))
        val client = client(transport)
        assertTrue(client.login("test-user", "test-password") is LoginResult.DevicePending)
        try { client.accounts(); fail("Pending device accepted") }
        catch (error: BankApiException) { assertEquals("LOGIN_REQUIRED", error.code) }
        assertEquals(2, transport.requests.size)
    }
    @Test fun closedSessionCannotBeResurrectedByLateNetworkResponse() = runTest {
        val started = CompletableDeferred<Unit>(); val complete = CompletableDeferred<Unit>()
        var count = 0
        val transport = BankTransport {
            count++
            if (count == 1) anon else { started.complete(Unit); complete.await(); login }
        }
        val client = client(transport)
        val task = launch {
            try { client.login("test-user", "test-password"); fail("Late login revived closed session") }
            catch (error: BankApiException) { assertEquals("SESSION_CLOSED", error.code) }
        }
        started.await(); client.clearSession(); complete.complete(Unit); task.join()
        try { client.accounts(); fail("Closed session usable") }
        catch (error: BankApiException) { assertEquals("LOGIN_REQUIRED", error.code) }
    }

    private val untrusted = response("""{"Code":"0000","Success":false,"Data":{"Token":"pending-fake-token","isDeviceSecure":false,"SessionTimeout":1}}""")

    @Test fun untrustedDeviceCannotReadAccountsOrAccessBusinessEndpoints() = runTest {
        val transport = FakeTransport(anon, untrusted)
        val client = client(transport)
        val pending = client.login("test-user", "test-password") as LoginResult.DevicePending
        assertTrue(pending.enrollmentAvailable)
        assertFalse(pending.restartLogin)
        try { client.accounts(); fail("Untrusted device read accounts") }
        catch (error: BankApiException) { assertEquals("LOGIN_REQUIRED", error.code) }
        try { client.businessRequest("GET", BankProtocol.API + "payee/getMyAccountsPayees"); fail("Untrusted business request") }
        catch (error: BankApiException) { assertEquals("LOGIN_REQUIRED", error.code) }
        assertEquals(2, transport.requests.size)
    }

    @Test fun absentDeviceSecurityFlagDoesNotEstablishPrivateSession() = runTest {
        val transport = FakeTransport(anon, response("""{"Code":"0000","Data":{"Token":"private-fake-token"}}"""))
        val client = client(transport)
        try { client.login("test-user", "test-password"); fail("Unknown device trusted") }
        catch (error: BankApiException) { assertEquals("INVALID_DEVICE_STATUS", error.code) }
        try { client.accounts(); fail("Corrupt login retained token") }
        catch (error: BankApiException) { assertEquals("LOGIN_REQUIRED", error.code) }
        assertEquals(2, transport.requests.size)
    }

    @Test fun securityQuestionSetupStopsNormalAuthenticatedNavigation() = runTest {
        val transport = FakeTransport(anon, response("""{"Code":"0000","Data":{"Token":"private-fake-token","isDeviceSecure":true,"completeChallengeQuestion":true}}"""))
        val client = client(transport)
        assertEquals(LoginResult.SetupRequired(false), client.login("test-user", "test-password"))
        try { client.accounts(); fail("Security setup session accessible") }
        catch (error: BankApiException) { assertEquals("LOGIN_REQUIRED", error.code) }
    }

    @Test fun explicitEnrollmentOtpReplaysEnrollmentThenRequiresFreshLogin() = runTest {
        val transport = FakeTransport(anon, untrusted,
            response("""{"Code":"SEC-0002","Data":{"__type":"SMS","__challengeId":"enroll-id","opaque":"bank-owned"}}"""),
            response("""{"availableOnline":true}"""), response("{}"))
        val client = client(transport)
        client.login("test-user", "test-password")
        assertEquals(VerificationPurpose.EXPLICIT, (client.enrollDevice() as LoginResult.Challenge).verificationPurpose)
        val pending = client.answerChallenge("123456") as LoginResult.DevicePending
        assertTrue(pending.restartLogin)
        assertFalse(pending.enrollmentAvailable)
        val enrollment = transport.requests[2]
        val replay = transport.requests[3]
        assertTrue(enrollment.url.endsWith("/device/enrollment"))
        assertEquals(enrollment.url, replay.url)
        assertEquals("pending-fake-token", replay.headers["X-SII-Authorization"])
        val body = BankProtocol.json.parseToJsonElement(replay.body!!).jsonObject
        assertTrue(body.containsKey("languaje"))
        assertFalse(body.containsKey("Password"))
        assertEquals("Android", body["OSVersion"]!!.jsonPrimitive.content)
        assertEquals("15", body["applicationVersion"]!!.jsonPrimitive.content)
        assertEquals("bank-owned", body["challenge"]!!.jsonObject["opaque"]!!.jsonPrimitive.content)
        try { client.accounts(); fail("Enrollment mistaken for authenticated login") }
        catch (error: BankApiException) { assertEquals("LOGIN_REQUIRED", error.code) }
        assertEquals(5, transport.requests.size)
        assertTrue(transport.requests.last().url.endsWith("/home/signOut"))
    }

    @Test fun enrollmentCooldownRemainsPendingWithoutAutomaticReplay() = runTest {
        val transport = FakeTransport(anon, untrusted,
            response("""{"availableOnline":false,"pendingDeviceInfo":{"timeLeftPendingDeviceHoursLabel":"8 horas"}}"""))
        val client = client(transport)
        client.login("test-user", "test-password")
        val result = client.enrollDevice() as LoginResult.DevicePending
        assertEquals("8 horas", result.description)
        assertFalse(result.enrollmentAvailable)
        assertFalse(result.restartLogin)
        assertEquals(result, client.checkDeviceApproval())
        try { client.enrollDevice(); fail("Enrollment silently repeated") }
        catch (error: BankApiException) { assertEquals("ENROLLMENT_UNAVAILABLE", error.code) }
        assertEquals(3, transport.requests.size)
    }

    @Test fun pendingApprovalResumesStoredLoginOnlyAfterBankReportsTrue() = runTest {
        val transport = FakeTransport(anon,
            response("""{"Code":"0000","Data":{"Token":"pending-fake-token","isDeviceSecure":true,"mustValidateInsecureLogin":true}}"""),
            response("""{"Status":"FALSE"}"""), response("""{"Status":"TRUE"}"""), response("[]"))
        val client = client(transport)
        assertTrue(client.login("test-user", "test-password") is LoginResult.DevicePending)
        assertTrue(client.checkDeviceApproval() is LoginResult.DevicePending)
        try { client.accounts(); fail("Waiting approval token accepted") }
        catch (error: BankApiException) { assertEquals("LOGIN_REQUIRED", error.code) }
        assertTrue(client.checkDeviceApproval() is LoginResult.Authenticated)
        assertTrue(client.accounts().isEmpty())
        assertEquals(5, transport.requests.size)
        assertEquals(1, transport.requests.count { it.url.endsWith("/auth/api/auth/init/") })
        assertEquals("pending-fake-token", transport.requests[2].headers["X-SII-Authorization"])
    }

    @Test fun bankApprovalStillRequiresEnrollmentWhenDeviceIsUntrusted() = runTest {
        val transport = FakeTransport(anon,
            response("""{"Code":"0000","Data":{"Token":"pending-fake-token","isDeviceSecure":false,"mustValidateInsecureLogin":true}}"""),
            response("""{"Status":"TRUE"}"""))
        val client = client(transport)
        client.login("test-user", "test-password")
        val result = client.checkDeviceApproval() as LoginResult.DevicePending
        assertTrue(result.enrollmentAvailable)
        try { client.accounts(); fail("Approval treated as device enrollment") }
        catch (error: BankApiException) { assertEquals("LOGIN_REQUIRED", error.code) }
        assertEquals(3, transport.requests.size)
    }

    @Test fun monotonicIdleExpiryUsesMinutesAndResetsForRequests() = runTest {
        var time = 0L
        val transport = FakeTransport(anon,
            response("""{"Code":"0000","Data":{"Token":"private-fake-token","isDeviceSecure":true,"SessionTimeout":1}}"""),
            response("[]"), response("[]"))
        val client = client(transport) { time }
        client.login("test-user", "test-password")
        time = 59_999; client.accounts()
        time = 119_998; client.accounts()
        time = 179_998
        try { client.accounts(); fail("Idle session reused") }
        catch (error: BankApiException) { assertEquals("SESSION_EXPIRED", error.code) }
        try { client.accounts(); fail("Expired state retained") }
        catch (error: BankApiException) { assertEquals("LOGIN_REQUIRED", error.code) }
        assertEquals(4, transport.requests.size)
    }

    @Test fun pendingTokenExpiresBeforeEnrollmentCanMutateBank() = runTest {
        var time = 0L
        val transport = FakeTransport(anon, untrusted)
        val client = client(transport) { time }
        client.login("test-user", "test-password")
        time = 60_000
        try { client.enrollDevice(); fail("Expired enrollment token used") }
        catch (error: BankApiException) { assertEquals("SESSION_EXPIRED", error.code) }
        assertEquals(2, transport.requests.size)
    }

    @Test fun businessServicesReceiveRawSuccessfulEnvelopeAndChallenges() = runTest {
        val envelope = """{"Code":"0000","Success":false,"Data":{"amountTo":25,"opaque":"bank"}}"""
        val challenge = """{"Code":"SEC-0001","Data":{"__challengeId":"bank-id"}}"""
        val transport = FakeTransport(anon, login, response(envelope), response(challenge))
        val client = client(transport); client.login("test-user", "test-password")
        val quote = client.businessRequest("POST", BankProtocol.API + "payments/checkTransaction", buildJsonObject { put("amountTo", 25) })
        assertEquals(BankProtocol.json.parseToJsonElement(envelope), quote)
        val prompted = client.businessRequest("POST", BankProtocol.API + "payments/submitTransaction", buildJsonObject { put("opaque", "bank") })
        assertEquals(BankProtocol.json.parseToJsonElement(challenge), prompted)
        assertEquals(4, transport.requests.size)
    }

    @Test fun acceptedContractBooleanCannotReplaceBankSignatureFlow() = runTest {
        val transport = FakeTransport(anon, response("""{"Code":"SEC-0003","Data":{"__type":"CONTRACT"}}"""))
        val client = client(transport); client.login("test-user", "test-password")
        try { client.answerChallenge("1", acceptedContract = true); fail("Unseen contract accepted") }
        catch (error: BankApiException) { assertEquals("CONTRACT_UNSUPPORTED", error.code) }
        assertEquals(2, transport.requests.size)
    }

    @Test fun corruptAuthTokensAndSecurityFlagsNeverEstablishSession() = runTest {
        for (data in listOf(
            """{"Token":123,"isDeviceSecure":true}""",
            """{"Token":"private-fake-token","isDeviceSecure":"true"}""",
            """{"Token":"private-fake-token","isDeviceSecure":true,"SessionTimeout":-1}"""
        )) {
            val transport = FakeTransport(anon, response("""{"Code":"0000","Data":$data}"""))
            val client = client(transport)
            try { client.login("test-user", "test-password"); fail("Corrupt auth trusted") }
            catch (_: BankApiException) { }
            try { client.accounts(); fail("Corrupt auth token retained") }
            catch (error: BankApiException) { assertEquals("LOGIN_REQUIRED", error.code) }
            assertEquals(2, transport.requests.size)
        }
    }

    @Test fun cancellationClearsPendingPasswordsAndDoesNotBecomeBankError() = runTest {
        val started = CompletableDeferred<Unit>()
        val blocker = CompletableDeferred<Unit>()
        var count = 0
        val transport = BankTransport {
            if (++count == 1) anon else {
                started.complete(Unit)
                blocker.await()
                login
            }
        }
        val client = client(transport)
        var cancelled = false
        val task = launch {
            try { client.login("test-user", "test-password") }
            catch (error: CancellationException) { cancelled = true; throw error }
        }
        started.await(); task.cancelAndJoin()
        assertTrue(cancelled)
        try { client.accounts(); fail("Cancelled login retained state") }
        catch (error: BankApiException) { assertEquals("LOGIN_REQUIRED", error.code) }
        try { client.answerChallenge("123456"); fail("Cancelled login retained password") }
        catch (error: BankApiException) { assertEquals("NO_CHALLENGE", error.code) }
        assertEquals(2, count)
    }

    @Test fun signedFinalSubmitPreservesHttp500AndUnknownOutcomeEvidence() = runTest {
        val transport = FakeTransport(anon, login, response("""{"Code":"W9914","Message":"No disponible","Data":null}""", 500))
        val client = client(transport); client.login("test-user", "test-password")
        try { client.businessRequest("POST", BankProtocol.API + "payments/submitTransaction", buildJsonObject { put("reviewed", true) }); fail("500 accepted") }
        catch (error: BankApiException) {
            assertEquals("W9914", error.code)
            assertEquals(500, error.httpStatus)
            assertTrue(error.requestMayHaveBeenSent)
        }
        assertEquals(3, transport.requests.size)
    }

    @Test fun finalSubmitWhoseResponseArrivesAfterLogoutIsMarkedUnknown() = runTest {
        lateinit var client: MobileBankClient
        var calls = 0
        val transport = BankTransport {
            when (++calls) {
                1 -> anon
                2 -> login
                else -> { client.clearSession(); response("""{"Code":"0000","Data":{"transactionID":"bank-fake"}}""") }
            }
        }
        client = client(transport); client.login("test-user", "test-password")
        try { client.businessRequest("POST", BankProtocol.API + "payments/submitTransaction", buildJsonObject { put("reviewed", true) }); fail("Closed submit accepted") }
        catch (error: BankApiException) {
            assertEquals("SESSION_CLOSED", error.code)
            assertTrue(error.requestMayHaveBeenSent)
        }
    }

    @Test fun preRequestMissingSessionNeverClaimsTransferWasSent() = runTest {
        val transport = FakeTransport()
        try { client(transport).businessRequest("POST", BankProtocol.API + "payments/submitTransaction"); fail("Anonymous transfer allowed") }
        catch (error: BankApiException) {
            assertEquals("LOGIN_REQUIRED", error.code)
            assertFalse(error.requestMayHaveBeenSent)
            assertNull(error.httpStatus)
        }
        assertTrue(transport.requests.isEmpty())
    }

    @Test fun cancellingSlowReadKeepsTrustedSessionForNextRead() = runTest {
        val started = CompletableDeferred<Unit>()
        val blocker = CompletableDeferred<Unit>()
        var calls = 0
        val transport = BankTransport {
            when (++calls) {
                1 -> anon
                2 -> login
                3 -> { started.complete(Unit); blocker.await(); response("[]") }
                else -> response("[]")
            }
        }
        val client = client(transport); client.login("test-user", "test-password")
        val task = launch { client.accounts() }
        started.await(); task.cancelAndJoin()
        assertTrue(client.accounts().isEmpty())
        assertEquals(4, calls)
    }

    @Test fun explicitSignOutRevokesOnceAndAlwaysClosesLocalSession() = runTest {
        val transport = FakeTransport(anon, login, response("""{"Code":"0000","Success":false,"Data":null}"""))
        val client = client(transport); client.login("test-user", "test-password")
        client.signOut(); client.signOut()
        assertEquals(3, transport.requests.size)
        val revocation = transport.requests.last()
        assertEquals("POST", revocation.method)
        assertTrue(revocation.url.endsWith("/home/signOut"))
        assertEquals("private-fake-token", revocation.headers["X-SII-Authorization"])
        assertEquals(5_000, revocation.timeoutMillis)
        try { client.accounts(); fail("Logout retained token") }
        catch (error: BankApiException) { assertEquals("LOGIN_REQUIRED", error.code) }
    }

    @Test fun offlineBankSignOutStillClearsLocalPrivateAndChallengeState() = runTest {
        var calls = 0
        val transport = BankTransport {
            when (++calls) { 1 -> anon; 2 -> login; else -> throw IOException("offline") }
        }
        val client = client(transport); client.login("test-user", "test-password")
        try { client.signOut(); fail("Bank revocation incorrectly confirmed") } catch (_: IOException) { }
        try { client.accounts(); fail("Offline logout retained token") }
        catch (error: BankApiException) { assertEquals("LOGIN_REQUIRED", error.code) }
        assertEquals(3, calls)
    }

    @Test fun signOutAcceptsSuccessfulVoidResponsesWithoutRetainingSession() = runTest {
        for (reply in listOf(response("null"), response("  ", 204))) {
            val transport = FakeTransport(anon, login, reply)
            val bank = client(transport)
            bank.login("test-user", "test-password")
            bank.signOut()
            bank.signOut()
            assertEquals(3, transport.requests.size)
            try { bank.accounts(); fail("Void logout retained token") }
            catch (failure: BankApiException) { assertEquals("LOGIN_REQUIRED", failure.code) }
        }
    }

    @Test fun signOutStillReportsRejectedOrMalformedResponsesAfterClearingLocalSession() = runTest {
        for (reply in listOf(response("""{"Code":"BANK_FAILURE","Message":"Rejected"}"""), response("not-json"), response("{}", 500))) {
            val transport = FakeTransport(anon, login, reply)
            val bank = client(transport)
            bank.login("test-user", "test-password")
            try { bank.signOut(); fail("Unconfirmed logout was accepted") }
            catch (_: BankApiException) { }
            try { bank.accounts(); fail("Unconfirmed logout retained token") }
            catch (failure: BankApiException) { assertEquals("LOGIN_REQUIRED", failure.code) }
            assertEquals(3, transport.requests.size)
        }
    }

    @Test fun securityQuestionChallengeRetainsActualBankQuestion() = runTest {
        val transport = FakeTransport(anon, response("""{"Code":"SEC-0001","Message":"Seguridad","Data":{"__type":"QUESTIONS","__challengeContent":"¿Cuál es tu ciudad de nacimiento?","__challengeId":"question-id"}}"""))
        val result = client(transport).login("test-user", "test-password") as LoginResult.Challenge
        assertEquals("QUESTIONS", result.type)
        assertEquals("¿Cuál es tu ciudad de nacimiento?", result.prompt)
        assertTrue(result.description.contains("Seguridad"))
        assertTrue(result.description.contains("ciudad de nacimiento"))
    }

    @Test fun cardHistoryUsesRecentTransactionsAndKeepsOriginalDateText() = runTest {
        val transport = FakeTransport(anon, login,
            response("""[{"accountNumber":"123","alias":"Tarjeta","accountType":"CREDITCARD","accountCurrency":"DOP","availableBalance":50}]"""),
            response("""{"transactions":[{"amount":2,"type":"DEBIT","description":"Compra","postedDate":"14/10/2026"}],"maxResults":1}"""))
        val client = client(transport); client.login("test-user", "test-password")
        val card = client.accounts().single()
        val rows = client.transactions(card)
        assertTrue(transport.requests.last().url.contains("/account/getRecentTransactions?"))
        assertTrue(transport.requests.last().url.contains("isPostDueTrans=false"))
        assertEquals("14/10/2026", rows.transactions.single().detail)
        assertTrue(rows.transactions.single().timestamp > 0)
        assertTrue(transport.requests.last().url.contains("startDate="))
    }

    @Test fun bankLogoutDoesNotWaitForSuspendedAccountRequestMutex() = runTest {
        val readStarted = CompletableDeferred<Unit>()
        val finishRead = CompletableDeferred<Unit>()
        var bankRevoked = false
        val transport = BankTransport { request ->
            when {
                request.url.endsWith("initAnonymous") -> anon
                request.url.endsWith("/auth/api/auth/init/") -> login
                request.url.endsWith("/home/signOut") -> { bankRevoked = true; response("{}") }
                else -> { readStarted.complete(Unit); finishRead.await(); response("[]") }
            }
        }
        val client = client(transport); client.login("test-user", "test-password")
        val read = launch {
            try { client.accounts(); fail("Read crossed logout generation") }
            catch (error: BankApiException) { assertEquals("SESSION_CLOSED", error.code) }
        }
        readStarted.await(); client.signOut()
        assertTrue(bankRevoked)
        assertFalse(read.isCompleted)
        finishRead.complete(Unit); read.join()
        try { client.accounts(); fail("Logout restored account session") }
        catch (error: BankApiException) { assertEquals("LOGIN_REQUIRED", error.code) }
    }

    @Test fun offeredTokenDeliveryIsExplicitAndUsesNewBankChallengeIds() = runTest {
        val challenge = response("""{"Code":"SEC-0001","Data":{"Token":"pending-fake-token","isDeviceSecure":false,"ShowTokenMediaOption":true,"Medias":[{"ShortName":"SMS","Label":"SMS registrado","ContactInfos":[]},{"ShortName":"EMAIL","Label":"Correo registrado","ContactInfos":[{"Value":"masked@example.test"}]},{"ShortName":"TOKEN","Label":"Token","ContactInfos":[]}],"__type":"CHALLENGE-TOKEN","__challengeId":"old-id","opaque":"preserve"}}""")
        val transport = FakeTransport(anon, challenge,
            response("""{"__challengeId":"new-id","__challengeIdExt":"new-ext"}"""), login)
        val client = client(transport)
        client.login("test-user", "test-password")
        assertEquals(2, transport.requests.size) // Rendering a challenge sent no SMS/email.
        val medias = client.supportedMedia()
        assertEquals(listOf("SMS", "EMAIL", "TOKEN"), medias.map { it.shortName })
        assertTrue(medias[0].supported)
        assertFalse(medias[1].supported)
        assertEquals(2, transport.requests.size) // New-device response supplied the methods.
        client.requestToken(medias[0])
        val delivery = transport.requests[2]
        assertTrue(delivery.url.endsWith("/device/askToken"))
        assertEquals("pending-fake-token", delivery.headers["X-SII-Authorization"])
        val body = BankProtocol.json.parseToJsonElement(delivery.body!!).jsonObject
        assertEquals("NEW_DEVICE", body["motive"]!!.jsonPrimitive.content)
        assertEquals("SMS", body["media"]!!.jsonPrimitive.content)
        assertEquals("CHALLENGE-TOKEN", body["mechanismType"]!!.jsonPrimitive.content)
        assertEquals(0, body["mobileId"]!!.jsonPrimitive.int)
        assertEquals("", body["contactInfo"]!!.jsonPrimitive.content)
        assertEquals("", body["contactInfoValue"]!!.jsonPrimitive.content)
        client.answerChallenge("654321")
        val replay = BankProtocol.json.parseToJsonElement(transport.requests[3].body!!).jsonObject
        assertTrue(transport.requests[3].url.endsWith("/auth/api/auth/init/"))
        assertEquals("new-id", replay["challenge"]!!.jsonObject["__challengeId"]!!.jsonPrimitive.content)
        assertEquals("new-ext", replay["challenge"]!!.jsonObject["__challengeIdExt"]!!.jsonPrimitive.content)
        assertEquals("preserve", replay["challenge"]!!.jsonObject["opaque"]!!.jsonPrimitive.content)
    }

    @Test fun trustedPendingAuthReadsOnlyBankOfferedMethodsForLoginMotive() = runTest {
        val transport = FakeTransport(anon,
            response("""{"Code":"SEC-0001","Data":{"Token":"pending-fake-token","isDeviceSecure":true,"ShowTokenMediaOption":true,"__type":"CHALLENGE-TOKEN","__challengeId":"old-id","__challengeIdExt":"old-ext"}}"""),
            response("""{"Medias":[{"ShortName":"EMAIL","Label":"Correo del banco","ContactInfos":[]}]}"""),
            response("""{"Code":"0000","Data":{"__challengeId":"new-id"}}"""), login)
        val client = client(transport)
        client.login("test-user", "test-password")
        val offered = client.supportedMedia()
        assertTrue(transport.requests[2].url.endsWith("/customer/GetCustomerAllowedMedias?motive=login"))
        assertEquals("pending-fake-token", transport.requests[2].headers["X-SII-Authorization"])
        client.requestToken(offered.single())
        val delivery = BankProtocol.json.parseToJsonElement(transport.requests[3].body!!).jsonObject
        assertEquals("login", delivery["motive"]!!.jsonPrimitive.content)
        client.answerChallenge("654321")
        val replay = BankProtocol.json.parseToJsonElement(transport.requests[4].body!!).jsonObject["challenge"]!!.jsonObject
        assertEquals("new-id", replay["__challengeId"]!!.jsonPrimitive.content)
        assertFalse(replay.containsKey("__challengeIdExt")) // Never reuse a stale extension ID.
    }

    @Test fun enrollmentDeliveryUsesProvisionalSessionAndPreservesEnrollmentReplay() = runTest {
        val transport = FakeTransport(anon,
            response("""{"Code":"0000","Data":{"Token":"pending-fake-token","isDeviceSecure":false,"ShowTokenMediaOption":true,"Medias":[{"ShortName":"SMS","Label":"SMS","ContactInfos":[]}]}}"""),
            response("""{"Code":"SEC-0002","Data":{"__type":"CHALLENGE-TOKEN","__challengeId":"old-id"}}"""),
            response("""{"__challengeId":"new-id","__challengeIdExt":"ext"}"""),
            response("""{"availableOnline":false,"timeLeftPendingDeviceHoursLabel":"8 horas"}"""))
        val client = client(transport)
        client.login("test-user", "test-password"); client.enrollDevice()
        val offered = client.supportedMedia()
        assertEquals(3, transport.requests.size)
        client.requestToken(offered.single())
        val delivery = BankProtocol.json.parseToJsonElement(transport.requests[3].body!!).jsonObject
        assertEquals("NEW_DEVICE", delivery["motive"]!!.jsonPrimitive.content)
        val result = client.answerChallenge("654321") as LoginResult.DevicePending
        assertEquals("8 horas", result.description)
        assertTrue(transport.requests[4].url.endsWith("/device/enrollment"))
        val replay = BankProtocol.json.parseToJsonElement(transport.requests[4].body!!).jsonObject
        assertFalse(replay.containsKey("Password"))
        assertEquals("new-id", replay["challenge"]!!.jsonObject["__challengeId"]!!.jsonPrimitive.content)
        try { client.accounts(); fail("MFA delivery mistaken for account authorization") }
        catch (error: BankApiException) { assertEquals("LOGIN_REQUIRED", error.code) }
        assertEquals(5, transport.requests.size)
    }

    @Test fun inventedOrContactSpecificDeliveryCannotCallBankSendEndpoint() = runTest {
        for (forged in listOf(false, true)) {
            val transport = FakeTransport(anon,
                response("""{"Code":"SEC-0001","Data":{"Token":"pending-fake-token","isDeviceSecure":false,"Medias":[{"ShortName":"EMAIL","Label":"Correo","ContactInfos":[{"Value":"masked@example.test"}]}],"__type":"CHALLENGE-TOKEN","__challengeId":"old-id"}}"""))
            val client = client(transport)
            client.login("test-user", "test-password")
            val methods = client.supportedMedia()
            try { client.requestToken(if (forged) BankTokenMedium("SMS", "Invented") else methods.single()); fail("Unproven delivery called") }
            catch (error: BankApiException) { assertEquals(if (forged) "INVALID_TOKEN_MEDIA" else "TOKEN_MEDIA_UNSUPPORTED", error.code) }
            assertEquals(2, transport.requests.size)
        }
    }

    @Test fun expiredPendingSessionCannotReadOrSendOtpMethods() = runTest {
        var time = 0L
        val transport = FakeTransport(anon,
            response("""{"Code":"SEC-0001","Data":{"Token":"pending-fake-token","isDeviceSecure":false,"SessionTimeout":1,"Medias":[{"ShortName":"SMS","Label":"SMS","ContactInfos":[]}],"__type":"CHALLENGE-TOKEN","__challengeId":"old-id"}}"""))
        val client = client(transport) { time }
        client.login("test-user", "test-password"); val sms = client.supportedMedia().single()
        time = 60_000
        try { client.requestToken(sms); fail("Expired token sent SMS") }
        catch (error: BankApiException) { assertEquals("SESSION_EXPIRED", error.code) }
        assertEquals(2, transport.requests.size)
    }

    private val combinedChallenge = response("""{"Code":"SEC-0001","Message":"Seguridad","Data":{"Token":"pending-fake-token","isDeviceSecure":true,"__type":"CHALLENGE-QUESTIONS-PLUS-TOKEN","__challengeId":"question-id","__challengeIdExt":"token-id","__challengeContent":"¿Ciudad de nacimiento?","__challengeContentExt":"Código de seguridad","opaque":{"bank":"preserve"}}}""")

    @Test fun combinedChallengeMetadataAndAnswersRemainSeparate() = runTest {
        val transport = FakeTransport(anon, combinedChallenge, login)
        val client = client(transport)
        val challenge = client.login("test-user", "test-password") as LoginResult.Challenge
        assertEquals("¿Ciudad de nacimiento?", challenge.prompt)
        assertEquals("Código de seguridad", challenge.tokenPrompt)
        assertTrue(challenge.metadata!!.combined)
        assertTrue(challenge.metadata!!.supported)
        assertFalse(challenge.toString().contains("nacimiento"))
        assertTrue(client.answerChallenge(questionAnswer = "Santo Domingo", tokenAnswer = "003456") is LoginResult.Authenticated)
        val replay = transport.requests[2]
        assertEquals(transport.requests[1].url, replay.url)
        assertEquals("pending-fake-token", replay.headers["X-SII-Authorization"])
        val data = BankProtocol.json.parseToJsonElement(replay.body!!).jsonObject["challenge"]!!.jsonObject
        assertEquals("Santo Domingo", data["__answerChallengeId"]!!.jsonPrimitive.content)
        assertEquals("003456", data["__answerChallengeIdExt"]!!.jsonPrimitive.content)
        assertEquals("question-id", data["__challengeId"]!!.jsonPrimitive.content)
        assertEquals("token-id", data["__challengeIdExt"]!!.jsonPrimitive.content)
        assertEquals("preserve", data["opaque"]!!.jsonObject["bank"]!!.jsonPrimitive.content)
        assertEquals("¿Ciudad de nacimiento?", data["__challengeContent"]!!.jsonPrimitive.content)
    }

    @Test fun combinedValidationDoesNotSendIncompleteAnswersOrDiscardChallenge() = runTest {
        val transport = FakeTransport(anon, combinedChallenge, login)
        val client = client(transport); client.login("test-user", "test-password")
        try { client.answerChallenge("Santo Domingo"); fail("Single answer accepted for combined challenge") }
        catch (error: BankApiException) { assertEquals("COMBINED_ANSWER_REQUIRED", error.code) }
        for (token in listOf("", "1234567", "ABCDEF")) {
            try { client.answerChallenge("Santo Domingo", token); fail("Invalid OTP sent") }
            catch (error: BankApiException) { assertEquals("TOKEN_REQUIRED", error.code) }
        }
        try { client.answerChallenge("a".repeat(101), "123456"); fail("Question limit ignored") }
        catch (error: BankApiException) { assertEquals("ANSWER_REQUIRED", error.code) }
        assertEquals(2, transport.requests.size)
        assertTrue(client.answerChallenge("Santo Domingo", "123456") is LoginResult.Authenticated)
        assertEquals(3, transport.requests.size)
    }

    @Test fun combinedEnrollmentUsesOfferedDeliveryAndReplaysEnrollmentOnly() = runTest {
        val transport = FakeTransport(anon,
            response("""{"Code":"0000","Data":{"Token":"pending-fake-token","isDeviceSecure":false,"Medias":[{"ShortName":"SMS","Label":"SMS registrado","ContactInfos":[]}]}}"""),
            response("""{"Code":"SEC-0001","Data":{"__type":"CHALLENGE-QUESTIONS-PLUS-TOKEN","__challengeId":"old-question","__challengeIdExt":"old-token","__challengeContent":"Pregunta del banco","__challengeContentExt":"Código SMS","opaque":"enrollment-only"}}"""),
            response("""{"__challengeId":"new-question","__challengeIdExt":"new-token"}"""),
            response("""{"availableOnline":false,"timeLeftPendingDeviceHoursLabel":"8 horas"}"""))
        val client = client(transport)
        client.login("test-user", "test-password"); client.enrollDevice()
        val choices = client.supportedMedia()
        assertEquals(3, transport.requests.size) // No automatic code delivery.
        client.requestToken(choices.single())
        val sent = BankProtocol.json.parseToJsonElement(transport.requests[3].body!!).jsonObject
        assertEquals("CHALLENGE-QUESTIONS-PLUS-TOKEN", sent["mechanismType"]!!.jsonPrimitive.content)
        assertEquals("NEW_DEVICE", sent["motive"]!!.jsonPrimitive.content)
        val pending = client.answerChallenge("Mi respuesta", "012345") as LoginResult.DevicePending
        assertEquals("8 horas", pending.description)
        val replay = transport.requests[4]
        assertTrue(replay.url.endsWith("/device/enrollment"))
        val body = BankProtocol.json.parseToJsonElement(replay.body!!).jsonObject
        assertFalse(body.containsKey("Password"))
        val data = body["challenge"]!!.jsonObject
        assertEquals("Mi respuesta", data["__answerChallengeId"]!!.jsonPrimitive.content)
        assertEquals("012345", data["__answerChallengeIdExt"]!!.jsonPrimitive.content)
        assertEquals("new-question", data["__challengeId"]!!.jsonPrimitive.content)
        assertEquals("new-token", data["__challengeIdExt"]!!.jsonPrimitive.content)
        assertEquals("enrollment-only", data["opaque"]!!.jsonPrimitive.content)
        try { client.accounts(); fail("Combined enrollment granted private access") }
        catch (error: BankApiException) { assertEquals("LOGIN_REQUIRED", error.code) }
    }

    @Test fun unknownChallengeMechanismCannotGuessAnswerOrSendToken() = runTest {
        val transport = FakeTransport(anon,
            response("""{"Code":"SEC-0001","Data":{"Token":"pending-fake-token","isDeviceSecure":false,"__type":"UNKNOWN-BIOMETRIC-METHOD","__challengeContent":"Validación desconocida","Medias":[{"ShortName":"SMS","Label":"SMS","ContactInfos":[]}]}}"""))
        val client = client(transport)
        val result = client.login("test-user", "test-password") as LoginResult.Challenge
        assertFalse(result.metadata!!.supported)
        assertTrue(client.supportedMedia().isEmpty())
        try { client.answerChallenge("123456"); fail("Unknown mechanism guessed") }
        catch (error: BankApiException) { assertEquals("CHALLENGE_UNSUPPORTED", error.code) }
        assertEquals(2, transport.requests.size)
    }

    @Test fun scalarQuestionChallengeCannotAcceptCombinedAnswerFields() = runTest {
        val transport = FakeTransport(anon,
            response("""{"Code":"SEC-0001","Data":{"__type":"QUESTIONS","__challengeId":"question-id","__challengeContent":"Pregunta"}}"""), login)
        val client = client(transport); client.login("test-user", "test-password")
        try { client.answerChallenge("Mi respuesta", "123456"); fail("Unexpected combined values sent") }
        catch (error: BankApiException) { assertEquals("CHALLENGE_TYPE_MISMATCH", error.code) }
        assertEquals(2, transport.requests.size)
        assertTrue(client.answerChallenge("Mi respuesta") is LoginResult.Authenticated)
    }

    @Test fun combinedChallengeSessionExpiresBeforeAnswersLeaveClient() = runTest {
        var time = 0L
        val transport = FakeTransport(anon,
            response("""{"Code":"SEC-0001","Data":{"Token":"pending-fake-token","SessionTimeout":1,"__type":"CHALLENGE-QUESTIONS-PLUS-TOKEN","__challengeId":"question-id","__challengeIdExt":"token-id"}}"""))
        val client = client(transport) { time }; client.login("test-user", "test-password")
        time = 60_000
        try { client.answerChallenge("Mi respuesta", "123456"); fail("Expired combined session reused") }
        catch (error: BankApiException) { assertEquals("SESSION_EXPIRED", error.code) }
        assertEquals(2, transport.requests.size)
    }

    @Test fun cancelledCombinedReplayClearsSecretStateAndCannotBeResumed() = runTest {
        val started = CompletableDeferred<Unit>()
        val blocker = CompletableDeferred<Unit>()
        var requests = 0
        val transport = BankTransport {
            when (++requests) {
                1 -> anon
                2 -> combinedChallenge
                else -> { started.complete(Unit); blocker.await(); login }
            }
        }
        val client = client(transport); client.login("test-user", "test-password")
        val call = launch { client.answerChallenge("Mi respuesta", "123456") }
        started.await(); call.cancelAndJoin()
        try { client.answerChallenge("Mi respuesta", "654321"); fail("Cancelled challenge retained password/token") }
        catch (error: BankApiException) { assertEquals("NO_CHALLENGE", error.code) }
        try { client.accounts(); fail("Cancelled challenge authenticated") }
        catch (error: BankApiException) { assertEquals("LOGIN_REQUIRED", error.code) }
        assertEquals(3, requests)
    }

    @Test fun renewedCombinedChallengeReplacesOpaqueBankIdsAndPrompts() = runTest {
        val transport = FakeTransport(anon, combinedChallenge,
            response("""{"Code":"SEC-0002","Message":"Inténtalo otra vez","Data":{"__type":"CHALLENGE-QUESTIONS-PLUS-TOKEN","__challengeId":"renewed-question","__challengeIdExt":"renewed-token","__challengeContent":"Nueva pregunta","__challengeContentExt":"Nuevo código","opaque":"renewed"}}"""), login)
        val client = client(transport); client.login("test-user", "test-password")
        val changed = client.answerChallenge("Primera respuesta", "123456") as LoginResult.Challenge
        assertEquals("Nueva pregunta", changed.prompt)
        assertEquals("Nuevo código", changed.tokenPrompt)
        client.answerChallenge("Segunda respuesta", "654321")
        val data = BankProtocol.json.parseToJsonElement(transport.requests[3].body!!).jsonObject["challenge"]!!.jsonObject
        assertEquals("renewed-question", data["__challengeId"]!!.jsonPrimitive.content)
        assertEquals("renewed-token", data["__challengeIdExt"]!!.jsonPrimitive.content)
        assertEquals("Segunda respuesta", data["__answerChallengeId"]!!.jsonPrimitive.content)
        assertEquals("654321", data["__answerChallengeIdExt"]!!.jsonPrimitive.content)
        assertEquals("renewed", data["opaque"]!!.jsonPrimitive.content)
    }
    @Test fun loginContractReadsSignsThenReplaysOnlyOriginalChallenge() = runTest {
        val transport = FakeTransport(anon,
            response("""{"Code":"SEC-0003","Data":{"__type":"CONTRACT","opaque":"bank-contract"}}"""),
            response("""{"Code":"0000","Data":{"Contract":"<p>Fictional terms</p>"}}"""),
            response("""{"Code":"0000","Data":{}}"""), login)
        val client = client(transport)
        assertTrue(client.login("test-user", "test-password") is LoginResult.Challenge)
        assertTrue(client.loginContractTerms().contains("Fictional"))
        assertEquals(3, transport.requests.size)
        assertTrue(client.acceptLoginContract() is LoginResult.Authenticated)
        assertTrue(transport.requests[3].url.endsWith("digitalWallet/RecordSignedContract"))
        val replay = BankProtocol.json.parseToJsonElement(transport.requests.last().body!!).jsonObject
        assertEquals("bank-contract", replay["challenge"]!!.jsonObject["opaque"]!!.jsonPrimitive.content)
        assertEquals("test-user", replay["UserName"]!!.jsonPrimitive.content)
    }
    @Test fun failedLoginContractSignatureCannotReplayLogin() = runTest {
        val transport = FakeTransport(anon,
            response("""{"Code":"SEC-0003","Data":{"__type":"CONTRACT"}}"""),
            response("""{"Code":"0000","Data":{"Contract":"Fictional terms"}}"""),
            response("""{"Code":"REJECTED","Message":"Fictional rejection"}"""))
        val client = client(transport); client.login("test-user", "test-password"); client.loginContractTerms()
        try { client.acceptLoginContract(); fail("Rejected signature accepted") } catch (_: BankApiException) { }
        try { client.acceptLoginContract(); fail("Signature retried") } catch (_: BankApiException) { }
        assertEquals(4, transport.requests.size)
    }

    @Test fun mandatoryPasswordChangeUsesPendingSessionAndRequiresFreshLogin() = runTest {
        val transport = FakeTransport(anon,
            response("""{"Code":"0000","Data":{"Token":"pending-fake-token","mustChangePassword":true}}"""),
            response("""{"Code":"0000","Data":{}}"""))
        val client = client(transport)
        assertEquals(LoginResult.SetupRequired(true), client.login("test-user", "test-password"))
        try { client.accounts(); fail("Setup allowed account access") } catch (_: BankApiException) { }
        val result = client.changeRequiredPassword("test-password", "new-test-password") as LoginResult.DevicePending
        assertTrue(result.restartLogin)
        assertTrue(transport.requests.last().url.endsWith("/auth/api/auth/changepassword"))
        val body = BankProtocol.json.parseToJsonElement(transport.requests.last().body!!).jsonObject
        assertEquals("test-password", body["OldPassword"]!!.jsonPrimitive.content)
        assertEquals("new-test-password", body["NewPassword"]!!.jsonPrimitive.content)
        assertEquals("", body["PasswordHint"]!!.jsonPrimitive.content)
        try { client.accounts(); fail("Setup completion granted access") } catch (_: BankApiException) { }
        assertEquals(3, transport.requests.size)
    }
    @Test fun requiredQuestionsUseFiveDistinctBankChoicesBeforeFreshLogin() = runTest {
        val transport = FakeTransport(anon,
            response("""{"Code":"0000","Data":{"Token":"pending-fake-token","completeChallengeQuestion":true,"isDeviceSecure":true}}"""),
            response("""["Fictional one?","Fictional two?","Fictional three?","Fictional four?","Fictional five?"]"""),
            response("""{"Code":"0000","Data":{}}"""))
        val client = client(transport)
        assertEquals(LoginResult.SetupRequired(false), client.login("test-user", "test-password"))
        val questions = client.loginSecurityQuestions()
        val result = client.saveRequiredQuestions(questions.mapIndexed { i, question -> question to "fake answer $i" }) as LoginResult.DevicePending
        assertTrue(result.restartLogin)
        val body = BankProtocol.json.parseToJsonElement(transport.requests.last().body!!).jsonObject
        val answers = body["SecurityQuestions"]!!.jsonArray
        assertEquals(questions, answers.map { it.jsonObject["Question"] })
        assertEquals("fake answer 4", answers.last().jsonObject["Answer"]!!.jsonPrimitive.content)
        assertTrue(transport.requests.last().url.endsWith("RegisterProfileSecurityQuestions"))
        try { client.accounts(); fail("Setup completion granted access") } catch (_: BankApiException) { }
    }
    @Test fun setupFailureClosesPendingSessionAndDoesNotRetryMutation() = runTest {
        val transport = FakeTransport(anon,
            response("""{"Code":"0000","Data":{"Token":"pending-fake-token","mustChangePassword":true}}"""),
            response("{}", 500))
        val client = client(transport); client.login("test-user", "test-password")
        try { client.changeRequiredPassword("test-password", "new-password"); fail("Failure accepted") }
        catch (error: BankApiException) { assertEquals("SETUP_UNKNOWN", error.code) }
        try { client.changeRequiredPassword("test-password", "new-password"); fail("Mutation retried") } catch (_: BankApiException) { }
        assertEquals(3, transport.requests.size)
    }

    @Test fun challengedSetupCannotRetryAfterUncertainReplay() = runTest {
        val transport = FakeTransport(anon,
            response("""{"Code":"0000","Data":{"Token":"pending-fake-token","mustChangePassword":true}}"""),
            response("""{"Code":"SEC-0001","Data":{"__type":"SMS","__challengeId":"fake-setup"}}"""), response("{}", 500))
        val client = client(transport); client.login("test-user", "test-password")
        assertEquals(VerificationPurpose.EXPLICIT, (client.changeRequiredPassword("test-password", "new-password") as LoginResult.Challenge).verificationPurpose)
        assertTrue(client.supportedMedia().isEmpty())
        assertEquals(3, transport.requests.size)
        try { client.answerChallenge("123456"); fail("Uncertain setup claimed success") }
        catch (error: BankApiException) { assertEquals("SETUP_UNKNOWN", error.code) }
        try { client.answerChallenge("123456"); fail("Uncertain setup retried") } catch (_: BankApiException) { }
        assertEquals(4, transport.requests.size)
    }

}
