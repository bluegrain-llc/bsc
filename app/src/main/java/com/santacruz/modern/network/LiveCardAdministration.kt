package com.santacruz.modern.network

import com.santacruz.modern.R
import com.santacruz.modern.i18n.*
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.*

data class CardControlReview(val id: String, val card: LiveCard, val control: CardControl, val block: Boolean) {
    val consequence: CharSequence get() = control.consequence(block) ?: message(R.string.msg_continues_on_the_official_channel)
    override fun toString() = "CardControlReview([redacted])"
}
sealed interface CardAdministrationResult {
    data object Idle : CardAdministrationResult
    data class Review(val review: CardControlReview) : CardAdministrationResult
    data class Challenge(val data: JsonObject, val description: CharSequence, val supported: Boolean, val verificationKey: String = UUID.randomUUID().toString(), val receivedSinceMillis: Long = System.currentTimeMillis()) : CardAdministrationResult {
        override fun toString() = "CardChallenge([redacted])"
    }
    data class Contract(val data: JsonObject, val terms: String? = null) : CardAdministrationResult {
        override fun toString() = "CardContract([redacted])"
    }
    data class OfficialChannel(val description: CharSequence) : CardAdministrationResult
    data class Confirmed(val message: CharSequence) : CardAdministrationResult
    data class Rejected(val message: CharSequence) : CardAdministrationResult
    data class Unknown(val message: CharSequence = message(R.string.msg_the_result_of_the_card_change_is_to_be)) : CardAdministrationResult
}

/** Original Visa Actions payload and generic challenge replay; no money/beneficiary guard is cleared. */
class LiveCardAdministration internal constructor(
    private val requestBank: suspend (String, String, JsonObject?, List<Pair<String, String>>) -> JsonElement,
    private val guard: SubmissionGuard = MemorySubmissionGuard(),
) {
    constructor(client: MobileBankClient, guard: SubmissionGuard = MemorySubmissionGuard()) :
        this({ method, path, body, parameters -> client.businessRequest(method, path, body, parameters) }, guard)
    private val requests = Mutex()
    private val lock = Any()
    private var revision = 0L
    private var result: CardAdministrationResult = CardAdministrationResult.Idle
    private var selected: LiveCard? = null
    private var options = emptyList<CardControl>()
    private var pending: CardControlReview? = null
    private var active = false
    private var checked = false
    private suspend fun request(method: String, path: String, body: JsonObject? = null, parameters: List<Pair<String, String>> = emptyList()) =
        requestBank(method, BankProtocol.API + "cab/" + path, body, parameters)
    fun snapshot(): CardAdministrationResult = synchronized(lock) {
        if (guard.isOutstanding() && !active) CardAdministrationResult.Unknown() else result
    }
    fun currentControls(): List<CardControl> = synchronized(lock) { options.toList() }
    fun clear() = synchronized(lock) {
        revision++; selected = null; pending = null; options = emptyList(); checked = false
        result = if (guard.isOutstanding()) CardAdministrationResult.Unknown() else CardAdministrationResult.Idle
    }
    suspend fun load(card: LiveCard): List<CardControl> = requests.withLock {
        val generation = synchronized(lock) { revision }
        if (card.type != LiveCardType.CREDIT) throw officialCardAdministration()
        val controls = readControls(card)
        synchronized(lock) {
            ensureCurrent(generation)
            selected = card; options = controls; checked = true
            if (!guard.isOutstanding() && result !is CardAdministrationResult.Challenge && result !is CardAdministrationResult.Contract) { pending = null; result = CardAdministrationResult.Idle }
        }
        controls
    }
    private suspend fun readControls(card: LiveCard, verifying: CardControl? = null): List<CardControl> {
        val id = card.records["visa"]?.cardText("AccountId") ?: throw officialCardAdministration()
        suspend fun read(path: String) = (cardData(request("GET", path, parameters = listOf("accountId" to id))) as? JsonArray
            ?: throw malformedCard()).map { it as? JsonObject ?: throw malformedCard() }
        val parents = read("getGlobalControlByCard").map { CardControl(it) }
        val children = parents.filter { it.raw.cardBoolean("HasSubFunctions") == true && it.raw.cardText("FunctionName") == "getTransactionControlByCard" }
            .flatMap { parent ->
                try { read("getTransactionControlByCard").map { CardControl(it, parent.name) } }
                catch (cancelled: CancellationException) { throw cancelled }
                catch (failure: Exception) {
                    if (verifying?.parentName == parent.name || failure is BankApiException && failure.code in setOf("LOGIN_REQUIRED", "SESSION_CLOSED", "SESSION_EXPIRED")) throw failure
                    emptyList()
                }
            }
        return parents + children
    }
    fun review(control: CardControl): CardControlReview = synchronized(lock) {
        if (active || guard.isOutstanding() || (result is CardAdministrationResult.Challenge || result is CardAdministrationResult.Contract)) throw BankApiException("CARD_CHANGE_PENDING", message(R.string.msg_complete_or_review_the_pending_card_change))
        val actual = options.singleOrNull { it == control } ?: throw officialCardAdministration()
        val globalBlocked = options.any { it.name == "TCT_GLOBAL" && it.blocked == true }
        if (actual.blocked == null || (actual.raw.cardBoolean("HasSubFunctions") != false && (actual.parentName == null || actual.raw.cardBoolean("HasSubFunctions") == true)) || (globalBlocked && actual.name != "TCT_GLOBAL") || actual.consequence(!actual.blocked!!) == null || options.any { it.name == actual.parentName && it.blocked == true }) throw officialCardAdministration()
        CardControlReview(UUID.randomUUID().toString(), selected ?: throw officialCardAdministration(), actual, !actual.blocked!!).also {
            pending = it; result = CardAdministrationResult.Review(it)
        }
    }
    suspend fun submit(reviewId: String): CardAdministrationResult = requests.withLock {
        val review = synchronized(lock) {
            val current = result as? CardAdministrationResult.Review ?: throw BankApiException("NO_CARD_REVIEW", message(R.string.msg_review_the_change_before_committing_it))
            if (current.review.id != reviewId || pending !== current.review) throw BankApiException("NO_CARD_REVIEW", message(R.string.msg_check_the_change_again))
            current.review
        }
        execute(review, null)
    }
    suspend fun answer(question: String, token: String = question): CardAdministrationResult = requests.withLock {
        val (review, challenge) = synchronized(lock) {
            val challenge = result as? CardAdministrationResult.Challenge ?: throw BankApiException("NO_CHALLENGE", message(R.string.msg_there_is_no_pending_card_validation))
            if (!challenge.supported || question.isBlank() || token.isBlank()) throw BankApiException("CARD_CHALLENGE_REQUIRED", message(R.string.msg_complete_the_validation_required_by_the_bank))
            (pending ?: throw officialCardAdministration()) to challenge
        }
        val answered = JsonObject(challenge.data + mapOf("__answerChallengeId" to JsonPrimitive(question.trim()), "__answerChallengeIdExt" to JsonPrimitive(token.trim())))
        execute(review, answered)
    }
    suspend fun contractTerms(): String = requests.withLock {
        val (generation, contract) = synchronized(lock) { revision to (result as? CardAdministrationResult.Contract ?: throw malformedCard()) }
        val terms = (cardData(requestBank("GET", BankProtocol.API + "digitalWallet/GetContract", null, emptyList())) as? JsonObject)?.cardText("Contract")?.takeIf { it.replace(Regex("<[^>]*>"), " ").replace("&nbsp;", " ").isNotBlank() } ?: throw malformedCard()
        synchronized(lock) { ensureCurrent(generation); result = contract.copy(terms = terms) }; terms
    }
    suspend fun acceptContract(): CardAdministrationResult = requests.withLock {
        val (review, contract) = synchronized(lock) {
            val contract = result as? CardAdministrationResult.Contract ?: throw malformedCard()
            if (contract.terms.isNullOrBlank()) throw malformedCard()
            (pending ?: throw malformedCard()) to contract
        }
        execute(review, contract.data, signContract = true)
    }
    fun acknowledgeReconciled() = synchronized(lock) {
        if (active || !checked || !guard.isOutstanding()) throw BankApiException("CARD_STATUS_REQUIRED", message(R.string.msg_update_the_status_and_confirm_your_review_with_the))
        guard.acknowledgeReconciled(); revision++; pending = null; result = CardAdministrationResult.Idle
    }
    private suspend fun execute(review: CardControlReview, challenge: JsonObject?, signContract: Boolean = false): CardAdministrationResult {
        val generation = synchronized(lock) { active = true; checked = false; revision }
        val startedAtMillis = System.currentTimeMillis()
        var marker: String? = null
        var acknowledged = false
        var sent = false
        try {
            marker = guard.begin()
            if (signContract) {
                sent = true
                cardData(requestBank("POST", BankProtocol.API + "digitalWallet/RecordSignedContract", JsonObject(emptyMap()), emptyList()))
                synchronized(lock) { ensureCurrent(generation) }
                acknowledged = true
            }
            val visa = review.card.records["visa"] ?: throw officialCardAdministration()
            val action = JsonObject(review.control.raw + (if (review.control.parentName != null) mapOf("PreviousShouldDeclineAll" to JsonPrimitive(review.control.blocked!!)) else emptyMap()) + ("ShouldDeclineAll" to JsonPrimitive(review.block)))
            val body = buildJsonObject {
                put("Creditcards", JsonArray(listOf(JsonObject(visa + ("Actions" to JsonArray(listOf(action)))))))
                challenge?.let { put("challenge", it) }
            }
            sent = true
            val raw = request("POST", "changeCreditCardControl", body)
            synchronized(lock) { ensureCurrent(generation) }
            val envelope = raw as? JsonObject ?: throw malformedCard()
            val code = envelope.cardText("Code")
            if (code in setOf("SEC-0001", "SEC-0002", "SEC-0003")) {
                val data = envelope["Data"] as? JsonObject ?: throw malformedCard()
                val type = data.cardText("__type")
                if (data.isEmpty()) throw malformedCard()
                if (code != "SEC-0003") {
                    val id = data["__challengeId"] as? JsonPrimitive ?: throw malformedCard()
                    if (id is JsonNull || id.contentOrNull.isNullOrBlank() || (!id.isString && id.booleanOrNull != null)) throw malformedCard()
                }
                val next = if (code == "SEC-0003") CardAdministrationResult.Contract(data)
                else CardAdministrationResult.Challenge(data, envelope.cardText("Message") ?: message(R.string.msg_complete_the_bank_validation),
                    type in setOf("SMS", "TOKEN", "OTP", "SII-TOTP", "QUESTIONS", "CHALLENGE-QUESTIONS", "CHALLENGE-QUESTIONS-PLUS-TOKEN"), receivedSinceMillis = startedAtMillis)
                synchronized(lock) { ensureCurrent(generation); guard.resolve(marker); result = next }
                return next
            }
            cardData(raw)
            // A callback alone is insufficient: refresh the same bank control and compare its state.
            acknowledged = true
            val controls = readControls(review.card, review.control)
            if (controls.singleOrNull { it.name == review.control.name && it.parentName == review.control.parentName }?.blocked != review.block) throw malformedCard()
            return synchronized(lock) {
                ensureCurrent(generation); guard.resolve(marker); options = controls; pending = null; checked = true
                CardAdministrationResult.Confirmed(message(R.string.msg_the_bank_confirmed_and_updated_the_change_of, review.control.label)).also { result = it }
            }
        } catch (cancelled: CancellationException) {
            synchronized(lock) { if (sent && marker != null) result = CardAdministrationResult.Unknown() }
            throw cancelled
        } catch (error: Exception) {
            return synchronized(lock) {
                val definiteRejection = !acknowledged && error is BankApiException && error.httpStatus?.let { it in 400..499 && it !in setOf(401, 408) } != false &&
                    !error.requestMayHaveBeenSent && error.code !in setOf("SESSION_CLOSED", "SESSION_EXPIRED", "LOGIN_REQUIRED", "INVALID_CARD_RESPONSE", "INVALID_RESPONSE", "REDIRECT", "UNKNOWN_OUTCOME", "SAFETY_STORAGE")
                if (revision != generation || (sent && !definiteRejection)) {
                    CardAdministrationResult.Unknown().also { result = it }
                } else {
                    marker?.let(guard::resolve); pending = null
                    CardAdministrationResult.Rejected(error.displayMessage ?: message(R.string.msg_the_bank_rejected_the_change)).also { result = it }
                }
            }
        } finally { synchronized(lock) { active = false } }
    }
    private fun ensureCurrent(generation: Long) { if (revision != generation) throw CancellationException("Closed card administration") }
}

internal fun cardControlConsequence(name: String, block: Boolean): CharSequence? {
    val use = when (name) {
        "TCT_GLOBAL" -> message(R.string.msg_shares_of_this_card)
        "TCT_ATM_WITHDRAW" -> message(R.string.msg_atm_withdrawals)
        "TCT_AUTO_PAY" -> message(R.string.msg_recurring_payments)
        "TCT_CROSS_BORDER" -> message(R.string.msg_foreign_transactions)
        "TCT_E_COMMERCE" -> message(R.string.msg_purchases_in_stores)
        "TCT_CONTACTLESS", "TCT_CROSS_BORDERx" -> message(R.string.msg_contactless_payments)
        else -> return null
    }
    return message(R.string.msg_according_to_the_bank_s_control, if (block) message(R.string.msg_suspend) else message(R.string.msg_enable), use)
}
private fun officialCardAdministration() = BankApiException("OFFICIAL_CHANNEL", message(R.string.msg_this_card_service_requires_the_bank_s_official_channel))

internal fun CardControl.consequence(block: Boolean): CharSequence? = cardControlConsequence(name, block)
    ?: if (parentName != null && raw.cardText("ControlDescription") != null) message(R.string.msg_according_to_the_bank_s_control,
        message(if (block) R.string.msg_suspend else R.string.msg_enable), label) else null
internal fun CardControl.canEdit() = blocked != null && consequence(blocked != true) != null &&
    (raw.cardBoolean("HasSubFunctions") == false || parentName != null && raw.cardBoolean("HasSubFunctions") == null)
