package com.santacruz.modern.network

import com.santacruz.modern.R
import com.santacruz.modern.i18n.message
import com.santacruz.modern.security.*
import java.net.URI
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.*

sealed interface TokenState {
    data object Empty : TokenState
    data object Active : TokenState
    data object Ready : TokenState
    data object Unknown : TokenState
    data object Restartable : TokenState
    data object ConfirmationPending : TokenState
    data object RecoveryLogin : TokenState
    data object BankEnrolled : TokenState
    data object DifferentOwner : TokenState
    class Proof(val canOpen: Boolean, val keepChecking: Boolean = true, val description: String? = null) : TokenState
    class Challenge(val data: JsonObject, val description: CharSequence, val contract: Boolean = false,
        val verificationKey: String = java.util.UUID.randomUUID().toString(),
        val activation: Boolean = false, val automaticContinuation: Boolean = true) : TokenState {
        val type get() = data.tokenText("__type")
        val combined get() = type == "CHALLENGE-QUESTIONS-PLUS-TOKEN"
        val supported get() = !contract && type in SUPPORTED_CHALLENGES
        override fun toString() = "TokenChallenge([redacted])"
    }
}

/** Own durable enrollment state. No failed or interrupted mutation is retried automatically. */
class LiveTokenService internal constructor(
    private val request: suspend (String, String, JsonObject?, List<Pair<String, String>>) -> JsonElement,
    private val currentAccount: () -> TokenAccount,
    private val currentSession: () -> Long,
    private val store: TokenStore,
    private val nowSeconds: () -> Long = { System.currentTimeMillis() / 1000 },
    private val loginEnrollment: (() -> TokenLoginEnrollment?)? = null,
) {
    constructor(client: MobileBankClient, store: TokenStore) : this(client.tokenRequester(), client::tokenAccount, client::tokenSession, store,
        loginEnrollment = client::tokenEnrollmentFromLogin)
    private val mutex = Mutex()
    private val account = currentAccount()
    private val session = currentSession()
    private var contract: String? = null
    private var proofUrl: String? = null // Short-lived browser capability: never persisted or logged.
    private var proofRecordId: String? = null
    private var pending: Pending? = null
    private var challenge: TokenState.Challenge? = null
    private var challengeContract: String? = null
    private var proofMayContinue = true
    private var proofDescription: String? = null
    private enum class Action { ENROLL, CONFIRM, DISABLE }
    private class Pending(val action: Action, val path: String, val body: JsonObject, val recordId: String) {
        override fun toString() = "PendingTokenRequest([redacted])"
    }
    private fun ensureSession() {
        if (session != currentSession() || !account.matches(currentAccount())) throw tokenError("TOKEN_SESSION_CHANGED")
    }
    private suspend fun callBank(method: String, path: String, body: JsonObject?, parameters: List<Pair<String, String>>): JsonElement {
        currentCoroutineContext().ensureActive(); ensureSession()
        val response = request(method, path, body, parameters)
        currentCoroutineContext().ensureActive(); ensureSession()
        return response
    }
    private fun record(): TokenRecord? { ensureSession(); return store.read() }
    fun snapshot(): TokenState {
        ensureSession()
        val value = try { store.read() } catch (_: Exception) { return TokenState.Unknown } ?: return TokenState.Empty
        if (!account.matches(value.account)) return TokenState.DifferentOwner
        challenge?.let {
            if (pending?.recordId == value.localId && value.phase == TokenPhase.CHALLENGE) return it
            challenge = null; pending = null
        }
        return when (value.phase) {
            TokenPhase.ACTIVE -> if (value.parameters != null) TokenState.Active else TokenState.Unknown
            TokenPhase.PROOF -> TokenState.Proof(proofUrl != null && proofRecordId == value.localId, proofMayContinue, proofDescription)
            TokenPhase.READY -> TokenState.Ready
            else -> recoveryState(value)
        }
    }
    private fun recoveryState(value: TokenRecord): TokenState {
        if (value.phase == TokenPhase.CONFIRMING && value.parameters != null && value.totpId != null && loginEnrollment != null) {
            return if (loginEnrollment.invoke()?.marker == (value.localId to value.phase)) TokenState.ConfirmationPending else TokenState.RecoveryLogin
        }
        // Never replace an existing seed, proof, revocation or an unreadable record.
        if (value.phase !in setOf(TokenPhase.REQUESTING, TokenPhase.CHALLENGE) || value.parameters != null || value.totpId != null || loginEnrollment == null)
            return TokenState.Unknown
        val evidence = loginEnrollment.invoke() ?: return TokenState.RecoveryLogin
        if (evidence.marker != (value.localId to value.phase)) return TokenState.RecoveryLogin
        if (evidence.enrolled == null) return TokenState.Unknown
        return if (evidence.enrolled) TokenState.BankEnrolled else TokenState.Restartable
    }
    suspend fun contract(): String = mutex.withLock {
        ensureSession()
        val raw = callBank("GET", API + "customer/getTemplateContractFilled", null, listOf("contractName" to "TOTP_CONTRACT"))
        ensureSession()
        val html = tokenData(raw).tokenText("Contract")?.takeIf { it.isNotBlank() && it.length <= 500_000 }
            ?: throw tokenError("TOKEN_CONTRACT_MISSING")
        if (html.replace(Regex("<[^>]*>"), " ").replace("&nbsp;", " ").isBlank()) throw tokenError("TOKEN_CONTRACT_MISSING")
        contract = html
        html
    }
    suspend fun enroll(accepted: Boolean): TokenState = mutex.withLock {
        ensureSession()
        if (!accepted || contract.isNullOrBlank()) throw tokenError("TOKEN_CONTRACT_REQUIRED")
        val previous = record()
        if (previous != null && (!account.matches(previous.account) || recoveryState(previous) != TokenState.Restartable))
            throw tokenError("TOKEN_ALREADY_PRESENT")
        // This encrypted marker survives a timeout before the bank returns its seed.
        val initial = TokenRecord(account, TokenPhase.REQUESTING)
        // A fresh bank login established absence. Keep the old marker until renewed consent,
        // then atomically replace it; there is no local-delete operation or absence interval.
        replace(previous, initial)
        execute(Pending(Action.ENROLL, API + "device/TOTPEnroll", buildJsonObject {
            put("deviceId", account.deviceId); put("contractSigned", true)
        }, initial.localId))
    }
    suspend fun confirm(): TokenState = mutex.withLock { confirmLocked() }
    /** Explicitly finish the same saved enrollment; this never creates or unlinks a token. */
    suspend fun resumeConfirmation(): TokenState = mutex.withLock {
        confirmLocked(resuming = true)
    }
    private suspend fun confirmLocked(resuming: Boolean = false): TokenState {
        val value = ownedRecord()
        if (value.phase != if (resuming) TokenPhase.CONFIRMING else TokenPhase.READY) throw tokenError("TOKEN_NOT_READY")
        val parameters = value.parameters ?: throw tokenError("TOKEN_DATA_MISSING")
        val id = value.totpId ?: throw tokenError("TOKEN_DATA_MISSING")
        if (resuming && loginEnrollment?.invoke()?.marker != (value.localId to value.phase)) throw tokenError("TOKEN_FRESH_LOGIN_REQUIRED")
        // Consume the fresh-login evidence once, including across concurrent service instances.
        // Keep the same bank enrollment ID/seed; only the local attempt identity changes.
        val next = if (resuming) TokenRecord(value.account, TokenPhase.CONFIRMING, parameters, id) else value.withPhase(TokenPhase.CONFIRMING)
        replace(value, next)
        return execute(Pending(Action.CONFIRM, API + "device/TOTPEnrollmentConfirm", buildJsonObject {
            put("TOTPId", id); put("TOTPValue", parameters.code(nowSeconds()))
        }, next.localId))
    }
    suspend fun checkProof(): TokenState = mutex.withLock {
        val value = ownedRecord()
        if (value.phase != TokenPhase.PROOF) throw tokenError("TOKEN_NOT_PENDING")
        val raw = callBank("POST", PROOF_PATH, JsonObject(emptyMap()), emptyList())
        ensureSession()
        val data = proofData(raw)
        when (data.tokenText("Code")) {
            "200" -> { replace(value, value.withPhase(TokenPhase.READY)); proofUrl = null; confirmLocked() }
            "500", "501", "502", "204" -> {
                proofMayContinue = (data["KeepChecking"] as? JsonPrimitive)?.booleanOrNull == true
                proofDescription = data.tokenText("Message")?.takeIf { it.isNotBlank() }
                snapshot()
            }
            else -> { proofMayContinue = false; throw tokenError("TOKEN_PROOF_UNRECOGNIZED") }
        }
    }
    fun verificationUrl(): String {
        val value = ownedRecord()
        if (value.phase != TokenPhase.PROOF || value.localId != proofRecordId) throw tokenError("TOKEN_NOT_PENDING")
        return proofUrl ?: throw tokenError("TOKEN_LINK_UNAVAILABLE")
    }
    fun currentCode(): Pair<String, Int> {
        val value = ownedRecord()
        if (value.phase != TokenPhase.ACTIVE) throw tokenError("TOKEN_NOT_ACTIVE")
        val parameters = value.parameters ?: throw tokenError("TOKEN_DATA_MISSING")
        val time = nowSeconds()
        return parameters.code(time) to parameters.remaining(time)
    }
    suspend fun disable(): TokenState = mutex.withLock {
        val value = ownedRecord()
        if (value.phase != TokenPhase.ACTIVE) throw tokenError("TOKEN_NOT_ACTIVE")
        val code = value.parameters?.code(nowSeconds()) ?: throw tokenError("TOKEN_DATA_MISSING")
        replace(value, value.withPhase(TokenPhase.DISABLING))
        execute(Pending(Action.DISABLE, API + "device/TOTPDisable", buildJsonObject { put("TOTPValue", code) }, value.localId))
    }
    suspend fun answer(primary: String, secondary: String = primary): TokenState = mutex.withLock { answerLocked(primary, secondary) }
    suspend fun challengeContractTerms(): String = mutex.withLock {
        ensureSession(); pendingRecord()
        if (challenge?.contract != true) throw tokenError("TOKEN_NO_CONTRACT")
        val terms = tokenData(callBank("GET", API + "digitalWallet/GetContract", null, emptyList())).tokenText("Contract")
            ?.takeIf { it.length <= 500_000 && it.replace(Regex("<[^>]*>"), " ").replace("&nbsp;", " ").isNotBlank() }
            ?: throw tokenError("TOKEN_CONTRACT_MISSING")
        challengeContract = terms
        terms
    }
    suspend fun acceptChallengeContract(): TokenState = mutex.withLock {
        ensureSession()
        val required = challenge?.takeIf { it.contract } ?: throw tokenError("TOKEN_NO_CONTRACT")
        val original = pending ?: throw tokenError("TOKEN_NO_CHALLENGE")
        if (challengeContract.isNullOrBlank()) throw tokenError("TOKEN_CONTRACT_REQUIRED")
        val value = pendingRecord()
        replace(value, value.withPhase(when (original.action) {
            Action.ENROLL -> TokenPhase.REQUESTING; Action.CONFIRM -> TokenPhase.CONFIRMING; Action.DISABLE -> TokenPhase.DISABLING
        }))
        // The durable in-flight phase also protects an uncertain contract signature.
        pending = null; challenge = null; challengeContract = null
        tokenData(callBank("POST", API + "digitalWallet/RecordSignedContract", JsonObject(emptyMap()), emptyList()))
        execute(Pending(original.action, original.path, JsonObject(original.body + ("challenge" to required.data)), original.recordId))
    }
    private fun matchesLocalToken(data: JsonObject) = data.tokenText("__type") == "SII-TOTP" &&
        data.tokenText("customerId").let { it == null || it == account.customerId } &&
        (data["IsPersonalUser"] as? JsonPrimitive)?.booleanOrNull != false
    fun canAnswerWithLocalToken() = pending?.action == Action.DISABLE && challenge?.data?.let(::matchesLocalToken) == true
    suspend fun answerWithLocalToken(): TokenState = mutex.withLock {
        ensureSession()
        if (!canAnswerWithLocalToken()) throw tokenError("TOKEN_NO_CHALLENGE")
        val code = ownedRecord().parameters?.code(nowSeconds()) ?: throw tokenError("TOKEN_DATA_MISSING")
        answerLocked(code, code)
    }
    private suspend fun answerLocked(primary: String, secondary: String): TokenState {
        ensureSession()
        val required = challenge ?: throw tokenError("TOKEN_NO_CHALLENGE")
        val original = pending ?: throw tokenError("TOKEN_NO_CHALLENGE")
        if (!required.supported || primary.isBlank() || primary.length > 512 || secondary.isBlank() || secondary.length > 512 ||
            (required.combined && (primary.length > 100 || !secondary.matches(Regex("[0-9]{1,6}"))))) throw tokenError("TOKEN_ANSWER_REQUIRED")
        val filled = JsonObject(required.data + mapOf("__answerChallengeId" to JsonPrimitive(primary),
            "__answerChallengeIdExt" to JsonPrimitive(if (required.combined) secondary else primary)))
        val originalRecord = pendingRecord()
        replace(originalRecord, originalRecord.withPhase(when (original.action) {
            Action.ENROLL -> TokenPhase.REQUESTING; Action.CONFIRM -> TokenPhase.CONFIRMING; Action.DISABLE -> TokenPhase.DISABLING
        }))
        return execute(Pending(original.action, original.path, JsonObject(original.body + ("challenge" to filled)), original.recordId))
    }
    /** Explicit, fresh server-offered delivery; the token seed is never sent to this endpoint. */
    suspend fun media(): List<BankTokenMedium> = mutex.withLock { mediaLocked() }
    private suspend fun mediaLocked(): List<BankTokenMedium> {
        ensureSession()
        val required = challenge ?: return emptyList()
        pendingRecord()
        if (!required.supported || required.type in setOf("QUESTIONS", "CHALLENGE-QUESTIONS", "SII-TOTP")) return emptyList()
        val raw = callBank("GET", API + "customer/GetCustomerAllowedMedias", null, listOf("motive" to motive()))
        ensureSession()
        val entries = tokenData(raw)["Medias"] as? JsonArray ?: throw tokenError("TOKEN_MEDIA_INVALID")
        val rows = entries.map { it as? JsonObject ?: throw tokenError("TOKEN_MEDIA_INVALID") }
        val names = rows.map { it.tokenText("ShortName") ?: throw tokenError("TOKEN_MEDIA_INVALID") }
        if (names.distinct().size != names.size) throw tokenError("TOKEN_MEDIA_INVALID")
        return rows.map { row ->
            val name = row.tokenText("ShortName")!!
            BankTokenMedium(name, row.tokenText("Label") ?: name, name in setOf("SMS", "EMAIL") && (row["ContactInfos"] as? JsonArray)?.isEmpty() == true)
        }
    }
    suspend fun sendCode(selected: BankTokenMedium): TokenState = mutex.withLock {
            ensureSession()
            val offered = mediaLocked().singleOrNull { it == selected && it.supported } ?: throw tokenError("TOKEN_MEDIA_UNSUPPORTED")
            val required = challenge ?: throw tokenError("TOKEN_NO_CHALLENGE")
            val raw = callBank("POST", API + "device/askToken", buildJsonObject {
                put("mechanismType", required.type); put("media", offered.shortName); put("mobileId", 0)
                put("contactInfo", ""); put("contactInfoValue", ""); put("motive", motive())
            }, emptyList())
            ensureSession()
            pendingRecord()
            val data = tokenData(raw)
            val id = data["__challengeId"] as? JsonPrimitive ?: throw tokenError("TOKEN_MEDIA_INVALID")
            if (id.contentOrNull.isNullOrBlank() || id.booleanOrNull != null) throw tokenError("TOKEN_MEDIA_INVALID")
            val updated = required.data.toMutableMap(); updated["__challengeId"] = id
            updated.remove("__challengeIdExt")
            data["__challengeIdExt"]?.let { require(it is JsonPrimitive); updated["__challengeIdExt"] = it }
            challenge = TokenState.Challenge(JsonObject(updated), required.description,
                verificationKey = required.verificationKey, activation = required.activation, automaticContinuation = required.automaticContinuation)
            snapshot()
    }
    private fun motive() = if (pending?.action == Action.DISABLE) "tokenDesactivation" else "tokenActivation"
    /** Owner must first confirm the token has been unlinked at the bank; local deletion cannot unlink it. */
    suspend fun clearAfterBankReconciliation(confirmed: Boolean): TokenState = mutex.withLock {
        ensureSession()
        if (!confirmed) throw tokenError("TOKEN_RECONCILIATION_REQUIRED")
        val existing = runCatching { store.read() }.getOrNull()
        if (existing != null && !account.matches(existing.account)) throw tokenError("TOKEN_OWNER_MISMATCH")
        replace(existing, null)
        pending = null; challenge = null; proofUrl = null; proofDescription = null; TokenState.Empty
    }
    private fun replace(expected: TokenRecord?, replacement: TokenRecord?) {
        ensureSession()
        if (!store.compareAndSet(expected, replacement)) throw tokenError("TOKEN_STATE_CHANGED")
    }
    private fun pendingRecord(): TokenRecord {
        val value = ownedRecord()
        if (value.phase != TokenPhase.CHALLENGE || value.localId != pending?.recordId) throw tokenError("TOKEN_STATE_CHANGED")
        return value
    }
    private fun ownedRecord(): TokenRecord {
        val value = record() ?: throw tokenError("TOKEN_MISSING")
        if (!account.matches(value.account)) throw tokenError("TOKEN_OWNER_MISMATCH")
        return value
    }
    private suspend fun execute(call: Pending): TokenState {
        ensureSession(); pending = null; challenge = null; challengeContract = null
        val expected = ownedRecord()
        if (expected.localId != call.recordId) throw tokenError("TOKEN_STATE_CHANGED")
        // Any exception leaves the durable in-flight phase, never an automatically retryable request.
        val raw = callBank("POST", call.path, call.body, emptyList())
        ensureSession()
        if (!expected.sameRevision(ownedRecord())) throw tokenError("TOKEN_STATE_CHANGED")
        val envelope = raw as? JsonObject ?: throw tokenError("TOKEN_INVALID_RESPONSE")
        if (envelope.tokenText("Code") in setOf("SEC-0001", "SEC-0002", "SEC-0003")) {
            val data = envelope["Data"] as? JsonObject ?: throw tokenError("TOKEN_INVALID_RESPONSE")
            if (data.isEmpty()) throw tokenError("TOKEN_INVALID_RESPONSE")
            if (envelope.tokenText("Code") != "SEC-0003" && call.action == Action.DISABLE && matchesLocalToken(data) &&
                (call.body["challenge"] as? JsonObject)?.tokenText("__type") != "SII-TOTP") {
                val code = ownedRecord().parameters?.code(nowSeconds()) ?: throw tokenError("TOKEN_DATA_MISSING")
                val filled = JsonObject(data + mapOf("__answerChallengeId" to JsonPrimitive(code), "__answerChallengeIdExt" to JsonPrimitive(code)))
                return execute(Pending(call.action, call.path, JsonObject(call.body + ("challenge" to filled)), call.recordId))
            }
            val next = if (envelope.tokenText("Code") == "SEC-0003") TokenState.Challenge(data, envelope.tokenText("Message") ?: message(R.string.msg_bank_contract), contract = true, activation = call.action != Action.DISABLE)
                else TokenState.Challenge(data, envelope.tokenText("Message") ?: message(R.string.msg_complete_the_bank_validation), activation = call.action != Action.DISABLE,
                    automaticContinuation = (call.body["challenge"] as? JsonObject)?.containsKey("__answerChallengeId") != true)
            replace(expected, expected.withPhase(TokenPhase.CHALLENGE)); pending = call; challenge = next
            return next
        }
        val data = tokenData(raw)
        when (call.action) {
            Action.ENROLL -> {
                val parameters = try { TotpParameters.fromBank(data) } catch (_: Exception) { throw tokenError("TOKEN_PARAMETERS_UNSUPPORTED") }
                val id = (data["totpId"] as? JsonPrimitive)?.takeIf { it !is JsonNull && it.booleanOrNull == null && it.content.isNotBlank() && it.content.length <= 256 } ?: throw tokenError("TOKEN_ID_MISSING")
                val proof = (data["requiresLiveProof"] as? JsonPrimitive)?.booleanOrNull
                    ?: throw tokenError("TOKEN_PROOF_FLAG_MISSING")
                val next = TokenRecord(account, if (proof) TokenPhase.PROOF else TokenPhase.READY, parameters, id, expected.localId)
                // Save recovery data before opening a browser or submitting confirmation.
                replace(expected, next)
                if (proof) {
                    proofRecordId = next.localId
                    proofUrl = data.tokenText("liveProofLink")?.takeIf(::validProofUrl)
                    proofMayContinue = true
                    proofDescription = null
                    if (proofUrl == null) throw tokenError("TOKEN_LINK_INVALID")
                } else return confirmLocked()
            }
            Action.CONFIRM -> replace(expected, expected.withPhase(TokenPhase.ACTIVE))
            Action.DISABLE -> replace(expected, null)
        }
        return snapshot()
    }
    private companion object { const val API = BankProtocol.API }
}

internal const val PROOF_PATH = BankProtocol.API + "live-proof/oneSpan/checkLiveProofStatus"
internal val SUPPORTED_CHALLENGES = setOf("SMS", "PIN", "SOFT_TOKEN", "CHALLENGE-SOFT_TOKEN", "SOFT-TOKEN-AGILISA", "SYMANTEC-TOKEN",
    "CHALLENGE-TOKEN", "SOFT-TOKEN-SBANKING", "SYMANTEC-SOFT-TOKEN", "SII-TOTP", "QUESTIONS", "CHALLENGE-QUESTIONS", "CHALLENGE-QUESTIONS-PLUS-TOKEN")
internal fun JsonObject.tokenText(key: String) = (get(key) as? JsonPrimitive)?.contentOrNull
internal fun tokenError(code: String) = BankApiException(code, message(R.string.nt_request_failed))
internal fun tokenData(raw: JsonElement): JsonObject {
    val envelope = raw as? JsonObject ?: throw tokenError("TOKEN_INVALID_RESPONSE")
    if (!envelope.containsKey("Code") && !envelope.containsKey("Success")) return envelope
    val code = envelope.tokenText("Code")
    if (code !in setOf("0000", "0") && !(code == null && (envelope["Success"] as? JsonPrimitive)?.booleanOrNull == true)) throw tokenError("TOKEN_REJECTED")
    return when (val data = envelope["Data"]) { null, JsonNull -> JsonObject(emptyMap()); is JsonObject -> data; else -> throw tokenError("TOKEN_INVALID_RESPONSE") }
}
internal fun proofData(raw: JsonElement): JsonObject {
    val envelope = raw as? JsonObject ?: throw tokenError("TOKEN_INVALID_RESPONSE")
    return if (envelope.tokenText("Code") in setOf("200", "500", "501", "502", "204")) envelope else tokenData(raw)
}
internal fun validProofUrl(value: String): Boolean = runCatching {
    val uri = URI(value)
    value.length <= 8192 && uri.scheme == "https" && uri.userInfo == null && uri.fragment == null && uri.port in setOf(-1, 443) &&
        uri.host != null && uri.host.contains('.') && !uri.host.endsWith(".local") && !uri.host.matches(Regex("[0-9.]+")) && !uri.host.contains(':')
}.getOrDefault(false)
