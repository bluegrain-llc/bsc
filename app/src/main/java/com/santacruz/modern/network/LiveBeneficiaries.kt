package com.santacruz.modern.network

import com.santacruz.modern.R
import com.santacruz.modern.i18n.*
import java.math.BigInteger
import java.text.Normalizer
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.*

enum class LiveBeneficiaryKind { SAME_BANK, OTHER_BANK }
enum class LiveBeneficiaryOperation { ADD, DELETE }

data class LiveBankBeneficiary(val kind: LiveBeneficiaryKind, val raw: JsonObject) {
    val number: String get() = raw.beneficiaryText("number") ?: throw malformedBeneficiary()
    val name: String get() = raw.beneficiaryText("customerName") ?: raw.beneficiaryText("name") ?: alias
    val alias: String get() = raw.beneficiaryText("alias") ?: ""
    val maskedNumber: String get() = raw.beneficiaryText("maskedNumber") ?: "•••• ${number.takeLast(4)}"
    val currency: String get() = raw.beneficiaryText("currency") ?: ""
    val bankName: String get() = raw.beneficiaryText("bankName") ?: ""
    override fun toString(): String = "LiveBankBeneficiary($kind, [redacted])"
}

data class LiveBeneficiaryOptions(
    val kind: LiveBeneficiaryKind,
    val banks: List<JsonObject>,
    val accountTypes: List<JsonObject>,
    val currencies: List<JsonObject>,
    val identificationTypes: List<JsonObject>,
) {
    override fun toString(): String = "LiveBeneficiaryOptions($kind, [redacted])"
}

data class LiveBeneficiaryDraft(
    val kind: LiveBeneficiaryKind,
    val contractNumber: String,
    val alias: String = "",
    val comment: String = "",
    val sendNotification: Boolean = false,
    val notificationInfo: String = "",
    val bank: JsonObject? = null,
    val accountType: JsonObject? = null,
    val currencies: List<JsonObject> = emptyList(),
    val identificationType: String = "",
    val identificationNumber: String = "",
    val customerName: String = "",
) {
    override fun toString(): String = "LiveBeneficiaryDraft($kind, [redacted])"
}

data class LiveBeneficiaryReview(
    val id: String,
    val kind: LiveBeneficiaryKind,
    val operation: LiveBeneficiaryOperation,
    val draft: LiveBeneficiaryDraft?,
    val beneficiary: LiveBankBeneficiary?,
    val validated: JsonObject?,
    val body: JsonObject,
    val availableCurrencies: List<JsonObject> = emptyList(),
    val canSubmit: Boolean = true,
) {
    override fun toString(): String = "LiveBeneficiaryReview($kind, $operation, [redacted])"
}

sealed interface LiveBeneficiaryResult {
    data object Idle : LiveBeneficiaryResult
    data class Review(val review: LiveBeneficiaryReview) : LiveBeneficiaryResult
    data class Challenge(val code: String, val description: CharSequence, val data: JsonObject, val supported: Boolean, val write: Boolean, val verificationKey: String = UUID.randomUUID().toString(), val receivedSinceMillis: Long = System.currentTimeMillis()) : LiveBeneficiaryResult {
        override fun toString(): String = "Challenge($code, [redacted])"
    }
    data class Contract(val description: CharSequence, val data: JsonObject, val termsHtml: String?, val write: Boolean) : LiveBeneficiaryResult {
        override fun toString(): String = "Contract([redacted])"
    }
    data class Completed(val kind: LiveBeneficiaryKind, val operation: LiveBeneficiaryOperation, val bankCode: String?, val raw: JsonElement, val partial: Boolean = false) : LiveBeneficiaryResult {
        override fun toString(): String = "Completed($kind, $operation, [redacted])"
    }
    data class Unknown(val message: CharSequence, val kind: LiveBeneficiaryKind? = null, val operation: LiveBeneficiaryOperation? = null, val bankResponse: JsonElement? = null) : LiveBeneficiaryResult {
        override fun toString(): String = "Unknown([redacted])"
    }
    data class Rejected(val code: String, val message: CharSequence, val raw: JsonElement? = null) : LiveBeneficiaryResult {
        override fun toString(): String = "Rejected($code, [redacted])"
    }
}

/** Private recipient data stays in memory; administrative writes require an explicit review ID. */
class LiveBeneficiaryService internal constructor(
    private val requestBank: suspend (String, String, JsonObject?, List<Pair<String, String>>) -> JsonElement,
    private val guard: SubmissionGuard = MemorySubmissionGuard(),
) {
    constructor(client: MobileBankClient, guard: SubmissionGuard = MemorySubmissionGuard()) :
        this({ method, path, body, parameters -> client.businessRequest(method, path, body, parameters) }, guard)

    private enum class Stage { VALIDATE_BANK, VALIDATE_DOCUMENT, ADD, DELETE }
    private data class Pending(
        val stage: Stage,
        val kind: LiveBeneficiaryKind,
        val path: String,
        val body: JsonObject,
        val revision: Long,
        val draft: LiveBeneficiaryDraft? = null,
        val review: LiveBeneficiaryReview? = null,
        val challenge: JsonObject? = null,
        val startedAtMillis: Long = System.currentTimeMillis(),
    ) {
        val write: Boolean get() = stage == Stage.ADD || stage == Stage.DELETE
        val operation: LiveBeneficiaryOperation get() = if (stage == Stage.DELETE) LiveBeneficiaryOperation.DELETE else LiveBeneficiaryOperation.ADD
        val motive: String get() = when {
            stage == Stage.DELETE && kind == LiveBeneficiaryKind.SAME_BANK -> "EDIT_BENEFICIARY"
            stage == Stage.DELETE -> "EDIT_EXTERNAL_BENEFICIARY"
            kind == LiveBeneficiaryKind.SAME_BANK -> "ADD_BANK_BENEFICIARY"
            else -> "ADD_INTERBANKING_BENEFICIARY"
        }
    }
    private data class MediaSelection(val pending: Pending, val challenge: JsonObject, val rows: Map<String, JsonObject>)

    private val requests = Mutex()
    private val lock = Any()
    private var revision = 0L
    private var result: LiveBeneficiaryResult = LiveBeneficiaryResult.Idle
    private var pending: Pending? = null
    private var active = false
    private var completedReviewId: String? = null
    private var catalogs = emptyMap<LiveBeneficiaryKind, LiveBeneficiaryOptions>()
    private var lists = emptyMap<LiveBeneficiaryKind, List<LiveBankBeneficiary>>()
    private var mediaSelection: MediaSelection? = null
    private var unknownKinds = emptySet<LiveBeneficiaryKind>()
    private var checkedKinds = emptySet<LiveBeneficiaryKind>()

    private suspend fun request(method: String, path: String, body: JsonObject? = null, parameters: List<Pair<String, String>> = emptyList()) =
        requestBank(method, BankProtocol.API + path, body, parameters)

    fun snapshot(): LiveBeneficiaryResult = synchronized(lock) {
        if (guard.isOutstanding() && !active) markUnknown(pending) else result
    }

    fun cancel() = synchronized(lock) {
        val call = pending
        revision++
        pending = null
        catalogs = emptyMap()
        lists = emptyMap()
        mediaSelection = null
        completedReviewId = null
        checkedKinds = emptySet()
        if (guard.isOutstanding()) markUnknown(call) else if (result !is LiveBeneficiaryResult.Unknown) result = LiveBeneficiaryResult.Idle
    }

    /** Refreshing lists never clears the marker. Owner confirmation is a separate UI action. */
    fun acknowledgeReconciled() = synchronized(lock) {
        if (active) throw BankApiException("REQUEST_ACTIVE", message(R.string.msg_wait_for_the_bank_query_to_finish))
        if (!guard.isOutstanding() && result !is LiveBeneficiaryResult.Unknown) throw BankApiException("NO_UNKNOWN_OUTCOME", message(R.string.msg_there_is_no_request_pending_verification))
        val required = unknownKinds.ifEmpty { LiveBeneficiaryKind.entries.toSet() }
        if (!checkedKinds.containsAll(required)) throw BankApiException("BENEFICIARY_RELOAD_REQUIRED", message(R.string.msg_update_the_affected_beneficiary_lists_and_check_the_result))
        guard.acknowledgeReconciled()
        unknownKinds = emptySet()
        checkedKinds = emptySet()
        revision++
        pending = null
        mediaSelection = null
        result = LiveBeneficiaryResult.Idle
    }

    suspend fun list(kind: LiveBeneficiaryKind): List<LiveBankBeneficiary> = requests.withLock {
        val generation = synchronized(lock) { revision }
        val path = if (kind == LiveBeneficiaryKind.SAME_BANK) "payee/getBankPayeesList" else "payee/getInterbankingPayees/list"
        val parameters = if (kind == LiveBeneficiaryKind.SAME_BANK) listOf("category" to "BANK") else emptyList()
        val rows = (beneficiaryData(request("GET", path, parameters = parameters)).second as? JsonArray ?: throw malformedBeneficiary()).map {
            val row = it.beneficiaryObject()
            if (row.beneficiaryText("number").isNullOrBlank() || row.beneficiaryText("payeeType").isNullOrBlank()) throw malformedBeneficiary()
            LiveBankBeneficiary(kind, row)
        }
        synchronized(lock) {
            ensureRevision(generation)
            lists = lists + (kind to rows)
            if (guard.isOutstanding() || result is LiveBeneficiaryResult.Unknown) checkedKinds = checkedKinds + kind
        }
        rows
    }

    suspend fun options(kind: LiveBeneficiaryKind): LiveBeneficiaryOptions = requests.withLock {
        val generation = synchronized(lock) { revision }
        suspend fun array(path: String, parameters: List<Pair<String, String>> = emptyList()): List<JsonObject> =
            (beneficiaryData(request("GET", path, parameters = parameters)).second as? JsonArray ?: throw malformedBeneficiary()).map { it.beneficiaryObject() }
        val banks = if (kind == LiveBeneficiaryKind.OTHER_BANK) array("payments/getBankList", listOf("bankType" to "ALL")) else emptyList()
        val types = if (kind == LiveBeneficiaryKind.OTHER_BANK) array("payments/getAccountTypeListTransfers") else {
            val data = beneficiaryData(request("GET", "payee/getCompanyServices", parameters = listOf("groupName" to "BANK"))).second.beneficiaryObject()
            (data["CompaniesServices"] as? JsonArray ?: throw malformedBeneficiary()).map { it.beneficiaryObject() }
        }
        val currencies = array("payments/getCurrencyList")
        currencies.forEach { if (it.beneficiaryText("shortName").isNullOrBlank()) throw malformedBeneficiary() }
        val options = LiveBeneficiaryOptions(kind, banks, types, currencies, DOCUMENT_TYPES)
        synchronized(lock) { ensureRevision(generation); catalogs = catalogs + (kind to options) }
        options
    }

    /** Explicit intended-recipient validation. It never registers the recipient. */
    suspend fun validate(draft: LiveBeneficiaryDraft): LiveBeneficiaryResult = requests.withLock {
        val call = synchronized(lock) {
            ensureWritable()
            validateDraft(draft)
            revision++
            completedReviewId = null
            mediaSelection = null
            result = LiveBeneficiaryResult.Idle
            val stage = if (draft.kind == LiveBeneficiaryKind.SAME_BANK) Stage.VALIDATE_BANK else Stage.VALIDATE_DOCUMENT
            val body = if (stage == Stage.VALIDATE_BANK) buildJsonObject {
                put("PayeesInfo", buildJsonObject {
                    put("payeeType", "BANK"); put("companyID", 0); put("contractNumber", draft.contractNumber.trim())
                    // Original String(null) before the bank resolves intrinsic account currency.
                    put("currency", "null")
                })
            } else buildJsonObject { put("documentType", draft.identificationType); put("documentNumber", draft.identificationNumber.trim()) }
            Pending(stage, draft.kind, if (stage == Stage.VALIDATE_BANK) "payee/validatePayee" else "payee/validateDocumentNumber", body, revision, draft).also { pending = it }
        }
        if (draft.kind == LiveBeneficiaryKind.OTHER_BANK && draft.identificationType !in setOf("CEDULA", "CEDULA_EXT")) {
            synchronized(lock) { val review = otherBankReview(draft, null); pending = null; LiveBeneficiaryResult.Review(review).also { result = it } }
        } else execute(call)
    }

    fun selectCurrencies(reviewId: String, currencies: List<JsonObject>): LiveBeneficiaryReview = synchronized(lock) {
        ensureWritable()
        if (active) throw BankApiException("REQUEST_ACTIVE", message(R.string.msg_wait_for_the_bank_query_to_finish))
        val current = (result as? LiveBeneficiaryResult.Review)?.review ?: throw noBeneficiaryReview()
        val validated = current.validated ?: throw noBeneficiaryReview()
        if (current.id != reviewId || current.kind != LiveBeneficiaryKind.SAME_BANK || current.operation != LiveBeneficiaryOperation.ADD
            || validated["PayeesInfo"]?.beneficiaryObject()?.beneficiaryText("type") != "CREDITCARD") throw noBeneficiaryReview()
        val draft = current.draft ?: throw noBeneficiaryReview()
        val codes = currencies.map { it.beneficiaryText("shortName") ?: throw malformedBeneficiary() }
        if (codes.toSet().size != codes.size || codes.any { code -> current.availableCurrencies.none { it.beneficiaryText("shortName") == code } }) {
            throw BankApiException("INVALID_CURRENCY", message(R.string.msg_select_currencies_offered_by_the_bank_for_this_card))
        }
        bankReview(draft.copy(currencies = currencies), validated).also { result = LiveBeneficiaryResult.Review(it) }
    }

    fun reviewDelete(beneficiary: LiveBankBeneficiary): LiveBeneficiaryReview = synchronized(lock) {
        ensureWritable()
        if (active) throw BankApiException("REQUEST_ACTIVE", message(R.string.msg_wait_for_the_bank_query_to_finish))
        if (lists[beneficiary.kind]?.none { it.raw == beneficiary.raw } != false) throw BankApiException("STALE_BENEFICIARY", message(R.string.msg_refresh_the_list_and_select_a_beneficiary_returned_by))
        val body = buildJsonObject {
            put("payeeID", beneficiary.raw["number"] ?: throw malformedBeneficiary())
            put("payeeType", beneficiary.raw["payeeType"] ?: throw malformedBeneficiary())
        }
        revision++
        pending = null
        completedReviewId = null
        mediaSelection = null
        LiveBeneficiaryReview(UUID.randomUUID().toString(), beneficiary.kind, LiveBeneficiaryOperation.DELETE, null, beneficiary, null, body)
            .also { result = LiveBeneficiaryResult.Review(it) }
    }

    /** Registration/deletion happens only after confirmation of this exact review ID. */
    suspend fun submit(reviewId: String): LiveBeneficiaryResult = requests.withLock {
        val call = synchronized(lock) {
            ensureWritable()
            if (completedReviewId == reviewId && result is LiveBeneficiaryResult.Completed) return@withLock result
            val review = (result as? LiveBeneficiaryResult.Review)?.review ?: throw noBeneficiaryReview()
            if (review.id != reviewId) throw noBeneficiaryReview()
            if (!review.canSubmit) throw BankApiException("CURRENCY_REQUIRED", message(R.string.msg_select_at_least_one_currency_on_the_card_before))
            val stage = if (review.operation == LiveBeneficiaryOperation.DELETE) Stage.DELETE else Stage.ADD
            val path = when {
                stage == Stage.DELETE -> "payee/deletePayee"
                review.body.containsKey("PayeesInfoList") -> "payee/addPayees"
                else -> "payee/addPayee"
            }
            Pending(stage, review.kind, path, review.body, revision, review.draft, review).also { pending = it }
        }
        execute(call)
    }

    suspend fun answerChallenge(answer: String): LiveBeneficiaryResult = answerChallengeValues(answer, null)
    suspend fun answerChallenge(questionAnswer: String, tokenAnswer: String): LiveBeneficiaryResult = answerChallengeValues(questionAnswer, tokenAnswer)

    private suspend fun answerChallengeValues(answer: String, token: String?): LiveBeneficiaryResult = requests.withLock {
        val call = synchronized(lock) {
            ensureWritable()
            val challenge = result as? LiveBeneficiaryResult.Challenge ?: throw BankApiException("NO_CHALLENGE", message(R.string.msg_there_is_no_pending_bank_validation))
            if (!challenge.supported) throw BankApiException("CHALLENGE_UNSUPPORTED", message(R.string.msg_complete_this_validation_on_the_bank_s_official_channel))
            val combined = challenge.data.beneficiaryText("__type") == COMBINED
            if (answer.isBlank() || answer.length > if (combined) 100 else 512) throw BankApiException("ANSWER_REQUIRED", message(R.string.msg_write_the_response_requested_by_the_bank))
            if (combined && token == null) throw BankApiException("COMBINED_ANSWER_REQUIRED", message(R.string.msg_write_the_answer_and_the_code_separately))
            if (combined && !token!!.matches(Regex("[0-9]{1,6}"))) throw BankApiException("TOKEN_REQUIRED", message(R.string.msg_write_the_bank_code_from_to_digits))
            if (!combined && token != null) throw BankApiException("CHALLENGE_TYPE_MISMATCH", message(R.string.msg_the_bank_did_not_request_a_combined_validation))
            val original = pending ?: throw noBeneficiaryReview()
            val filled = JsonObject(challenge.data + mapOf("__answerChallengeId" to JsonPrimitive(answer), "__answerChallengeIdExt" to JsonPrimitive(if (combined) token!! else answer)))
            original.copy(body = JsonObject(original.body + ("challenge" to filled)), challenge = filled).also { pending = it }
        }
        execute(call)
    }

    suspend fun supportedMedia(): List<BankTokenMedium> = requests.withLock {
        val (call, challenge) = synchronized(lock) {
            ensureWritable()
            mediaSelection = null
            if (result is LiveBeneficiaryResult.Contract) return@withLock emptyList()
            val current = result as? LiveBeneficiaryResult.Challenge ?: throw BankApiException("NO_CHALLENGE", message(R.string.msg_there_is_no_pending_bank_validation))
            val type = current.data.beneficiaryText("__type")
            if (type in setOf("QUESTIONS", "CHALLENGE-QUESTIONS", "SII-TOTP") || !current.supported) return@withLock emptyList()
            (pending ?: throw noBeneficiaryReview()) to current
        }
        val data = beneficiaryData(request("GET", "customer/GetCustomerAllowedMedias", parameters = listOf("motive" to call.motive))).second.beneficiaryObject()
        val rows = linkedMapOf<String, JsonObject>()
        for (entry in data["Medias"] as? JsonArray ?: throw malformedBeneficiary()) {
            val row = entry.beneficiaryObject()
            val name = row.beneficiaryText("ShortName")?.takeIf(String::isNotBlank) ?: throw malformedBeneficiary()
            if (rows.put(name, row) != null) throw malformedBeneficiary()
        }
        synchronized(lock) { ensurePending(call, challenge.data); mediaSelection = MediaSelection(call, challenge.data, rows) }
        rows.values.map(::beneficiaryMedium)
    }

    suspend fun requestToken(selected: BankTokenMedium): Unit = requests.withLock {
        if (selected.shortName == "TOKEN") throw BankApiException("TOKEN_MEDIA_UNSUPPORTED", message(R.string.token_bsc_code_help))
        val (call, challenge) = synchronized(lock) {
            ensureWritable()
            val current = result as? LiveBeneficiaryResult.Challenge ?: throw BankApiException("NO_CHALLENGE", message(R.string.msg_there_is_no_pending_bank_validation))
            val original = pending ?: throw noBeneficiaryReview()
            val offered = mediaSelection
            if (offered == null || offered.pending !== original || offered.challenge != current.data) throw BankApiException("INVALID_TOKEN_MEDIA", message(R.string.msg_load_the_methods_offered_by_the_bank_for_this))
            val row = offered.rows[selected.shortName] ?: throw BankApiException("INVALID_TOKEN_MEDIA", message(R.string.msg_select_a_method_offered_by_the_bank))
            val actual = beneficiaryMedium(row)
            if (actual != selected || !actual.supported) throw BankApiException("TOKEN_MEDIA_UNSUPPORTED", message(R.string.msg_this_method_requires_selecting_a_contact_in_the_official))
            original to current
        }
        val body = buildJsonObject {
            put("mechanismType", challenge.data.beneficiaryText("__type") ?: throw malformedBeneficiary())
            put("media", selected.shortName); put("mobileId", 0); put("contactInfo", ""); put("contactInfoValue", ""); put("motive", call.motive)
        }
        val data = beneficiaryData(request("POST", "device/askToken", body)).second.beneficiaryObject()
        val id = bankChallengeId(data["__challengeId"] ?: throw malformedBeneficiary())
        val updated = challenge.data.toMutableMap()
        updated["__challengeId"] = id
        if (data.containsKey("__challengeIdExt")) updated["__challengeIdExt"] = bankChallengeId(data.getValue("__challengeIdExt"), optional = true)
        else updated.remove("__challengeIdExt")
        synchronized(lock) {
            ensurePending(call, challenge.data)
            val replacement = JsonObject(updated)
            pending = call.copy(challenge = replacement)
            result = challenge.copy(data = replacement)
            mediaSelection = null
        }
    }

    suspend fun contractTerms(): String = requests.withLock {
        val call = synchronized(lock) { pending ?: throw noBeneficiaryReview() }
        val current = synchronized(lock) { result as? LiveBeneficiaryResult.Contract ?: throw BankApiException("NO_CONTRACT", message(R.string.msg_there_is_no_pending_banking_contract)) }
        val data = beneficiaryData(request("GET", "digitalWallet/GetContract")).second.beneficiaryObject()
        val terms = data.beneficiaryText("Contract")?.takeIf(String::isNotBlank) ?: throw BankApiException("INVALID_CONTRACT", message(R.string.msg_the_bank_did_not_return_the_terms_of_the_4469a))
        synchronized(lock) { ensureRevision(call.revision); if (pending !== call) throw noBeneficiaryReview(); result = current.copy(termsHtml = terms) }
        terms
    }

    suspend fun acceptContract(): LiveBeneficiaryResult = requests.withLock {
        val call = synchronized(lock) {
            ensureWritable()
            val current = result as? LiveBeneficiaryResult.Contract ?: throw BankApiException("NO_CONTRACT", message(R.string.msg_there_is_no_pending_banking_contract))
            if (current.termsHtml.isNullOrBlank()) throw BankApiException("CONTRACT_REQUIRED", message(R.string.msg_read_the_terms_sent_by_the_bank_before_accepting))
            pending ?: throw noBeneficiaryReview()
        }
        beneficiaryData(request("POST", "digitalWallet/RecordSignedContract", JsonObject(emptyMap())))
        synchronized(lock) { ensureRevision(call.revision); if (pending !== call) throw noBeneficiaryReview() }
        val replay = call.copy(body = JsonObject(call.body + ("challenge" to (call.challenge ?: throw malformedBeneficiary()))))
        synchronized(lock) { pending = replay }
        execute(replay)
    }

    private suspend fun execute(call: Pending): LiveBeneficiaryResult {
        synchronized(lock) { ensureRevision(call.revision); active = true }
        var marker: String? = null
        var sent = false
        return try {
            if (call.write) marker = guard.begin()
            sent = true
            val raw = request("POST", call.path, call.body)
            synchronized(lock) {
                ensureRevision(call.revision)
                val next = interpret(call, raw)
                result = next
                marker?.let(guard::resolve)
                next
            }
        } catch (cancel: CancellationException) {
            synchronized(lock) { if (call.write && sent) markUnknown(call) else if (call.revision == revision) { pending = null; result = LiveBeneficiaryResult.Idle } }
            throw cancel
        } catch (error: Exception) {
            synchronized(lock) {
                if (call.write && sent && isAmbiguous(error)) markUnknown(call)
                else if (revision != call.revision) throw error
                else {
                    pending = null
                    mediaSelection = null
                    if (error is BankApiException) {
                        try { marker?.let(guard::resolve); LiveBeneficiaryResult.Rejected(error.code, error.displayMessage ?: message(R.string.msg_the_bank_rejected_the_request)).also { result = it } }
                        catch (_: Exception) { markUnknown(call) }
                    } else { result = LiveBeneficiaryResult.Idle; throw error }
                }
            }
        } finally { synchronized(lock) { active = false } }
    }

    private fun interpret(call: Pending, raw: JsonElement): LiveBeneficiaryResult {
        mediaSelection = null
        val envelope = raw as? JsonObject
        val code = envelope?.beneficiaryText("Code")
        if (code in setOf("SEC-0001", "SEC-0002", "SEC-0003")) {
            val challenge = envelope?.get("Data")?.beneficiaryObject() ?: throw malformedBeneficiary()
            if (challenge.isEmpty()) throw malformedBeneficiary()
            pending = call.copy(challenge = challenge)
            val description = envelope.beneficiaryText("Message") ?: envelope.beneficiaryText("Description") ?: message(R.string.msg_complete_the_validation_required_by_the_bank)
            if (code == "SEC-0003") return LiveBeneficiaryResult.Contract(description, challenge, null, call.write)
            bankChallengeId(challenge["__challengeId"] ?: throw malformedBeneficiary())
            challenge["__challengeIdExt"]?.let { bankChallengeId(it, optional = true) }
            val type = challenge.beneficiaryText("__type") ?: throw malformedBeneficiary()
            val scalarQuestion = type in setOf("QUESTIONS", "CHALLENGE-QUESTIONS") && (challenge["__challengeContent"] as? JsonPrimitive)?.isString == true
            return LiveBeneficiaryResult.Challenge(code!!, description, challenge, type in SINGLE_CHALLENGES || type == COMBINED || scalarQuestion, call.write, receivedSinceMillis = call.startedAtMillis)
        }
        val (bankCode, data) = beneficiaryData(raw)
        if (!call.write) {
            val draft = call.draft ?: throw malformedBeneficiary()
            val validated = if (call.stage == Stage.VALIDATE_DOCUMENT) documentData(data.beneficiaryObject()) else data.beneficiaryObject()
            val review = if (call.stage == Stage.VALIDATE_BANK) bankReview(draft, validated) else otherBankReview(draft, validated)
            pending = null
            return LiveBeneficiaryResult.Review(review)
        }
        val review = call.review ?: throw malformedBeneficiary()
        if (call.stage == Stage.ADD && review.body.containsKey("PayeesInfoList")) {
            val rows = data as? JsonArray ?: throw malformedBeneficiary()
            val expected = review.body["PayeesInfoList"] as? JsonArray ?: throw malformedBeneficiary()
            if (rows.isEmpty() || rows.size != expected.size) throw malformedBeneficiary()
            val statuses = rows.map { it.beneficiaryObject().beneficiaryText("errorCode")?.takeIf(String::isNotBlank) ?: throw malformedBeneficiary() }
            if (statuses.none { it == "0000" }) {
                pending = null
                return LiveBeneficiaryResult.Rejected(statuses.first(), rows.first().beneficiaryObject().beneficiaryText("errorDescription") ?: message(R.string.msg_the_bank_rejected_the_registration), data)
            }
            pending = null
            completedReviewId = review.id
            return LiveBeneficiaryResult.Completed(call.kind, call.operation, bankCode, data, partial = statuses.any { it != "0000" })
        }
        // Original single-add/delete callbacks use no body fields. Preserve acknowledgment;
        // neither a registration ID nor a success receipt can be invented from that contract.
        if (data !is JsonObject) throw malformedBeneficiary()
        pending = null
        completedReviewId = review.id
        return LiveBeneficiaryResult.Completed(call.kind, call.operation, bankCode, data)
    }

    private fun bankReview(draft: LiveBeneficiaryDraft, validated: JsonObject): LiveBeneficiaryReview {
        val info = validated["PayeesInfo"]?.beneficiaryObject() ?: throw malformedBeneficiary()
        val name = info.beneficiaryText("customerName")?.takeIf(String::isNotBlank) ?: throw malformedBeneficiary()
        val type = info.beneficiaryText("type")?.takeIf(String::isNotBlank) ?: throw malformedBeneficiary()
        val card = type == "CREDITCARD"
        val currencies = if (card && info["Currencies"] is JsonArray) (info["Currencies"] as JsonArray).map { entry ->
            val row = entry.beneficiaryObject()
            buildJsonObject { put("shortName", row.beneficiaryText("currency") ?: throw malformedBeneficiary()); put("label", row.beneficiaryText("currencyLabel") ?: row.beneficiaryText("currency")!!) }
        } else catalogs[LiveBeneficiaryKind.SAME_BANK]?.currencies ?: throw malformedBeneficiary()
        val chosen = if (card) selectedCurrencies(draft.currencies, currencies, allowEmpty = true) else listOf(
            buildJsonObject { put("shortName", info.beneficiaryText("currency")?.takeIf(String::isNotBlank) ?: throw malformedBeneficiary()) },
        )
        fun payload(currency: String) = buildJsonObject {
            put("payeeType", "BANK"); put("bankID", 0)
            put("companyID", if (card) beneficiaryNumeric(info["companyID"] ?: JsonPrimitive(0)) else JsonPrimitive(0))
            put("type", type); put("typeName", info.beneficiaryText("typeName") ?: "")
            if (!card) put("SearchInfo", "undefined") // Exact generic builder String(undefined).
            put("contractNumber", draft.contractNumber.trim()); put("currency", currency)
            put("identificationType", info.beneficiaryText("identificationType") ?: ""); put("identificationNumber", info.beneficiaryText("identificationNumber") ?: "")
            put("customerName", name); put("alias", draft.alias.trim().ifEmpty { name })
            put("sendNotification", if (draft.sendNotification) 1 else 0); put("notificationInfo", draft.notificationInfo.trim()); put("comment", draft.comment.trim())
        }
        val address = emptyAddress()
        val body = if (card) buildJsonObject {
            put("PayeesInfoList", JsonArray(chosen.map { payload(it.beneficiaryText("shortName")!!) })); put("PayeeAddress", address)
        } else buildJsonObject { put("PayeesInfo", payload(chosen.single().beneficiaryText("shortName")!!)); put("payeeAddress", address) }
        return LiveBeneficiaryReview(UUID.randomUUID().toString(), draft.kind, LiveBeneficiaryOperation.ADD, draft.copy(customerName = name, currencies = chosen), null, validated, body, currencies, canSubmit = !card || chosen.isNotEmpty())
    }

    private fun otherBankReview(draft: LiveBeneficiaryDraft, validated: JsonObject?): LiveBeneficiaryReview {
        val name = validated?.beneficiaryText("FullName")?.takeIf(String::isNotBlank) ?: draft.customerName.trim()
        if (name.length < 3) throw BankApiException("NAME_REQUIRED", message(R.string.msg_enter_the_recipient_s_name_or_use_the_name))
        val bank = draft.bank ?: throw malformedBeneficiary()
        val type = draft.accountType ?: throw malformedBeneficiary()
        val currencies = selectedCurrencies(draft.currencies, catalogs[draft.kind]?.currencies ?: throw malformedBeneficiary(), allowEmpty = false)
        val address = emptyAddress().toMutableMap()
        if (bank.containsKey("bic")) address["swiftCode"] = bank.getValue("bic") else address.remove("swiftCode")
        val body = buildJsonObject {
            put("PayeesInfoList", JsonArray(currencies.map { currency -> buildJsonObject {
                put("payeeType", "INTERBANKING"); put("bankID", beneficiaryNumeric(bank["bankID"] ?: throw malformedBeneficiary()))
                put("companyID", beneficiaryNumeric(type["ID"] ?: throw malformedBeneficiary())); put("type", type.beneficiaryText("shortName") ?: throw malformedBeneficiary())
                put("typeName", ""); put("contractNumber", draft.contractNumber.trim()); put("currency", currency.beneficiaryText("shortName") ?: throw malformedBeneficiary())
                put("identificationType", draft.identificationType); put("identificationNumber", draft.identificationNumber.trim())
                put("customerName", name); put("alias", draft.alias.trim().ifEmpty { name }); put("sendNotification", if (draft.sendNotification) 1 else 0)
                put("notificationInfo", draft.notificationInfo.trim()); put("comment", draft.comment.trim())
            } }))
            put("PayeeAddress", JsonObject(address))
        }
        return LiveBeneficiaryReview(UUID.randomUUID().toString(), draft.kind, LiveBeneficiaryOperation.ADD, draft.copy(customerName = name), null, validated, body)
    }

    private fun documentData(response: JsonObject): JsonObject {
        // The document endpoint also has a message-only wrapper without generic Code/Success.
        // Its consumer reads Data.FullName; do not mistake that wrapper for the actual identity.
        response.beneficiaryText("Message")?.let { message ->
            val normalized = Normalizer.normalize(message, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").lowercase(Locale.ROOT)
            if (Regex("\\b(?:invalido|invalida|invalid|incorrecto|incorrecta)\\b|\\bno\\s+(?:valido|valida)\\b").containsMatchIn(normalized)) {
                throw BankApiException("INVALID_DOCUMENT", message)
            }
        }
        return response["Data"]?.takeUnless { it == JsonNull }?.beneficiaryObject() ?: response
    }

    private fun validateDraft(draft: LiveBeneficiaryDraft) {
        val options = catalogs[draft.kind] ?: throw BankApiException("OPTIONS_REQUIRED", message(R.string.msg_load_the_bank_options_before_continuing))
        val number = draft.contractNumber.trim()
        val maximum = if (draft.kind == LiveBeneficiaryKind.OTHER_BANK) 30 else 34
        if (!number.matches(Regex("[0-9]{4,$maximum}"))) throw BankApiException("INVALID_ACCOUNT", message(R.string.msg_enter_a_valid_account_number_of_to_digits, maximum))
        if (draft.alias.length > 100 || draft.comment.length > 200 || draft.alias.any(Char::isISOControl) || draft.comment.any(Char::isISOControl)) throw BankApiException("INVALID_TEXT", message(R.string.msg_review_the_entered_alias_and_comment))
        if (draft.sendNotification && !draft.notificationInfo.trim().matches(Regex("[^\\s@]+@[^\\s@]+\\.[^\\s@]+"))) throw BankApiException("INVALID_EMAIL", message(R.string.msg_write_the_email_to_which_you_want_to_send))
        if (draft.kind == LiveBeneficiaryKind.SAME_BANK) return
        if (draft.bank == null || options.banks.none { it == draft.bank } || draft.accountType == null || options.accountTypes.none { it == draft.accountType }) throw BankApiException("INVALID_BANK_OPTIONS", message(R.string.msg_select_a_bank_and_account_type_returned_by_the))
        val type = draft.accountType.beneficiaryText("shortName") ?: throw malformedBeneficiary()
        val selected = selectedCurrencies(draft.currencies, options.currencies, allowEmpty = false)
        if (type != "CC" && selected.size != 1) throw BankApiException("INVALID_CURRENCY", message(R.string.msg_select_a_single_currency_for_this_account))
        if (type == "CC" && selected.any { it.beneficiaryText("shortName") == "EUR" }) throw BankApiException("INVALID_CURRENCY", message(R.string.msg_the_bank_form_does_not_offer_eur_for_this))
        val document = DOCUMENT_TYPES.find { it.beneficiaryText("value") == draft.identificationType } ?: throw BankApiException("INVALID_DOCUMENT", message(R.string.msg_select_a_supported_identification_type))
        val documentNumber = draft.identificationNumber.trim()
        val minimum = document.getValue("minLength").jsonPrimitive.int
        val maximumLength = document.getValue("maxLength").jsonPrimitive.int
        if (documentNumber.length !in minimum..maximumLength || !documentNumber.matches(Regex(document.beneficiaryText("pattern")!!))) throw BankApiException("INVALID_DOCUMENT", message(R.string.msg_review_the_format_and_length_of_the_id))
        if (draft.identificationType !in setOf("CEDULA", "CEDULA_EXT") && draft.customerName.trim().length < 3) throw BankApiException("NAME_REQUIRED", message(R.string.msg_write_the_name_of_the_recipient))
    }

    private fun selectedCurrencies(selected: List<JsonObject>, available: List<JsonObject>, allowEmpty: Boolean): List<JsonObject> {
        val codes = selected.map { it.beneficiaryText("shortName") ?: throw malformedBeneficiary() }
        if ((!allowEmpty && codes.isEmpty()) || codes.toSet().size != codes.size) throw BankApiException("INVALID_CURRENCY", message(R.string.msg_select_the_currencies_offered_by_the_bank_without_duplicating))
        return codes.map { code -> available.find { it.beneficiaryText("shortName") == code } ?: throw BankApiException("INVALID_CURRENCY", message(R.string.msg_the_selected_currency_is_not_available)) }
    }

    private fun ensureRevision(expected: Long) { if (revision != expected) throw BankApiException("BENEFICIARY_CANCELED", message(R.string.msg_the_request_was_cancelled_update_bank_details)) }
    private fun ensurePending(call: Pending, challenge: JsonObject) {
        ensureRevision(call.revision)
        if (pending !== call || (result as? LiveBeneficiaryResult.Challenge)?.data != challenge) throw noBeneficiaryReview()
    }
    private fun ensureWritable() {
        if (guard.isOutstanding() || result is LiveBeneficiaryResult.Unknown) { markUnknown(pending); throw BankApiException("RECONCILIATION_REQUIRED", UNKNOWN_MESSAGE) }
    }
    private fun markUnknown(call: Pending?): LiveBeneficiaryResult.Unknown {
        val completed = result as? LiveBeneficiaryResult.Completed
        val previous = result as? LiveBeneficiaryResult.Unknown
        val kind = call?.kind ?: completed?.kind ?: previous?.kind
        if (unknownKinds.isEmpty()) {
            unknownKinds = kind?.let { setOf(it) } ?: LiveBeneficiaryKind.entries.toSet()
            checkedKinds = emptySet()
        }
        pending = null
        completedReviewId = null
        mediaSelection = null
        return LiveBeneficiaryResult.Unknown(UNKNOWN_MESSAGE, kind, call?.operation ?: completed?.operation ?: previous?.operation, completed?.raw ?: previous?.bankResponse).also { result = it }
    }
    private fun isAmbiguous(error: Exception): Boolean = error !is BankApiException || error.code in setOf("INVALID_RESPONSE", "BENEFICIARY_CANCELED", "REDIRECT", "SAFETY_STORAGE", "SESSION_CLOSED", "SESSION_EXPIRED", "SESSION_CHANGED")
        || (error.httpStatus ?: 0) >= 500 || error.code.startsWith("HTTP_") || (error.requestMayHaveBeenSent && error.httpStatus in setOf(401, 403))

    private companion object {
        const val COMBINED = "CHALLENGE-QUESTIONS-PLUS-TOKEN"
        val UNKNOWN_MESSAGE = message(R.string.msg_we_could_not_confirm_the_result_update_and_check)
        val SINGLE_CHALLENGES = setOf("SOFT_TOKEN", "CHALLENGE-SOFT_TOKEN", "SOFT-TOKEN-AGILISA", "SYMANTEC-TOKEN", "CHALLENGE-TOKEN", "SOFT-TOKEN-SBANKING", "SYMANTEC-SOFT-TOKEN", "SII-TOTP")
        val DOCUMENT_TYPES = listOf(
            document("RNC", "RNC", 9, 9, "[0-9]*"), document("CEDULA", "Cédula", 11, 11, "[0-9]*"),
            document("PASAPORTE", "Pasaporte", 6, 15, "[a-zA-Z0-9]+"), document("CEDULA_EXT", "Cédula Extranjeros", 11, 11, "[0-9]*"),
            document("PASAPORTE_EXT", "Pasaporte Extranjero", 6, 15, "[a-zA-Z0-9]+"),
        )
        fun document(value: String, label: String, minimum: Int, maximum: Int, pattern: String) = buildJsonObject {
            put("value", value); put("label", label); put("minLength", minimum); put("maxLength", maximum); put("pattern", pattern)
        }
    }
}

private fun emptyAddress() = buildJsonObject {
    for (key in listOf("country", "city", "state", "zipCode", "phoneNumber", "swiftCode", "nationality", "address")) put(key, "")
}
private fun JsonElement.beneficiaryObject(): JsonObject = this as? JsonObject ?: throw malformedBeneficiary()
private fun JsonObject.beneficiaryText(key: String): String? = (get(key) as? JsonPrimitive)?.contentOrNull
private fun malformedBeneficiary() = BankApiException("INVALID_RESPONSE", message(R.string.msg_the_bank_returned_unrecognized_beneficiary_information_we_will_not))
private fun noBeneficiaryReview() = BankApiException("NO_REVIEW", message(R.string.msg_check_the_beneficiary_again_before_continuing))
private fun beneficiaryNumeric(value: JsonElement): JsonPrimitive {
    val text = (value as? JsonPrimitive)?.contentOrNull ?: throw malformedBeneficiary()
    if (!text.matches(Regex("[0-9]{1,34}"))) throw malformedBeneficiary()
    return JsonPrimitive(BigInteger(text))
}
private fun bankChallengeId(value: JsonElement, optional: Boolean = false): JsonPrimitive {
    val primitive = value as? JsonPrimitive ?: throw malformedBeneficiary()
    if (!optional && primitive.contentOrNull.isNullOrBlank()) throw malformedBeneficiary()
    if (primitive !is JsonNull && !primitive.isString && primitive.booleanOrNull != null) throw malformedBeneficiary()
    return primitive
}
private fun beneficiaryMedium(row: JsonObject): BankTokenMedium {
    val name = row.beneficiaryText("ShortName")?.takeIf(String::isNotBlank) ?: throw malformedBeneficiary()
    val contacts = row["ContactInfos"] as? JsonArray
    return BankTokenMedium(name, row.beneficiaryText("Label")?.takeIf(String::isNotBlank) ?: name, name == "TOKEN" || (contacts != null && contacts.isEmpty()))
}
private fun beneficiaryData(raw: JsonElement): Pair<String?, JsonElement> {
    if (raw is JsonArray) return null to raw
    val envelope = raw.beneficiaryObject()
    if (!envelope.containsKey("Code") && !envelope.containsKey("Success")) return null to envelope
    val code = envelope.beneficiaryText("Code")
    val success = (envelope["Success"] as? JsonPrimitive)?.booleanOrNull
    if ((code != null && code !in setOf("0000", "0")) || (code == null && success != true)) throw BankApiException(code ?: "BANK_ERROR", envelope.beneficiaryText("Message") ?: message(R.string.msg_the_bank_rejected_the_request))
    return code to (envelope["Data"] ?: throw malformedBeneficiary())
}
