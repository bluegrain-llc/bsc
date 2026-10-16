package com.santacruz.modern.network

import com.santacruz.modern.data.Account
import com.santacruz.modern.data.Currency
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.runCurrent
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

class LiveCardsTest {
    private fun obj(body: String) = BankProtocol.json.parseToJsonElement(body).jsonObject
    private fun product(type: String = "SAVINGS", number: String = "00123456", id: String = "bank-a", currency: Currency = Currency.DOP) =
        LiveAccountProduct(Account(number, "Cuenta ficticia", number, currency, 10000), obj("""{"accountNumber":"$number","accountId":"$id","accountType":"$type","accountCurrency":"$currency","availableBalance":100,"currentBalance":30,"maskedNumber":"****3456"}"""))
    private fun wallet(id: String = "plastic-a", account: String = "bank-a", type: String = "DEBIT", digits: String = "9876") =
        obj("""{"cardId":"$id","accountId":"$account","plasticType":"$type","brandName":"Visa","maskedNumber":"4444********$digits","status":"ACTIVA"}""")
    private class FakeApi {
        val calls = mutableListOf<String>()
        var walletRows = JsonArray(emptyList())
        var cabRows = JsonArray(emptyList())
        var visaRows = JsonArray(emptyList())
        var failCab = false
        var payments = JsonObject(mapOf("Accounts" to JsonArray(emptyList()), "Payees" to JsonArray(emptyList())))
        val service = LiveCardService { method, path, body, params ->
            calls += "$method:${path.substringAfterLast('/')}"
            when (path.substringAfterLast('/')) {
                "creditcardsforactivateblock" -> {
                    assertEquals("POST", method); assertNull(body); assertTrue(params.isEmpty())
                    if (failCab) throw BankApiException("CARD_UNAVAILABLE", "No disponible")
                    JsonObject(mapOf("CreditCards" to cabRows))
                }
                "getVisaCreditCards" -> visaRows
                "getCardListNonUI" -> JsonObject(mapOf("Code" to JsonPrimitive("0000"), "Data" to walletRows))
                "getCreditCardPayees" -> payments
                else -> error("Unexpected fake card route $path")
            }
        }
    }
    @Test fun zeroOneManyCataloguesLoadOnceWithNoPreviewRequests() = runTest {
        val api = FakeApi()
        assertTrue(api.service.catalogue(listOf(product())).cards.isEmpty())
        repeat(8) { api.service.catalogue(listOf(product())) }
        assertEquals(3, api.calls.size)
        api.walletRows = JsonArray(listOf(wallet()))
        assertEquals(1, api.service.catalogue(listOf(product()), true).cards.size)
        api.walletRows = JsonArray((1..5).map { wallet(id = "plastic-$it") })
        val many = api.service.catalogue(listOf(product()), true)
        assertEquals(5, many.cards.size)
        assertTrue(many.cards.all { it.linkedProducts(listOf(product())).single().profileId == "00123456" })
    }
    @Test fun currencyNamesAndLastDigitsNeverEstablishRelationshipsOrIdentity() = runTest {
        val api = FakeApi()
        api.walletRows = JsonArray(listOf(wallet(account = "no-relationship", digits = "3456"), wallet(id = "plastic-b", account = "no-relationship", digits = "3456")))
        val cards = api.service.catalogue(listOf(product())).cards
        assertEquals(2, cards.size)
        assertTrue(cards.all { it.linkedProducts(listOf(product())).isEmpty() })
        assertFalse(cards.first().toString().contains("3456"))
        assertEquals("•••• 3456", cards.first().maskedNumber)
    }
    @Test fun confirmedAccountRelationshipCarriesCreditProductIntoPaymentMatching() = runTest {
        val api = FakeApi()
        val product = product("CREDITCARD", "bank-credit-profile", "bank-credit-id")
        api.walletRows = JsonArray(listOf(wallet(account = "bank-credit-id", type = "CREDIT")))
        val card = api.service.catalogue(listOf(product)).cards.single()
        assertEquals(setOf("bank-credit-profile"), card.profileIds)
        api.payments = obj("""{"Accounts":[],"Payees":[{"number":"bank-credit-profile","currency":"DOP","typeShortName":"CREDIT_CARD"}]}""")
        // This fixture tests identity projection independently of the additional detail read.
        val options = LiveTransferOptions(LiveTransferKind.CREDIT_CARD, emptyList(), listOf(LiveParty(api.payments["Payees"]!!.jsonArray.single().jsonObject)), api.payments)
        assertEquals(1, card.paymentPayees(options).size)
    }
    @Test fun confirmedDuplicateIdentitiesMergeButCurrencyBalancesRemainSeparate() = runTest {
        val dop = product("CREDITCARD", "profile-dop", currency = Currency.DOP)
        val usd = product("CREDITCARD", "profile-usd", currency = Currency.USD)
        val cards = summaryCards(listOf(dop, usd)).map { it.copy(identity = "card:physical-1") }
        val merged = mergeCards(cards + cards)
        assertEquals(1, merged.size)
        assertEquals(setOf("profile-dop", "profile-usd"), merged.single().profileIds)
        assertEquals(listOf(Currency.DOP, Currency.USD), merged.single().balances.map { it.currency })
        assertEquals(2, merged.single().records.size)
    }
    @Test fun cataloguesKeepNamespacesAndDebitCapabilitiesDistinct() = runTest {
        val api = FakeApi()
        api.cabRows = JsonArray(listOf(obj("""{"id":"same","number":"4444444444441234","currency":"DOP"}""")))
        api.visaRows = JsonArray(listOf(obj("""{"AccountId":"same","MaskedNumber":"****1234"}""")))
        api.walletRows = JsonArray(listOf(wallet(id = "same")))
        val cards = api.service.catalogue(listOf(product())).cards
        assertEquals(3, cards.size)
        assertEquals(1, cards.count { it.type == LiveCardType.DEBIT })
        assertEquals(2, cards.count { it.type == LiveCardType.CREDIT })
    }
    @Test fun catalogueFailurePreservesOtherCardsAndOffersExplicitRetry() = runTest {
        val api = FakeApi(); api.failCab = true; api.walletRows = JsonArray(listOf(wallet()))
        val partial = api.service.catalogue(listOf(product()))
        assertEquals(listOf("cab"), partial.failures)
        assertEquals(1, partial.cards.size)
        api.failCab = false
        assertTrue(api.service.catalogue(listOf(product()), true).failures.isEmpty())
        assertEquals(6, api.calls.size)
    }
    @Test fun refreshedSummariesReplaceOldMemoryBalancesAndClearRequeriesAllCatalogues() = runTest {
        val api = FakeApi()
        val original = product("CREDITCARD")
        val updated = original.copy(raw = JsonObject(original.raw + ("availableBalance" to JsonPrimitive(42))))
        assertEquals(10000L, api.service.catalogue(listOf(original)).cards.single().balances.single().availableMinor)
        assertEquals(4200L, api.service.catalogue(listOf(updated)).cards.single().balances.single().availableMinor)
        api.service.clear()
        api.service.catalogue(listOf(updated))
        assertEquals(6, api.calls.size)
    }
    @Test fun exactPayeeSelectionRejectsSimilarDigitsAndNonDepositFunding() {
        val card = LiveCard("cab:x", LiveCardType.CREDIT, "Visa", "1234", "ACTIVA", profileIds = setOf("0000111122221234"))
        fun party(number: String, type: String, currency: String = "DOP") = LiveParty(obj("""{"number":"$number","currency":"$currency","typeShortName":"$type"}"""))
        val right = party("0000111122221234", "CREDIT_CARD")
        val similar = party("9999111122221234", "CREDIT_CARD")
        val dop = party("00123456", "SAVINGS")
        val usd = party("00123456", "SAVINGS", "USD")
        val credit = party("00123456", "CREDITCARD")
        val options = LiveTransferOptions(LiveTransferKind.CREDIT_CARD, listOf(dop, usd, credit), listOf(similar, right), obj("{}"))
        val selected = cardPaymentOptions(card, options)
        assertEquals(listOf(right), selected.payees)
        assertEquals(listOf(dop, usd), selected.accounts)
        assertEquals(0, eligibleCardFunding(product(), selected))
        assertNull(eligibleCardFunding(product("CREDITCARD"), selected))
        assertNull(eligibleCardFunding(product(), options.copy(accounts = listOf(dop, dop))))
        assertTrue(card.copy(type = LiveCardType.DEBIT).paymentPayees(options).isEmpty())
    }
    @Test fun displayCatalogueExcludesProductOnlyAndIncompleteCardRecords() {
        val productOnly = summaryCards(listOf(product("CREDITCARD"))).single()
        val incomplete = parseCard(wallet().let { JsonObject(it - "maskedNumber") }, "wallet")
        val complete = parseCard(wallet(), "wallet")
        assertEquals(listOf(complete), CardCatalogue(listOf(productOnly, incomplete, complete), emptyList()).loadedCards())
    }
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    @Test fun lateCatalogueCannotRecreateLoggedOutCache() = runTest {
        val gate = CompletableDeferred<Unit>()
        var calls = 0
        val service = LiveCardService { _, path, _, _ ->
            calls++
            if (path.endsWith("creditcardsforactivateblock")) { gate.await(); obj("""{"CreditCards":[]}""") } else JsonArray(emptyList())
        }
        val job = launch { try { service.catalogue(listOf(product())) } catch (_: CancellationException) { } }
        runCurrent()
        service.clear()
        gate.complete(Unit)
        job.join()
        service.clear()
        service.catalogue(listOf(product()))
        assertEquals(6, calls)
    }
}
