package com.santacruz.modern.network

import com.santacruz.modern.R
import com.santacruz.modern.i18n.*
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.*

enum class CardOperation(val catalogue: String, val endpoint: String, val title: Int) {
    STATUS("creditcardsforactivateblock", "processactivateblock", R.string.co_status),
    LOST("creditcardsforloststolen", "processloststolen", R.string.msg_report_loss),
    STOLEN("creditcardsforloststolen", "processloststolen", R.string.msg_report_theft),
    TRAVEL("creditcardsfortravel", "processtravelreport", R.string.msg_travel_notice),
}

data class CardDestination(val country: JsonObject, val from: LocalDate, val to: LocalDate, val phone: String) {
    override fun toString() = "CardDestination([redacted])"
}
class CardOperationReview internal constructor(val id: String, val card: JsonObject, val label: CharSequence,
    internal val body: JsonObject, internal val use: String? = null, internal val active: Boolean? = null,
    val destinations: List<CardDestination> = emptyList()) {
    override fun toString() = "CardOperationReview([redacted])"
}
sealed interface CardOperationState {
    data object Editing : CardOperationState
    data class Review(val review: CardOperationReview) : CardOperationState
    data class Challenge(val challenge: CardAdministrationResult.Challenge) : CardOperationState
    data class Contract(val data: JsonObject, val terms: String? = null) : CardOperationState {
        override fun toString() = "CardContract([redacted])"
    }
    data class Completed(val text: CharSequence) : CardOperationState
    data object Unknown : CardOperationState
}

/** Dedicated CAB catalogues establish eligibility; card suffixes never select a write target. */
class LiveCardOperations internal constructor(
    val operation: CardOperation,
    private val requestBank: suspend (String, String, JsonObject?, List<Pair<String, String>>) -> JsonElement,
    private val guard: SubmissionGuard,
    private val today: () -> LocalDate = { LocalDate.now() },
) {
    constructor(operation: CardOperation, client: MobileBankClient, guard: SubmissionGuard) :
        this(operation, { method, path, body, parameters -> client.businessRequest(method, path, body, parameters) }, guard)
    private val mutex = Mutex()
    private val lock = Any()
    private var revision = 0L
    private var state: CardOperationState = CardOperationState.Editing
    private var cards = emptyList<JsonObject>()
    private var countries = emptyList<JsonObject>()
    private var pending: CardOperationReview? = null
    private var checked = false
    private var active = false
    fun snapshot(): CardOperationState = synchronized(lock) { if (guard.isOutstanding()) CardOperationState.Unknown else state }
    fun clear() = synchronized(lock) { revision++; cards = emptyList(); countries = emptyList(); pending = null; checked = false; state = CardOperationState.Editing }
    private fun ensureCurrent(generation: Long) { if (generation != revision) throw CancellationException("Closed card operation") }
    private suspend fun request(method: String, route: String, body: JsonObject? = null) = requestBank(method, BankProtocol.API + route, body, emptyList())
    private suspend fun catalogue(): List<JsonObject> {
        val data = cardData(request("POST", "cab/${operation.catalogue}")) as? JsonObject ?: throw malformedCard()
        return (data["CreditCards"] as? JsonArray ?: throw malformedCard()).map { it as? JsonObject ?: throw malformedCard() }
    }
    suspend fun load(): List<JsonObject> = mutex.withLock {
        val generation = synchronized(lock) { checked = false; revision }
        val loaded = catalogue().filter { validCard(it) }
        synchronized(lock) { ensureCurrent(generation); cards = loaded; checked = true; pending = null; state = CardOperationState.Editing }
        loaded
    }
    suspend fun countries(): List<JsonObject> = mutex.withLock {
        val generation = synchronized(lock) { revision }
        val loaded = (cardData(request("GET", "home/getCountries")) as? JsonArray ?: throw malformedCard()).map {
            (it as? JsonObject)?.takeIf { row -> row.cardIdentity("ID") != null && row.cardText("iscode2") != null && row.cardText("description") != null } ?: throw malformedCard()
        }
        synchronized(lock) { ensureCurrent(generation); countries = loaded }; loaded
    }
    fun uses(card: JsonObject): List<JsonObject> = (card["uses"] as? JsonArray)?.mapNotNull { it as? JsonObject }?.filter {
        it.cardBoolean("active") != null && it.cardText("value") != null && it.cardText("description") != null &&
            allowed(card, if (it.cardBoolean("active") == true) "BLOCK" else "ACTIVATE")
    }.orEmpty()
    fun review(card: JsonObject, use: JsonObject? = null, destinations: List<CardDestination> = emptyList()): CardOperationReview = synchronized(lock) {
        if (active || guard.isOutstanding() || state !is CardOperationState.Editing) throw BankApiException("CARD_CHANGE_PENDING", message(R.string.msg_complete_or_review_the_pending_card_change))
        val actual = cards.singleOrNull { it == card } ?: throw malformedCard()
        val active = if (operation == CardOperation.STATUS) {
            if (use == null || uses(actual).count { it == use } != 1) throw malformedCard()
            !use.cardBoolean("active")!!
        } else null
        if (operation == CardOperation.TRAVEL) {
            if (destinations.isEmpty() || actual.cardText("applyFor") == null) throw malformedCard()
            destinations.forEach {
                if (countries.count { row -> row == it.country } != 1 || it.from < today() || it.to < it.from || !it.phone.matches(Regex("[+0-9 ()-]{5,30}")))
                    throw BankApiException("INVALID_TRAVEL", message(R.string.co_invalid_travel))
            }
        }
        val action = if (operation in setOf(CardOperation.LOST, CardOperation.STOLEN) || active == false) "BLOCK" else "ACTIVATE"
        val scope = when (operation) {
            CardOperation.STATUS -> use!!.getValue("value")
            CardOperation.LOST -> JsonPrimitive("LOST")
            CardOperation.STOLEN -> JsonPrimitive("STOLEN")
            CardOperation.TRAVEL -> actual.getValue("applyFor")
        }
        val row = buildJsonObject {
            put("action", action); put("applyFor", scope)
            listOf("currency", "number", "id").forEach { put(it, actual.getValue(it)) }
            if (operation == CardOperation.TRAVEL) put("countries", JsonArray(destinations.map { destination -> buildJsonObject {
                put("CountryId", destination.country.getValue("ID")); put("CountryCode", destination.country.getValue("iscode2"))
                val format = DateTimeFormatter.ofPattern("yyyy/MM/dd")
                put("DateFrom", destination.from.format(format)); put("DateTo", destination.to.format(format)); put("ContactNumber", destination.phone)
            } }))
        }
        val body = buildJsonObject { put("CreditCards", JsonArray(listOf(row))); if (operation == CardOperation.TRAVEL) put("Reason", "") }
        val label = if (active != null) message(if (active) R.string.msg_enable_70a09 else R.string.msg_suspend_67ad1, use!!.cardText("description")!!) else message(operation.title)
        CardOperationReview(UUID.randomUUID().toString(), actual, label, body, use?.cardText("value"), active, destinations.toList()).also {
            pending = it; state = CardOperationState.Review(it)
        }
    }
    fun edit() = synchronized(lock) {
        if (active || guard.isOutstanding()) throw BankApiException("UNKNOWN_OUTCOME", message(R.string.msg_complete_or_review_the_pending_card_change))
        pending = null; state = CardOperationState.Editing
    }
    suspend fun submit(id: String): CardOperationState = mutex.withLock {
        val review = synchronized(lock) { (state as? CardOperationState.Review)?.review?.takeIf { it.id == id && it === pending } ?: throw malformedCard() }
        execute(review, null)
    }
    suspend fun answer(primary: String, secondary: String = primary): CardOperationState = mutex.withLock {
        val (review, challenge) = synchronized(lock) {
            val challenge = (state as? CardOperationState.Challenge)?.challenge ?: throw malformedCard()
            if (!challenge.supported || primary.isBlank() || secondary.isBlank() || primary.length > 512 || secondary.length > 512 ||
                challenge.data.cardText("__type") == "CHALLENGE-QUESTIONS-PLUS-TOKEN" && (primary.length > 100 || !secondary.matches(Regex("[0-9]{1,6}")))) throw malformedCard()
            (pending ?: throw malformedCard()) to challenge
        }
        execute(review, JsonObject(challenge.data + mapOf("__answerChallengeId" to JsonPrimitive(primary.trim()), "__answerChallengeIdExt" to JsonPrimitive(secondary.trim()))))
    }
    suspend fun contractTerms(): String = mutex.withLock {
        val (generation, contract) = synchronized(lock) { revision to (state as? CardOperationState.Contract ?: throw malformedCard()) }
        val terms = (cardData(request("GET", "digitalWallet/GetContract")) as? JsonObject)?.cardText("Contract")?.takeIf { it.replace(Regex("<[^>]*>"), " ").replace("&nbsp;", " ").isNotBlank() } ?: throw malformedCard()
        synchronized(lock) { ensureCurrent(generation); state = contract.copy(terms = terms) }; terms
    }
    suspend fun acceptContract(): CardOperationState = mutex.withLock {
        val (review, contract) = synchronized(lock) {
            val contract = state as? CardOperationState.Contract ?: throw malformedCard()
            if (contract.terms.isNullOrBlank()) throw malformedCard()
            (pending ?: throw malformedCard()) to contract
        }
        execute(review, contract.data, signContract = true)
    }
    fun acknowledgeReconciled() = synchronized(lock) {
        if (active || !checked || !guard.isOutstanding()) throw BankApiException("CARD_STATUS_REQUIRED", message(R.string.msg_update_the_status_and_confirm_your_review_with_the))
        guard.acknowledgeReconciled(); pending = null; state = CardOperationState.Editing
    }
    private suspend fun execute(review: CardOperationReview, challenge: JsonObject?, signContract: Boolean = false): CardOperationState {
        val generation = synchronized(lock) { active = true; checked = false; revision }
        var marker: String? = null
        var sent = false
        var acknowledged = false
        try {
            marker = guard.begin()
            if (signContract) {
                sent = true
                cardData(request("POST", "digitalWallet/RecordSignedContract", JsonObject(emptyMap())))
                synchronized(lock) { ensureCurrent(generation) }
                acknowledged = true
            }
            val started = System.currentTimeMillis()
            val body = if (challenge == null) review.body else JsonObject(review.body + ("challenge" to challenge))
            sent = true
            val raw = request("POST", "cab/${operation.endpoint}", body) as? JsonObject ?: throw malformedCard()
            synchronized(lock) { ensureCurrent(generation) }
            val code = raw.cardText("Code")
            if (code in setOf("SEC-0001", "SEC-0002", "SEC-0003")) {
                val data = raw["Data"] as? JsonObject ?: throw malformedCard()
                if (data.isEmpty() || code != "SEC-0003" && data.cardIdentity("__challengeId") == null) throw malformedCard()
                val next = if (code == "SEC-0003") CardOperationState.Contract(data) else CardOperationState.Challenge(CardAdministrationResult.Challenge(
                    data, raw.cardText("Message") ?: message(R.string.msg_complete_the_bank_validation),
                    data.cardText("__type") in setOf("SMS", "TOKEN", "OTP", "SII-TOTP", "QUESTIONS", "CHALLENGE-QUESTIONS", "CHALLENGE-QUESTIONS-PLUS-TOKEN"), receivedSinceMillis = started))
                synchronized(lock) { ensureCurrent(generation); guard.resolve(marker); state = next }; return next
            }
            cardData(raw)
            if (code !in setOf("0", "0000") && raw.cardBoolean("Success") != true) throw malformedCard()
            acknowledged = true
            if (operation == CardOperation.STATUS) {
                val updated = catalogue().singleOrNull { sameCard(it, review.card) } ?: throw malformedCard()
                val use = (updated["uses"] as? JsonArray)?.mapNotNull { it as? JsonObject }?.singleOrNull { it.cardText("value") == review.use }
                if (use?.cardBoolean("active") != review.active) throw malformedCard()
            }
            val next = CardOperationState.Completed(if (operation == CardOperation.STATUS) message(R.string.msg_the_bank_confirmed_and_updated_the_change_of, review.label)
                else joinedText(message(R.string.co_received), raw.cardText("Message")?.let { "\n$it" }.orEmpty()))
            synchronized(lock) { ensureCurrent(generation); guard.resolve(marker); pending = null; state = next }; return next
        } catch (cancelled: CancellationException) {
            if (sent) synchronized(lock) { state = CardOperationState.Unknown }
            throw cancelled
        } catch (failure: Exception) {
            val definite = !acknowledged && failure is BankApiException && !failure.requestMayHaveBeenSent &&
                failure.httpStatus?.let { it in 400..499 && it !in setOf(401, 408) } != false &&
                failure.code !in setOf("SESSION_CLOSED", "SESSION_EXPIRED", "LOGIN_REQUIRED", "INVALID_CARD_RESPONSE", "INVALID_RESPONSE", "REDIRECT", "UNKNOWN_OUTCOME", "SAFETY_STORAGE")
            if (sent && !definite || synchronized(lock) { generation != revision }) {
                synchronized(lock) { state = CardOperationState.Unknown }; return CardOperationState.Unknown
            }
            marker?.let(guard::resolve)
            synchronized(lock) { pending = null; state = CardOperationState.Editing }
            throw failure
        } finally { synchronized(lock) { active = false } }
    }
    private fun allowed(card: JsonObject, action: String) = listOf("action", "applyFor").all { action in card.cardText(it).orEmpty().split('|') }
    private fun validCard(card: JsonObject) = card.cardText("plasticType")?.uppercase() !in setOf("DEBIT", "DEBITCARD", "UNKNOWN") && card.cardIdentity("id") != null && card.cardText("number")?.takeLast(4)?.matches(Regex("[0-9]{4}")) == true && card.cardText("currency") != null
    private fun sameCard(first: JsonObject, second: JsonObject) = listOf("id", "number", "currency").all { first[it] == second[it] }
}
