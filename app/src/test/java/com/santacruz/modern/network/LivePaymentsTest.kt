package com.santacruz.modern.network

import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

class LivePaymentsTest {
    @Test fun registrationIdCollisionDoesNotReplaceTheDestinationAccount() = runBlocking {
        val api = FakeApi().apply {
            val base = context()
            val payee = JsonObject(base["Payees"]!!.jsonArray.single().jsonObject + mapOf(
                "number" to JsonPrimitive("100001"), "payeeNumber" to JsonPrimitive("200002")))
            contextResponse = JsonObject(base + ("Payees" to JsonArray(listOf(payee))))
        }
        val service = api.service()
        val options = service.options(LiveTransferKind.SAME_BANK)
        assertTrue(service.preflight(draft(options)) is LivePaymentResult.Review)
        val body = api.calls.last().body!!
        assertEquals("100001", body["accountFrom"]!!.jsonPrimitive.content)
        assertEquals("100001", body["payeeID"]!!.jsonPrimitive.content)
        assertEquals("200002", body["payeeNumber"]!!.jsonPrimitive.content)
    }

    @Test fun actualSameBankDestinationIsRejectedEvenWithAnotherRegistrationId() = runBlocking {
        for (kind in listOf(LiveTransferKind.OWN, LiveTransferKind.SAME_BANK)) {
            val api = FakeApi().apply {
                val base = context()
                val payee = JsonObject(base["Payees"]!!.jsonArray.single().jsonObject +
                    ("payeeNumber" to JsonPrimitive("0100001")))
                contextResponse = JsonObject(base + ("Payees" to JsonArray(listOf(payee))))
            }
            val service = api.service()
            val options = service.options(kind)
            try { service.preflight(draft(options)); fail("Same destination accepted") }
            catch (failure: BankApiException) { assertEquals("SAME_ACCOUNT", failure.code) }
            assertTrue(api.calls.none { it.path.endsWith("checkTransaction") || it.path.endsWith("submitTransaction") })
        }
    }

    @Test fun anotherBanksAccountNumberMayEqualTheSourceNumber() = runBlocking {
        val api = FakeApi().apply {
            val base = context()
            val payee = JsonObject(base["Payees"]!!.jsonArray.single().jsonObject +
                ("payeeNumber" to JsonPrimitive("100001")))
            contextResponse = JsonObject(base + ("Payees" to JsonArray(listOf(payee))))
        }
        val service = api.service()
        val options = service.options(LiveTransferKind.OTHER_BANK)
        assertTrue(service.preflight(draft(options)) is LivePaymentResult.Review)
        assertEquals("100001", api.calls.last().body!!["payeeNumber"]!!.jsonPrimitive.content)
    }

    @Test fun completedCachedCategoryDoesNotWaitForPendingOwnRead() = runBlocking {
        withTimeout(5_000) {
            val entered = CompletableDeferred<Unit>()
            val release = CompletableDeferred<Unit>()
            val cache = LiveTransferOptionsCache(this) { kind ->
                if (kind == LiveTransferKind.OWN) { entered.complete(Unit); release.await() }
                readLiveTransferOptions(kind) { context() }
            }
            val service = LivePaymentService({ _, _, _, _ -> error("Cached options must not repeat bank reads") }, optionsCache = cache)
            val own = async { service.options(LiveTransferKind.OWN) }
            try {
                entered.await()
                assertEquals(LiveTransferKind.SAME_BANK, service.options(LiveTransferKind.SAME_BANK).kind)
                assertFalse(own.isCompleted)
            } finally { release.complete(Unit) }
            assertEquals(LiveTransferKind.OWN, own.await().kind)
        }
    }

    @Test fun canceledServiceRejectsLateCachedOptions() = runBlocking {
        withTimeout(5_000) {
            val entered = CompletableDeferred<Unit>()
            val release = CompletableDeferred<Unit>()
            val cache = LiveTransferOptionsCache(this) { kind ->
                entered.complete(Unit); release.await()
                readLiveTransferOptions(kind) { context() }
            }
            val service = LivePaymentService({ _, _, _, _ -> error("Cached options must not repeat bank reads") }, optionsCache = cache)
            val response = async {
                try { service.options(LiveTransferKind.OWN); fail("Canceled service accepted cached options") }
                catch (failure: BankApiException) { assertEquals("PAYMENT_CANCELED", failure.code) }
            }
            try { entered.await(); service.cancel() }
            finally { release.complete(Unit) }
            response.await()
            assertEquals(LivePaymentResult.Idle, service.snapshot())
        }
    }

    @Test
    fun loadsExactBankContextsWithoutInventingRecipients() = runBlocking {
        val api = FakeApi()
        val service = api.service()
        for (kind in listOf(LiveTransferKind.OWN, LiveTransferKind.SAME_BANK, LiveTransferKind.OTHER_BANK)) {
            val options = service.options(kind)
            assertEquals(kind, options.kind)
            assertEquals(context(), options.raw)
            assertEquals("Cuenta real de prueba", options.accounts.single().label)
            assertEquals("SAVINGS", options.accounts.single().normalizedType)
            assertEquals("ACCOUNT", options.payees.single().normalizedType)
        }
        assertEquals(listOf("getMyAccountsPayees", "getAccountsThirdPartyPayees", "getInterbankingPayees"), api.calls.map { it.path.substringAfterLast('/') })
        assertTrue(api.calls.all { it.method == "GET" && it.body == null })
    }

    @Test
    fun paymentContextsUseExactCardAndContractServiceRoutes() = runBlocking {
        val api = FakeApi()
        val service = api.service()
        val cards = service.options(LiveTransferKind.CREDIT_CARD)
        val services = service.options(LiveTransferKind.SERVICE)
        assertEquals("PAYCREDITCARD", cards.kind.transactionType)
        assertEquals("PAYSERVICE", services.kind.transactionType)
        assertEquals(listOf("getCreditCardPayees", "getContractServices"), api.calls.map { it.path.substringAfterLast('/') })
        assertTrue(api.calls.all { it.method == "GET" && it.parameters.isEmpty() && it.body == null })
    }

    @Test
    fun cardBalanceQueriesContextIdentifierAndPaymentRetainsContextRecipient() = runBlocking {
        val api = FakeApi().apply {
            contextResponse = paymentContext(LiveTransferKind.CREDIT_CARD)
            cardBalanceResponse = buildJsonObject {
                put("minPayment", JsonPrimitive("25.50")); put("currentBalance", JsonPrimitive("100.00")); put("duePayment", JsonPrimitive("85.75"))
                put("payeeNumber", "unproven-balance-number"); put("currency", "USD"); put("opaqueBalanceField", "retain-bank-data")
            }
        }
        val service = api.service()
        val options = service.options(LiveTransferKind.CREDIT_CARD)
        assertEquals(api.cardBalanceResponse, service.balance(options.kind, options.payees.single()))
        val lookup = api.calls.last()
        assertEquals(BankProtocol.API + "payee/getCreditCardBalance", lookup.path)
        assertEquals(listOf("payeeNumber" to "200002", "payeeType" to "CREDIT_CARD"), lookup.parameters)
        assertEquals("GET", lookup.method)
        assertNull(lookup.body)
        // Custom amounts are submitted to bank preflight; no invented local overpay rule.
        val review = (service.preflight(draft(options)) as LivePaymentResult.Review).quote
        val preflight = api.calls.last().body!!
        assertEquals("PAYCREDITCARD", preflight["transactionType"]!!.jsonPrimitive.content)
        assertEquals("PAYCREDITCARD", preflight["actionName"]!!.jsonPrimitive.content)
        assertEquals("200002", preflight["payeeNumber"]!!.jsonPrimitive.content)
        assertEquals("CREDIT_CARD", preflight["payeeType"]!!.jsonPrimitive.content)
        assertEquals("DOP", preflight["payeeCurrency"]!!.jsonPrimitive.content)
        assertFalse(preflight.containsKey("companyServiceID"))
        assertTrue(service.submit(review.id) is LivePaymentResult.Completed)
        assertEquals("PAYCREDITCARD", api.calls.last().body!!["transactionInfo"]!!.jsonObject["transactionType"]!!.jsonPrimitive.content)
        assertEquals(review.payeeInfo, api.calls.last().body!!["payeeInfo"])
        assertFalse(api.calls.last().body!!.containsKey("actionName"))
    }

    @Test
    fun serviceBalanceFlattensOriginalSectionsAndUsesBankResolvedTargetAndCompany() = runBlocking {
        val api = FakeApi().apply {
            contextResponse = paymentContext(LiveTransferKind.SERVICE)
            checkResponse = JsonObject(quote() + ("companyServiceID" to JsonPrimitive("0771234")))
        }
        val service = api.service()
        val options = service.options(LiveTransferKind.SERVICE)
        val values = service.balance(options.kind, options.payees.single())
        assertEquals(listOf("payeeNumber" to "200002"), api.calls.last().parameters)
        assertEquals(BankProtocol.API + "payee/getBillBalance", api.calls.last().path)
        assertEquals("turn-value", values["overriddenField"]!!.jsonPrimitive.content)
        assertEquals("1250.50", values["duePayment"]!!.jsonPrimitive.content)
        assertEquals(api.billBalanceResponse.jsonObject["monetaryInfo"], values["monetaryInfo"])
        assertEquals(api.billBalanceResponse.jsonObject["PaymentDetail"], values["PaymentDetail"])
        val review = (service.preflight(draft(options)) as LivePaymentResult.Review).quote
        val preflight = api.calls.last().body!!
        assertEquals("PAYSERVICE", preflight["transactionType"]!!.jsonPrimitive.content)
        assertEquals("PAYSERVICE", preflight["actionName"]!!.jsonPrimitive.content)
        assertEquals("200002", preflight["payeeID"].toString())
        assertEquals("contract-801244", preflight["payeeNumber"]!!.jsonPrimitive.content)
        assertEquals("SERVICE-ACCOUNT", preflight["payeeType"]!!.jsonPrimitive.content)
        assertEquals("DOP", preflight["payeeCurrency"]!!.jsonPrimitive.content)
        assertEquals("771234", preflight["companyServiceID"].toString())
        assertTrue(service.submit(review.id) is LivePaymentResult.Completed)
        val sentPayee = api.calls.last().body!!["payeeInfo"]!!.jsonObject
        assertEquals("771234", sentPayee["companyServiceID"].toString())
        assertEquals("contract-801244", sentPayee["payeeNumber"]!!.jsonPrimitive.content)
        assertEquals("200002", sentPayee["payeeID"].toString())
    }

    @Test
    fun serviceCurrencyComesFromResolvedBillAndRequiresActualFxDebitQuote() = runBlocking {
        val api = FakeApi().apply {
            contextResponse = paymentContext(LiveTransferKind.SERVICE)
            billBalanceResponse = billBalance(currency = "USD")
            checkResponse = buildJsonObject {
                put("amountFrom", JsonPrimitive("6000.00")); put("amountTo", JsonPrimitive("100.00")); put("exchangeRate", JsonPrimitive("60.00"))
                put("commissionAmount", JsonPrimitive("2.75")); put("electronicTaxAmount", JsonPrimitive("0.15"))
            }
        }
        val service = api.service()
        val options = service.options(LiveTransferKind.SERVICE)
        service.balance(options.kind, options.payees.single())
        val review = (service.preflight(draft(options, 10_000L)) as LivePaymentResult.Review).quote
        assertEquals("USD", review.destinationCurrency)
        assertEquals("USD", api.calls.last().body!!["payeeCurrency"]!!.jsonPrimitive.content)
        assertEquals("6000.00", review.transactionInfo["amountFrom"]!!.jsonPrimitive.content)
        api.checkResponse = JsonObject(api.checkResponse.jsonObject.filterKeys { it != "amountFrom" })
        assertEquals("INCOMPLETE_QUOTE", (service.preflight(draft(options, 10_000L)) as LivePaymentResult.Rejected).bankCode)
        assertTrue(api.calls.none { it.path.endsWith("submitTransaction") })
    }

    @Test
    fun paymentBalanceIsRequiredAndContextRefreshInvalidatesOldBalance() = runBlocking {
        for (kind in listOf(LiveTransferKind.CREDIT_CARD, LiveTransferKind.SERVICE)) {
            val api = FakeApi().apply { contextResponse = paymentContext(kind) }
            val service = api.service()
            val options = service.options(kind)
            expectBankError("BALANCE_REQUIRED") { service.preflight(draft(options)) }
            assertTrue(api.calls.none { it.path.endsWith("checkTransaction") })
            service.balance(kind, options.payees.single())
            service.options(kind)
            expectBankError("BALANCE_REQUIRED") { service.preflight(draft(options)) }
        }
    }

    @Test
    fun serviceBalanceMissingResolvedRecipientFailsWithoutPaymentRequest() = runBlocking {
        for (missing in listOf("payeeNumber")) {
            val api = FakeApi().apply {
                contextResponse = paymentContext(LiveTransferKind.SERVICE)
                billBalanceResponse = billBalance().let { raw ->
                    JsonObject(raw + ("generalInfo" to JsonObject(raw["generalInfo"]!!.jsonObject.filterKeys { it != missing })))
                }
            }
            val service = api.service()
            val options = service.options(LiveTransferKind.SERVICE)
            expectBankError("SERVICE_BALANCE_" + missing.uppercase(java.util.Locale.ROOT)) { service.balance(options.kind, options.payees.single()) }
            expectBankError("BALANCE_REQUIRED") { service.preflight(draft(options)) }
            assertTrue(api.calls.none { it.path.endsWith("checkTransaction") || it.path.endsWith("submitTransaction") })
        }
    }

    @Test
    fun registeredServiceUsesExplicitContextContractWhenBalanceOmitsIdentity() = runBlocking {
        val api = FakeApi().apply {
            val context = paymentContext(LiveTransferKind.SERVICE)
            val payee = context["Payees"]!!.jsonArray.single().jsonObject
            contextResponse = JsonObject(context + ("Payees" to JsonArray(listOf(JsonObject(payee + mapOf(
                "contractNumber" to JsonPrimitive("registered-contract-42"),
                "billerAccountType" to JsonPrimitive("BILLER-ACCOUNT"),
            ))))))
            billBalanceResponse = JsonObject(billBalance() + ("generalInfo" to buildJsonObject {}))
        }
        val service = api.service()
        val options = service.options(LiveTransferKind.SERVICE)
        val values = service.balance(options.kind, options.payees.single())
        assertEquals("registered-contract-42", values["payeeNumber"]!!.jsonPrimitive.content)
        assertEquals("BILLER-ACCOUNT", values["billerAccountType"]!!.jsonPrimitive.content)
        assertEquals("DOP", values["currency"]!!.jsonPrimitive.content)
        assertTrue(service.preflight(draft(options)) is LivePaymentResult.Review)
        val body = api.calls.last().body!!
        assertEquals("registered-contract-42", body["payeeNumber"]!!.jsonPrimitive.content)
        assertEquals("200002", body["payeeID"]!!.jsonPrimitive.content)
        assertEquals("BILLER-ACCOUNT", body["payeeType"]!!.jsonPrimitive.content)
        assertTrue(api.calls.none { it.path.endsWith("submitTransaction") })
    }

    @Test
    fun balanceContractAliasesTakePriorityOverRegisteredMetadata() = runBlocking {
        val api = FakeApi().apply {
            contextResponse = paymentContext(LiveTransferKind.SERVICE)
            billBalanceResponse = JsonObject(billBalance() + ("generalInfo" to buildJsonObject {
                put("contractNumber", "balance-contract-42"); put("payeeType", "BANK-SERVICE"); put("payeeCurrency", "USD")
            }))
        }
        val service = api.service()
        val options = service.options(LiveTransferKind.SERVICE)
        val values = service.balance(options.kind, options.payees.single())
        assertEquals("balance-contract-42", values["payeeNumber"]!!.jsonPrimitive.content)
        assertEquals("BANK-SERVICE", values["billerAccountType"]!!.jsonPrimitive.content)
        assertEquals("USD", values["currency"]!!.jsonPrimitive.content)
        assertTrue(api.calls.none { it.path.endsWith("checkTransaction") || it.path.endsWith("submitTransaction") })
    }

    @Test
    fun resolvedBalanceIdentityWinsOverRegisteredContextMetadata() = runBlocking {
        val api = FakeApi().apply {
            val context = paymentContext(LiveTransferKind.SERVICE)
            val payee = context["Payees"]!!.jsonArray.single().jsonObject
            contextResponse = JsonObject(context + ("Payees" to JsonArray(listOf(JsonObject(payee + mapOf(
                "contractNumber" to JsonPrimitive("context-contract"), "billerAccountType" to JsonPrimitive("CONTEXT-TYPE"),
            ))))))
        }
        val service = api.service()
        val options = service.options(LiveTransferKind.SERVICE)
        val values = service.balance(options.kind, options.payees.single())
        assertEquals("contract-801244", values["payeeNumber"]!!.jsonPrimitive.content)
        assertEquals("SERVICE-ACCOUNT", values["billerAccountType"]!!.jsonPrimitive.content)
        assertTrue(api.calls.none { it.path.endsWith("checkTransaction") || it.path.endsWith("submitTransaction") })
    }

    @Test
    fun malformedServiceBalanceReportsOnlySchemaFieldAndNeverStartsPayment() = runBlocking {
        for ((field, code) in listOf("monetaryInfo" to "MONETARY", "generalInfo" to "GENERALINFO", "turnFieldInfo" to "TURNFIELDINFO")) {
            val api = FakeApi().apply {
                contextResponse = paymentContext(LiveTransferKind.SERVICE)
                billBalanceResponse = JsonObject(billBalance() + (field to JsonPrimitive("private-fixture-value")))
            }
            val service = api.service()
            val options = service.options(LiveTransferKind.SERVICE)
            try {
                service.balance(options.kind, options.payees.single())
                fail("Expected schema validation")
            } catch (failure: BankApiException) {
                assertEquals("SERVICE_BALANCE_" + code, failure.code)
                assertFalse(failure.code.contains("private-fixture-value"))
            }
            expectBankError("BALANCE_REQUIRED") { service.preflight(draft(options)) }
            assertTrue(api.calls.none { it.path.endsWith("checkTransaction") || it.path.endsWith("submitTransaction") })
        }
    }

    @Test
    fun serviceQuoteCannotReplaceResolvedContractTypeCurrencyOrCompany() = runBlocking {
        for (replacement in listOf(
            "payeeNumber" to JsonPrimitive("another-contract"), "payeeType" to JsonPrimitive("OTHER-PROVIDER"),
            "payeeCurrency" to JsonPrimitive("USD"), "companyServiceID" to JsonPrimitive(777777),
        )) {
            val api = FakeApi().apply { contextResponse = paymentContext(LiveTransferKind.SERVICE); checkResponse = JsonObject(quote() + replacement) }
            val service = api.service()
            val options = service.options(LiveTransferKind.SERVICE)
            service.balance(options.kind, options.payees.single())
            assertTrue(service.preflight(draft(options)) is LivePaymentResult.Rejected)
            assertTrue(api.calls.none { it.path.endsWith("submitTransaction") })
        }
    }

    @Test
    fun rewardPointsAreNeverPresentedAsMonetaryFundingAccounts() = runBlocking {
        val api = FakeApi().apply {
            val cash = paymentContext(LiveTransferKind.CREDIT_CARD)
            val reward = JsonObject(cash["Accounts"]!!.jsonArray.single().jsonObject + mapOf("number" to JsonPrimitive("100003"), "typeShortName" to JsonPrimitive("REWARD")))
            contextResponse = JsonObject(cash + ("Accounts" to JsonArray(cash["Accounts"]!!.jsonArray + reward)))
        }
        val service = api.service()
        val options = service.options(LiveTransferKind.CREDIT_CARD)
        assertEquals(1, options.accounts.size)
        assertEquals(2, options.raw["Accounts"]!!.jsonArray.size)
        service.balance(options.kind, options.payees.single())
        val reward = LiveParty(options.raw["Accounts"]!!.jsonArray.last().jsonObject)
        expectBankError("STALE_OPTIONS") { service.preflight(draft(options).copy(source = reward)) }
        assertTrue(api.calls.none { it.path.endsWith("checkTransaction") })
    }

    @Test
    fun serviceSubmitRetainsUnknownGuardOnTimeout() = runBlocking {
        val guard = MemorySubmissionGuard()
        val api = FakeApi().apply { contextResponse = paymentContext(LiveTransferKind.SERVICE); failSubmit = IOException("lost service-payment response") }
        val service = api.service(guard)
        val options = service.options(LiveTransferKind.SERVICE)
        service.balance(options.kind, options.payees.single())
        val quote = (service.preflight(draft(options)) as LivePaymentResult.Review).quote
        assertTrue(service.submit(quote.id) is LivePaymentResult.Unknown)
        assertTrue(guard.isOutstanding())
        expectBankError("RECONCILIATION_REQUIRED") { service.submit(quote.id) }
        assertEquals(1, api.calls.count { it.path.endsWith("submitTransaction") })
    }

    @Test
    fun preflightSendsExactNumericAmountsAndRetainsOpaqueQuote() = runBlocking {
        val api = FakeApi()
        val service = api.service()
        val options = service.options(LiveTransferKind.OWN)
        val rawQuote = quote().let { JsonObject(it + ("serverOnlyQuoteId" to JsonPrimitive("bank-opaque-value"))) }
        api.checkResponse = rawQuote
        val draft = draft(options, 125_050L)
        val reviewed = service.preflight(draft) as LivePaymentResult.Review
        assertEquals(rawQuote, reviewed.quote.raw)
        val body = api.calls.last().body!!
        assertEquals(setOf("transactionType", "accountFrom", "amountFrom", "payeeID", "payeeNumber", "payeeType", "payeeCurrency", "amountTo", "intertradeNumber"), body.keys)
        assertEquals("1250.50", body["amountFrom"].toString())
        assertFalse(body["amountFrom"]!!.jsonPrimitive.isString)
        assertEquals("100001", body["accountFrom"].toString())
        assertEquals("200002", body["payeeID"].toString())
        assertEquals("2.75", reviewed.quote.transactionInfo["commissionAmount"]!!.jsonPrimitive.content)
        assertEquals("4.13", reviewed.quote.transactionInfo["electronicTaxAmount"]!!.jsonPrimitive.content)
        assertEquals("Concepto de prueba", reviewed.quote.transactionInfo["comment"]!!.jsonPrimitive.content)
        assertTrue(api.calls.none { it.path.endsWith("submitTransaction") })
    }

    @Test
    fun preflightDoesNotRoundLongMaximumThroughDouble() = runBlocking {
        val api = FakeApi()
        val service = api.service()
        val options = service.options(LiveTransferKind.SAME_BANK)
        service.preflight(draft(options, Long.MAX_VALUE))
        assertEquals("92233720368547758.07", api.calls.last().body!!["amountFrom"].toString())
        assertEquals("THIRD-PARTY-PAYMENT", api.calls.last().body!!["transactionType"]!!.jsonPrimitive.content)
    }

    @Test
    fun serviceQuoteRetainsFractionalElectronicTaxThroughExplicitSubmission() = runBlocking {
        for (tax in listOf(JsonPrimitive(java.math.BigDecimal("1.87575")), JsonPrimitive("1.87575"))) {
            val api = FakeApi().apply {
                contextResponse = paymentContext(LiveTransferKind.SERVICE)
                checkResponse = JsonObject(quote() + ("electronicTaxAmount" to tax))
            }
            val service = api.service()
            val options = service.options(LiveTransferKind.SERVICE)
            service.balance(options.kind, options.payees.single())
            val review = (service.preflight(draft(options)) as LivePaymentResult.Review).quote
            assertEquals(api.checkResponse, review.raw)
            assertEquals(tax, review.transactionInfo["electronicTaxAmount"])
            assertEquals("1250.50", review.transactionInfo["amountTo"]!!.jsonPrimitive.content)
            assertTrue(api.calls.none { it.path.endsWith("submitTransaction") })
            assertTrue(service.submit(review.id) is LivePaymentResult.Completed)
            val submitted = api.calls.last().body!!["transactionInfo"]!!.jsonObject
            assertEquals(tax, submitted["electronicTaxAmount"])
            assertEquals(1, api.calls.count { it.path.endsWith("submitTransaction") })
        }
    }

    @Test
    fun electronicTaxStillRejectsNegativeMalformedAndOutOfRangeValues() = runBlocking {
        val invalidTaxes = listOf(JsonPrimitive("-0.00001"), JsonPrimitive("NaN"), JsonPrimitive(true),
            buildJsonObject { put("amount", "1.87575") }, JsonPrimitive("92233720368547758.071"))
        for (tax in invalidTaxes) {
            val api = FakeApi().apply { checkResponse = JsonObject(quote() + ("electronicTaxAmount" to tax)) }
            val service = api.service()
            val options = service.options(LiveTransferKind.OWN)
            val rejected = service.preflight(draft(options)) as LivePaymentResult.Rejected
            assertEquals("INVALID_RESPONSE", rejected.bankCode)
            assertTrue(rejected.message.toString().contains("[QUOTE_ELECTRONICTAXAMOUNT]"))
            assertTrue(api.calls.none { it.path.endsWith("submitTransaction") })
        }
    }

    @Test
    fun fractionalElectronicTaxNeverRelaxesPrincipalMinorUnitPrecision() = runBlocking {
        for (field in listOf("amountFrom", "amountTo")) {
            val api = FakeApi().apply { checkResponse = JsonObject(quote() + mapOf(
                "electronicTaxAmount" to JsonPrimitive("1.87575"), field to JsonPrimitive("1250.501"))) }
            val service = api.service()
            val options = service.options(LiveTransferKind.OWN)
            assertTrue(service.preflight(draft(options)) is LivePaymentResult.Rejected)
            assertTrue(api.calls.none { it.path.endsWith("submitTransaction") })
        }
    }

    @Test
    fun missingFeesRejectQuoteRatherThanDefaultingToZero() = runBlocking {
        val api = FakeApi()
        val service = api.service()
        val options = service.options(LiveTransferKind.OWN)
        api.checkResponse = JsonObject(quote().filterKeys { it != "electronicTaxAmount" })
        val result = service.preflight(draft(options)) as LivePaymentResult.Review
        assertFalse(result.quote.transactionInfo.containsKey("electronicTaxAmount"))
        expectBankError("INCOMPLETE_QUOTE") { service.submit(result.quote.id) }
        assertTrue(api.calls.none { it.path.endsWith("submitTransaction") })
    }

    @Test
    fun serviceQuoteAcceptsAbsentNullAndEmptyNetworkChoicesWithoutChangingBankAmounts() = runBlocking {
        for (networks in listOf(null, JsonNull, JsonArray(emptyList()))) {
            val api = FakeApi().apply {
                contextResponse = paymentContext(LiveTransferKind.SERVICE)
                checkResponse = if (networks == null) quote() else JsonObject(quote() + ("networks" to networks))
            }
            val service = api.service()
            val options = service.options(LiveTransferKind.SERVICE)
            service.balance(options.kind, options.payees.single())
            val review = (service.preflight(draft(options)) as LivePaymentResult.Review).quote
            assertEquals(api.checkResponse, review.raw)
            assertTrue(review.networks.isEmpty())
            assertEquals("1250.50", review.transactionInfo["amountTo"]!!.jsonPrimitive.content)
            assertEquals("2.75", review.transactionInfo["commissionAmount"]!!.jsonPrimitive.content)
            assertTrue(api.calls.none { it.path.endsWith("submitTransaction") })
            assertTrue(service.submit(review.id) is LivePaymentResult.Completed)
            assertEquals(review.payeeInfo, api.calls.last().body!!["payeeInfo"])
        }
    }

    @Test
    fun nullNetworksNeverSubstituteForUnreportedCosts() = runBlocking {
        for (missing in listOf("commissionAmount", "electronicTaxAmount")) {
            val api = FakeApi().apply {
                contextResponse = paymentContext(LiveTransferKind.SERVICE)
                checkResponse = JsonObject(quote().filterKeys { it != missing } + ("networks" to JsonNull))
            }
            val service = api.service()
            val options = service.options(LiveTransferKind.SERVICE)
            service.balance(options.kind, options.payees.single())
            val review = (service.preflight(draft(options)) as LivePaymentResult.Review).quote
            expectBankError("INCOMPLETE_QUOTE") { service.submit(review.id) }
            assertTrue(api.calls.none { it.path.endsWith("submitTransaction") })
        }
    }

    @Test
    fun malformedQuoteDiagnosticsIdentifyOnlyTheFieldAndNeverStartPayment() = runBlocking {
        val replacements = listOf(
            Triple("networks", JsonPrimitive("private-fixture-value"), "QUOTE_NETWORKS"),
            Triple("networks", JsonArray(listOf(JsonNull)), "QUOTE_NETWORKS"),
            Triple("networks", JsonArray(listOf(JsonPrimitive("ACH"))), "QUOTE_NETWORKS"),
            Triple("networks", JsonArray(listOf(JsonArray(emptyList()))), "QUOTE_NETWORKS"),
            Triple("payeeType", JsonPrimitive("private-fixture-value"), "QUOTE_PAYEE_TYPE"),
            Triple("payeeID", JsonPrimitive("private-fixture-value"), "QUOTE_PAYEE_ID"),
            Triple("payeeNumber", JsonPrimitive("private-fixture-value"), "QUOTE_PAYEE_NUMBER"),
            Triple("accountFrom", JsonPrimitive("private-fixture-value"), "QUOTE_SOURCE"),
            Triple("currencyFrom", JsonPrimitive("private-fixture-value"), "QUOTE_SOURCE_CURRENCY"),
            Triple("currencyTo", JsonPrimitive("private-fixture-value"), "QUOTE_DESTINATION_CURRENCY"),
            Triple("companyServiceID", JsonPrimitive("private-fixture-value"), "QUOTE_COMPANY"),
            Triple("commissionAmount", JsonPrimitive("private-fixture-value"), "QUOTE_COMMISSIONAMOUNT"),
        )
        for ((field, value, diagnostic) in replacements) {
            val api = FakeApi().apply {
                contextResponse = paymentContext(LiveTransferKind.SERVICE)
                checkResponse = JsonObject(quote() + (field to value))
            }
            val service = api.service()
            val options = service.options(LiveTransferKind.SERVICE)
            service.balance(options.kind, options.payees.single())
            val rejected = service.preflight(draft(options)) as LivePaymentResult.Rejected
            assertEquals("INVALID_RESPONSE", rejected.bankCode)
            assertTrue(rejected.message.toString().contains("[$diagnostic]"))
            assertFalse(rejected.message.toString().contains("private-fixture-value"))
            assertTrue(api.calls.none { it.path.endsWith("submitTransaction") })
        }
    }

    @Test
    fun quoteShapeDiagnosticsDistinguishResponseRootEnvelopeAndDataWithoutBankValues() = runBlocking {
        for ((response, diagnostic) in listOf(
            JsonArray(emptyList()) to "QUOTE_ROOT",
            buildJsonObject { put("Code", "0000") } to "QUOTE_ENVELOPE",
            envelope(JsonArray(emptyList())) to "QUOTE_DATA",
        )) {
            val api = FakeApi().apply { checkResponse = response }
            val service = api.service()
            val options = service.options(LiveTransferKind.OWN)
            val rejected = service.preflight(draft(options)) as LivePaymentResult.Rejected
            assertEquals("INVALID_RESPONSE", rejected.bankCode)
            assertTrue(rejected.message.toString().contains("[$diagnostic]"))
            assertTrue(api.calls.none { it.path.endsWith("submitTransaction") })
        }
    }

    @Test
    fun invalidPreparationInputsAndTransportShapesHaveSeparateDiagnostics() = runBlocking {
        val invalid = "private-fixture-value"
        val sourceApi = FakeApi().apply {
            val original = context()
            contextResponse = JsonObject(original + ("Accounts" to buildJsonArray {
                add(JsonObject(original["Accounts"]!!.jsonArray.single().jsonObject + ("number" to JsonPrimitive(invalid))))
            }))
        }
        val sourceService = sourceApi.service()
        val sourceOptions = sourceService.options(LiveTransferKind.OWN)
        try {
            sourceService.preflight(draft(sourceOptions)); fail("Expected invalid source")
        } catch (failure: BankApiException) {
            assertEquals("INVALID_RESPONSE", failure.code)
            assertTrue(failure.displayMessage.toString().contains("[INPUT_SOURCE]"))
            assertFalse(failure.displayMessage.toString().contains(invalid))
        }
        assertTrue(sourceApi.calls.none { it.path.endsWith("checkTransaction") || it.path.endsWith("submitTransaction") })

        val api = FakeApi().apply { beforeCheck = { throw BankApiException("INVALID_RESPONSE", invalid) } }
        val service = api.service()
        val options = service.options(LiveTransferKind.OWN)
        val rejected = service.preflight(draft(options)) as LivePaymentResult.Rejected
        assertEquals("INVALID_RESPONSE", rejected.bankCode)
        assertTrue(rejected.message.toString().contains("[QUOTE_RESPONSE]"))
        assertFalse(rejected.message.toString().contains(invalid))
        assertTrue(api.calls.none { it.path.endsWith("submitTransaction") })
    }

    @Test
    fun wrongCurrencyNegativeFeeAndInvalidQuoteShapesAreRejected() = runBlocking {
        val badQuotes = listOf(
            JsonObject(quote() + ("currencyFrom" to JsonPrimitive("USD"))),
            JsonObject(quote() + ("commissionAmount" to JsonPrimitive(-1))),
            JsonObject(quote() + ("amountFrom" to JsonPrimitive("1.001"))),
            JsonObject(quote() + ("networks" to JsonPrimitive("ACH"))),
            JsonObject(quote() + ("payeeID" to JsonPrimitive(999999))),
            JsonArray(emptyList()),
        )
        for (bad in badQuotes) {
            val api = FakeApi()
            val service = api.service()
            val options = service.options(LiveTransferKind.OWN)
            api.checkResponse = bad
            val result = service.preflight(draft(options))
            assertTrue(result is LivePaymentResult.Rejected)
            assertTrue(api.calls.none { it.path.endsWith("submitTransaction") })
        }
    }

    @Test
    fun crossCurrencyRequiresAndPreservesActualBankExchangeQuote() = runBlocking {
        val api = FakeApi().apply { contextResponse = context(sourceCurrency = "USD", payeeCurrency = "DOP") }
        val service = api.service()
        val options = service.options(LiveTransferKind.OTHER_BANK)
        api.checkResponse = JsonObject(quote() + mapOf("currencyFrom" to JsonPrimitive("USD"), "exchangeRate" to JsonPrimitive("59.3755"), "amountFrom" to JsonPrimitive("10.00"), "amountTo" to JsonPrimitive("593.76")))
        val result = service.preflight(draft(options, 1_000L).copy(amountToMinor = 59_376L)) as LivePaymentResult.Review
        assertEquals("59.3755", result.quote.transactionInfo["exchangeRate"]!!.jsonPrimitive.content)
        assertEquals("593.76", result.quote.transactionInfo["amountTo"]!!.jsonPrimitive.content)
        assertEquals("TRANSFER_LBTR_SEND", api.calls.last().body!!["transactionType"]!!.jsonPrimitive.content)
        api.checkResponse = JsonObject(api.checkResponse.jsonObject + ("exchangeRate" to JsonPrimitive(0)))
        assertTrue(service.preflight(draft(options)) is LivePaymentResult.Rejected)
    }

    @Test
    fun crossCurrencyQuoteWithoutBankDebitNeverInheritsDestinationAmount() = runBlocking {
        val api = FakeApi().apply {
            contextResponse = context(sourceCurrency = "USD", payeeCurrency = "DOP")
            // Independent incomplete FX response: the rate and charges do not establish a
            // quoted source debit. User requested DOP 100.00, never USD 100.00.
            checkResponse = buildJsonObject {
                put("currencyFrom", "USD")
                put("currencyTo", "DOP")
                put("amountTo", JsonPrimitive("100.00"))
                put("exchangeRate", JsonPrimitive("60.00"))
                put("commissionAmount", JsonPrimitive("0.05"))
                put("electronicTaxAmount", JsonPrimitive("0.01"))
            }
        }
        val service = api.service()
        val options = service.options(LiveTransferKind.OWN)
        val result = service.preflight(draft(options, 10_000L)) as LivePaymentResult.Rejected
        assertEquals("INCOMPLETE_QUOTE", result.bankCode)
        assertTrue(service.snapshot() is LivePaymentResult.Rejected)
        expectBankError("NO_QUOTE") { service.submit("unquoted-fx-debit") }
        assertTrue(api.calls.none { it.path.endsWith("submitTransaction") })
    }

    @Test
    fun rejectsUnloadedOrReconstructedBankSelectionsBeforeNetworkCalls() = runBlocking {
        val api = FakeApi()
        val service = api.service()
        val arbitrary = LiveTransferOptions(LiveTransferKind.OWN, listOf(LiveParty(context()["Accounts"]!!.jsonArray.single().jsonObject)), listOf(LiveParty(context()["Payees"]!!.jsonArray.single().jsonObject)), context())
        expectBankError("OPTIONS_REQUIRED") { service.preflight(draft(arbitrary)) }
        assertEquals(0, api.calls.size)
        val options = service.options(LiveTransferKind.OWN)
        val altered = options.payees.single().copy(raw = JsonObject(options.payees.single().raw + ("number" to JsonPrimitive("999999"))))
        expectBankError("STALE_OPTIONS") { service.preflight(draft(options).copy(payee = altered)) }
        expectBankError("INVALID_AMOUNT") { service.preflight(draft(options, 0L)) }
        assertEquals(1, api.calls.size)
    }

    @Test
    fun selectingNetworkCopiesActualFeeAndInvalidatesEarlierQuote() = runBlocking {
        val network = buildJsonObject {
            put("name", "ACH"); put("caption", "ACH ofrecido por el banco"); put("commissionAmt", JsonPrimitive("8.45")); put("isWireless", true)
            put("paymentType", "WIRELESS"); put("transferPolicyMessage", "Horario indicado por el banco")
        }
        val api = FakeApi().apply { checkResponse = JsonObject(quote().filterKeys { it != "commissionAmount" } + ("networks" to JsonArray(listOf(network)))) }
        val service = api.service()
        val options = service.options(LiveTransferKind.OTHER_BANK)
        val original = (service.preflight(draft(options)) as LivePaymentResult.Review).quote
        expectBankError("NETWORK_REQUIRED") { service.submit(original.id) }
        expectBankError("INVALID_NETWORK") { service.selectNetwork(original.id, "invented-network") }
        val selected = service.selectNetwork(original.id, "ACH")
        assertNotEquals(original.id, selected.id)
        assertEquals(network, selected.selectedNetwork)
        assertEquals("8.45", selected.transactionInfo["commissionAmount"]!!.jsonPrimitive.content)
        assertEquals(true, selected.transactionInfo["isWireless"]!!.jsonPrimitive.boolean)
        expectBankError("NO_QUOTE") { service.submit(original.id) }
        service.submit(selected.id)
        assertEquals(selected.transactionInfo, api.calls.last().body!!["transactionInfo"])
        assertEquals(1, api.calls.count { it.path.endsWith("submitTransaction") })
    }

    @Test
    fun explicitSubmitUsesReviewedEnvelopeAndReturnsActualReceiptAndCode() = runBlocking {
        val api = FakeApi()
        val service = api.service()
        val options = service.options(LiveTransferKind.OWN)
        val reviewed = (service.preflight(draft(options)) as LivePaymentResult.Review).quote
        val actualReceipt = buildJsonObject { put("transactionID", "bank-actual-123"); put("status", "ACCEPTED"); put("amountFrom", JsonPrimitive("1250.50")) }
        api.submitResponses.add(envelope(actualReceipt))
        val completed = service.submit(reviewed.id) as LivePaymentResult.Completed
        assertEquals("0000", completed.bankCode)
        assertEquals(actualReceipt, completed.receipt)
        val sent = api.calls.last().body!!
        assertEquals(setOf("transactionInfo", "payeeInfo", "coords"), sent.keys)
        assertEquals(reviewed.transactionInfo, sent["transactionInfo"])
        assertEquals(reviewed.payeeInfo, sent["payeeInfo"])
        assertEquals(JsonObject(emptyMap()), sent["coords"])
        assertEquals("", reviewed.payeeInfo["saveForLater"]!!.jsonPrimitive.content)
        assertEquals(completed, service.submit(reviewed.id))
        assertEquals(1, api.calls.count { it.path.endsWith("submitTransaction") })
    }

    @Test
    fun challengeReplayPreservesExactSubmittedBodyAndBothAnswerFields() = runBlocking {
        val api = FakeApi()
        val service = api.service()
        val options = service.options(LiveTransferKind.SAME_BANK)
        val reviewed = (service.preflight(draft(options)) as LivePaymentResult.Review).quote
        val challengeData = challenge()
        api.submitResponses.add(envelope(challengeData, "SEC-0001"))
        val waiting = service.submit(reviewed.id) as LivePaymentResult.Challenge
        assertTrue(waiting.supported)
        assertTrue(waiting.submission)
        assertEquals(challengeData, waiting.data)
        val original = api.calls.last().body!!
        assertEquals(1, api.calls.count { it.path.endsWith("submitTransaction") })
        api.submitResponses.add(envelope(receipt()))
        assertTrue(service.answerChallenge("471938") is LivePaymentResult.Completed)
        val replay = api.calls.last().body!!
        assertEquals(original, JsonObject(replay.filterKeys { it != "challenge" }))
        assertEquals(challengeData + mapOf("__answerChallengeId" to JsonPrimitive("471938"), "__answerChallengeIdExt" to JsonPrimitive("471938")), replay["challenge"]!!.jsonObject)
        assertEquals(2, api.calls.count { it.path.endsWith("submitTransaction") })
    }

    @Test
    fun codeDeliveryIsExplicitAndUsesOnlyBankOfferedContactlessMedia() = runBlocking {
        val api = FakeApi()
        val service = api.service()
        val options = service.options(LiveTransferKind.OWN)
        val quote = (service.preflight(draft(options)) as LivePaymentResult.Review).quote
        api.submitResponses.add(envelope(challenge(), "SEC-0001"))
        service.submit(quote.id)
        assertTrue(api.calls.none { it.path.endsWith("GetCustomerAllowedMedias") || it.path.endsWith("askToken") })
        expectBankError("INVALID_TOKEN_MEDIA") { service.requestToken(BankTokenMedium("SMS", "SMS registrado")) }
        val media = service.supportedMedia()
        assertEquals(listOf(BankTokenMedium("SMS", "SMS registrado"), BankTokenMedium("EMAIL", "Correo registrado", false), BankTokenMedium("TOKEN", "Token existente")), media)
        assertEquals(listOf("motive" to "TRANSFERS_INDIVIDUAL"), api.calls.last().parameters)
        assertTrue(api.calls.none { it.path.endsWith("askToken") })
        service.requestToken(media.first())
        val delivery = api.calls.last()
        assertEquals("POST", delivery.method)
        assertEquals(BankProtocol.API + "device/askToken", delivery.path)
        assertEquals(setOf("mechanismType", "media", "mobileId", "contactInfo", "contactInfoValue", "motive"), delivery.body!!.keys)
        assertEquals("CHALLENGE-TOKEN", delivery.body["mechanismType"]!!.jsonPrimitive.content)
        assertEquals("SMS", delivery.body["media"]!!.jsonPrimitive.content)
        assertEquals("0", delivery.body["mobileId"].toString())
        assertEquals("", delivery.body["contactInfo"]!!.jsonPrimitive.content)
        assertEquals("", delivery.body["contactInfoValue"]!!.jsonPrimitive.content)
        assertEquals("TRANSFERS_INDIVIDUAL", delivery.body["motive"]!!.jsonPrimitive.content)
        assertEquals(1, api.calls.count { it.path.endsWith("submitTransaction") })
    }

    @Test
    fun everyPaymentMotiveUsesExactPrivateStateSuffixAndActualChallengeType() = runBlocking {
        val cases = listOf(
            Triple(LiveTransferKind.OWN, "TRANSFERS_INDIVIDUAL", "SOFT_TOKEN"),
            Triple(LiveTransferKind.SAME_BANK, "TRANSFERS_THIRDPARTY", "CHALLENGE-SOFT_TOKEN"),
            Triple(LiveTransferKind.OTHER_BANK, "TRANSFERS_INTERBANKING_LOCAL", "SYMANTEC-TOKEN"),
            Triple(LiveTransferKind.CREDIT_CARD, "PAYMENTS_INDIVIDUAL_CC", "SOFT-TOKEN-AGILISA"),
            Triple(LiveTransferKind.SERVICE, "PAYMENTS_INDIVIDUAL_SERVICES", "SYMANTEC-SOFT-TOKEN"),
        )
        for ((kind, expectedMotive, mechanism) in cases) {
            val api = FakeApi().apply { contextResponse = if (kind in listOf(LiveTransferKind.CREDIT_CARD, LiveTransferKind.SERVICE)) paymentContext(kind) else context() }
            val service = api.service()
            val options = service.options(kind)
            if (kind in listOf(LiveTransferKind.CREDIT_CARD, LiveTransferKind.SERVICE)) service.balance(kind, options.payees.single())
            val quote = (service.preflight(draft(options)) as LivePaymentResult.Review).quote
            api.submitResponses.add(envelope(JsonObject(challenge(mechanism) + ("isDeviceSecure" to JsonPrimitive(false))), "SEC-0002"))
            service.submit(quote.id)
            val media = service.supportedMedia()
            assertEquals(listOf("motive" to expectedMotive), api.calls.last().parameters)
            service.requestToken(media.first())
            assertEquals(expectedMotive, api.calls.last().body!!["motive"]!!.jsonPrimitive.content)
            assertEquals(mechanism, api.calls.last().body!!["mechanismType"]!!.jsonPrimitive.content)
            assertFalse(expectedMotive.startsWith("priv."))
            assertNotEquals("NEW_DEVICE", api.calls.last().body!!["motive"]!!.jsonPrimitive.content)
            assertEquals(1, api.calls.count { it.path.endsWith("submitTransaction") })
        }
    }

    @Test
    fun deliveredCodeUpdatesIdsPreservesOpaqueChallengeAndReplaysOnlyOnAnswer() = runBlocking {
        val api = FakeApi()
        val service = api.service()
        val options = service.options(LiveTransferKind.OWN)
        val quote = (service.preflight(draft(options)) as LivePaymentResult.Review).quote
        val opaque = challenge()
        api.submitResponses.add(envelope(opaque, "SEC-0001"))
        service.submit(quote.id)
        val originalPayment = api.calls.last().body!!
        val sms = service.supportedMedia().first()
        service.requestToken(sms)
        val updated = (service.snapshot() as LivePaymentResult.Challenge).data
        assertEquals(JsonObject(opaque + mapOf("__challengeId" to JsonPrimitive("new-bank-id"), "__challengeIdExt" to JsonPrimitive("new-bank-external-id"))), updated)
        assertEquals(1, api.calls.count { it.path.endsWith("submitTransaction") })
        expectBankError("INVALID_TOKEN_MEDIA") { service.requestToken(sms) }
        api.submitResponses.add(envelope(receipt()))
        assertTrue(service.answerChallenge("472918") is LivePaymentResult.Completed)
        val replay = api.calls.last().body!!
        assertEquals(originalPayment, JsonObject(replay.filterKeys { it != "challenge" }))
        assertEquals(JsonObject(updated + mapOf("__answerChallengeId" to JsonPrimitive("472918"), "__answerChallengeIdExt" to JsonPrimitive("472918"))), replay["challenge"])
        assertEquals(2, api.calls.count { it.path.endsWith("submitTransaction") })
    }

    @Test
    fun absentDeliveryExtensionIdRemovesStaleIdWithoutInventingOne() = runBlocking {
        val api = FakeApi().apply { tokenResponse = buildJsonObject { put("__challengeId", "new-id-only") } }
        val service = api.service()
        val options = service.options(LiveTransferKind.OWN)
        val quote = (service.preflight(draft(options)) as LivePaymentResult.Review).quote
        api.submitResponses.add(envelope(challenge(), "SEC-0001"))
        service.submit(quote.id)
        service.requestToken(service.supportedMedia().first())
        assertFalse((service.snapshot() as LivePaymentResult.Challenge).data.containsKey("__challengeIdExt"))
        api.submitResponses.add(envelope(receipt()))
        service.answerChallenge("492713")
        val answered = api.calls.last().body!!["challenge"]!!.jsonObject
        assertFalse(answered.containsKey("__challengeIdExt"))
        assertEquals("new-id-only", answered["__challengeId"]!!.jsonPrimitive.content)
        assertEquals("492713", answered["__answerChallengeId"]!!.jsonPrimitive.content)
        assertEquals("492713", answered["__answerChallengeIdExt"]!!.jsonPrimitive.content)
    }

    @Test
    fun unofferedForgedContactSpecificAndExternalTokenMediaNeverSendCodes() = runBlocking {
        val api = FakeApi()
        val service = api.service()
        val options = service.options(LiveTransferKind.OWN)
        val quote = (service.preflight(draft(options)) as LivePaymentResult.Review).quote
        api.submitResponses.add(envelope(challenge(), "SEC-0001"))
        service.submit(quote.id)
        val offered = service.supportedMedia()
        expectBankError("INVALID_TOKEN_MEDIA") { service.requestToken(BankTokenMedium("WHATSAPP", "Invented medium")) }
        expectBankError("TOKEN_MEDIA_UNSUPPORTED") { service.requestToken(BankTokenMedium("TOKEN", "Token existente")) }
        expectBankError("TOKEN_MEDIA_UNSUPPORTED") { service.requestToken(offered.single { it.shortName == "EMAIL" }) }
        expectBankError("TOKEN_MEDIA_UNSUPPORTED") { service.requestToken(offered.single { it.shortName == "EMAIL" }.copy(supported = true)) }
        assertTrue(api.calls.none { it.path.endsWith("askToken") })
    }

    @Test
    fun codeMediaCannotSurviveCancelOrAnotherChallengeEvenWithIdenticalIds() = runBlocking {
        val api = FakeApi()
        val service = api.service()
        val options = service.options(LiveTransferKind.OWN)
        var quote = (service.preflight(draft(options)) as LivePaymentResult.Review).quote
        api.submitResponses.add(envelope(challenge(), "SEC-0001"))
        service.submit(quote.id)
        val stale = service.supportedMedia().first()
        quote = (service.preflight(draft(options)) as LivePaymentResult.Review).quote
        api.submitResponses.add(envelope(challenge(), "SEC-0001"))
        service.submit(quote.id)
        expectBankError("INVALID_TOKEN_MEDIA") { service.requestToken(stale) }
        service.cancel()
        expectBankError("NO_CHALLENGE") { service.requestToken(stale) }
        assertTrue(api.calls.none { it.path.endsWith("askToken") })
    }

    @Test
    fun questionsTotpCombinedAndContractNeverFetchOrSendCodeMedia() = runBlocking {
        for (type in listOf("QUESTIONS", "CHALLENGE-QUESTIONS", "CHALLENGE-QUESTIONS-PLUS-TOKEN", "SII-TOTP", "CONTRACT")) {
            val api = FakeApi()
            val service = api.service()
            val options = service.options(LiveTransferKind.OWN)
            val quote = (service.preflight(draft(options)) as LivePaymentResult.Review).quote
            api.submitResponses.add(envelope(challenge(type), if (type == "CONTRACT") "SEC-0003" else "SEC-0002"))
            service.submit(quote.id)
            assertEquals(emptyList<BankTokenMedium>(), service.supportedMedia())
            assertTrue(api.calls.none { it.path.endsWith("GetCustomerAllowedMedias") || it.path.endsWith("askToken") })
        }
    }

    @Test
    fun scalarQuestionAnswerPreservesActualPromptAndDoesNotRequireExtensionId() = runBlocking {
        for (type in listOf("QUESTIONS", "CHALLENGE-QUESTIONS")) {
            val api = FakeApi()
            val service = api.service()
            val options = service.options(LiveTransferKind.OWN)
            val quote = (service.preflight(draft(options)) as LivePaymentResult.Review).quote
            val question = JsonObject(challenge(type).filterKeys { it != "__challengeIdExt" } + ("__challengeContent" to JsonPrimitive("¿Cuál es tu respuesta registrada?")))
            api.submitResponses.add(envelope(question, "SEC-0002"))
            assertTrue((service.submit(quote.id) as LivePaymentResult.Challenge).supported)
            api.submitResponses.add(envelope(receipt()))
            service.answerChallenge("Respuesta del titular")
            assertEquals(JsonObject(question + mapOf("__answerChallengeId" to JsonPrimitive("Respuesta del titular"), "__answerChallengeIdExt" to JsonPrimitive("Respuesta del titular"))), api.calls.last().body!!["challenge"])
            assertTrue(api.calls.none { it.path.endsWith("askToken") })
        }
    }

    @Test
    fun malformedCodeDeliveryNeverReplaysPaymentOrReplacesOpaqueChallenge() = runBlocking {
        for (response in listOf(JsonObject(emptyMap()), buildJsonObject { put("__challengeId", true) }, buildJsonObject { put("__challengeId", "new-id"); put("__challengeIdExt", false) })) {
            val api = FakeApi().apply { tokenResponse = response }
            val service = api.service()
            val options = service.options(LiveTransferKind.OWN)
            val quote = (service.preflight(draft(options)) as LivePaymentResult.Review).quote
            api.submitResponses.add(envelope(challenge(), "SEC-0001"))
            val pending = service.submit(quote.id) as LivePaymentResult.Challenge
            val sms = service.supportedMedia().first()
            expectBankError("INVALID_RESPONSE") { service.requestToken(sms) }
            assertEquals(pending, service.snapshot())
            assertEquals(1, api.calls.count { it.path.endsWith("submitTransaction") })
        }
    }

    @Test
    fun preflightChallengeReplaysPreflightRatherThanSubmittingFunds() = runBlocking {
        val api = FakeApi().apply { checkResponse = envelope(challenge(), "SEC-0002") }
        val service = api.service()
        val options = service.options(LiveTransferKind.OWN)
        val response = service.preflight(draft(options)) as LivePaymentResult.Challenge
        assertFalse(response.submission)
        api.checkResponse = quote()
        assertTrue(service.answerChallenge("837264") is LivePaymentResult.Review)
        assertEquals("checkTransaction", api.calls.last().path.substringAfterLast('/'))
        assertTrue(api.calls.none { it.path.endsWith("submitTransaction") })
    }

    @Test
    fun unknownChallengeTypeNeverReplaysAutomaticallyOrAcceptsScalarAnswer() = runBlocking {
        val api = FakeApi().apply { checkResponse = envelope(challenge("CHALLENGE-QUESTIONS-PLUS-TOKEN"), "SEC-0002") }
        val service = api.service()
        val options = service.options(LiveTransferKind.OWN)
        val challenge = service.preflight(draft(options)) as LivePaymentResult.Challenge
        assertFalse(challenge.supported)
        expectBankError("UNSUPPORTED_CHALLENGE") { service.answerChallenge("not-a-valid-question-answer") }
        assertEquals(2, api.calls.size)
    }

    @Test
    fun contractRequiresActualTermsExplicitAcceptanceAndSuccessfulSignatureRecord() = runBlocking {
        val opaque = buildJsonObject { put("contractId", "bank-contract-789"); put("nonce", "opaque-contract-proof") }
        val api = FakeApi()
        val service = api.service()
        val options = service.options(LiveTransferKind.OWN)
        val quote = (service.preflight(draft(options)) as LivePaymentResult.Review).quote
        api.submitResponses.add(envelope(opaque, "SEC-0003"))
        val contract = service.submit(quote.id) as LivePaymentResult.Contract
        assertEquals(opaque, contract.data)
        expectBankError("CONTRACT_REQUIRED") { service.acceptContract() }
        assertTrue(api.calls.none { it.path.endsWith("RecordSignedContract") })
        assertEquals("<p>Términos enviados por el banco</p>", service.contractTerms())
        assertTrue(api.calls.none { it.path.endsWith("RecordSignedContract") })
        api.submitResponses.add(envelope(receipt()))
        assertTrue(service.acceptContract() is LivePaymentResult.Completed)
        val record = api.calls.single { it.path.endsWith("RecordSignedContract") }
        assertEquals("POST", record.method)
        assertEquals(JsonObject(emptyMap()), record.body)
        assertEquals(opaque, api.calls.last().body!!["challenge"])
        assertTrue(api.calls.last().body!!["challenge"]!!.jsonObject.keys.none { it.startsWith("__answer") })
    }

    @Test
    fun missingTermsOrRejectedContractSignatureNeverReplaysTransfer() = runBlocking {
        for (blankTerms in listOf(true, false)) {
            val api = FakeApi()
            val service = api.service()
            val options = service.options(LiveTransferKind.OWN)
            val quote = (service.preflight(draft(options)) as LivePaymentResult.Review).quote
            api.submitResponses.add(envelope(buildJsonObject { put("contractId", "actual-contract") }, "SEC-0003"))
            service.submit(quote.id)
            if (blankTerms) {
                api.terms = ""
                expectBankError("INVALID_CONTRACT") { service.contractTerms() }
                expectBankError("CONTRACT_REQUIRED") { service.acceptContract() }
            } else {
                service.contractTerms()
                api.recordResponse = envelope(JsonObject(emptyMap()), "CONTRACT_REJECTED")
                expectBankError("CONTRACT_REJECTED") { service.acceptContract() }
            }
            assertEquals(1, api.calls.count { it.path.endsWith("submitTransaction") })
        }
    }

    @Test
    fun submitTimeoutLatchesUnknownWithoutRetryUntilExplicitReconciliation() = runBlocking {
        val api = FakeApi()
        val service = api.service()
        val options = service.options(LiveTransferKind.OWN)
        val quote = (service.preflight(draft(options)) as LivePaymentResult.Review).quote
        api.failSubmit = IOException("timeout after send")
        assertTrue(service.submit(quote.id) is LivePaymentResult.Unknown)
        expectBankError("RECONCILIATION_REQUIRED") { service.submit(quote.id) }
        expectBankError("RECONCILIATION_REQUIRED") { service.preflight(draft(options)) }
        assertEquals(1, api.calls.count { it.path.endsWith("submitTransaction") })
        service.cancel()
        assertTrue(service.snapshot() is LivePaymentResult.Unknown)
        expectBankError("RECONCILIATION_REQUIRED") { service.submit(quote.id) }
        service.acknowledgeReconciled()
        assertEquals(LivePaymentResult.Idle, service.snapshot())
        assertEquals(1, api.calls.count { it.path.endsWith("submitTransaction") })
    }

    @Test
    fun durableGuardRetainsUnknownAcrossServiceRecreation() = runBlocking {
        val guard = MemorySubmissionGuard()
        val api = FakeApi()
        val service = api.service(guard)
        val options = service.options(LiveTransferKind.OWN)
        val quote = (service.preflight(draft(options)) as LivePaymentResult.Review).quote
        api.failSubmit = IOException("response lost after bank submission")
        service.submit(quote.id)
        assertTrue(guard.isOutstanding())
        val recreated = api.service(guard)
        assertTrue(recreated.snapshot() is LivePaymentResult.Unknown)
        expectBankError("RECONCILIATION_REQUIRED") { recreated.preflight(draft(options)) }
        expectBankError("RECONCILIATION_REQUIRED") { recreated.answerChallenge("123456") }
        recreated.cancel()
        assertTrue(guard.isOutstanding())
        recreated.acknowledgeReconciled()
        assertFalse(guard.isOutstanding())
        assertEquals(1, api.calls.count { it.path.endsWith("submitTransaction") })
    }

    @Test
    fun guardStorageFailurePreventsAnyMonetaryNetworkCall() = runBlocking {
        val guard = object : SubmissionGuard {
            override fun isOutstanding() = false
            override fun begin(): String = throw BankApiException("SAFETY_STORAGE", "Guard storage failed")
            override fun resolve(marker: String) = Unit
            override fun acknowledgeReconciled() = Unit
        }
        val api = FakeApi()
        val service = api.service(guard)
        val options = service.options(LiveTransferKind.OWN)
        val quote = (service.preflight(draft(options)) as LivePaymentResult.Review).quote
        assertEquals("SAFETY_STORAGE", (service.submit(quote.id) as LivePaymentResult.Rejected).bankCode)
        assertTrue(api.calls.none { it.path.endsWith("submitTransaction") })
    }

    @Test
    fun guardCleanupFailureRetainsAcknowledgedBankReceiptAndBlocksFurtherSubmission() = runBlocking {
        val memory = MemorySubmissionGuard()
        val guard = object : SubmissionGuard {
            override fun isOutstanding() = memory.isOutstanding()
            override fun begin() = memory.begin()
            override fun resolve(marker: String) { throw BankApiException("SAFETY_STORAGE", "Could not persist marker cleanup") }
            override fun acknowledgeReconciled() = memory.acknowledgeReconciled()
        }
        val api = FakeApi()
        val service = api.service(guard)
        val options = service.options(LiveTransferKind.OWN)
        val quote = (service.preflight(draft(options)) as LivePaymentResult.Review).quote
        val unknown = service.submit(quote.id) as LivePaymentResult.Unknown
        assertEquals(receipt(), unknown.bankReceipt)
        assertEquals("0000", unknown.bankCode)
        assertTrue(guard.isOutstanding())
        expectBankError("RECONCILIATION_REQUIRED") { service.submit(quote.id) }
        assertEquals(receipt(), (service.snapshot() as LivePaymentResult.Unknown).bankReceipt)
        assertEquals(1, api.calls.count { it.path.endsWith("submitTransaction") })
    }

    @Test
    fun server500WithBusinessCodeAndPostSendSessionFailureAreUnknown() = runBlocking {
        for (error in listOf(
            BankApiException("W9914", "Server failed after send", httpStatus = 500, requestMayHaveBeenSent = true),
            BankApiException("SESSION_CLOSED", "Session closed while awaiting result", requestMayHaveBeenSent = true),
            BankApiException("SESSION_EXPIRED", "Session response expired", httpStatus = 401, requestMayHaveBeenSent = true),
        )) {
            val guard = MemorySubmissionGuard()
            val api = FakeApi().apply { failSubmit = error }
            val service = api.service(guard)
            val options = service.options(LiveTransferKind.OWN)
            val quote = (service.preflight(draft(options)) as LivePaymentResult.Review).quote
            assertTrue(service.submit(quote.id) is LivePaymentResult.Unknown)
            assertTrue(guard.isOutstanding())
            expectBankError("RECONCILIATION_REQUIRED") { service.submit(quote.id) }
            assertEquals(1, api.calls.count { it.path.endsWith("submitTransaction") })
        }
    }

    @Test
    fun preSendMissingLoginRejectsSafelyAndResolvesGuard() = runBlocking {
        val guard = MemorySubmissionGuard()
        val api = FakeApi().apply { failSubmit = BankApiException("LOGIN_REQUIRED", "No private session", requestMayHaveBeenSent = false) }
        val service = api.service(guard)
        val options = service.options(LiveTransferKind.OWN)
        val quote = (service.preflight(draft(options)) as LivePaymentResult.Review).quote
        assertEquals("LOGIN_REQUIRED", (service.submit(quote.id) as LivePaymentResult.Rejected).bankCode)
        assertFalse(guard.isOutstanding())
    }

    @Test
    fun omittedPrincipalAndCurrencyUsesExactRequestAndBankOptionsWithoutInventedCosts() = runBlocking {
        val api = FakeApi().apply {
            checkResponse = buildJsonObject { put("commissionAmount", JsonPrimitive("2.75")); put("electronicTaxAmount", JsonPrimitive("4.13")) }
        }
        val service = api.service()
        val options = service.options(LiveTransferKind.OWN)
        val review = (service.preflight(draft(options)) as LivePaymentResult.Review).quote
        assertEquals("1250.50", review.transactionInfo["amountFrom"].toString())
        assertEquals("1250.50", review.transactionInfo["amountTo"].toString())
        assertFalse(review.transactionInfo.containsKey("taxAmountFrom"))
        assertFalse(review.transactionInfo.containsKey("taxAmountTo"))
        assertFalse(review.transactionInfo.containsKey("exchangeRate"))
        assertTrue(service.submit(review.id) is LivePaymentResult.Completed)
        assertFalse(api.calls.last().body!!["transactionInfo"]!!.jsonObject.containsKey("taxAmountFrom"))
    }

    @Test
    fun bankCannotChangeReviewedRecipientNumberOrSameCurrencyPrincipal() = runBlocking {
        for (mutation in listOf(
            "payeeNumber" to JsonPrimitive("999999"),
            "amountFrom" to JsonPrimitive("1250.51"),
            "amountTo" to JsonPrimitive("1250.49"),
        )) {
            val api = FakeApi().apply { checkResponse = JsonObject(quote() + mutation) }
            val service = api.service()
            val options = service.options(LiveTransferKind.OWN)
            assertTrue(service.preflight(draft(options)) is LivePaymentResult.Rejected)
            assertTrue(api.calls.none { it.path.endsWith("submitTransaction") })
        }
    }

    @Test
    fun malformedFinalReceiptIsUnknownRatherThanFabricatedSuccessOrRetry() = runBlocking {
        val api = FakeApi()
        val service = api.service()
        val options = service.options(LiveTransferKind.OWN)
        val quote = (service.preflight(draft(options)) as LivePaymentResult.Review).quote
        api.submitResponses.add(envelope(buildJsonObject { put("amountFrom", 1250) }))
        assertTrue(service.submit(quote.id) is LivePaymentResult.Unknown)
        expectBankError("RECONCILIATION_REQUIRED") { service.submit(quote.id) }
        assertEquals(1, api.calls.count { it.path.endsWith("submitTransaction") })
    }

    @Test
    fun explicitBankRejectionIsReturnedWithCodeAndNeverRetried() = runBlocking {
        val api = FakeApi()
        val service = api.service()
        val options = service.options(LiveTransferKind.OWN)
        val quote = (service.preflight(draft(options)) as LivePaymentResult.Review).quote
        api.submitResponses.add(envelope(JsonObject(emptyMap()), "INSUFFICIENT_FUNDS"))
        val result = service.submit(quote.id) as LivePaymentResult.Rejected
        assertEquals("INSUFFICIENT_FUNDS", result.bankCode)
        expectBankError("NO_QUOTE") { service.submit(quote.id) }
        assertEquals(1, api.calls.count { it.path.endsWith("submitTransaction") })
    }

    @Test
    fun cancellationOrLogoutInvalidatesPendingQuoteAndCachedContexts() = runBlocking {
        val api = FakeApi()
        val service = api.service()
        val options = service.options(LiveTransferKind.OWN)
        val quote = (service.preflight(draft(options)) as LivePaymentResult.Review).quote
        service.cancel()
        assertEquals(LivePaymentResult.Idle, service.snapshot())
        expectBankError("NO_QUOTE") { service.submit(quote.id) }
        expectBankError("OPTIONS_REQUIRED") { service.preflight(draft(options)) }
        assertTrue(api.calls.none { it.path.endsWith("submitTransaction") })
    }

    @Test
    fun cancellationWhileQuoteRequestRunsCannotRestoreReview() = runBlocking {
        val api = FakeApi()
        val entered = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        api.beforeCheck = { entered.complete(Unit); release.await() }
        val service = api.service()
        val options = service.options(LiveTransferKind.OWN)
        val response = async {
            try { service.preflight(draft(options)) }
            catch (error: BankApiException) { assertEquals("PAYMENT_CANCELED", error.code); null }
        }
        entered.await()
        service.cancel()
        release.complete(Unit)
        response.await()
        assertEquals(LivePaymentResult.Idle, service.snapshot())
    }

    @Test
    fun cancellationWhileSubmitRunsConservativelyLatchesUnknown() = runBlocking {
        val api = FakeApi()
        val entered = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        api.beforeSubmit = { entered.complete(Unit); release.await() }
        val service = api.service()
        val options = service.options(LiveTransferKind.OWN)
        val quote = (service.preflight(draft(options)) as LivePaymentResult.Review).quote
        val response = async { service.submit(quote.id) }
        entered.await()
        service.cancel()
        release.complete(Unit)
        assertTrue(response.await() is LivePaymentResult.Unknown)
        expectBankError("RECONCILIATION_REQUIRED") { service.submit(quote.id) }
        assertEquals(1, api.calls.count { it.path.endsWith("submitTransaction") })
    }

    @Test fun memoBoundariesRejectBeforeAnyPreflightRequestAndPreserveValidText() = runBlocking {
        val invalid = listOf("a", "ab", "  ab  ", "x".repeat(101)) +
            ((0..31) + (127..159)).map { "memo${it.toChar()}text" }
        for (note in invalid) {
            val api = FakeApi()
            val service = api.service()
            val options = service.options(LiveTransferKind.OWN)
            api.calls.clear()
            expectBankError("INVALID_NOTE") { service.preflight(draft(options).copy(note = note)) }
            assertTrue("Invalid memo made a bank request", api.calls.isEmpty())
            assertEquals(LivePaymentResult.Idle, service.snapshot())
        }
        for (note in listOf("", "   ", "abc", "x".repeat(100), "  abc  ", "Pago de café")) {
            val api = FakeApi()
            val service = api.service()
            val options = service.options(LiveTransferKind.OWN)
            api.calls.clear()
            val review = service.preflight(draft(options).copy(note = note)) as LivePaymentResult.Review
            assertEquals(listOf("checkTransaction"), api.calls.map { it.path.substringAfterLast('/') })
            assertEquals(note.trim(), review.quote.transactionInfo["comment"]!!.jsonPrimitive.content)
        }
    }

    private suspend fun expectBankError(code: String, action: suspend () -> Unit) {
        try { action(); fail("Expected $code") }
        catch (error: BankApiException) { assertEquals(code, error.code) }
    }

    private fun draft(options: LiveTransferOptions, amount: Long = 125_050L) = LiveTransferDraft(options.kind, options.accounts.single(), options.payees.single(), amount, "Concepto de prueba")

    private class FakeApi {
        data class Call(val method: String, val path: String, val body: JsonObject?, val parameters: List<Pair<String, String>>)
        val calls = mutableListOf<Call>()
        var contextResponse: JsonElement = context()
        var checkResponse: JsonElement = quote()
        var cardBalanceResponse: JsonElement = buildJsonObject { put("minPayment", JsonPrimitive("25.50")); put("currentBalance", JsonPrimitive("1000.00")); put("duePayment", JsonPrimitive("850.75")) }
        var billBalanceResponse: JsonElement = billBalance()
        val submitResponses = ArrayDeque<JsonElement>()
        var failSubmit: Exception? = null
        var terms = "<p>Términos enviados por el banco</p>"
        var recordResponse: JsonElement = envelope(JsonObject(emptyMap()))
        var mediaResponse: JsonElement = buildJsonObject {
            put("Medias", buildJsonArray {
                add(buildJsonObject { put("ShortName", "SMS"); put("Label", "SMS registrado"); put("ContactInfos", JsonArray(emptyList())) })
                add(buildJsonObject { put("ShortName", "EMAIL"); put("Label", "Correo registrado"); put("ContactInfos", buildJsonArray { add(buildJsonObject { put("Value", "masked@example.test") }) }) })
                add(buildJsonObject { put("ShortName", "TOKEN"); put("Label", "Token existente"); put("ContactInfos", JsonArray(emptyList())) })
            })
        }
        var tokenResponse: JsonElement = buildJsonObject { put("__challengeId", "new-bank-id"); put("__challengeIdExt", "new-bank-external-id") }
        var beforeCheck: (suspend () -> Unit)? = null
        var beforeSubmit: (suspend () -> Unit)? = null
        fun service(guard: SubmissionGuard = MemorySubmissionGuard()) = LivePaymentService({ method, path, body, parameters ->
            calls.add(Call(method, path, body, parameters))
            when (path.substringAfterLast('/')) {
                "getMyAccountsPayees", "getAccountsThirdPartyPayees", "getInterbankingPayees", "getCreditCardPayees", "getContractServices" -> contextResponse
                "getCreditCardBalance" -> cardBalanceResponse
                "getBillBalance" -> billBalanceResponse
                "GetCustomerAllowedMedias" -> mediaResponse
                "askToken" -> tokenResponse
                "checkTransaction" -> { beforeCheck?.invoke(); checkResponse }
                "submitTransaction" -> {
                    beforeSubmit?.invoke()
                    failSubmit?.let { throw it }
                    if (submitResponses.isEmpty()) envelope(receipt()) else submitResponses.removeFirst()
                }
                "GetContract" -> buildJsonObject { put("Contract", terms) }
                "RecordSignedContract" -> recordResponse
                else -> error("Unexpected mock route: $path")
            }
        }, guard)
    }

    companion object {
        private fun context(sourceCurrency: String = "DOP", payeeCurrency: String = "DOP") = buildJsonObject {
            put("Accounts", buildJsonArray { add(buildJsonObject {
                put("number", "100001"); put("currency", sourceCurrency); put("alias", "Cuenta real de prueba"); put("maskedNumber", "•••• 0001"); put("availableBalance", JsonPrimitive("10000.00")); put("typeShortName", "SAVINGS")
            }) })
            put("Payees", buildJsonArray { add(buildJsonObject {
                put("number", "200002"); put("currency", payeeCurrency); put("alias", "Beneficiario de prueba"); put("name", "Persona de prueba"); put("maskedNumber", "•••• 0002"); put("payeeType", "ACCOUNT")
            }) })
            put("serverMetadata", "Retain this opaque context")
        }
        private fun paymentContext(kind: LiveTransferKind): JsonObject {
            val base = context()
            val payee = JsonObject(base["Payees"]!!.jsonArray.single().jsonObject + buildMap {
                put("payeeType", JsonPrimitive(if (kind == LiveTransferKind.CREDIT_CARD) "CREDIT_CARD" else "SERVICE-CONTEXT"))
                if (kind == LiveTransferKind.SERVICE) put("companyId", JsonPrimitive(771234))
            })
            return JsonObject(base + ("Payees" to JsonArray(listOf(payee))))
        }
        private fun billBalance(currency: String = "DOP") = buildJsonObject {
            put("monetaryInfo", buildJsonObject { put("duePayment", JsonPrimitive("1250.50")); put("activateDuePayment", true); put("overriddenField", "monetary-value") })
            put("commisionInfo", buildJsonObject { put("bankCommissionDescription", "Reported bank metadata"); put("overriddenField", "commission-value") })
            put("dateInfo", buildJsonObject { put("dueDate", "2026/10/25"); put("overriddenField", "date-value") })
            put("generalInfo", buildJsonObject {
                put("payeeNumber", "contract-801244"); put("billerAccountType", "SERVICE-ACCOUNT"); put("currency", currency)
                put("companyName", "Empresa de prueba del banco"); put("overriddenField", "general-value")
            })
            put("turnFieldInfo", buildJsonObject { put("overriddenField", "turn-value") })
            put("PaymentDetail", buildJsonObject { put("bankOnlyReference", "preserve-opaque-detail") })
        }
        private fun quote() = buildJsonObject {
            put("amountFrom", JsonPrimitive("1250.50")); put("amountTo", JsonPrimitive("1250.50"))
            put("taxAmountFrom", JsonPrimitive("0.00")); put("taxAmountTo", JsonPrimitive("0.00"))
            put("exchangeRate", JsonPrimitive("1.0000")); put("electronicTaxAmount", JsonPrimitive("4.13")); put("electronicTaxPercent", JsonPrimitive("0.15")); put("commissionAmount", JsonPrimitive("2.75"))
            put("currencyFrom", "DOP"); put("currencyTo", "DOP"); put("exchangeRateLabel", "Tasa del banco")
        }
        private fun challenge(type: String = "CHALLENGE-TOKEN") = buildJsonObject {
            put("__type", type); put("__challengeId", "bank-challenge-id"); put("__challengeIdExt", "bank-external-id")
            put("__challengeContent", "Código enviado por el banco"); put("opaqueServerField", buildJsonObject { put("nonce", "preserve-me") })
        }
        private fun receipt() = buildJsonObject { put("transactionID", "bank-receipt-123"); put("transactionDate", "2026/10/14"); put("result", "From bank response") }
        private fun envelope(data: JsonElement, code: String = "0000") = buildJsonObject { put("Code", code); put("Success", code == "0000"); put("Message", if (code == "0000") "OK" else "Requisito del banco"); put("Data", data) }
    }
}
