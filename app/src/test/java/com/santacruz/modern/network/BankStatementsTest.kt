package com.santacruz.modern.network

import com.santacruz.modern.data.*
import java.time.LocalDate
import kotlinx.coroutines.*
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

class BankStatementsTest {
    @Test fun downloadedFilenameUsesLastFourDigitsAndEnglishPeriodEndMonth() {
        assertEquals("statement-1234-2026-Sep.pdf", statementFileName("001234", LocalDate.of(2026, 9, 30)))
        assertEquals("statement-9876-2027-Jan.pdf", statementFileName("009876", LocalDate.of(2027, 1, 1)))
        assertEquals("statement-account-2026-Sep.pdf", statementFileName("../private-id", LocalDate.of(2026, 9, 30)))
    }

    private val pdf = "%PDF-1.4\nFAKE STATEMENT\n%%EOF\n".toByteArray()
    private class Fake : BankTransport {
        val requests = mutableListOf<BankRequest>()
        var accountType = "SAVINGS"
        var dates = """[{"DateStart":"2026-09-01","DateEnd":"2026-09-30","ExportStatement":true}]"""
        var response: BankHttpResponse? = null
        var gate: (suspend () -> Unit)? = null
        override suspend fun execute(request: BankRequest): BankHttpResponse {
            requests += request
            return when {
                request.url.endsWith("initAnonymous") -> BankHttpResponse(200, """{"Code":"0000","Data":{"Token":"fake-public"}}""")
                request.url.endsWith("/auth/api/auth/init/") -> BankHttpResponse(200, """{"Code":"0000","Data":{"Token":"fake-private","isDeviceSecure":true}}""")
                request.url.endsWith("summary/summary/accounts") -> BankHttpResponse(200, """[{"accountNumber":"001234","accountCurrency":"DOP","accountType":"$accountType","alias":"Fictitious account","availableBalance":100}]""")
                request.url.contains("StatementDates") -> BankHttpResponse(200, dates)
                request.url.contains("getAccountStatementDownloadFile") -> { gate?.invoke(); response ?: error("Missing fake PDF") }
                else -> error("Unexpected fixture request")
            }
        }
    }
    private fun client(fake: Fake, clock: () -> Long = { 1 }) = MobileBankClient(ClientSigningConfiguration("fake-app", "fake-secret"),
        DeviceIdentity("fake-device", "Pixel", "Google", "Android"), fake, clock)
    private suspend fun login(bank: MobileBankClient): Account { bank.login("fake-user", "fake-password"); return bank.accounts().single() }
    private suspend fun fails(code: String? = null, action: suspend () -> Unit) {
        try { action(); fail("Expected rejected statement request") }
        catch (failure: BankApiException) { if (code != null) assertEquals(code, failure.code) }
    }
    @Test fun exactBankDatesAndOwnedAccountReachSignedPdfReadOnlyAfterExplicitDownload() = runTest {
        val fake = Fake(); val bank = client(fake); val account = login(bank)
        val offered = bank.statementPeriods(account).single()
        assertEquals(4, fake.requests.size)
        assertTrue(fake.requests.last().url.endsWith("getStatementDates?accountNumber=001234"))
        val bytes = pdf.copyOf(); fake.response = BankHttpResponse(200, "", bytes, "application/pdf; charset=binary")
        assertArrayEquals(pdf, bank.statementPdf(account, offered))
        assertTrue(bytes.all { it == 0.toByte() })
        val sent = fake.requests.last()
        assertEquals("GET", sent.method); assertNull(sent.body); assertEquals(BankResponseType.PDF, sent.responseType)
        assertTrue(sent.url.endsWith("getAccountStatementDownloadFile?accountNumber=001234&startDate=2026-09-01&endDate=2026-09-30"))
        assertEquals("fake-private", sent.headers["X-SII-Authorization"])
        assertTrue(sent.headers["Authorization"]!!.startsWith("hmacauth "))
        assertFalse(sent.toString().contains("001234")); assertFalse(fake.response.toString().contains("FAKE STATEMENT"))
    }
    @Test fun creditStatementsUseCreditDateCatalogueWithoutGuessingACardNumber() = runTest {
        val fake = Fake().apply { accountType = "CREDITCARD" }; val bank = client(fake); val account = login(bank)
        bank.statementPeriods(account)
        assertTrue(fake.requests.last().url.endsWith("getCreditCardStatementDates?accountNumber=001234"))
    }
    @Test fun unownedUnsupportedAndForgedPeriodsNeverReachTheDownloadEndpoint() = runTest {
        val fake = Fake(); val bank = client(fake); val account = login(bank)
        val count = fake.requests.size
        fails("STATEMENT_ACCOUNT_UNAVAILABLE") { bank.statementPeriods(account.copy(number = "999999")) }
        fails("STATEMENT_ACCOUNT_UNAVAILABLE") { bank.statementPeriods(account.copy(currency = Currency.USD)) }
        assertEquals(count, fake.requests.size)
        val offered = bank.statementPeriods(account).single()
        val forged = BankStatementPeriod(offered.start, offered.end, true)
        fails("STATEMENT_EXPIRED") { bank.statementPdf(account, forged) }
        assertTrue(fake.requests.none { it.responseType == BankResponseType.PDF })
        fake.accountType = "LOAN"; bank.accounts()
        fails("STATEMENT_ACCOUNT_UNAVAILABLE") { bank.statementPeriods(account) }
    }
    @Test fun nonExportableAndPostCutoffPeriodsCannotBeDownloaded() = runTest {
        val fake = Fake().apply { dates = """[{"DateStart":"2026-09-01","DateEnd":"2026-09-30","ExportStatement":false},{"DateStart":"2026-10-01","DateEnd":"2026-10-15","PostDueDate":"2026-10-10","ExportStatement":true}]""" }
        val bank = client(fake); val account = login(bank)
        val offered = bank.statementPeriods(account).single()
        assertFalse(offered.downloadable)
        fails("STATEMENT_EXPIRED") { bank.statementPdf(account, offered) }
        assertTrue(fake.requests.none { it.responseType == BankResponseType.PDF })
    }
    @Test fun refreshingPeriodsOrAccountsInvalidatesOldSelection() = runTest {
        val fake = Fake(); val bank = client(fake); val account = login(bank)
        val old = bank.statementPeriods(account).single()
        val current = bank.statementPeriods(account).single()
        fails("STATEMENT_EXPIRED") { bank.statementPdf(account, old) }
        bank.accounts(); fails("STATEMENT_EXPIRED") { bank.statementPdf(account, current) }
        assertTrue(fake.requests.none { it.responseType == BankResponseType.PDF })
    }
    @Test fun logoutAndSessionExpiryRejectLateBinaryResponsesAndEraseReturnedBytes() = runTest {
        val fake = Fake(); var clock = 1L; val bank = client(fake) { clock }; val account = login(bank)
        val period = bank.statementPeriods(account).single()
        val bytes = pdf.copyOf(); fake.response = BankHttpResponse(200, "", bytes, "application/pdf")
        fake.gate = { bank.clearSession() }
        fails("SESSION_CLOSED") { bank.statementPdf(account, period) }
        assertTrue(bytes.all { it == 0.toByte() })
        login(bank); val next = bank.statementPeriods(account).single()
        fake.gate = { clock += 31 * 60_000 }; fake.response = BankHttpResponse(200, "", pdf.copyOf(), "application/pdf")
        fails("SESSION_EXPIRED") { bank.statementPdf(account, next) }
    }
    @Test fun canceledBinaryReadCannotReturnAPreview() = runTest {
        val fake = Fake(); val bank = client(fake); val account = login(bank); val offered = bank.statementPeriods(account).single()
        val bytes = pdf.copyOf(); fake.response = BankHttpResponse(200, "", bytes, "application/pdf")
        val entered = CompletableDeferred<Unit>(); val release = CompletableDeferred<Unit>()
        fake.gate = { withContext(NonCancellable) { entered.complete(Unit); release.await() } }
        var returned = false
        val request = launch { bank.statementPdf(account, offered); returned = true }
        entered.await(); request.cancel(); release.complete(Unit); request.join()
        assertFalse(returned); assertTrue(bytes.all { it == 0.toByte() })
    }
    @Test fun htmlJsonRedirectsOversizedAndTruncatedResponsesNeverBecomePdf() = runTest {
        val replies = listOf(
            BankHttpResponse(200, "", "<html>login</html>".toByteArray(), "text/html"),
            BankHttpResponse(200, "", """{"Code":"SEC-0001","Message":"Fake validation needed","Data":{}}""".toByteArray(), "application/json"),
            BankHttpResponse(302, "", pdf.copyOf(), "application/pdf"),
            BankHttpResponse(200, "", "%PDF-1.4\ntruncated".toByteArray(), "application/pdf"),
            BankHttpResponse(200, "", ByteArray(MAX_STATEMENT_PDF_BYTES + 1), "application/pdf"))
        for (reply in replies) {
            val fake = Fake(); val bank = client(fake); val account = login(bank); val period = bank.statementPeriods(account).single()
            fake.response = reply; fails { bank.statementPdf(account, period) }
            assertTrue(reply.bytes!!.all { it == 0.toByte() })
            assertEquals(1, fake.requests.count { it.responseType == BankResponseType.PDF })
        }
    }
    @Test fun unauthorizedPdfResponseClosesBankSession() = runTest {
        val fake = Fake(); val bank = client(fake); val account = login(bank); val period = bank.statementPeriods(account).single()
        fake.response = BankHttpResponse(401, "", ByteArray(0), "text/html")
        fails("SESSION_EXPIRED") { bank.statementPdf(account, period) }
        val sent = fake.requests.size
        fails { bank.statementPeriods(account) }; assertEquals(sent, fake.requests.size)
    }
    @Test fun malformedDatesAndDuplicatePeriodsAreRejectedAndTimestampsUseBankTimeZone() {
        fun parse(json: String) = statementPeriods(BankProtocol.json.parseToJsonElement(json))
        for (json in listOf("{}", """[{"DateStart":"2026-02-30","DateEnd":"2026-03-01"}]""", """[{"DateStart":"2026-10-01","DateEnd":"2026-09-01"}]""", """[{"DateStart":"2026-09-01","DateEnd":"2026-09-30"},{"DateStart":"2026-09-01","DateEnd":"2026-09-30"}]""")) {
            try { parse(json); fail("Invalid bank dates accepted") } catch (_: BankApiException) { }
        }
        assertEquals(LocalDate.of(2026, 9, 1), statementDate("2026-09-01T04:00:00Z"))
        assertEquals(LocalDate.of(2026, 8, 31), statementDate("2026-09-01T00:00:00Z"))
        assertEquals(LocalDate.of(2026, 9, 1), statementDate("2026-09-01T00:00:00"))
        assertFalse(parse("""[{"DateStart":"2026-09-01","DateEnd":"2026-09-30"}]""").single().downloadable)
    }
}
