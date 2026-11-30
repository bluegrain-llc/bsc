package com.santacruz.modern.network

import com.santacruz.modern.R
import com.santacruz.modern.security.TokenAccount
import com.santacruz.modern.security.TokenPhase
import com.santacruz.modern.i18n.*
import com.santacruz.modern.data.Account
import com.santacruz.modern.data.Currency
import com.santacruz.modern.data.Transaction
import com.santacruz.modern.data.TransactionKind
import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeFormatterBuilder
import java.time.format.DateTimeParseException
import java.time.format.ResolverStyle
import java.time.ZoneId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.*

class BankApiException(
    val code: String,
    override val displayMessage: CharSequence,
    val httpStatus: Int? = null,
    val requestMayHaveBeenSent: Boolean = false,
) : Exception(displayMessage.toString()), MessageFailure

data class DeviceIdentity(
    val id: String,
    val model: String,
    val manufacturer: String,
    val osVersion: String,
    val applicationVersion: String = "2.0.11",
)

/** Submission policy follows the originating request, not the displayed challenge mechanism. */
enum class VerificationPurpose { LOGIN, TOKEN_ACTIVATION, EXPLICIT }

sealed interface LoginResult {
    data class SetupRequired(val password: Boolean) : LoginResult
    data class Authenticated(val metadata: JsonObject) : LoginResult {
        override fun toString() = "Authenticated([redacted])"
    }
    data class Challenge(
        val code: String,
        val description: CharSequence,
        val contract: Boolean,
        val type: String? = null,
        val prompt: String? = null,
        val tokenPrompt: String? = null,
        val metadata: BankChallengeMetadata? = null,
        val verificationKey: String = java.util.UUID.randomUUID().toString(),
        val receivedSinceMillis: Long = System.currentTimeMillis(),
        val automaticContinuation: Boolean = true,
        val verificationPurpose: VerificationPurpose = VerificationPurpose.LOGIN,
    ) : LoginResult {
        override fun toString() = "Challenge($code, $type, [redacted])"
    }
    data class DevicePending(
        val description: CharSequence,
        val enrollmentAvailable: Boolean = false,
        val restartLogin: Boolean = false,
    ) : LoginResult
}

data class BankChallengeMetadata(
    val type: String,
    val questionPrompt: String?,
    val tokenPrompt: String?,
    val combined: Boolean,
    val supported: Boolean,
) {
    override fun toString() = "BankChallengeMetadata($type, combined=$combined, supported=$supported, [redacted])"
}

data class BankTransactions(val transactions: List<Transaction>, val maxResults: Int)
data class BankFaq(val question: String, val answerHtml: String, val group: String)
/** A selectable bank method; TOKEN is manual entry and never a delivery request. */
data class BankTokenMedium(val shortName: String, val label: String, val supported: Boolean = true) {
    override fun toString() = "BankTokenMedium($shortName, [redacted])"
}

/** Bank response bound to the local revision that existed before this login began. */
internal class TokenLoginEnrollment(val enrolled: Boolean?, val marker: Pair<String, TokenPhase>?) {
    override fun toString() = "TokenLoginEnrollment([redacted])"
}

/** Compatible mobile protocol. User password/session are memory-only and never logged. */
class MobileBankClient(
    private val configuration: ClientSigningConfiguration,
    private val device: DeviceIdentity,
    private val transport: BankTransport = HttpsBankTransport(),
    private val monotonicMillis: () -> Long = { System.nanoTime() / 1_000_000L },
    private val tokenCode: (username: String, customerId: String?, deviceId: String) -> String? = { _, _, _ -> null },
    private val tokenRecoveryMarker: () -> Pair<String, TokenPhase>? = { null },
    private val onTokenRequestDiagnostic: (String) -> Unit = {},
) {
    private enum class PendingKind { LOGIN, ENROLLMENT, SETUP }
    private data class PendingOperation(val kind: PendingKind, val path: String, val body: JsonObject, val startedAtMillis: Long = System.currentTimeMillis())

    private val mutex = Mutex()
    // clearSession may run while a suspended transport owns mutex. All commits also
    // hold this monitor so an old response cannot restore a closed session.
    private val stateLock = Any()
    private var generation = 0L
    private var anonymousToken: String? = null
    private var anonymousLastUse: Long? = null
    private var anonymousTimeout = DEFAULT_TIMEOUT
    private var privateToken: String? = null
    private var pendingToken: String? = null
    private var tokenUsername: String? = null
    private var tokenCustomerId: String? = null
    private var tokenPersonal = true
    private var tokenMarkerAtLogin: Pair<String, TokenPhase>? = null
    private var tokenLoginEnrollment: TokenLoginEnrollment? = null
    private var trustedDevice = false
    private var accountTypes = emptyMap<String, String>()
    private var statementAccounts = emptyMap<String, Set<Currency>>()
    private var offeredStatements = emptyMap<String, List<BankStatementPeriod>>()
    private var lastInteraction: Long? = null
    private var sessionTimeout = DEFAULT_TIMEOUT
    private var pendingOperation: PendingOperation? = null
    private var challengeData: JsonObject? = null
    private var pendingCode: String? = null
    private var pendingContractTerms: String? = null
    private var loginSetup: LoginResult.SetupRequired? = null
    private var setupQuestions = emptyList<JsonElement>()
    private var approvalData: JsonObject? = null
    private var devicePending: LoginResult.DevicePending? = null
    private var mfaContext = JsonObject(emptyMap())
    private var deliveryMedia = emptyMap<String, JsonObject>()

    /** Monetary services retain raw envelopes; they own their explicit challenge/review flow. */
    internal suspend fun businessRequest(
        method: String,
        path: String,
        body: JsonObject? = null,
        parameters: List<Pair<String, String>> = emptyList(),
    ): JsonElement {
        var responseReceived = false
        try {
            return operation { current ->
                val raw = request(current, method, path, body, parameters, requirePrivateSession(current))
                responseReceived = true
                val code = (raw as? JsonObject)?.text("Code")
                if (code !in CHALLENGES) validated(raw)
                raw
            }
        } catch (error: BankApiException) {
            val submit = method == "POST" && path in setOf(BankProtocol.API + "payments/submitTransaction", BankProtocol.API + "cab/changeCreditCardControl")
            if (submit && responseReceived && error.code in setOf("SESSION_CLOSED", "SESSION_EXPIRED")) {
                throw BankApiException(error.code, error.displayMessage ?: message(R.string.msg_the_session_was_closed), error.httpStatus, true)
            }
            throw error
        }
    }

    /** Presentation hint only; tokenAccount and bank requests enforce eligibility and expiry. */
    internal fun hasTrustedSession(): Boolean = synchronized(stateLock) { privateToken != null && trustedDevice }

    /** These identities are available only after bank authentication and device approval. */
    fun tokenAccount(): TokenAccount = synchronized(stateLock) {
        checkPendingSession()
        if (privateToken == null || !trustedDevice || !tokenPersonal) throw tokenError("TOKEN_LOGIN_REQUIRED")
        TokenAccount(tokenUsername ?: throw tokenError("TOKEN_OWNER_MISSING"),
            tokenCustomerId ?: throw tokenError("TOKEN_OWNER_MISSING"), device.id)
    }
    /** Local receipt exports require a trusted bank session, independent of Token BSC eligibility. */
    fun receiptSession(): Long = synchronized(stateLock) { requirePrivateSession(generation); generation }

    fun tokenSession(): Long = synchronized(stateLock) { tokenAccount(); generation }

    internal fun tokenEnrollmentFromLogin(): TokenLoginEnrollment? = synchronized(stateLock) {
        tokenAccount()
        tokenLoginEnrollment
    }

    internal fun tokenRequester(): suspend (String, String, JsonObject?, List<Pair<String, String>>) -> JsonElement {
        val expected = tokenSession()
        return { method, path, body, parameters ->
            operation { current ->
                if (current != expected) throw tokenError("TOKEN_SESSION_CHANGED")
                // Token management owns its durable mutation and one-answer replay budget.
                val raw = request(current, method, path, body, parameters, requirePrivateSession(current), allowLocalToken = false)
                val code = (raw as? JsonObject)?.text("Code")
                val proofStatus = path == PROOF_PATH && code in setOf("200", "500", "501", "502", "204")
                if (!proofStatus && code !in CHALLENGES) validated(raw)
                raw
            }
        }
    }

    suspend fun faqs(): List<BankFaq> = operation { current ->
        ensureAnonymous(current)
        val token = state(current) { anonymousToken }
        val data = success(request(current, "GET", BankProtocol.API + "home/getFAQ", token = token)).obj()
        (data["faqs"] as? JsonArray ?: throw malformed()).map { entry ->
            val row = entry.obj()
            BankFaq(row.text("question") ?: "", row.text("answer") ?: "", row.text("groupName") ?: "")
        }
    }

    suspend fun login(userName: String, password: String): LoginResult {
        require(userName.isNotBlank() && password.isNotEmpty())
        return operation(reset = true, clearOnFailure = true) { current ->
            val marker = try { tokenRecoveryMarker() }
                catch (cancelled: CancellationException) { throw cancelled }
                catch (_: Exception) { null }
            state(current) { tokenUsername = userName; tokenMarkerAtLogin = marker }
            ensureAnonymous(current)
            val body = buildJsonObject {
                put("AppId", configuration.appId)
                put("Password", password)
                put("deviceID", device.id)
                put("deviceModel", device.model)
                put("applicationVersion", device.applicationVersion)
                put("deviceType", "${device.manufacturer}-${device.model}")
                put("OSVersion", device.osVersion)
                put("phoneNumber", "")
                put("latitude", "")
                put("longitude", "")
                put("UserName", userName)
            }
            val pending = PendingOperation(PendingKind.LOGIN, LOGIN_PATH, body)
            state(current) { pendingOperation = pending }
            interpret(current, pending, request(current, "POST", pending.path, body, token = state(current) { anonymousToken }))
        }
    }

    private suspend fun ensureAnonymous(current: Long) {
        val existing = state(current) {
            val lastUse = anonymousLastUse
            if (lastUse != null && expired(lastUse, anonymousTimeout)) {
                anonymousToken = null
                anonymousLastUse = null
            }
            anonymousToken
        }
        if (existing != null) return
        val anonymous = request(current, "POST", "/auth/api/auth/initAnonymous", buildJsonObject {
            put("AppId", configuration.appId)
            put("UserName", "Anonymous")
            put("DeviceModel", device.model)
            put("DeviceID", device.id)
            put("DeviceType", "${device.manufacturer}-${device.model}")
        })
        val data = success(anonymous).obj()
        val token = data.sessionToken()
            ?: throw BankApiException("INVALID_SESSION", message(R.string.msg_the_bank_did_not_return_a_valid_public_session))
        val timeout = timeoutMillis(data)
        state(current) {
            anonymousToken = token
            anonymousTimeout = timeout
            anonymousLastUse = monotonicMillis()
        }
    }

    suspend fun answerChallenge(answer: String, acceptedContract: Boolean = false): LoginResult =
        answerChallengeValues(answer, null, acceptedContract)

    /** Combined bank challenge: question answer and OTP occupy different protocol fields. */
    suspend fun answerChallenge(questionAnswer: String, tokenAnswer: String): LoginResult =
        answerChallengeValues(questionAnswer, tokenAnswer, acceptedContract = false)

    /** SEC-0003 uses the original client's wallet contract service with the pending session. */
    suspend fun loginContractTerms(): String = operation { current ->
        val token = state(current) {
            checkPendingSession()
            if (pendingCode != "SEC-0003" || pendingOperation == null) throw BankApiException("NO_CONTRACT", message(R.string.msg_there_is_no_pending_banking_contract))
            pendingToken ?: anonymousToken
        }
        val terms = success(request(current, "GET", BankProtocol.API + "digitalWallet/GetContract", token = token)).obj().text("Contract")
            ?.takeIf { it.replace(Regex("<[^>]*>"), " ").replace("&nbsp;", " ").isNotBlank() }
            ?: throw BankApiException("INVALID_CONTRACT", message(R.string.msg_could_not_obtain_terms_from_bank))
        state(current) { pendingContractTerms = terms }
        terms
    }

    suspend fun acceptLoginContract(): LoginResult = operation(clearOnFailure = true) { current ->
        val (original, challenge, token) = state(current) {
            checkPendingSession()
            if (pendingCode != "SEC-0003" || pendingContractTerms.isNullOrBlank()) throw BankApiException("CONTRACT_REQUIRED", message(R.string.msg_read_the_terms_sent_by_the_bank_before_accepting))
            Triple(pendingOperation ?: throw malformed(), challengeData ?: throw malformed(), pendingToken ?: anonymousToken)
        }
        // A failed or uncertain signature closes this pending login, preventing automatic replay.
        success(request(current, "POST", BankProtocol.API + "digitalWallet/RecordSignedContract", JsonObject(emptyMap()), token = token))
        val replay = original.copy(body = JsonObject(original.body + ("challenge" to challenge)))
        state(current) { pendingContractTerms = null; pendingOperation = replay }
        if (original.kind == PendingKind.SETUP) executeLoginSetup(current, replay)
        else interpret(current, replay, request(current, "POST", replay.path, replay.body, token = token))
    }

    suspend fun loginSecurityQuestions(): List<JsonElement> = operation { current ->
        val token = state(current) {
            checkPendingSession()
            if (loginSetup?.password != false) throw malformed()
            pendingToken ?: throw malformed()
        }
        val questions = success(request(current, "GET", "/auth/api/auth/ListSecurityQuestionsTemplate", token = token)) as? JsonArray ?: throw malformed()
        if (questions.size < 5 || questions.any { securityQuestionLabel(it).isNullOrBlank() } || questions.distinct().size != questions.size) throw malformed()
        state(current) { setupQuestions = questions.toList() }
        questions.toList()
    }

    suspend fun changeRequiredPassword(old: String, new: String): LoginResult = operation(clearOnFailure = true) { current ->
        state(current) {
            checkPendingSession()
            if (loginSetup?.password != true || old.isBlank() || new.isBlank() || old == new || old.length > 512 || new.length > 512) throw BankApiException("INVALID_PASSWORD", message(R.string.ls_password_help))
        }
        submitLoginSetup(current, "/auth/api/auth/changepassword", buildJsonObject {
            put("OldPassword", old); put("NewPassword", new); put("PasswordHint", "")
        })
    }

    suspend fun saveRequiredQuestions(answers: List<Pair<JsonElement, String>>): LoginResult = operation(clearOnFailure = true) { current ->
        state(current) {
            checkPendingSession()
            if (loginSetup?.password != false || answers.size != 5 || answers.map { it.first }.distinct().size != 5 ||
                answers.any { it.first !in setupQuestions || it.second.isBlank() || it.second.length > 100 }) throw BankApiException("INVALID_QUESTIONS", message(R.string.ls_questions_help))
        }
        submitLoginSetup(current, "/auth/api/auth/RegisterProfileSecurityQuestions", buildJsonObject {
            put("SecurityQuestions", JsonArray(answers.map { (question, answer) -> buildJsonObject { put("Question", question); put("Answer", answer) } }))
        })
    }

    private suspend fun submitLoginSetup(current: Long, path: String, body: JsonObject): LoginResult {
        val pending = PendingOperation(PendingKind.SETUP, path, body)
        state(current) { pendingOperation = pending; loginSetup = null; setupQuestions = emptyList() }
        return executeLoginSetup(current, pending)
    }

    private suspend fun executeLoginSetup(current: Long, pending: PendingOperation): LoginResult {
        val token = state(current) { pendingToken ?: throw malformed() }
        return try { interpret(current, pending, request(current, "POST", pending.path, pending.body, token = token)) }
        catch (cancelled: CancellationException) { throw cancelled }
        catch (failure: Exception) {
            closeIfCurrent(current)
            if (failure !is BankApiException || failure.requestMayHaveBeenSent || failure.code in setOf("INVALID_RESPONSE", "SESSION_CLOSED", "SESSION_EXPIRED") || failure.httpStatus?.let { it >= 500 || it == 408 } == true)
                throw BankApiException("SETUP_UNKNOWN", message(R.string.ls_unknown), requestMayHaveBeenSent = true)
            throw BankApiException("SETUP_REJECTED", failure.displayMessage, failure.httpStatus)
        }
    }

    private suspend fun answerChallengeValues(
        primaryAnswer: String,
        tokenAnswer: String?,
        acceptedContract: Boolean,
    ): LoginResult = operation(clearOnCancellation = true) { current ->
        val (pending, challenge, code) = state(current) {
            checkPendingSession()
            Triple(pendingOperation, challengeData, pendingCode)
        }
        val original = pending ?: throw BankApiException("NO_CHALLENGE", message(R.string.msg_log_in_again))
        val data = challenge ?: throw BankApiException("NO_CHALLENGE", message(R.string.msg_there_is_no_pending_validation))
        if (code == "SEC-0003") {
            // A boolean cannot replace fetching, reading and recording the bank's contract.
            throw BankApiException(if (acceptedContract) "CONTRACT_UNSUPPORTED" else "CONTRACT_REQUIRED",
                message(R.string.msg_read_the_terms_sent_by_the_bank_before_accepting))
        }
        val type = data.text("__type")
        val combined = type == COMBINED_CHALLENGE
        if (!combined && type !in SINGLE_ANSWER_CHALLENGES) {
            throw BankApiException("CHALLENGE_UNSUPPORTED", message(R.string.msg_this_validation_requires_the_bank_s_official_channel))
        }
        val answerLimit = if (combined) 100 else 512
        if (primaryAnswer.isBlank() || primaryAnswer.length > answerLimit) {
            throw BankApiException("ANSWER_REQUIRED", message(R.string.msg_write_the_response_requested_by_the_bank))
        }
        if (combined && tokenAnswer == null) {
            throw BankApiException("COMBINED_ANSWER_REQUIRED", message(R.string.msg_write_the_security_response_and_the_code_separately))
        }
        if (combined && !tokenAnswer!!.matches(Regex("[0-9]{1,6}"))) {
            throw BankApiException("TOKEN_REQUIRED", message(R.string.msg_write_the_code_requested_by_the_bank_up_to))
        }
        if (!combined && tokenAnswer != null) {
            throw BankApiException("CHALLENGE_TYPE_MISMATCH", message(R.string.msg_the_bank_did_not_request_a_combined_validation))
        }
        val filled = JsonObject(data + mapOf(
            "__answerChallengeId" to JsonPrimitive(primaryAnswer),
            "__answerChallengeIdExt" to JsonPrimitive(if (combined) tokenAnswer!! else primaryAnswer),
        ))
        val replay = original.copy(body = JsonObject(original.body + ("challenge" to filled)))
        state(current) { pendingOperation = replay }
        if (original.kind == PendingKind.SETUP) executeLoginSetup(current, replay)
        else interpret(current, replay, request(current, "POST", replay.path, replay.body,
            token = state(current) { pendingToken ?: anonymousToken }))
    }

    /** Reads bank-offered verification methods, including manually entered tokens. */
    suspend fun supportedMedia(): List<BankTokenMedium> = operation { current ->
        // No setup-specific delivery motive has been established. Keep explicit bank challenges/manual codes.
        if (state(current) { pendingOperation?.kind == PendingKind.SETUP }) return@operation emptyList()
        val (challenge, context, token) = state(current) {
            checkPendingSession()
            val pending = challengeData ?: throw BankApiException("NO_CHALLENGE", message(R.string.msg_there_is_no_pending_validation))
            if (pendingOperation == null) throw BankApiException("NO_CHALLENGE", message(R.string.msg_log_in_again))
            Triple(pending, mfaContext, pendingToken)
        }
        val type = challenge.text("__type")
        if ((type != COMBINED_CHALLENGE && type !in SINGLE_ANSWER_CHALLENGES) ||
            type in setOf("QUESTIONS", "CHALLENGE-QUESTIONS", "SII-TOTP") ||
            state(current) { pendingCode == "SEC-0003" } || context["ShowTokenMediaOption"].bankBoolean() == false) {
            state(current) { deliveryMedia = emptyMap() }
            return@operation emptyList()
        }
        val embedded = context["Medias"] as? JsonArray
        val secure = context["isDeviceSecure"].bankBoolean()
        val medias = if (secure != true && embedded != null) embedded else {
            val provisional = token ?: throw BankApiException("TOKEN_MEDIA_UNAVAILABLE", message(R.string.msg_token_delivery_unavailable))
            val data = success(request(current, "GET", BankProtocol.API + "customer/GetCustomerAllowedMedias",
                parameters = listOf("motive" to "login"), token = provisional)).obj()
            data["Medias"] as? JsonArray ?: throw malformed()
        }
        val offered = linkedMapOf<String, JsonObject>()
        for (element in medias) {
            val row = element.obj()
            val name = row.text("ShortName")?.takeIf(String::isNotBlank) ?: throw malformed()
            if (offered.put(name, row) != null) throw malformed()
        }
        state(current) { deliveryMedia = offered }
        offered.values.map(::medium)
    }

    /** Bank-offered delivery only; the UI may reuse the owner's saved channel choice. */
    suspend fun requestToken(selected: BankTokenMedium): Unit = operation(clearOnFailure = true) { current ->
        if (selected.shortName == "TOKEN") throw BankApiException("TOKEN_MEDIA_UNSUPPORTED", message(R.string.token_bsc_code_help))
        val (challenge, context, offered) = state(current) {
            checkPendingSession()
            val pending = challengeData ?: throw BankApiException("NO_CHALLENGE", message(R.string.msg_there_is_no_pending_validation))
            if (pendingOperation == null || pendingCode == "SEC-0003") throw BankApiException("NO_CHALLENGE", message(R.string.msg_log_in_again))
            if (pendingOperation?.kind == PendingKind.SETUP) throw BankApiException("TOKEN_MEDIA_UNSUPPORTED", message(R.string.msg_this_validation_requires_the_bank_s_official_channel))
            Triple(pending, mfaContext, deliveryMedia[selected.shortName])
        }
        val row = offered ?: throw BankApiException("INVALID_TOKEN_MEDIA", message(R.string.msg_select_a_method_offered_by_the_bank))
        val allowed = medium(row)
        if (allowed != selected || !allowed.supported) {
            throw BankApiException("TOKEN_MEDIA_UNSUPPORTED", message(R.string.msg_this_method_requires_selecting_a_contact_on_the_bank))
        }
        val provisional = state(current) { pendingToken }
            ?: throw BankApiException("TOKEN_MEDIA_UNAVAILABLE", message(R.string.msg_the_bank_has_not_enabled_sending_codes_in_this))
        val mechanism = challenge.text("__type")?.takeIf(String::isNotBlank) ?: throw malformed()
        // The original remains in login UI during enrollment. Untrusted auth changes its
        // request motive to NEW_DEVICE; other login challenges use the literal login state.
        val motive = if (context["isDeviceSecure"].bankBoolean() == false) "NEW_DEVICE" else "login"
        val body = buildJsonObject {
            put("mechanismType", mechanism)
            put("media", allowed.shortName)
            put("mobileId", 0)
            put("contactInfo", "")
            put("contactInfoValue", "")
            put("motive", motive)
        }
        val data = success(request(current, "POST", BankProtocol.API + "device/askToken", body, token = provisional)).obj()
        val id = data["__challengeId"] as? JsonPrimitive ?: throw malformed()
        if (id.contentOrNull.isNullOrBlank() || (!id.isString && id.booleanOrNull != null)) throw malformed()
        val updated = challenge.toMutableMap()
        updated["__challengeId"] = id
        if (data.containsKey("__challengeIdExt")) {
            val extra = data["__challengeIdExt"]!!
            if (extra !is JsonPrimitive || (extra !is JsonNull && !extra.isString && extra.booleanOrNull != null)) throw malformed()
            updated["__challengeIdExt"] = extra
        } else {
            // Original assigns undefined, so JSON.stringify omits the old extension ID.
            updated.remove("__challengeIdExt")
        }
        state(current) { challengeData = JsonObject(updated) }
    }

    private fun medium(row: JsonObject): BankTokenMedium {
        val name = row.text("ShortName")?.takeIf(String::isNotBlank) ?: throw malformed()
        val contacts = row["ContactInfos"] as? JsonArray
        return BankTokenMedium(name, row.text("Label")?.takeIf(String::isNotBlank) ?: name,
            supported = name == "TOKEN" || (contacts != null && contacts.isEmpty()))
    }

    /** Device binding is invoked only by a visible, explicit enrollment action. */
    suspend fun enrollDevice(): LoginResult = operation(clearOnFailure = true) { current ->
        val token = state(current) {
            checkPendingSession()
            if (devicePending?.enrollmentAvailable != true || pendingToken == null) {
                throw BankApiException("ENROLLMENT_UNAVAILABLE", message(R.string.msg_the_bank_has_not_enabled_registration_for_this_device))
            }
            pendingToken
        }
        val body = buildJsonObject {
            put("languaje", "es-do") // Original bank payload misspells this field.
            put("deviceID", device.id)
            put("enrollmentToken", "")
            put("phoneNumber", "")
            put("deviceModel", device.model)
            put("applicationVersion", device.applicationVersion)
            put("deviceType", "${device.manufacturer}-${device.model}")
            put("OSVersion", device.osVersion)
        }
        val pending = PendingOperation(PendingKind.ENROLLMENT, BankProtocol.API + "device/enrollment", body)
        state(current) { pendingOperation = pending }
        interpret(current, pending, request(current, "POST", pending.path, body, token = token))
    }

    /** Explicit poll only when a successful login is waiting for the bank's approval. */
    suspend fun checkDeviceApproval(): LoginResult = operation(clearOnFailure = true) { current ->
        val (stored, token, pending) = state(current) {
            checkPendingSession()
            Triple(approvalData, pendingToken, devicePending)
        }
        if (stored == null) {
            return@operation pending ?: throw BankApiException("NO_LOGIN", message(R.string.msg_log_in_again))
        }
        val response = request(current, "POST", "/auth/api/auth/checkInsecureLogin", token = token)
        val data = success(response).obj()
        val approvalStatus = data.text("Status") ?: throw malformed()
        if (approvalStatus == "TRUE") {
            // Original resumes the successful login metadata instead of resending the password.
            finishLogin(current, stored, approvalConfirmed = true)
        } else LoginResult.DevicePending(data.text("Message")
            ?: message(R.string.msg_confirm_access_from_your_registered_device))
    }

    suspend fun accounts(): List<Account> = accountProducts().map { it.account }

    suspend fun accountProducts(): List<LiveAccountProduct> = operation { current ->
        val token = requirePrivateSession(current)
        val data = success(request(current, "GET", BankProtocol.API + "summary/summary/accounts", token = token))
        val array = data as? JsonArray ?: throw malformed()
        val products = array.map { element ->
            val row = element.obj()
            val number = row.text("accountNumber")?.takeIf(String::isNotBlank) ?: throw malformed()
            val currency = currency(row.text("accountCurrency") ?: throw malformed())
            val balance = minor(row["availableBalance"] ?: row["currentBalance"] ?: throw malformed())
            LiveAccountProduct(Account(number, row.text("alias")?.takeIf(String::isNotBlank)
                ?: row.text("productName") ?: "Cuenta", number, currency, balance), row)
        }
        state(current) {
            accountTypes = products.associate { it.account.number to (it.raw.text("accountType") ?: "") }
            statementAccounts = products.groupBy { it.account.number }.filterValues { rows -> rows.map { it.raw.text("accountType") }.distinct().size == 1 }.mapValues { (_, rows) -> rows.map { it.account.currency }.toSet() }
            offeredStatements = emptyMap()
        }
        products
    }

    suspend fun transactions(account: Account, page: Int = 0, recordsPerPage: Int = 30): BankTransactions = operation { current ->
        require(page >= 0 && recordsPerPage in 1..100)
        val token = requirePrivateSession(current)
        val zone = ZoneId.of("America/Santo_Domingo")
        val now = LocalDate.now(zone)
        val instantFormat = DateTimeFormatterBuilder().appendInstant(3).toFormatter()
        val start = instantFormat.format(now.minusDays(30).atStartOfDay(zone).toInstant())
        val end = instantFormat.format(now.plusDays(1).atStartOfDay(zone).toInstant().minusMillis(1))
        val isCreditCard = state(current) { accountTypes[account.number] == "CREDITCARD" }
        val parameters = listOf(
            "accountNumber" to account.number,
            "recordsPerPage" to recordsPerPage.toString(),
            "pageNumber" to page.toString(),
            "startDate" to start,
            "endDate" to end,
        ) + if (isCreditCard) listOf("isPostDueTrans" to "false") else emptyList()
        val route = if (isCreditCard) "getRecentTransactions" else "searchTransactions"
        val data = success(request(current, "GET", BankProtocol.API + "account/$route", parameters = parameters, token = token)).obj()
        val transactions = (data["transactions"] as? JsonArray ?: throw malformed()).mapIndexed { index, element ->
            val row = element.obj()
            val amount = minor(row["amount"] ?: throw malformed()).absExact()
            val type = row.text("type")
            if (type !in setOf("DEBIT", "CREDIT")) throw malformed()
            val debit = type == "DEBIT"
            val reference = row.text("referenceNumber") ?: ""
            val date = row.text("postedDate") ?: row.text("effectiveDate") ?: ""
            Transaction("${account.id}:$page:$index:$reference", account.id,
                row.text("description") ?: "Movimiento", date,
                if (debit) -amount else amount,
                if (debit) TransactionKind.TRANSFER else TransactionKind.CREDIT,
                parseDate(date), reference)
        }
        val count = (data["maxResults"] as? JsonPrimitive)?.intOrNull ?: transactions.size
        if (count < 0) throw malformed()
        BankTransactions(transactions, count)
    }

    suspend fun statementPeriods(account: Account): List<BankStatementPeriod> = operation { current ->
        val token = requirePrivateSession(current)
        val type = state(current) {
            requireStatementAccount(account)
            offeredStatements = offeredStatements - account.number
            accountTypes.getValue(account.number)
        }
        val route = if (type == "CREDITCARD") "getCreditCardStatementDates" else "getStatementDates"
        val raw = success(request(current, "GET", BankProtocol.API + "account/$route",
            parameters = listOf("accountNumber" to account.number), token = token))
        val periods = com.santacruz.modern.network.statementPeriods(raw)
        state(current) { offeredStatements = offeredStatements + (account.number to periods) }
        periods
    }

    /** No arbitrary account identifiers or dates can reach the binary download endpoint. */
    fun validateStatement(account: Account, period: BankStatementPeriod) = synchronized(stateLock) {
        requirePrivateSession(generation)
        requireStatementAccount(account)
        if (!period.downloadable || offeredStatements[account.number]?.any { it === period } != true) {
            throw BankApiException("STATEMENT_EXPIRED", message(R.string.st_refresh_required))
        }
    }
    private fun requireStatementAccount(account: Account) {
        if (accountTypes[account.number] !in STATEMENT_ACCOUNT_TYPES || statementAccounts[account.number]?.contains(account.currency) != true) {
            throw BankApiException("STATEMENT_ACCOUNT_UNAVAILABLE", message(R.string.st_account_unavailable))
        }
    }

    suspend fun statementPdf(account: Account, period: BankStatementPeriod): ByteArray = operation { current ->
        validateStatement(account, period)
        val token = requirePrivateSession(current)
        val parameters = listOf("accountNumber" to account.number, "startDate" to period.start.toString(), "endDate" to period.end.toString())
        val url = BankProtocol.url(STATEMENT_DOWNLOAD_PATH, parameters)
        val headers = linkedMapOf("language" to "es-do", "deviceID" to device.id,
            "Authorization" to BankProtocol.authorization(configuration, device.id, "GET", url, null), "X-SII-Authorization" to token)
        state(current) { lastInteraction = monotonicMillis() }
        val response = transport.execute(BankRequest("GET", url, headers = headers, responseType = BankResponseType.PDF))
        val bytes = response.bytes ?: response.body.toByteArray(Charsets.UTF_8)
        try {
            currentCoroutineContext().ensureActive()
            state(current) { validateStatement(account, period) }
            if (response.status == 401 || response.status == 403) {
                closeIfCurrent(current)
                throw BankApiException("SESSION_EXPIRED", message(R.string.msg_the_bank_session_expired_sign_in_again), response.status)
            }
            if (response.status in 300..399) throw BankApiException("REDIRECT", message(R.string.msg_the_bank_redirected_the_connection_use_bsc_online), response.status)
            if (bytes.size > MAX_STATEMENT_PDF_BYTES) throw statementError()
            // A JSON error/extra challenge is never saved or shared as a PDF.
            val first = bytes.firstOrNull { it.toInt().toChar() !in " \r\n\t" }
            if (first == '{'.code.toByte()) {
                val envelope = runCatching { BankProtocol.json.parseToJsonElement(bytes.toString(Charsets.UTF_8)) as? JsonObject }.getOrNull()
                if (envelope != null) validated(envelope)
                throw statementError()
            }
            if (response.status !in 200..299) throw BankApiException("HTTP_${response.status}", message(R.string.st_download_failed), response.status)
            requireStatementPdf(bytes, response.contentType)
            bytes.copyOf()
        } finally { bytes.fill(0) }
    }

    /** Revokes the captured bank session once, without waiting for another in-flight operation. */
    suspend fun signOut() {
        val (token, current) = synchronized(stateLock) {
            val captured = privateToken ?: pendingToken
            clearState() // Local credentials disappear before any network work.
            captured to generation
        }
        try {
            if (token != null) revokeToken(token)
        } finally {
            // Do not wipe a newer login if the owner restarted while revocation was in flight.
            closeIfCurrent(current)
        }
    }

    private suspend fun revokeToken(token: String) {
        val path = BankProtocol.API + "home/signOut"
        val url = BankProtocol.url(path)
        val headers = linkedMapOf("language" to "es-do", "deviceID" to device.id,
            "Authorization" to BankProtocol.authorization(configuration, device.id, "POST", url, null),
            "X-SII-Authorization" to token)
        val response = withTimeout(5_000) {
            transport.execute(BankRequest("POST", url, headers = headers, timeoutMillis = 5_000))
        }
        if (response.status !in 200..299) {
            throw BankApiException("SIGN_OUT_UNCONFIRMED", message(R.string.msg_the_local_session_was_closed_we_could_not_confirm), response.status)
        }
        if (response.body.isNotBlank()) {
            val body = try { BankProtocol.json.parseToJsonElement(response.body) }
                catch (_: IllegalArgumentException) {
                    throw BankApiException("SIGN_OUT_UNCONFIRMED", message(R.string.msg_the_local_session_was_closed_the_bank_returned_an), response.status)
                }
            // A void logout can return JSON null instead of an empty HTTP body.
            // Explicit failure envelopes still need normal validation.
            if (body !is JsonNull) validated(body)
        }
    }

    fun clearSession() = synchronized(stateLock) { clearState() }

    private fun clearState() {
        generation++
        anonymousToken = null
        anonymousLastUse = null
        privateToken = null
        pendingToken = null
        trustedDevice = false
        accountTypes = emptyMap()
        statementAccounts = emptyMap(); offeredStatements = emptyMap()
        lastInteraction = null
        sessionTimeout = DEFAULT_TIMEOUT
        pendingOperation = null
        challengeData = null
        pendingCode = null
        pendingContractTerms = null
        loginSetup = null; setupQuestions = emptyList()
        approvalData = null
        devicePending = null
        mfaContext = JsonObject(emptyMap())
        deliveryMedia = emptyMap()
        tokenUsername = null; tokenCustomerId = null; tokenPersonal = true
        tokenMarkerAtLogin = null; tokenLoginEnrollment = null
    }

    private suspend fun <T> operation(
        reset: Boolean = false,
        clearOnFailure: Boolean = false,
        clearOnCancellation: Boolean = clearOnFailure || reset,
        block: suspend (Long) -> T,
    ): T = mutex.withLock {
        if (reset) clearSession()
        val current = synchronized(stateLock) { generation }
        try {
            val result = block(current)
            state(current) { }
            result
        } catch (cancelled: CancellationException) {
            if (clearOnCancellation) closeIfCurrent(current)
            throw cancelled
        } catch (error: Exception) {
            if (clearOnFailure) closeIfCurrent(current)
            throw error
        }
    }

    private fun closeIfCurrent(current: Long) = synchronized(stateLock) {
        if (generation == current) clearState()
    }

    private fun <T> state(current: Long, block: () -> T): T = synchronized(stateLock) {
        if (generation != current) throw BankApiException("SESSION_CLOSED", message(R.string.msg_the_session_was_closed_sign_in_again))
        block()
    }

    private suspend fun interpret(current: Long, pending: PendingOperation, raw: JsonElement): LoginResult {
        val response = raw.obj()
        val code = response.text("Code")
        if (code == null && pending.kind == PendingKind.LOGIN) throw malformed()
        val data = response["Data"] as? JsonObject
        if (code == "0003" && pending.kind == PendingKind.LOGIN && data != null) {
            return finishLogin(current, JsonObject(data + ("mustChangePassword" to JsonPrimitive(true))))
        }
        if (code in CHALLENGES) {
            val challenge = data?.takeIf { it.isNotEmpty() } ?: throw malformed()
            state(current) {
                privateToken = null
                trustedDevice = false
                challengeData = challenge
                mfaContext = JsonObject(mfaContext + challenge.filterKeys {
                    it in setOf("ShowTokenMediaOption", "isDeviceSecure", "Medias")
                })
                deliveryMedia = emptyMap()
                pendingCode = code
                pendingContractTerms = null
                pendingOperation = pending
                sessionTimeout = timeoutMillis(challenge)
                lastInteraction = monotonicMillis()
                challenge.sessionToken()?.let {
                    pendingToken = it
                    sessionTimeout = timeoutMillis(challenge)
                    lastInteraction = monotonicMillis()
                }
            }
            val prompt = challenge.text("__challengeContent")?.takeIf(String::isNotBlank)
            val message = response.text("Message") ?: response.text("Description")
                ?: message(R.string.msg_complete_the_bank_validation)
            val type = challenge.text("__type")
            val tokenPrompt = challenge.text("__challengeContentExt")?.takeIf(String::isNotBlank)
            val metadata = type?.let { BankChallengeMetadata(it, prompt, tokenPrompt,
                it == COMBINED_CHALLENGE, it == COMBINED_CHALLENGE || it in SINGLE_ANSWER_CHALLENGES) }
            return LoginResult.Challenge(code!!,
                joinText(listOfNotNull(message, prompt).distinct(), "\n"), code == "SEC-0003",
                type, prompt, tokenPrompt, metadata, receivedSinceMillis = pending.startedAtMillis,
                automaticContinuation = (pending.body["challenge"] as? JsonObject)?.containsKey("__answerChallengeId") != true,
                verificationPurpose = if (pending.kind == PendingKind.LOGIN) VerificationPurpose.LOGIN else VerificationPurpose.EXPLICIT)
        }
        if (code == "9934") {
            val description = (data?.get("pendingDeviceInfo") as? JsonObject)?.text("timeLeftPendingDeviceHoursLabel")
                ?: response.text("Message") ?: message(R.string.msg_the_bank_requires_validating_this_device)
            return state(current) {
                pendingOperation = null
                challengeData = null
                pendingCode = null
                approvalData = null
                privateToken = null
                trustedDevice = false
                devicePending = LoginResult.DevicePending(description)
                devicePending!!
            }
        }
        val payload = success(response).obj()
        return when (pending.kind) {
            PendingKind.LOGIN -> finishLogin(current, payload)
            PendingKind.ENROLLMENT -> finishEnrollment(current, payload)
            PendingKind.SETUP -> {
                // Reauthentication rechecks every login/device prerequisite; local flags cannot grant access.
                state(current) { pendingOperation = null; pendingToken = null; challengeData = null; pendingCode = null; trustedDevice = false; privateToken = null }
                LoginResult.DevicePending(message(R.string.ls_done), restartLogin = true)
            }
        }
    }

    private fun finishLogin(current: Long, data: JsonObject, approvalConfirmed: Boolean = false): LoginResult {
        val token = data.sessionToken()
            ?: throw BankApiException("INVALID_SESSION", message(R.string.msg_the_bank_did_not_return_a_valid_private_session))
        val timeout = timeoutMillis(data)
        if (data.flag("mustChangePassword") || data.flag("completeChallengeQuestion")) {
            return state(current) {
                privateToken = null; trustedDevice = false; pendingToken = token
                sessionTimeout = timeout; lastInteraction = monotonicMillis()
                pendingOperation = null; challengeData = null; pendingCode = null
                LoginResult.SetupRequired(data.flag("mustChangePassword")).also { loginSetup = it; setupQuestions = emptyList() }
            }
        }
        val secure = data["isDeviceSecure"].bankBoolean()
            ?: throw BankApiException("INVALID_DEVICE_STATUS", message(R.string.msg_the_bank_did_not_confirm_the_security_of_this))
        return state(current) {
            privateToken = null
            trustedDevice = false
            pendingOperation = null // Password no longer needed after a complete auth response.
            challengeData = null
            pendingCode = null
            pendingToken = token
            mfaContext = JsonObject(data.filterKeys { it in setOf("ShowTokenMediaOption", "isDeviceSecure", "Medias") })
            deliveryMedia = emptyMap()
            sessionTimeout = timeout
            lastInteraction = monotonicMillis()
            if (data.flag("mustValidateInsecureLogin") && !approvalConfirmed) {
                approvalData = data
                devicePending = LoginResult.DevicePending(message(R.string.msg_confirm_access_from_your_device_registered_with_the_bank))
                devicePending!!
            } else if (!secure) {
                approvalData = null
                devicePending = LoginResult.DevicePending(message(R.string.msg_the_bank_requires_registering_this_device_before_accessing_your), enrollmentAvailable = true)
                devicePending!!
            } else {
                privateToken = token
                tokenCustomerId = data.text("customerId")?.takeIf(String::isNotBlank)
                tokenPersonal = data["IsPersonalUser"].bankBoolean() != false
                // A stored response reused after device approval is not a fresh token-status read.
                tokenLoginEnrollment = if (approvalConfirmed) null else
                    TokenLoginEnrollment(data["hasTotpEnrolled"].bankBoolean(), tokenMarkerAtLogin)
                pendingToken = null
                trustedDevice = true
                approvalData = null
                devicePending = null
                LoginResult.Authenticated(JsonObject(data.filterKeys {
                    it.lowercase() !in setOf("token", "devicetoken", "codeverifier")
                }))
            }
        }
    }

    private suspend fun finishEnrollment(current: Long, data: JsonObject): LoginResult {
        val available = data["availableOnline"].bankBoolean() ?: throw malformed()
        if (available) {
            // The original signs out and logs in again after binding. Require a new user login;
            // the enrollment response alone never becomes an authenticated session.
            val token = state(current) { pendingToken ?: privateToken }
            state(current) {
                anonymousToken = null
                anonymousLastUse = null
                privateToken = null
                pendingToken = null
                trustedDevice = false
                lastInteraction = null
                pendingOperation = null
                challengeData = null
                pendingCode = null
                approvalData = null
                mfaContext = JsonObject(emptyMap())
                deliveryMedia = emptyMap()
                devicePending = LoginResult.DevicePending(message(R.string.msg_the_bank_completed_the_registration_please_log_in_again), restartLogin = true)
            }
            if (token != null) {
                try { revokeToken(token) }
                catch (cancelled: CancellationException) { throw cancelled }
                catch (_: Exception) {
                    state(current) {
                        devicePending = LoginResult.DevicePending(message(R.string.msg_the_bank_completed_the_registration_the_closing_of_the), restartLogin = true)
                    }
                }
            }
            return state(current) { devicePending!! }
        }
        val description = data.text("Message") ?: data.text("message")
            ?: data.text("timeLeftPendingDeviceHoursLabel")
            ?: (data["pendingDeviceInfo"] as? JsonObject)?.text("timeLeftPendingDeviceHoursLabel")
            ?: message(R.string.msg_the_bank_is_pending_the_registration_of_this_device)
        return state(current) {
            pendingOperation = null
            challengeData = null
            pendingCode = null
            approvalData = null
            devicePending = LoginResult.DevicePending(description)
            devicePending!!
        }
    }

    private suspend fun request(
        current: Long,
        method: String,
        path: String,
        body: JsonObject? = null,
        parameters: List<Pair<String, String>> = emptyList(),
        token: String? = null,
        allowLocalToken: Boolean = true,
    ): JsonElement {
        currentCoroutineContext().ensureActive()
        state(current) {
            checkPendingSession()
            if (privateToken != null || pendingToken != null || pendingOperation != null) lastInteraction = monotonicMillis()
            if (token == anonymousToken && token != null) anonymousLastUse = monotonicMillis()
        }
        val url = BankProtocol.url(path, parameters)
        val bytes = body?.let(BankProtocol::compact)
        val headers = linkedMapOf("language" to "es-do", "deviceID" to device.id,
            "Authorization" to BankProtocol.authorization(configuration, device.id, method, url, bytes))
        token?.let { headers["X-SII-Authorization"] = it }
        // The official proof check allows two minutes for the complete request.
        val proofTimeout = if (path == PROOF_PATH) 120_000 else null
        tokenRequestStep(path)?.let { step ->
            runCatching { onTokenRequestDiagnostic("step=$step stage=send") }
        }
        val response = transport.execute(BankRequest(method, url, bytes, headers,
            timeoutMillis = proofTimeout, overallTimeoutMillis = proofTimeout?.toLong()))
        tokenResponseDiagnostic(path, response)?.let { diagnostic ->
            // Diagnostic failures must never affect a bank operation or its uncertainty state.
            runCatching { onTokenRequestDiagnostic(diagnostic) }
        }
        currentCoroutineContext().ensureActive()
        val submitted = method == "POST" && path in setOf(BankProtocol.API + "payments/submitTransaction", BankProtocol.API + "cab/changeCreditCardControl")
        try {
            state(current) { checkPendingSession() }
        } catch (error: BankApiException) {
            throw BankApiException(error.code, error.displayMessage ?: message(R.string.msg_the_session_was_closed), response.status, submitted)
        }
        if (response.status == 401 || response.status == 403) {
            closeIfCurrent(current)
            throw BankApiException("SESSION_EXPIRED", message(R.string.msg_the_bank_session_expired_sign_in_again), response.status, submitted)
        }
        if (response.status in 300..399) throw BankApiException("REDIRECT", message(R.string.msg_the_bank_redirected_the_connection_use_bsc_online), response.status, submitted)
        val result = try { BankProtocol.json.parseToJsonElement(response.body) }
            catch (_: IllegalArgumentException) { throw BankApiException("INVALID_RESPONSE", message(R.string.msg_the_bank_returned_an_unacknowledged_response), response.status, submitted) }
        val envelope = result as? JsonObject
        if (response.status >= 500 || (response.status !in 200..299 && envelope?.text("Code") !in CHALLENGES && envelope?.text("Code") != "9934")) {
            throw BankApiException(envelope?.text("Code") ?: "HTTP_${response.status}",
                envelope?.text("Message") ?: message(R.string.msg_we_could_not_connect_with_the_bank_please_try), response.status, submitted && response.status >= 500)
        }
        val required = envelope?.get("Data") as? JsonObject
        val previousChallenge = body?.get("challenge") as? JsonObject
        if (allowLocalToken && method == "POST" && body != null && envelope?.text("Code") in setOf("SEC-0001", "SEC-0002") &&
            required?.text("__type") == "SII-TOTP" && previousChallenge?.text("__type") != "SII-TOTP") {
            val identity = state(current) { tokenUsername?.takeIf { tokenPersonal && (privateToken == null || tokenCustomerId != null) }?.let { it to tokenCustomerId } }
            if (required["IsPersonalUser"].bankBoolean() == false) return result
            val bankCustomer = required.text("customerId")
            if (bankCustomer != null && identity?.second != null && bankCustomer != identity.second) return result
            val customer = identity?.second ?: bankCustomer
            val generated = identity?.let {
                try { tokenCode(it.first, customer, device.id) }
                catch (cancelled: CancellationException) { throw cancelled }
                catch (_: Exception) { null }
            }
            if (generated != null && generated.matches(Regex("[0-9]{6,8}"))) {
                val replayToken = state(current) {
                    checkPendingSession()
                    required.sessionToken()?.also {
                        pendingToken = it
                        sessionTimeout = timeoutMillis(required)
                        lastInteraction = monotonicMillis()
                    } ?: token
                }
                val answered = JsonObject(required + mapOf("__answerChallengeId" to JsonPrimitive(generated), "__answerChallengeIdExt" to JsonPrimitive(generated)))
                return request(current, method, path, JsonObject(body + ("challenge" to answered)), parameters, replayToken, allowLocalToken = false)
            }
        }
        return result
    }

    private fun validated(raw: JsonElement): JsonElement {
        if (raw is JsonArray) return raw
        val envelope = raw.obj()
        if (!envelope.containsKey("Code") && !envelope.containsKey("Success")) return envelope
        val code = envelope.text("Code")
        val flag = (envelope["Success"] as? JsonPrimitive)?.booleanOrNull
        if ((code != null && code != "0000" && code != "0") || (code == null && flag == false)) {
            throw BankApiException(code ?: "BANK_ERROR", envelope.text("Message") ?: message(R.string.msg_the_bank_was_unable_to_complete_the_request))
        }
        if (flag != true && code == null) throw malformed()
        return envelope
    }

    private fun success(raw: JsonElement): JsonElement {
        validated(raw)
        if (raw is JsonArray) return raw
        val objectValue = raw.obj()
        return if (objectValue.containsKey("Code") || objectValue.containsKey("Success")) {
            objectValue["Data"]?.takeUnless { it is JsonNull } ?: throw malformed()
        } else objectValue
    }

    private fun requirePrivateSession(current: Long): String = state(current) {
        checkPendingSession()
        if (!trustedDevice) throw BankApiException("LOGIN_REQUIRED", message(R.string.msg_log_in_and_complete_device_validation_with_the_bank))
        privateToken ?: throw BankApiException("LOGIN_REQUIRED", message(R.string.msg_log_in_with_the_bank))
    }

    private fun checkPendingSession() {
        val lastUse = lastInteraction ?: return
        if (expired(lastUse, sessionTimeout)) {
            clearState()
            throw BankApiException("SESSION_EXPIRED", message(R.string.msg_the_bank_session_expired_sign_in_again))
        }
    }

    private fun expired(lastUse: Long, timeout: Long): Boolean {
        val elapsed = monotonicMillis() - lastUse
        return elapsed < 0 || elapsed >= timeout
    }

    private fun timeoutMillis(data: JsonObject): Long {
        val value = data["SessionTimeout"] ?: return DEFAULT_TIMEOUT
        if (value is JsonNull) return DEFAULT_TIMEOUT
        return try {
            val millis = BigDecimal((value as? JsonPrimitive)?.content ?: throw malformed())
                .multiply(BigDecimal(60_000)).longValueExact()
            if (millis == 0L) DEFAULT_TIMEOUT else millis.takeIf { it > 0 } ?: throw malformed()
        } catch (_: ArithmeticException) { throw malformed() }
        catch (_: NumberFormatException) { throw malformed() }
    }

    private fun malformed() = BankApiException("INVALID_RESPONSE", message(R.string.msg_unrecognized_bank_response_we_will_not_show_test_data))
    private fun currency(raw: String): Currency = when (raw.uppercase()) {
        "DOP", "RD$", "PESOS" -> Currency.DOP
        "USD", "US$", "DOLARES", "DÓLARES" -> Currency.USD
        else -> throw BankApiException("UNSUPPORTED_CURRENCY", message(R.string.msg_unrecognized_bank_currency, raw))
    }
    private fun minor(raw: JsonElement): Long = try {
        BigDecimal((raw as? JsonPrimitive)?.content ?: throw malformed()).movePointRight(2).longValueExact()
    } catch (_: ArithmeticException) { throw malformed() }
    catch (_: NumberFormatException) { throw malformed() }
    private fun Long.absExact(): Long = if (this == Long.MIN_VALUE) throw malformed() else kotlin.math.abs(this)
    private fun parseDate(raw: String): Long {
        try { return OffsetDateTime.parse(raw).toInstant().toEpochMilli() }
        catch (_: DateTimeParseException) { }
        try { return LocalDateTime.parse(raw, DateTimeFormatter.ISO_LOCAL_DATE_TIME)
            .atZone(ZoneId.of("America/Santo_Domingo")).toInstant().toEpochMilli() }
        catch (_: DateTimeParseException) { }
        for (format in listOf(DateTimeFormatter.ISO_LOCAL_DATE,
            DateTimeFormatter.ofPattern("uuuu/MM/dd").withResolverStyle(ResolverStyle.STRICT),
            DateTimeFormatter.ofPattern("dd/MM/uuuu").withResolverStyle(ResolverStyle.STRICT))) {
            try { return LocalDate.parse(raw, format).atStartOfDay(ZoneId.of("America/Santo_Domingo")).toInstant().toEpochMilli() }
            catch (_: DateTimeParseException) { }
        }
        throw BankApiException("INVALID_DATE", message(R.string.msg_the_bank_returned_an_unrecognized_movement_date))
    }

    private companion object {
        const val DEFAULT_TIMEOUT = 30L * 60_000
        const val LOGIN_PATH = "/auth/api/auth/init/"
        val CHALLENGES = setOf("SEC-0001", "SEC-0002", "SEC-0003")
        const val COMBINED_CHALLENGE = "CHALLENGE-QUESTIONS-PLUS-TOKEN"
        val SINGLE_ANSWER_CHALLENGES = setOf(
            "SOFT_TOKEN", "CHALLENGE-SOFT_TOKEN", "SOFT-TOKEN-AGILISA", "SYMANTEC-TOKEN",
            "CHALLENGE-TOKEN", "SOFT-TOKEN-SBANKING", "SYMANTEC-SOFT-TOKEN", "QUESTIONS",
            "CHALLENGE-QUESTIONS", "SII-TOTP", "SMS", "PIN",
        )
    }
}

private fun JsonElement.obj(): JsonObject = this as? JsonObject
    ?: throw BankApiException("INVALID_RESPONSE", message(R.string.msg_unrecognized_bank_response))
private fun JsonObject.text(key: String): String? = (get(key) as? JsonPrimitive)?.contentOrNull
private fun JsonObject.flag(key: String): Boolean {
    val value = get(key) ?: return false
    return value.bankBoolean()
        ?: throw BankApiException("INVALID_RESPONSE", message(R.string.msg_unrecognized_banking_security_status))
}

private fun JsonObject.sessionToken(): String? = (get("Token") as? JsonPrimitive)
    ?.takeIf { it.isString }?.contentOrNull?.takeIf(String::isNotBlank)
private fun JsonElement?.bankBoolean(): Boolean? = (this as? JsonPrimitive)
    ?.takeUnless { it.isString }?.booleanOrNull

internal fun securityQuestionLabel(question: JsonElement): String? = when (question) {
    is JsonPrimitive -> question.takeIf { it.isString }?.content
    is JsonObject -> (question["alias"] as? JsonPrimitive)?.takeIf { it.isString }?.content
    else -> null
}
