package com.santacruz.modern.network

import com.santacruz.modern.R
import com.santacruz.modern.i18n.*
import com.santacruz.modern.data.Account
import com.santacruz.modern.data.Currency
import java.math.BigDecimal
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.*

enum class LiveProductType { DEPOSIT, CREDIT_CARD, OTHER }
enum class LiveCardType { DEBIT, CREDIT, UNKNOWN }

/** Live bank identities and capabilities never enter Account persistence. */
data class LiveAccountProduct(val account: Account, val raw: JsonObject) {
    val supportsStatements: Boolean get() = raw.cardText("accountType") in STATEMENT_ACCOUNT_TYPES
    val profileId: String get() = account.number
    val bankAccountId: String? get() = raw.cardIdentity("accountId") ?: raw.cardIdentity("Id")
    val type: LiveProductType get() = when (raw.cardText("accountType")) {
        "SAVINGS", "CHECKING", "ACCOUNT" -> LiveProductType.DEPOSIT
        "CREDITCARD" -> LiveProductType.CREDIT_CARD
        else -> LiveProductType.OTHER
    }
    val functions: JsonObject get() = raw["functions"] as? JsonObject ?: JsonObject(emptyMap())
    override fun toString() = "LiveAccountProduct($type, [redacted])"
}

data class CardBalance(val currency: Currency, val debtMinor: Long?, val availableMinor: Long?,
    val minimumMinor: Long? = null, val dueDate: String? = null) {
    override fun toString() = "CardBalance($currency, [redacted])"
}
data class CardCapabilities(val payment: Boolean, val canReadUsageControls: Boolean)

data class LiveCard(
    val identity: String,
    val type: LiveCardType,
    val brand: CharSequence,
    val lastFour: String?,
    val status: CharSequence,
    val accountIds: Set<String> = emptySet(),
    val profileIds: Set<String> = emptySet(),
    val balances: List<CardBalance> = emptyList(),
    val paymentEligible: Boolean = false,
    val records: Map<String, JsonObject> = emptyMap(),
) {
    val capabilities: CardCapabilities get() = CardCapabilities(paymentEligible, type == LiveCardType.CREDIT && records.containsKey("visa"))
    // Display bank-supplied fields only. Masked suffixes and product numbers are never reconstructed into a PAN.
    val cardIdentifier: String? get() = records.values.asSequence().mapNotNull { row ->
        row.cardIdentity("cardId") ?: row.cardIdentity("id") ?: row.cardIdentity("AccountId")
    }.distinct().toList().singleOrNull()
    val fullCardNumber: String? get() = records.values.asSequence().mapNotNull { row ->
        (row.cardText("cardNumber") ?: row.cardText("fullCardNumber") ?: row.cardText("PAN"))
            ?.replace(" ", "")?.takeIf { it.matches(Regex("[0-9]{13,19}")) }
    }.distinct().toList().singleOrNull()
    val holderName: String? get() = records.values.asSequence().mapNotNull { row ->
        row.cardText("cardHolderName") ?: row.cardText("cardholderName") ?: row.cardText("holderName") ?: row.cardText("nameOnCard")
    }.distinct().toList().singleOrNull()
    val maskedNumber: String get() = "•••• ${lastFour ?: "••••"}"
    val typeLabel: CharSequence get() = when (type) { LiveCardType.CREDIT -> message(R.string.demo_credit_card); LiveCardType.DEBIT -> message(R.string.demo_debit_card); else -> message(R.string.msg_card) }
    fun linkedProducts(products: List<LiveAccountProduct>): List<LiveAccountProduct> = products.filter {
        it.profileId in profileIds || it.bankAccountId?.let(accountIds::contains) == true
    }
    fun paymentPayees(options: LiveTransferOptions): List<LiveParty> {
        if (type != LiveCardType.CREDIT || options.kind != LiveTransferKind.CREDIT_CARD) return emptyList()
        return options.payees.filter { payee ->
            val contract = payee.raw.cardText("number") ?: payee.raw.cardText("accountNumber")
            // The original PAYCREDITCARD context sends this exact number as payeeNumber.
            payee.normalizedType in setOf("CREDIT_CARD", "CREDITCARD") && (
                contract != null && (contract in profileIds || records.values.any { it.cardText("number") == contract }) ||
                payee.raw.cardIdentity("cardId")?.let { id -> records.values.any { it.cardText("cardId") == id } } == true)
        }
    }
    override fun toString() = "LiveCard($type, [redacted])"
}

data class CardCatalogue(val cards: List<LiveCard>, val failures: List<String>) {
    fun loadedCards(): List<LiveCard> = cards.filter { card ->
        card.lastFour != null && card.records.keys.any { !it.startsWith("summary:") }
    }
}
data class CardControl(val raw: JsonObject, val parentName: String? = null) {
    val name get() = raw.cardText("ControlName") ?: ""
    val label get() = raw.cardText("ControlDescription") ?: name
    val blocked get() = raw.cardBoolean("ShouldDeclineAll")
    override fun toString() = "CardControl([redacted])"
}

/** Signed, read-only card discovery. Failures stay separate from account summaries. */
class LiveCardService internal constructor(
    private val requestBank: suspend (String, String, JsonObject?, List<Pair<String, String>>) -> JsonElement,
) {
    constructor(client: MobileBankClient) : this({ method, path, body, parameters -> client.businessRequest(method, path, body, parameters) })
    private val requests = Mutex()
    private val lock = Any()
    private var revision = 0L
    private var cache: CardCatalogue? = null
    private var paymentContext: LiveTransferOptions? = null
    fun clear() = synchronized(lock) { revision++; cache = null; paymentContext = null }
    private suspend fun request(method: String, path: String, body: JsonObject? = null, parameters: List<Pair<String, String>> = emptyList()) =
        cardData(requestBank(method, BankProtocol.API + path, body, parameters))

    suspend fun catalogue(products: List<LiveAccountProduct>, refresh: Boolean = false): CardCatalogue = requests.withLock {
        val (generation, previous) = synchronized(lock) { revision to cache }
        if (!refresh && previous != null) return@withLock previous.copy(cards = withSummaryCards(previous.cards, products))
        val cards = mutableListOf<LiveCard>()
        val failures = mutableListOf<String>()
        suspend fun read(source: String, method: String, path: String, key: String? = null) {
            try {
                val data = request(method, path)
                val array = if (key == null) data as? JsonArray else (data as? JsonObject)?.get(key) as? JsonArray
                if (array == null) throw malformedCard()
                cards += array.map { parseCard(it as? JsonObject ?: throw malformedCard(), source) }
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (error: BankApiException) {
                if (error.code in setOf("LOGIN_REQUIRED", "SESSION_CLOSED", "SESSION_EXPIRED")) throw error
                failures += source
            } catch (_: Exception) { failures += source }
        }
        read("cab", "POST", "cab/creditcardsforactivateblock", "CreditCards")
        read("visa", "GET", "cab/getVisaCreditCards")
        // This read does not register, activate or enroll a card in a wallet.
        read("wallet", "GET", "digitalWallet/getCardListNonUI")
        synchronized(lock) {
            if (revision != generation) throw CancellationException("Closed card session")
            cache = CardCatalogue(mergeCards(cards), failures)
            cache!!.copy(cards = withSummaryCards(cards, products))
        }
    }

    suspend fun details(card: LiveCard, products: List<LiveAccountProduct>): LiveCard = requests.withLock {
        val generation = synchronized(lock) { revision }
        val creditProducts = card.linkedProducts(products).filter { it.type == LiveProductType.CREDIT_CARD }
        val balances = creditProducts.map { product ->
            val detail = request("GET", "summary/summary/account/detail/${encodedCardId(product.profileId)}") as? JsonObject ?: throw malformedCard()
            val summary = detail["Summary"] as? JsonObject ?: throw malformedCard()
            val statedCurrency = summary.cardText("accountCurrency")
            if (statedCurrency != null && statedCurrency != product.account.currency.name) throw malformedCard()
            if (creditProducts.any { it.profileId == product.profileId && it.account.currency != product.account.currency } && statedCurrency == null) throw malformedCard()
            balance(summary, product.account.currency)
        }
        synchronized(lock) { if (revision != generation) throw CancellationException("Closed card session") }
        val paymentOptions = if (card.type == LiveCardType.CREDIT) {
            synchronized(lock) { paymentContext } ?: LivePaymentService(requestBank).options(LiveTransferKind.CREDIT_CARD).also {
                synchronized(lock) { if (revision != generation) throw CancellationException("Closed card session"); paymentContext = it }
            }
        } else null
        synchronized(lock) { if (revision != generation) throw CancellationException("Closed card session") }
        card.copy(balances = balances.ifEmpty { card.balances }, paymentEligible = paymentOptions?.let { card.paymentPayees(it).isNotEmpty() } == true)
    }


}

private fun withSummaryCards(cards: List<LiveCard>, products: List<LiveAccountProduct>): List<LiveCard> {
    val linked = cards.map { card ->
        val creditProducts = card.linkedProducts(products).filter { it.type == LiveProductType.CREDIT_CARD }
        card.copy(profileIds = card.profileIds + creditProducts.map { it.profileId },
            balances = creditProducts.map { balance(it.raw, it.account.currency) }.ifEmpty { card.balances })
    }
    // Product summaries represent only products without discovered, bank-linked plastics.
    val missing = products.filter { product -> linked.none { card -> card.type == LiveCardType.CREDIT && product in card.linkedProducts(products) } }
    return mergeCards(linked + summaryCards(missing))
}

internal fun summaryCards(products: List<LiveAccountProduct>): List<LiveCard> = products.filter { it.type == LiveProductType.CREDIT_CARD }.map { product ->
    val raw = product.raw
    LiveCard(raw.cardIdentity("cardId")?.let { "card:$it" } ?: "profile:${product.profileId}", LiveCardType.CREDIT,
        raw.cardText("plasticBrand") ?: message(R.string.msg_card), lastFour(raw.cardText("maskedNumber")), raw.cardText("status") ?: message(R.string.msg_status_not_reported),
        setOfNotNull(product.bankAccountId), setOf(product.profileId), listOf(balance(raw, product.account.currency)), records = mapOf("summary:${product.account.currency}" to raw))
}

internal fun parseCard(row: JsonObject, source: String): LiveCard {
    val id = when (source) {
        "wallet" -> row.cardIdentity("cardId")?.let { "card:$it" } ?: throw malformedCard()
        "visa" -> row.cardIdentity("AccountId")?.let { "visa:$it" } ?: throw malformedCard()
        else -> row.cardIdentity("id")?.let { "cab:$it" } ?: throw malformedCard()
    }
    val type = when (row.cardText("plasticType")?.uppercase()) {
        "CREDIT", "CREDITCARD" -> LiveCardType.CREDIT
        "DEBIT", "DEBITCARD" -> LiveCardType.DEBIT
        else -> if (source == "cab" || source == "visa") LiveCardType.CREDIT else LiveCardType.UNKNOWN
    }
    return LiveCard(id, type, row.cardText("brandName") ?: row.cardText("plasticBrand") ?: row.cardText("BrandName") ?: message(R.string.msg_card),
        lastFour(row.cardText("maskedNumber") ?: row.cardText("MaskedNumber") ?: row.cardText("number")),
        row.cardText("status") ?: message(R.string.msg_status_not_reported), setOfNotNull(if (source == "wallet") row.cardIdentity("accountId") else null),
        records = mapOf((if (source == "visa") source else "$source:${row.cardText("currency").orEmpty()}") to row))
}

/** Only exact confirmed identities merge. Last four digits and currencies are never identity keys. */
internal fun mergeCards(rows: List<LiveCard>): List<LiveCard> = rows.groupBy { it.identity }.values.map { group ->
    val first = group.first()
    val types = group.map { it.type }.filter { it != LiveCardType.UNKNOWN }.distinct()
    first.copy(type = types.singleOrNull() ?: LiveCardType.UNKNOWN,
        brand = group.map { it.brand }.firstOrNull { it != message(R.string.msg_card) } ?: first.brand,
        lastFour = group.mapNotNull { it.lastFour }.distinct().singleOrNull(),
        status = group.map { it.status }.distinct().filter { it != message(R.string.msg_status_not_reported) }.let { if (it.isEmpty()) message(R.string.msg_status_not_reported) else joinText(it, " · ") },
        accountIds = group.flatMap { it.accountIds }.toSet(), profileIds = group.flatMap { it.profileIds }.toSet(),
        balances = group.flatMap { it.balances }.distinct(), records = group.flatMap { it.records.entries }.associate { it.toPair() })
}

internal fun cardData(raw: JsonElement): JsonElement {
    if (raw is JsonArray) return raw
    val obj = raw as? JsonObject ?: throw malformedCard()
    if (!obj.containsKey("Code") && !obj.containsKey("Success")) return obj
    val code = obj.cardText("Code")
    if ((code != null && code !in setOf("0000", "0")) || (code == null && obj.cardBoolean("Success") != true))
        throw BankApiException(code ?: "BANK_ERROR", obj.cardText("Message") ?: message(R.string.msg_the_bank_could_not_complete_the_card_inquiry))
    return obj["Data"] ?: throw malformedCard()
}
internal fun JsonObject.cardText(key: String): String? = (this[key] as? JsonPrimitive)?.takeUnless { it is JsonNull }?.contentOrNull?.takeIf { it.isNotBlank() }
internal fun JsonObject.cardIdentity(key: String): String? {
    val value = this[key] as? JsonPrimitive ?: return null
    if (value is JsonNull || (!value.isString && value.booleanOrNull != null)) return null
    return value.contentOrNull?.takeIf { it.isNotBlank() }
}
internal fun JsonObject.cardBoolean(key: String): Boolean? = (this[key] as? JsonPrimitive)?.booleanOrNull
private fun lastFour(value: String?): String? = value?.takeLast(4)?.takeIf { it.matches(Regex("[0-9]{4}")) }
private fun encodedCardId(value: String): String = java.net.URLEncoder.encode(value, "UTF-8").replace("+", "%20")
internal fun malformedCard() = BankApiException("INVALID_CARD_RESPONSE", message(R.string.msg_unrecognized_card_response_check_the_bank_s_official_channel))
internal fun balance(row: JsonObject, currency: Currency): CardBalance {
    fun minor(key: String): Long? = row[key]?.takeUnless { it is JsonNull }?.let {
        try { BigDecimal((it as? JsonPrimitive)?.content ?: throw malformedCard()).movePointRight(2).longValueExact() }
        catch (_: Exception) { throw malformedCard() }
    }
    return CardBalance(currency, minor("currentBalance"), minor("availableBalance"), minor("minPayment"), row.cardText("paymentDate") ?: row.cardText("dueDate"))
}

/** A card's payment shortcut requires a unique bank payee per currency, never masked digits. */
fun cardPaymentOptions(card: LiveCard, options: LiveTransferOptions): LiveTransferOptions = options.copy(
    accounts = options.accounts.filter { (it.raw.cardText("typeShortName") ?: it.raw.cardText("accountType")) in setOf("SAVINGS", "CHECKING", "ACCOUNT") },
    payees = card.paymentPayees(options))
fun eligibleCardFunding(product: LiveAccountProduct?, options: LiveTransferOptions): Int? {
    if (product?.type != LiveProductType.DEPOSIT) return null
    return options.accounts.withIndex().filter { (_, party) -> party.number == product.account.number && party.currency == product.account.currency.name &&
        (party.raw.cardText("typeShortName") ?: party.raw.cardText("accountType")) in setOf("SAVINGS", "CHECKING", "ACCOUNT") }.singleOrNull()?.index
}
