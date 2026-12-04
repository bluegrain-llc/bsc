package com.santacruz.modern.network

import com.santacruz.modern.R
import com.santacruz.modern.i18n.*
import java.math.BigDecimal
import java.math.BigInteger
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.*

enum class LiveTransferKind(val transactionType: String, internal val contextRoute: String, internal val tokenMotive: String) {
    OWN("TRANSFER", "getMyAccountsPayees", "TRANSFERS_INDIVIDUAL"),
    SAME_BANK("THIRD-PARTY-PAYMENT", "getAccountsThirdPartyPayees", "TRANSFERS_THIRDPARTY"),
    OTHER_BANK("TRANSFER_LBTR_SEND", "getInterbankingPayees", "TRANSFERS_INTERBANKING_LOCAL"),
    CREDIT_CARD("PAYCREDITCARD", "getCreditCardPayees", "PAYMENTS_INDIVIDUAL_CC"),
    SERVICE("PAYSERVICE", "getContractServices", "PAYMENTS_INDIVIDUAL_SERVICES"),
    TAX("PAYTAX", "getPayTaxInfo", "PAYMENTS_INDIVIDUAL_TAXES"),
}

/** Retains the actual payer/payee object; summary-account DTOs have a different bank schema. */
data class LiveParty(val raw: JsonObject) {
    val number: String get() = raw.liveText("number") ?: raw.liveText("accountNumber") ?: throw invalidLiveResponse()
    val currency: String get() = raw.liveText("currency") ?: throw invalidLiveResponse()
    val label: String get() = raw.liveText("alias")?.takeIf(String::isNotBlank) ?: raw.liveText("name")?.takeIf(String::isNotBlank) ?: maskedNumber
    val maskedNumber: String get() = raw.liveText("maskedNumber") ?: "•••• ${number.takeLast(4)}"
    val normalizedType: String? get() = raw.liveText("payeeType") ?: raw.liveText("typeShortName")
    override fun toString(): String = "LiveParty([redacted])"
}

data class LiveTransferOptions(
    val kind: LiveTransferKind,
    val accounts: List<LiveParty>,
    val payees: List<LiveParty>,
    val raw: JsonObject,
    val taxCompanies: List<LiveTaxCompany> = emptyList(),
) {
    override fun toString(): String = "LiveTransferOptions($kind, [redacted])"
}

data class LiveTransferDraft(
    val kind: LiveTransferKind,
    val source: LiveParty,
    val payee: LiveParty,
    val amountMinor: Long,
    val note: String = "",
    val amountToMinor: Long = amountMinor,
    val intertradeNumber: String = "",
    val transactionDate: String = LocalDate.now(ZoneId.of("America/Santo_Domingo")).format(DateTimeFormatter.ofPattern("yyyy/MM/dd")),
    val taxAssessment: LiveTaxAssessment? = null,
) {
    override fun toString(): String = "LiveTransferDraft($kind, [redacted])"
}

data class LivePaymentQuote(
    val id: String,
    val draft: LiveTransferDraft,
    val raw: JsonObject,
    val transactionInfo: JsonObject,
    val payeeInfo: JsonObject,
    val coords: JsonObject = JsonObject(emptyMap()),
    val selectedNetwork: JsonObject? = null,
) {
    val networks: List<JsonObject> get() = (raw["networks"] as? JsonArray)?.map { it.liveObject() } ?: emptyList()
    val destinationCurrency: String get() = payeeInfo.liveText("payeeCurrency") ?: throw invalidLiveResponse()
    override fun toString(): String = "LivePaymentQuote([redacted])"
}

sealed interface LivePaymentResult {
    data object Idle : LivePaymentResult
    data class Review(val quote: LivePaymentQuote) : LivePaymentResult
    data class Challenge(val code: String, val description: CharSequence, val data: JsonObject, val supported: Boolean, val submission: Boolean, val verificationKey: String = UUID.randomUUID().toString(), val receivedSinceMillis: Long = System.currentTimeMillis()) : LivePaymentResult {
        override fun toString(): String = "Challenge($code, [redacted])"
    }
    data class Contract(val description: CharSequence, val data: JsonObject, val termsHtml: String?, val submission: Boolean) : LivePaymentResult {
        override fun toString(): String = "Contract([redacted])"
    }
    data class Completed(val bankCode: String?, val receipt: JsonObject) : LivePaymentResult {
        override fun toString(): String = "Completed($bankCode, [redacted])"
    }
    data class Unknown(val message: CharSequence, val bankReceipt: JsonObject? = null, val bankCode: String? = null) : LivePaymentResult {
        override fun toString(): String = "Unknown([redacted])"
    }
    data class Rejected(val bankCode: String, val message: CharSequence) : LivePaymentResult
}

/**
 * Quote/confirm/challenge state machine recovered from the shipped client.
 * Monetary endpoints are called only by explicit preflight/submit/answer actions; never retried.
 * Successful authenticated response shapes still require validation with the account owner.
 */
class LivePaymentService internal constructor(
    private val requestBank: suspend (method: String, path: String, body: JsonObject?, parameters: List<Pair<String, String>>) -> JsonElement,
    private val guard: SubmissionGuard = MemorySubmissionGuard(),
    private val optionsCache: LiveTransferOptionsCache? = null,
) {
    constructor(client: MobileBankClient, guard: SubmissionGuard = MemorySubmissionGuard(), optionsCache: LiveTransferOptionsCache? = null) : this({ method, path, body, parameters -> client.businessRequest(method, path, body, parameters) }, guard, optionsCache)

    private val requests = Mutex()
    private val lock = Any()
    private var revision = 0L
    private var result: LivePaymentResult = LivePaymentResult.Idle
    private var contexts = emptyMap<LiveTransferKind, LiveTransferOptions>()
    private var balances = emptyMap<BalanceKey, JsonObject>()
    private var pending: Pending? = null
    private var requestActive = false
    private var ambiguousSubmission = false
    private var completedQuoteId: String? = null
    private var deliverySelection: DeliverySelection? = null
    private var taxAssessment: LiveTaxAssessment? = null

    private data class BalanceKey(val kind: LiveTransferKind, val payee: JsonObject)
    private data class Recipient(val number: JsonElement, val type: String, val currency: String, val companyId: JsonElement? = null)
    private data class DeliverySelection(val pending: Pending, val challenge: JsonObject, val rows: Map<String, JsonObject>)

    private suspend fun request(method: String, path: String, body: JsonObject? = null, parameters: List<Pair<String, String>> = emptyList()): JsonElement =
        requestBank(method, path, body, parameters)

    private data class Pending(
        val path: String,
        val body: JsonObject,
        val draft: LiveTransferDraft,
        val quote: LivePaymentQuote?,
        val revision: Long,
        val submission: Boolean,
        val challenge: JsonObject? = null,
        val startedAtMillis: Long = System.currentTimeMillis(),
    )

    fun snapshot(): LivePaymentResult = synchronized(lock) {
        if (guard.isOutstanding() && !requestActive) markUnknown() else result
    }

    /** Logout also calls this; an in-flight response can never restore a canceled quote. */
    fun cancel() = synchronized(lock) {
        revision++
        pending = null
        contexts = emptyMap()
        balances = emptyMap()
        taxAssessment = null
        deliverySelection = null
        completedQuoteId = null
        if (guard.isOutstanding()) markUnknown() else if (!ambiguousSubmission) result = LivePaymentResult.Idle
    }

    /** The UI must expose this only after the owner explicitly checks bank history/status. */
    fun acknowledgeReconciled() = synchronized(lock) {
        if (requestActive) throw BankApiException("REQUEST_ACTIVE", message(R.string.msg_wait_for_the_bank_query_to_finish))
        if (!ambiguousSubmission && !guard.isOutstanding()) throw BankApiException("NO_UNKNOWN_OUTCOME", message(R.string.msg_there_is_no_operation_pending_review))
        guard.acknowledgeReconciled()
        ambiguousSubmission = false
        revision++
        pending = null
        deliverySelection = null
        result = LivePaymentResult.Idle
    }

    suspend fun options(kind: LiveTransferKind): LiveTransferOptions {
        val generation = synchronized(lock) { revision }
        // Session preloads are independent reads; a pending category must not block completed ones.
        val cached = optionsCache?.get(kind)
        return requests.withLock {
            synchronized(lock) { ensureRevision(generation) }
            val options = cached ?: readLiveTransferOptions(kind) {
                request("GET", BankProtocol.API + "payee/${kind.contextRoute}", null)
            }
            synchronized(lock) {
                ensureRevision(generation)
                contexts = contexts + (kind to options)
                balances = balances.filterKeys { it.kind != kind }
                if (kind == LiveTransferKind.TAX) taxAssessment = null
            }
            options
        }
    }

    /** Validation reads the owner's intended tax reference; it never quotes or sends money. */
    suspend fun taxBalance(company: LiveTaxCompany, reference: String): LiveTaxAssessment = requests.withLock {
        val generation = synchronized(lock) {
            taxAssessment = null
            val context = contexts[LiveTransferKind.TAX] ?: throw invalidLiveResponse("TAX_OPTIONS")
            if (context.taxCompanies.count { it == company } != 1) throw invalidLiveResponse("TAX_COMPANY")
            if (!company.accepts(reference)) throw BankApiException("INVALID_TAX_REFERENCE", message(R.string.tax_invalid_reference))
            revision
        }
        val response = liveData(request("POST", BankProtocol.API + "payee/getTaxBalance", buildJsonObject {
            put("PayeesInfo", buildJsonObject {
                put("payeeType", "BILLER")
                put("companyID", numericId(company.raw.getValue("id")))
                put("contractNumber", reference)
                put("currency", company.currency)
            })
        })).second.liveObject()
        val assessment = readLiveTaxAssessment(company, reference, response)
        synchronized(lock) { ensureRevision(generation); taxAssessment = assessment }
        assessment
    }

    fun clearTaxAssessment() = synchronized(lock) { taxAssessment = null }

    /** Bank-owned balances and recipient metadata, never a locally calculated payment limit. */
    suspend fun balance(kind: LiveTransferKind, payee: LiveParty): JsonObject = requests.withLock {
        val generation = synchronized(lock) {
            val context = contexts[kind] ?: throw BankApiException("OPTIONS_REQUIRED", message(R.string.msg_load_the_bank_s_payment_products_before_continuing))
            if (context.payees.none { it.raw == payee.raw }) throw BankApiException("STALE_OPTIONS", message(R.string.msg_the_product_does_not_belong_to_the_bank_s))
            revision
        }
        val parameters = when (kind) {
            LiveTransferKind.CREDIT_CARD -> listOf("payeeNumber" to payee.number, "payeeType" to (payee.normalizedType ?: throw invalidLiveResponse()))
            LiveTransferKind.SERVICE -> listOf("payeeNumber" to payee.number)
            else -> throw BankApiException("UNSUPPORTED_BALANCE", message(R.string.msg_this_operation_does_not_have_a_payment_balance_inquiry))
        }
        val route = if (kind == LiveTransferKind.CREDIT_CARD) "getCreditCardBalance" else "getBillBalance"
        val response = liveData(request("GET", BankProtocol.API + "payee/$route", parameters = parameters)).second
        val raw = response as? JsonObject ?: if (kind == LiveTransferKind.SERVICE) throw invalidBillBalance("ROOT") else throw invalidLiveResponse()
        val values = if (kind == LiveTransferKind.SERVICE) {
            val flattened = raw.toMutableMap()
            val monetary = raw["monetaryInfo"] as? JsonObject ?: throw invalidBillBalance("MONETARY")
            flattened.putAll(monetary)
            for (section in listOf("commisionInfo", "dateInfo", "generalInfo", "turnFieldInfo")) {
                val value = raw[section] ?: continue
                if (value == JsonNull) continue
                flattened.putAll(value as? JsonObject ?: throw invalidBillBalance(section.uppercase(Locale.ROOT)))
            }
            if (raw.containsKey("PaymentDetail")) flattened["PaymentDetail"] = raw.getValue("PaymentDetail") else flattened.remove("PaymentDetail")
            // Some registered billers omit identity fields from the balance response.
            // Reuse only explicit bank-owned contract metadata from this selected payee;
            // its registration `number` is an ID and must never become the contract.
            fun supply(field: String, vararg contextFields: String) {
                if (!(flattened[field] as? JsonPrimitive)?.contentOrNull.isNullOrBlank()) return
                val supplied = listOf(flattened, payee.raw).firstNotNullOfOrNull { fields ->
                    contextFields.firstNotNullOfOrNull { name ->
                        fields[name]?.takeIf { it is JsonPrimitive && !it.contentOrNull.isNullOrBlank() }
                    }
                }
                if (supplied != null) flattened[field] = supplied
            }
            supply("payeeNumber", "payeeNumber", "contractNumber")
            supply("billerAccountType", "billerAccountType", "payeeType")
            supply("currency", "currency", "payeeCurrency")
            JsonObject(flattened).also {
                for (field in listOf("payeeNumber", "billerAccountType", "currency")) {
                    if (it.liveText(field).isNullOrBlank()) throw invalidBillBalance(field.uppercase(Locale.ROOT))
                }
            }
        } else raw
        synchronized(lock) {
            ensureRevision(generation)
            balances = balances + (BalanceKey(kind, payee.raw) to values)
        }
        values
    }

    suspend fun preflight(draft: LiveTransferDraft): LivePaymentResult = requests.withLock {
        val call = synchronized(lock) {
            ensureNoAmbiguousSubmission()
            validateDraft(draft)
            revision++
            completedQuoteId = null
            deliverySelection = null
            result = LivePaymentResult.Idle
            Pending(BankProtocol.API + "payments/checkTransaction", checkBody(draft), draft, null, revision, false).also { pending = it }
        }
        execute(call)
    }

    /** A changed network produces a new quote ID, requiring review of its bank-provided fee. */
    fun selectNetwork(quoteId: String, name: String): LivePaymentQuote = synchronized(lock) {
        if (requestActive) throw BankApiException("REQUEST_ACTIVE", message(R.string.msg_wait_for_the_bank_query_to_finish))
        val current = (result as? LivePaymentResult.Review)?.quote ?: throw noQuote()
        if (current.id != quoteId) throw noQuote()
        val network = current.networks.singleOrNull { it.liveText("name") == name }
            ?: throw BankApiException("INVALID_NETWORK", message(R.string.msg_select_a_network_offered_by_the_bank))
        val commission = network["commissionAmt"] ?: throw invalidLiveResponse()
        validateDecimal(commission, monetary = true)
        val wireless = network["isWireless"] as? JsonPrimitive
        if (wireless?.booleanOrNull == null) throw invalidLiveResponse()
        val updated = current.copy(
            id = UUID.randomUUID().toString(),
            transactionInfo = JsonObject(current.transactionInfo + mapOf(
                "networkCode" to JsonPrimitive(name), "commissionAmount" to commission, "isWireless" to wireless,
            )),
            selectedNetwork = network,
        )
        pending = pending?.copy(quote = updated)
        result = LivePaymentResult.Review(updated)
        updated
    }

    /** Call only after final user confirmation of this exact quote ID. */
    suspend fun submit(quoteId: String): LivePaymentResult = requests.withLock {
        val call = synchronized(lock) {
            ensureNoAmbiguousSubmission()
            if (completedQuoteId == quoteId && result is LivePaymentResult.Completed) return@withLock result
            val quote = (result as? LivePaymentResult.Review)?.quote ?: throw noQuote()
            if (quote.id != quoteId) throw noQuote()
            if (quote.networks.isNotEmpty() && quote.selectedNetwork == null) {
                throw BankApiException("NETWORK_REQUIRED", message(R.string.msg_select_the_network_and_review_its_commission_before_confirming))
            }
            validateFinancialQuote(quote.raw, quote.transactionInfo, quote.draft, quote.destinationCurrency, finalConfirmation = true)
            val body = buildJsonObject {
                put("transactionInfo", quote.transactionInfo)
                put("payeeInfo", quote.payeeInfo)
                put("coords", quote.coords)
            }
            Pending(BankProtocol.API + "payments/submitTransaction", body, quote.draft, quote, revision, true).also { pending = it }
        }
        execute(call)
    }

    suspend fun answerChallenge(answer: String): LivePaymentResult = requests.withLock {
        val call = synchronized(lock) {
            ensureNoAmbiguousSubmission()
            val challenge = result as? LivePaymentResult.Challenge
                ?: throw BankApiException("NO_CHALLENGE", message(R.string.msg_there_is_no_pending_bank_validation))
            if (!challenge.supported) throw BankApiException("UNSUPPORTED_CHALLENGE", message(R.string.msg_this_validation_requires_the_bank_s_official_channel))
            if (answer.isBlank() || answer.length > 512) throw BankApiException("ANSWER_REQUIRED", message(R.string.msg_write_the_response_requested_by_the_bank))
            val original = pending ?: throw noQuote()
            val filled = JsonObject(challenge.data + mapOf(
                "__answerChallengeId" to JsonPrimitive(answer), "__answerChallengeIdExt" to JsonPrimitive(answer),
            ))
            original.copy(body = JsonObject(original.body + ("challenge" to filled)), challenge = filled).also { pending = it }
        }
        execute(call)
    }

    /** Reads bank-offered verification choices. This never sends a code or replays a payment. */
    suspend fun supportedMedia(): List<BankTokenMedium> = requests.withLock {
        val (original, challenge) = synchronized(lock) {
            ensureNoAmbiguousSubmission()
            deliverySelection = null
            if (result is LivePaymentResult.Contract) return@withLock emptyList()
            val current = result as? LivePaymentResult.Challenge
                ?: throw BankApiException("NO_CHALLENGE", message(R.string.msg_there_is_no_pending_bank_validation))
            val call = pending ?: throw noQuote()
            if (current.code !in setOf("SEC-0001", "SEC-0002")) throw BankApiException("NO_CHALLENGE", message(R.string.msg_there_is_no_pending_bank_validation))
            val type = current.data.liveText("__type") ?: throw invalidLiveResponse()
            if (type in NO_DELIVERY_CHALLENGES || type !in STRING_CHALLENGES) return@withLock emptyList()
            call to current
        }
        val data = liveData(request("GET", BankProtocol.API + "customer/GetCustomerAllowedMedias",
            parameters = listOf("motive" to original.draft.kind.tokenMotive))).second.liveObject()
        val rows = linkedMapOf<String, JsonObject>()
        for (element in data["Medias"] as? JsonArray ?: throw invalidLiveResponse()) {
            val row = element.liveObject()
            val name = row.liveText("ShortName")?.takeIf(String::isNotBlank) ?: throw invalidLiveResponse()
            if (rows.put(name, row) != null) throw invalidLiveResponse()
        }
        synchronized(lock) {
            ensureRevision(original.revision)
            if (pending !== original || (result as? LivePaymentResult.Challenge)?.data != challenge.data) throw noQuote()
            deliverySelection = DeliverySelection(original, challenge.data, rows)
        }
        rows.values.map(::tokenMedium)
    }

    /** Explicit owner action. New IDs affect only the challenge; the payment is not resent. */
    suspend fun requestToken(selected: BankTokenMedium): Unit = requests.withLock {
        if (selected.shortName == "TOKEN") throw BankApiException("TOKEN_MEDIA_UNSUPPORTED", message(R.string.token_bsc_code_help))
        val (original, challenge, medium) = synchronized(lock) {
            ensureNoAmbiguousSubmission()
            val current = result as? LivePaymentResult.Challenge
                ?: throw BankApiException("NO_CHALLENGE", message(R.string.msg_there_is_no_pending_bank_validation))
            val call = pending ?: throw noQuote()
            val offered = deliverySelection
            if (offered == null || offered.pending !== call || offered.challenge != current.data) {
                throw BankApiException("INVALID_TOKEN_MEDIA", message(R.string.msg_load_the_bank_s_shipping_methods_for_this_validation))
            }
            val row = offered.rows[selected.shortName]
                ?: throw BankApiException("INVALID_TOKEN_MEDIA", message(R.string.msg_select_a_method_offered_by_the_bank))
            val actual = tokenMedium(row)
            if (actual != selected || !actual.supported) throw BankApiException("TOKEN_MEDIA_UNSUPPORTED", message(R.string.msg_this_method_requires_selecting_a_contact_on_the_bank))
            Triple(call, current, actual)
        }
        val body = buildJsonObject {
            put("mechanismType", challenge.data.liveText("__type") ?: throw invalidLiveResponse())
            put("media", medium.shortName)
            put("mobileId", 0)
            put("contactInfo", "")
            put("contactInfoValue", "")
            put("motive", original.draft.kind.tokenMotive)
        }
        val data = liveData(request("POST", BankProtocol.API + "device/askToken", body)).second.liveObject()
        val id = data["__challengeId"] as? JsonPrimitive ?: throw invalidLiveResponse()
        if (id.contentOrNull.isNullOrBlank() || (!id.isString && id.booleanOrNull != null)) throw invalidLiveResponse()
        val updated = challenge.data.toMutableMap()
        updated["__challengeId"] = id
        if (data.containsKey("__challengeIdExt")) {
            val extra = data.getValue("__challengeIdExt")
            if (extra !is JsonPrimitive || (extra !is JsonNull && !extra.isString && extra.booleanOrNull != null)) throw invalidLiveResponse()
            updated["__challengeIdExt"] = extra
        } else {
            // Original assigns undefined; compact JSON must omit a stale extension ID.
            updated.remove("__challengeIdExt")
        }
        synchronized(lock) {
            ensureRevision(original.revision)
            if (pending !== original || (result as? LivePaymentResult.Challenge)?.data != challenge.data) throw noQuote()
            val replacement = JsonObject(updated)
            pending = original.copy(challenge = replacement)
            result = challenge.copy(data = replacement)
            deliverySelection = null
        }
    }

    private fun tokenMedium(row: JsonObject): BankTokenMedium {
        val name = row.liveText("ShortName")?.takeIf(String::isNotBlank) ?: throw invalidLiveResponse()
        val contacts = row["ContactInfos"] as? JsonArray
        return BankTokenMedium(name, row.liveText("Label")?.takeIf(String::isNotBlank) ?: name,
            supported = name == "TOKEN" || (contacts != null && contacts.isEmpty()))
    }

    /** Fetches actual terms; blank or malformed terms can never imply acceptance. */
    suspend fun contractTerms(): String = requests.withLock {
        val current = synchronized(lock) {
            (result as? LivePaymentResult.Contract) ?: throw BankApiException("NO_CONTRACT", message(R.string.msg_there_is_no_pending_banking_contract))
        }
        val generation = synchronized(lock) { revision }
        val data = liveData(request("GET", BankProtocol.API + "digitalWallet/GetContract", null)).second.liveObject()
        val terms = data.liveText("Contract")?.takeIf(String::isNotBlank)
            ?: throw BankApiException("INVALID_CONTRACT", message(R.string.msg_the_bank_did_not_return_the_terms_of_the))
        synchronized(lock) {
            ensureRevision(generation)
            result = current.copy(termsHtml = terms)
        }
        terms
    }

    /** User acceptance is an explicit action after contractTerms; never inferred from server data. */
    suspend fun acceptContract(): LivePaymentResult = requests.withLock {
        val call = synchronized(lock) {
            ensureNoAmbiguousSubmission()
            val contract = result as? LivePaymentResult.Contract
                ?: throw BankApiException("NO_CONTRACT", message(R.string.msg_there_is_no_pending_banking_contract))
            if (contract.termsHtml.isNullOrBlank()) throw BankApiException("CONTRACT_REQUIRED", message(R.string.msg_read_the_terms_sent_by_the_bank_before_accepting))
            pending ?: throw noQuote()
        }
        // Explicit contract signing is a separate bank mutation. Rejection never replays payment.
        liveData(request("POST", BankProtocol.API + "digitalWallet/RecordSignedContract", JsonObject(emptyMap())))
        synchronized(lock) { ensureRevision(call.revision) }
        val replay = call.copy(body = JsonObject(call.body + ("challenge" to (call.challenge ?: throw invalidLiveResponse()))))
        synchronized(lock) { pending = replay }
        execute(replay)
    }

    private suspend fun execute(call: Pending): LivePaymentResult {
        synchronized(lock) {
            ensureRevision(call.revision)
            requestActive = true
        }
        var marker: String? = null
        var sent = false
        return try {
            // A durable opaque marker must exist before any monetary request/replay is sent.
            if (call.submission) marker = guard.begin()
            sent = true
            val raw = try { request("POST", call.path, call.body) }
            catch (failure: BankApiException) {
                if (!call.submission && failure.code == "INVALID_RESPONSE") throw invalidLiveResponse("QUOTE_RESPONSE")
                throw failure
            }
            synchronized(lock) {
                ensureRevision(call.revision)
                val interpreted = interpret(call, raw)
                // Keep an acknowledged receipt available if durable guard cleanup fails.
                result = interpreted
                marker?.let(guard::resolve)
                interpreted
            }
        } catch (cause: CancellationException) {
            synchronized(lock) {
                if (call.submission && sent) markUnknown() else if (call.revision == revision) { pending = null; result = LivePaymentResult.Idle }
            }
            throw cause
        } catch (cause: Exception) {
            synchronized(lock) {
                if (call.submission && sent && (cause !is BankApiException || cause.code in AMBIGUOUS_CODES || cause.code.startsWith("HTTP_")
                        || (cause.httpStatus ?: 0) >= 500
                        || (cause.requestMayHaveBeenSent && (cause.code in AMBIGUOUS_SESSION_CODES || cause.httpStatus in setOf(401, 403))))) {
                    markUnknown()
                } else if (call.revision != revision) {
                    throw cause
                } else {
                    pending = null
                    if (cause is BankApiException) {
                        try {
                            marker?.let(guard::resolve)
                            LivePaymentResult.Rejected(cause.code, cause.displayMessage ?: message(R.string.msg_the_bank_rejected_the_request)).also { result = it }
                        } catch (_: Exception) { markUnknown() }
                    } else {
                        result = LivePaymentResult.Idle
                        throw cause
                    }
                }
            }
        } finally {
            synchronized(lock) { requestActive = false }
        }
    }

    private fun interpret(call: Pending, raw: JsonElement): LivePaymentResult {
        deliverySelection = null
        val response = raw as? JsonObject ?: throw invalidLiveResponse(if (call.submission) null else "QUOTE_ROOT")
        val code = response.liveText("Code")
        if (code in setOf("SEC-0001", "SEC-0002", "SEC-0003")) {
            val challenge = response["Data"]?.liveObject() ?: throw invalidLiveResponse()
            if (challenge.isEmpty()) throw invalidLiveResponse()
            pending = call.copy(challenge = challenge)
            val description = response.liveText("Message") ?: response.liveText("Description") ?: message(R.string.msg_complete_the_validation_required_by_the_bank)
            if (code == "SEC-0003") return LivePaymentResult.Contract(description, challenge, null, call.submission)
            val type = challenge.liveText("__type") ?: throw invalidLiveResponse()
            val id = challenge["__challengeId"] as? JsonPrimitive ?: throw invalidLiveResponse()
            if (id.contentOrNull.isNullOrBlank() || (!id.isString && id.booleanOrNull != null)) throw invalidLiveResponse()
            challenge["__challengeIdExt"]?.let { extra ->
                if (extra !is JsonPrimitive || (extra !is JsonNull && !extra.isString && extra.booleanOrNull != null)) throw invalidLiveResponse()
            }
            val supported = type in STRING_CHALLENGES || (type in SCALAR_QUESTION_CHALLENGES
                && (challenge["__challengeContent"] as? JsonPrimitive)?.let { it.isString && !it.contentOrNull.isNullOrBlank() } == true)
            return LivePaymentResult.Challenge(code!!, description, challenge, supported, call.submission, receivedSinceMillis = call.startedAtMillis)
        }
        val (bankCode, data) = try { liveData(raw) }
        catch (failure: BankApiException) {
            if (!call.submission && failure.code == "INVALID_RESPONSE") throw invalidLiveResponse("QUOTE_ENVELOPE")
            throw failure
        }
        val body = data as? JsonObject ?: throw invalidLiveResponse(if (call.submission) null else "QUOTE_DATA")
        if (!call.submission) {
            val quote = buildQuote(call.draft, body)
            pending = call.copy(quote = quote, challenge = null)
            return LivePaymentResult.Review(quote)
        }
        val transactionId = body.liveText("transactionID") ?: body.liveText("transactionId")
        if (transactionId.isNullOrBlank() || transactionId == "0") throw invalidLiveResponse()
        pending = null
        completedQuoteId = call.quote?.id
        return LivePaymentResult.Completed(bankCode, body)
    }

    private fun buildQuote(draft: LiveTransferDraft, raw: JsonObject): LivePaymentQuote {
        val preflight = checkBody(draft)
        val fields = preflight + mapOf(
            "transactionDate" to JsonPrimitive(draft.transactionDate),
            "comment" to JsonPrimitive(draft.note.trim()),
            "alias" to (draft.payee.raw["alias"] ?: JsonPrimitive("")),
            "name" to (draft.payee.raw["name"] ?: JsonPrimitive("")),
            "email" to (draft.payee.raw["email"] ?: JsonPrimitive("")),
        )
        val transaction = linkedMapOf<String, JsonElement>(
            "isSchedule" to JsonPrimitive(false), "isWireless" to JsonPrimitive(false),
            "approveRequired" to JsonPrimitive(false), "networkCode" to JsonPrimitive(""),
            "moneyMarketTermId" to JsonPrimitive(""),
        )
        val payee = PAYEE_FIELDS.associateWith { JsonPrimitive("") as JsonElement }.toMutableMap()
        for ((key, value) in fields + raw) {
            if (key in TRANSACTION_FIELDS) transaction[key] = value
            if (key in PAYEE_FIELDS) payee[key] = value
        }
        if (draft.kind in setOf(LiveTransferKind.SERVICE, LiveTransferKind.TAX)) {
            val companyId = preflight["companyServiceID"] ?: throw invalidLiveResponse()
            raw["companyServiceID"]?.let { if (!samePartyNumber(it, companyId)) throw invalidLiveResponse("QUOTE_COMPANY") }
            // Original PAYSERVICE submit restores selectedPayee.companyId after quote overlays.
            payee["companyServiceID"] = companyId
        }
        // The packaged callback always restores the selected payee date after merging the quote.
        transaction["transactionDate"] = JsonPrimitive(draft.transactionDate)
        val info = JsonObject(transaction)
        val payeeInfo = JsonObject(payee)
        if (info.liveText("transactionType") != draft.kind.transactionType) throw invalidLiveResponse("QUOTE_TRANSACTION_TYPE")
        if (numericId(info["accountFrom"] ?: throw invalidLiveResponse("QUOTE_SOURCE"), "QUOTE_SOURCE") != numericId(preflight["accountFrom"]!!)) throw invalidLiveResponse("QUOTE_SOURCE")
        if (numericId(payeeInfo["payeeID"] ?: throw invalidLiveResponse("QUOTE_PAYEE_ID"), "QUOTE_PAYEE_ID") != numericId(preflight["payeeID"]!!)) throw invalidLiveResponse("QUOTE_PAYEE_ID")
        if (payeeInfo.liveText("payeeCurrency")?.let(::normalizedCurrency) != preflight.liveText("payeeCurrency")?.let(::normalizedCurrency)) throw invalidLiveResponse("QUOTE_PAYEE_CURRENCY")
        if (payeeInfo.liveText("payeeType") != preflight.liveText("payeeType")) throw invalidLiveResponse("QUOTE_PAYEE_TYPE")
        if (!samePartyNumber(payeeInfo["payeeNumber"] ?: throw invalidLiveResponse("QUOTE_PAYEE_NUMBER"), preflight["payeeNumber"]!!)) throw invalidLiveResponse("QUOTE_PAYEE_NUMBER")
        if (draft.kind in setOf(LiveTransferKind.SERVICE, LiveTransferKind.TAX) && !samePartyNumber(payeeInfo["companyServiceID"] ?: throw invalidLiveResponse("QUOTE_COMPANY"), preflight["companyServiceID"]!!)) throw invalidLiveResponse("QUOTE_COMPANY")
        validateFinancialQuote(raw, info, draft, preflight.liveText("payeeCurrency") ?: throw invalidLiveResponse(), finalConfirmation = false)
        return LivePaymentQuote(UUID.randomUUID().toString(), draft, raw, info, payeeInfo)
    }

    private fun validateFinancialQuote(raw: JsonObject, info: JsonObject, draft: LiveTransferDraft, destinationCurrency: String, finalConfirmation: Boolean) {
        if (raw.containsKey("currencyFrom") && raw.liveText("currencyFrom")?.let(::normalizedCurrency) != normalizedCurrency(draft.source.currency)) throw invalidLiveResponse("QUOTE_SOURCE_CURRENCY")
        if (raw.containsKey("currencyTo") && raw.liveText("currencyTo")?.let(::normalizedCurrency) != normalizedCurrency(destinationCurrency)) throw invalidLiveResponse("QUOTE_DESTINATION_CURRENCY")
        for (field in FINANCIAL_FIELDS) {
            // Same-currency principal may come from the exact request. A foreign-currency
            // debit must be explicitly quoted below. Costs never receive invented defaults.
            val value = info[field]
            val required = field in setOf("amountFrom", "amountTo") || (finalConfirmation && field in setOf("commissionAmount", "electronicTaxAmount"))
            if (value == null || value == JsonNull) {
                if (required) throw BankApiException("INCOMPLETE_QUOTE", message(R.string.msg_the_bank_s_quote_does_not_include_all_amounts))
                continue
            }
            // The reference client carries the bank's computed electronic tax as
            // a decimal through review and submission (getTotalDebigBalance).
            // It need not be an integer number of cents. Principal amounts still
            // require exact minor units; no bank value is rounded or replaced.
            validateDecimal(value, monetary = field !in setOf("exchangeRate", "electronicTaxPercent"),
                positive = field in setOf("amountFrom", "amountTo"), diagnostic = "QUOTE_" + field.uppercase(Locale.ROOT),
                allowFractionalMinorUnits = field == "electronicTaxAmount")
        }
        if (minorFromQuote(info["amountTo"] ?: throw invalidLiveResponse()) != draft.amountToMinor) {
            throw BankApiException("QUOTE_AMOUNT_CHANGED", message(R.string.msg_the_bank_changed_the_destination_amount_review_the_amount))
        }
        if (normalizedCurrency(draft.source.currency) != normalizedCurrency(destinationCurrency)) {
            val quotedDebit = raw["amountFrom"]?.takeUnless { it == JsonNull }
                ?: throw BankApiException("INCOMPLETE_QUOTE", message(R.string.msg_the_bank_did_not_quote_the_original_amount_for))
            validateDecimal(quotedDebit, monetary = true, positive = true)
            validateDecimal(raw["exchangeRate"] ?: throw invalidLiveResponse(), monetary = false, positive = true)
        } else if (minorFromQuote(info["amountFrom"] ?: throw invalidLiveResponse()) != draft.amountMinor) {
            throw BankApiException("QUOTE_AMOUNT_CHANGED", message(R.string.msg_the_bank_changed_the_original_amount_review_the_amount))
        }
        // The reference client offers network selection only for a nonempty array.
        // JSON null, like an omitted value, declares no network choices; costs must
        // still be supplied by the bank before final confirmation.
        val networks = raw["networks"]
        if (networks != null && networks != JsonNull && networks !is JsonArray) throw invalidLiveResponse("QUOTE_NETWORKS")
        if (networks is JsonArray && networks.any { it !is JsonObject }) throw invalidLiveResponse("QUOTE_NETWORKS")
    }

    private fun validateDraft(draft: LiveTransferDraft) {
        if (draft.amountMinor <= 0L || draft.amountToMinor <= 0L) throw BankApiException("INVALID_AMOUNT", message(R.string.msg_the_amount_must_be_greater_than_zero))
        if (draft.note.trim().length > 100 || (draft.note.isNotBlank() && draft.note.trim().length < 3) || draft.note.any(Char::isISOControl)) {
            throw BankApiException("INVALID_NOTE", message(R.string.msg_the_concept_must_be_between_and_characters))
        }
        val context = contexts[draft.kind] ?: throw BankApiException("OPTIONS_REQUIRED", message(R.string.msg_load_the_bank_accounts_and_beneficiaries_before_continuing))
        val validPayee = if (draft.kind == LiveTransferKind.TAX) {
            val assessed = taxAssessment
            assessed != null && draft.taxAssessment === assessed && draft.payee.raw == assessed.payee.raw &&
                draft.amountMinor == assessed.amountMinor && draft.amountToMinor == assessed.amountMinor
        } else context.payees.any { it.raw == draft.payee.raw }
        if (context.accounts.none { it.raw == draft.source.raw } || !validPayee) {
            throw BankApiException("STALE_OPTIONS", message(R.string.msg_the_account_or_beneficiary_does_not_belong_to_the))
        }
        if (isRewardAccount(draft.source)) throw BankApiException("UNSUPPORTED_FUNDING", message(R.string.msg_payment_with_points_requires_the_bank_s_official_channel))
        val recipient = recipient(draft)
        if (draft.source.currency.isBlank() || recipient.currency.isBlank() || recipient.type.isBlank()) throw invalidLiveResponse()
        if (draft.kind in setOf(LiveTransferKind.OWN, LiveTransferKind.SAME_BANK) &&
            numericId(JsonPrimitive(draft.source.number), "INPUT_SOURCE") == numericId(recipient.number, "INPUT_PAYEE_NUMBER")) {
            throw BankApiException("SAME_ACCOUNT", message(R.string.msg_the_source_and_destination_account_must_be_different))
        }
        try { LocalDate.parse(draft.transactionDate, DateTimeFormatter.ofPattern("yyyy/MM/dd")) }
        catch (_: Exception) { throw BankApiException("INVALID_DATE", message(R.string.msg_the_operation_date_is_not_valid)) }
        if (draft.intertradeNumber.isNotEmpty() && !draft.intertradeNumber.matches(Regex("^[a-zA-ZñÑ0-9:]+$"))) {
            throw BankApiException("INVALID_REFERENCE", message(R.string.msg_the_reference_only_allows_letters_numbers_and_colons))
        }
    }

    private fun recipient(draft: LiveTransferDraft): Recipient {
        if (draft.kind == LiveTransferKind.TAX) {
            val assessed = draft.taxAssessment?.takeIf { it === taxAssessment } ?: throw invalidLiveResponse("TAX_VALIDATION")
            return Recipient(JsonPrimitive(assessed.contractNumber), "GL", assessed.currency, assessed.company.raw.getValue("id"))
        }
        if (draft.kind == LiveTransferKind.CREDIT_CARD || draft.kind == LiveTransferKind.SERVICE) {
            val balance = balances[BalanceKey(draft.kind, draft.payee.raw)]
                ?: throw BankApiException("BALANCE_REQUIRED", message(R.string.msg_check_the_product_balance_in_the_bank_before_continuing))
            if (draft.kind == LiveTransferKind.SERVICE) {
                val companyId = draft.payee.raw["companyId"]?.takeUnless { it == JsonNull || (it as? JsonPrimitive)?.contentOrNull.isNullOrBlank() }
                    ?: throw BankApiException("INCOMPLETE_PAYEE", message(R.string.msg_the_bank_did_not_inform_the_service_company_payment))
                return Recipient(balance["payeeNumber"] ?: throw invalidLiveResponse(), balance.liveText("billerAccountType") ?: throw invalidLiveResponse(), balance.liveText("currency") ?: throw invalidLiveResponse(), companyId)
            }
            // CreditCard.html uses updateAmountTo(): unlike services/loans it does not replace
            // the context recipient number/type/currency with balance response properties.
            return Recipient(draft.payee.raw["number"] ?: draft.payee.raw["accountNumber"] ?: throw invalidLiveResponse(), draft.payee.normalizedType ?: throw invalidLiveResponse(), draft.payee.currency)
        }
        return Recipient(draft.payee.raw["payeeNumber"] ?: draft.payee.raw["number"] ?: draft.payee.raw["accountNumber"] ?: throw invalidLiveResponse(), draft.payee.normalizedType ?: throw invalidLiveResponse(), draft.payee.currency)
    }

    private fun checkBody(draft: LiveTransferDraft): JsonObject {
        val recipient = recipient(draft)
        return buildJsonObject {
            put("transactionType", draft.kind.transactionType)
            put("accountFrom", numericId(JsonPrimitive(draft.source.number), "INPUT_SOURCE"))
            put("amountFrom", decimalMinor(draft.amountMinor))
            put("payeeID", numericId(JsonPrimitive(draft.payee.number), "INPUT_PAYEE_ID"))
            put("payeeNumber", recipient.number)
            put("payeeType", recipient.type)
            put("payeeCurrency", recipient.currency)
            put("amountTo", decimalMinor(draft.amountToMinor))
            put("intertradeNumber", draft.intertradeNumber)
            if (draft.kind in setOf(LiveTransferKind.CREDIT_CARD, LiveTransferKind.SERVICE, LiveTransferKind.TAX)) put("actionName", draft.kind.transactionType)
            recipient.companyId?.let { put("companyServiceID", it) }
            draft.payee.raw["contractNumber"]?.takeUnless { it == JsonNull }?.let { put("contractNumber", it) }
            draft.taxAssessment?.takeIf { draft.kind == LiveTransferKind.TAX }?.let { put("contractNumber", it.reference) }
        }
    }

    private fun isRewardAccount(party: LiveParty): Boolean = party.raw.liveText("typeShortName")?.uppercase(Locale.ROOT) == "REWARD"

    private fun ensureRevision(expected: Long) {
        if (revision != expected) throw BankApiException("PAYMENT_CANCELED", message(R.string.msg_the_operation_was_cancelled_reload_the_bank_details))
    }

    private fun ensureNoAmbiguousSubmission() {
        if (ambiguousSubmission || guard.isOutstanding()) {
            markUnknown()
            throw BankApiException("RECONCILIATION_REQUIRED", UNKNOWN_MESSAGE)
        }
    }

    private fun markUnknown(): LivePaymentResult.Unknown {
        val acknowledged = result as? LivePaymentResult.Completed
        val previous = result as? LivePaymentResult.Unknown
        ambiguousSubmission = true
        pending = null
        completedQuoteId = null
        deliverySelection = null
        return LivePaymentResult.Unknown(UNKNOWN_MESSAGE, acknowledged?.receipt ?: previous?.bankReceipt, acknowledged?.bankCode ?: previous?.bankCode).also { result = it }
    }

    private fun noQuote() = BankApiException("NO_QUOTE", message(R.string.msg_quote_is_no_longer_available_check_the_operation_again))

    private companion object {
        val UNKNOWN_MESSAGE = message(R.string.msg_we_could_not_confirm_the_result_review_your_account)
        val AMBIGUOUS_CODES = setOf("INVALID_RESPONSE", "INCOMPLETE_QUOTE", "PAYMENT_CANCELED", "REDIRECT", "SAFETY_STORAGE")
        val AMBIGUOUS_SESSION_CODES = setOf("SESSION_CLOSED", "SESSION_EXPIRED", "SESSION_CHANGED", "AUTH_EXPIRED", "AUTH_REQUIRED", "LOGIN_REQUIRED")
        val STRING_CHALLENGES = setOf("SOFT_TOKEN", "CHALLENGE-SOFT_TOKEN", "SOFT-TOKEN-AGILISA", "SYMANTEC-TOKEN", "CHALLENGE-TOKEN", "SOFT-TOKEN-SBANKING", "SYMANTEC-SOFT-TOKEN", "SII-TOTP")
        val SCALAR_QUESTION_CHALLENGES = setOf("QUESTIONS", "CHALLENGE-QUESTIONS")
        val NO_DELIVERY_CHALLENGES = SCALAR_QUESTION_CHALLENGES + setOf("CHALLENGE-QUESTIONS-PLUS-TOKEN", "SII-TOTP")
        val FINANCIAL_FIELDS = setOf("amountFrom", "amountTo", "taxAmountFrom", "taxAmountTo", "exchangeRate", "electronicTaxAmount", "electronicTaxPercent", "commissionAmount")
        val TRANSACTION_FIELDS = FINANCIAL_FIELDS + setOf("transactionType", "transactionDate", "isSchedule", "isWireless", "accountFrom", "comment", "approveRequired", "networkCode", "moneyMarketTermId", "intertradeNumber")
        val PAYEE_FIELDS = setOf("companyServiceID", "payeeNumber", "payeeType", "payeeCurrency", "alias", "name", "email", "saveForLater", "payeeID", "swiftCode", "identificationType", "identificationNumber")
    }
}

internal suspend fun readLiveTransferOptions(kind: LiveTransferKind, read: suspend () -> JsonElement): LiveTransferOptions {
    val data = liveData(read()).second.liveObject()
    fun rows(key: String): List<LiveParty> = (data[key] as? JsonArray ?: throw invalidLiveResponse()).map {
        LiveParty(it.liveObject()).also { party ->
            if (party.number.isBlank() || party.currency.isBlank()) throw invalidLiveResponse()
        }
    }
    // Reward-point funding has a separate PAYCREDITCARD_REWARD protocol, unsupported here.
    val accounts = rows("Accounts").filterNot { it.raw.liveText("typeShortName")?.uppercase(Locale.ROOT) == "REWARD" }
    if (kind == LiveTransferKind.TAX) {
        val companies = (data["Companies"] as? JsonArray ?: throw invalidLiveResponse("TAX_COMPANIES")).map {
            readLiveTaxCompany(it.liveObject())
        }
        if (companies.map { numericId(it.raw.getValue("id")) }.distinct().size != companies.size) throw invalidLiveResponse("TAX_COMPANIES")
        return LiveTransferOptions(kind, accounts, emptyList(), data, companies)
    }
    return LiveTransferOptions(kind, accounts, rows("Payees"), data)
}

private fun JsonElement.liveObject(): JsonObject = this as? JsonObject ?: throw invalidLiveResponse()
private fun JsonObject.liveText(key: String): String? = (get(key) as? JsonPrimitive)?.contentOrNull
// Diagnostics are fixed schema identifiers, never response values or bank data.
// Keep the error code unchanged: post-send INVALID_RESPONSE remains uncertain.
private fun invalidLiveResponse(diagnostic: String? = null) = BankApiException("INVALID_RESPONSE",
    message(R.string.msg_the_bank_returned_an_unacknowledged_response_an_operation_with).let {
        if (diagnostic == null) it else joinedText(it, " [", diagnostic, "]")
    })
// Only a fixed schema field name enters this code; no bank values, identifiers or response body.
private fun invalidBillBalance(field: String) = BankApiException("SERVICE_BALANCE_" + field, message(R.string.msg_the_bank_returned_an_unacknowledged_response_an_operation_with))
private fun normalizedCurrency(value: String): String = when (val code = value.trim().uppercase(Locale.ROOT)) {
    "RD$", "PESOS" -> "DOP"
    "US$", "DOLARES", "DÓLARES" -> "USD"
    else -> code
}
private fun decimalMinor(minor: Long): JsonPrimitive = JsonPrimitive(BigDecimal.valueOf(minor, 2))
private fun numericId(value: JsonElement, diagnostic: String? = null): JsonPrimitive {
    val text = (value as? JsonPrimitive)?.contentOrNull ?: throw invalidLiveResponse(diagnostic)
    if (!text.matches(Regex("^[0-9]{1,34}$"))) throw invalidLiveResponse(diagnostic)
    return JsonPrimitive(BigInteger(text))
}
private fun samePartyNumber(first: JsonElement, second: JsonElement): Boolean {
    val firstText = (first as? JsonPrimitive)?.contentOrNull ?: return false
    val secondText = (second as? JsonPrimitive)?.contentOrNull ?: return false
    if (firstText.matches(Regex("^[0-9]{1,34}$")) && secondText.matches(Regex("^[0-9]{1,34}$"))) {
        return BigInteger(firstText) == BigInteger(secondText)
    }
    return firstText == secondText
}
private fun minorFromQuote(value: JsonElement): Long = try { BigDecimal(value.jsonPrimitive.content).movePointRight(2).longValueExact() }
catch (_: Exception) { throw invalidLiveResponse() }
private fun validateDecimal(value: JsonElement, monetary: Boolean, positive: Boolean = false, diagnostic: String? = null,
    allowFractionalMinorUnits: Boolean = false) {
    try {
        val number = BigDecimal((value as? JsonPrimitive)?.contentOrNull ?: throw invalidLiveResponse(diagnostic))
        if (number.signum() < 0 || (positive && number.signum() == 0)) throw invalidLiveResponse(diagnostic)
        if (monetary) {
            val minor = number.movePointRight(2)
            if (allowFractionalMinorUnits) {
                if (minor > BigDecimal.valueOf(Long.MAX_VALUE)) throw invalidLiveResponse(diagnostic)
            } else minor.longValueExact()
        }
    } catch (cause: BankApiException) { throw cause }
    catch (_: Exception) { throw invalidLiveResponse(diagnostic) }
}
/** Recognizes raw business objects plus envelopes without treating Success=false as success. */
private fun liveData(raw: JsonElement): Pair<String?, JsonElement> {
    if (raw is JsonArray) return null to raw
    val objectValue = raw.liveObject()
    if (!objectValue.containsKey("Code") && !objectValue.containsKey("Success")) return null to objectValue
    val code = objectValue.liveText("Code")
    val success = (objectValue["Success"] as? JsonPrimitive)?.booleanOrNull
    if ((code != null && code !in setOf("0000", "0")) || (code == null && success != true)) {
        throw BankApiException(code ?: "BANK_ERROR", objectValue.liveText("Message") ?: message(R.string.msg_the_bank_rejected_the_request))
    }
    return code to (objectValue["Data"] ?: throw invalidLiveResponse())
}
