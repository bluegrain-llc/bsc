package com.santacruz.modern.data

import java.util.concurrent.Callable
import java.util.concurrent.Executors
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class BankRepositoryTest {
    private val initial = DemoFixtures.state()

    @Test
    fun seedsDeterministicFictionalStateAndPersistsImmediately() {
        val storage = CountingPersistence()
        val repository = BankRepository(storage)
        assertEquals(initial, repository.snapshot())
        assertEquals(1, storage.writes)
        assertEquals(initial, BankRepository(storage).snapshot())
        assertEquals(1, storage.writes)
        assertEquals(3, initial.accounts.size)
        assertEquals(2, initial.cards.size)
        assertEquals(3, initial.bills.size)
        assertEquals(4, initial.beneficiaries.size)
        assertTrue(initial.transactions.all { it.detail.contains("fictici") })
    }

    @Test
    fun fixtureHistoryMatchesExplicitFictionalOpeningBalances() {
        val opening = mapOf("dop-savings" to 11_900_050L, "dop-current" to 3_000_000L, "usd-savings" to 290_550L)
        initial.accounts.forEach { account ->
            assertEquals(account.balanceMinor, opening.getValue(account.id) + initial.transactions.filter { it.accountId == account.id }.sumOf { it.amountMinor })
        }
        val own = initial.transactions.filter { it.reference == "EJEMPLO-009" }
        assertEquals(2, own.size)
        assertEquals(0L, own.sumOf { it.amountMinor })
    }

    @Test
    fun ownTransferUpdatesTwoBalancesSymmetricJournalAndReceiptAtomically() {
        val storage = CountingPersistence()
        val repository = BankRepository(storage)
        val receipt = repository.transfer(ownTransfer("own-1", 125_050L))
        val result = repository.snapshot()
        assertEquals(balance(initial, "dop-savings") - 125_050L, balance(result, "dop-savings"))
        assertEquals(balance(initial, "dop-current") + 125_050L, balance(result, "dop-current"))
        assertEquals(balance(initial, "usd-savings"), balance(result, "usd-savings"))
        assertEquals(initial.accounts.filter { it.currency == Currency.DOP }.sumOf { it.balanceMinor }, result.accounts.filter { it.currency == Currency.DOP }.sumOf { it.balanceMinor })
        val journal = result.transactions.filter { it.reference == receipt.reference }
        assertEquals(2, journal.size)
        assertEquals(0L, journal.sumOf { it.amountMinor })
        assertEquals(setOf(-125_050L, 125_050L), journal.map { it.amountMinor }.toSet())
        assertEquals(0L, receipt.feeMinor)
        assertEquals(Currency.DOP, receipt.currency)
        assertEquals(1, result.receipts.size)
        assertEquals(result, BankRepository(storage).snapshot())
        assertEquals(2, storage.writes)
    }

    @Test
    fun beneficiaryTransferDebitsOneAccountAndLeavesOtherAccountsAlone() {
        val repository = repository()
        val receipt = repository.transfer(TransferCommand("beneficiary-1", "dop-current", beneficiaryId = "beneficiary-luz", amountMinor = 99_901L, note = "Prueba local"))
        val result = repository.snapshot()
        assertEquals(balance(initial, "dop-current") - 99_901L, balance(result, "dop-current"))
        assertEquals(balance(initial, "dop-savings"), balance(result, "dop-savings"))
        val journal = result.transactions.filter { it.reference == receipt.reference }
        assertEquals(1, journal.size)
        assertEquals(-99_901L, journal.single().amountMinor)
        assertEquals("Prueba local", receipt.note)
        assertTrue(receipt.destination.contains("Luz Demo"))
    }

    @Test
    fun usdBeneficiaryTransferUsesUsdBalanceAndCurrency() {
        val repository = repository()
        val receipt = repository.transfer(TransferCommand("usd", "usd-savings", beneficiaryId = "beneficiary-elena", amountMinor = 123L))
        assertEquals(Currency.USD, receipt.currency)
        assertEquals(327_927L, balance(repository.snapshot(), "usd-savings"))
        assertEquals(balance(initial, "dop-savings"), balance(repository.snapshot(), "dop-savings"))
    }

    @Test
    fun repeatedOperationReturnsOriginalReceiptEvenAcrossRestart() {
        val storage = CountingPersistence()
        val repository = BankRepository(storage)
        val command = ownTransfer("repeat", 125_000L)
        val receipt = repository.transfer(command)
        val afterFirst = repository.snapshot()
        assertEquals(receipt, repository.transfer(command.copy(amountMinor = 250_000L)))
        assertEquals(afterFirst, repository.snapshot())
        assertEquals(receipt, BankRepository(storage).transfer(command))
        assertEquals(2, storage.writes)
    }

    @Test
    fun reusedIdAcrossCommandTypesStillNeverDeductsTwice() {
        val repository = repository()
        val receipt = repository.transfer(ownTransfer("global-id", 500L))
        val before = repository.snapshot()
        assertEquals(receipt, repository.pay(PaymentCommand("global-id", "dop-savings", billId = "bill-water", amountMinor = 500L)))
        assertEquals(before, repository.snapshot())
    }

    @Test
    fun concurrentRetriesCommitExactlyOnce() {
        val storage = CountingPersistence()
        val repository = BankRepository(storage)
        val pool = Executors.newFixedThreadPool(6)
        try {
            val results = pool.invokeAll((1..30).map { Callable { repository.transfer(ownTransfer("concurrent", 1_000L)) } }).map { it.get() }
            assertEquals(1, results.distinct().size)
            assertEquals(balance(initial, "dop-savings") - 1_000L, balance(repository.snapshot(), "dop-savings"))
            assertEquals(2, storage.writes)
        } finally {
            pool.shutdownNow()
        }
    }

    @Test
    fun rejectsNonpositiveInsufficientSameAccountAndAmbiguousDestinations() {
        val repository = repository()
        val before = repository.snapshot()
        listOf(
            ownTransfer("zero", 0L),
            ownTransfer("negative", -1L),
            ownTransfer("huge", Long.MAX_VALUE),
            ownTransfer("same", 1L).copy(destinationAccountId = "dop-savings"),
            ownTransfer("missing", 1L).copy(destinationAccountId = null),
            ownTransfer("both", 1L).copy(beneficiaryId = "beneficiary-daniel"),
            ownTransfer("unknown", 1L).copy(sourceAccountId = "not-an-account"),
            ownTransfer("blank-id", 1L).copy(operationId = " "),
            ownTransfer("long-note", 1L).copy(note = "a".repeat(201)),
        ).forEach { command -> expectBankException { repository.transfer(command) } }
        assertEquals(before, repository.snapshot())
    }

    @Test
    fun transferringExactAvailableBalanceIsAllowed() {
        val repository = repository()
        repository.transfer(ownTransfer("all-funds", balance(initial, "dop-savings")))
        assertEquals(0L, balance(repository.snapshot(), "dop-savings"))
    }

    @Test
    fun rejectsCrossCurrencyOwnBeneficiaryBillAndCardOperations() {
        val repository = repository()
        val before = repository.snapshot()
        expectBankException { repository.transfer(ownTransfer("own-fx", 1L).copy(destinationAccountId = "usd-savings")) }
        expectBankException { repository.transfer(TransferCommand("beneficiary-fx", "dop-savings", beneficiaryId = "beneficiary-elena", amountMinor = 1L)) }
        expectBankException { repository.pay(PaymentCommand("bill-fx", "usd-savings", billId = "bill-water", amountMinor = 1L)) }
        expectBankException { repository.pay(PaymentCommand("card-fx", "dop-savings", cardId = "card-usd", amountMinor = 1L)) }
        assertEquals(before, repository.snapshot())
    }

    @Test
    fun destinationBalanceOverflowRejectsEntireTransfer() {
        val maximum = initial.copy(accounts = initial.accounts.map { if (it.id == "dop-current") it.copy(balanceMinor = Long.MAX_VALUE) else it })
        val storage = CountingPersistence(Json.encodeToString(maximum))
        val repository = BankRepository(storage)
        expectBankException { repository.transfer(ownTransfer("overflow", 1L)) }
        assertEquals(maximum, repository.snapshot())
        assertEquals(0, storage.writes)
    }

    @Test
    fun partialAndFullBillPaymentsTrackRemainingBalanceAndPaidState() {
        val storage = CountingPersistence()
        val repository = BankRepository(storage)
        val first = repository.pay(PaymentCommand("bill-part", "dop-savings", billId = "bill-water", amountMinor = 10_000L))
        val partial = repository.snapshot().bills.single { it.id == "bill-water" }
        assertEquals(32_500L, partial.amountMinor)
        assertFalse(partial.paid)
        assertEquals(first, repository.pay(PaymentCommand("bill-part", "dop-savings", billId = "bill-water", amountMinor = 10_000L)))
        repository.pay(PaymentCommand("bill-full", "dop-savings", billId = "bill-water", amountMinor = 32_500L))
        val after = repository.snapshot()
        assertTrue(after.bills.single { it.id == "bill-water" }.paid)
        assertEquals(0L, after.bills.single { it.id == "bill-water" }.amountMinor)
        assertEquals(balance(initial, "dop-savings") - 42_500L, balance(after, "dop-savings"))
        assertEquals(2, after.receipts.size)
        assertEquals(after, BankRepository(storage).snapshot())
        expectBankException { repository.pay(PaymentCommand("bill-again", "dop-savings", billId = "bill-water", amountMinor = 1L)) }
        assertEquals(after, repository.snapshot())
    }

    @Test
    fun overpayingBillOrCardDoesNotChangeState() {
        val repository = repository()
        expectBankException { repository.pay(PaymentCommand("bill-over", "dop-savings", billId = "bill-water", amountMinor = 42_501L)) }
        expectBankException { repository.pay(PaymentCommand("card-over", "dop-savings", cardId = "card-dop", amountMinor = 1_875_026L)) }
        assertEquals(initial, repository.snapshot())
    }

    @Test
    fun cardPaymentsReduceOutstandingAndRemainingMinimumWithoutGoingNegative() {
        val repository = repository()
        repository.pay(PaymentCommand("card-min-part", "dop-savings", cardId = "card-dop", amountMinor = 10_000L))
        val partial = repository.snapshot().cards.single { it.id == "card-dop" }
        assertEquals(1_865_025L, partial.outstandingMinor)
        assertEquals(177_503L, partial.minimumMinor)
        repository.pay(PaymentCommand("card-full", "dop-savings", cardId = "card-dop", amountMinor = partial.outstandingMinor))
        val paid = repository.snapshot().cards.single { it.id == "card-dop" }
        assertEquals(0L, paid.outstandingMinor)
        assertEquals(0L, paid.minimumMinor)
        assertEquals(balance(initial, "dop-savings") - 1_875_025L, balance(repository.snapshot(), "dop-savings"))
    }

    @Test
    fun insufficientBillFundsRejectWithoutChangingPendingAmount() {
        val low = initial.copy(accounts = initial.accounts.map { if (it.id == "dop-savings") it.copy(balanceMinor = 100L) else it })
        val repository = BankRepository(MemoryPersistence(Json.encodeToString(low)))
        expectBankException { repository.pay(PaymentCommand("bill-no-funds", "dop-savings", billId = "bill-water", amountMinor = 101L)) }
        assertEquals(low, repository.snapshot())
    }

    @Test
    fun paymentRequiresOneExistingTargetAndPositiveAmount() {
        val repository = repository()
        listOf(
            PaymentCommand("neither", "dop-savings", amountMinor = 1L),
            PaymentCommand("both", "dop-savings", billId = "bill-water", cardId = "card-dop", amountMinor = 1L),
            PaymentCommand("missing", "dop-savings", billId = "missing", amountMinor = 1L),
            PaymentCommand("zero", "dop-savings", billId = "bill-water", amountMinor = 0L),
        ).forEach { expectBankException { repository.pay(it) } }
        assertEquals(initial, repository.snapshot())
    }

    @Test
    fun beneficiaryValidationRejectsBlankNamesInvalidNumbersDuplicatesAndOwnAccounts() {
        val repository = repository()
        expectBankException { repository.addBeneficiary(" ", "Banco de prueba", "123456", Currency.DOP, BeneficiaryKind.OTHER_BANK) }
        expectBankException { repository.addBeneficiary("Nombre", " ", "123456", Currency.DOP, BeneficiaryKind.OTHER_BANK) }
        listOf("12345", "1".repeat(35), "12345a", "123 456", "١٢٣٤٥٦").forEach { number ->
            expectBankException { repository.addBeneficiary("Nombre", "Banco de prueba", number, Currency.DOP, BeneficiaryKind.OTHER_BANK) }
        }
        expectBankException { repository.addBeneficiary("Otro nombre", " banco santa cruz ", "900000002001", Currency.USD, BeneficiaryKind.SAME_BANK) }
        expectBankException { repository.addBeneficiary("Mi cuenta", "Banco Santa Cruz", "900000001001", Currency.DOP, BeneficiaryKind.SAME_BANK) }
        assertEquals(initial, repository.snapshot())
    }

    @Test
    fun beneficiaryAddDeletePersistsAndExistingReceiptSurvivesDeletion() {
        val storage = MemoryPersistence()
        val repository = BankRepository(storage)
        val beneficiary = repository.addBeneficiary("  Nora Demo  ", "  Banco de prueba  ", "123456", Currency.DOP, BeneficiaryKind.OTHER_BANK)
        assertEquals("Nora Demo", beneficiary.name)
        val receipt = repository.transfer(TransferCommand("nora-transfer", "dop-savings", beneficiaryId = beneficiary.id, amountMinor = 100L))
        repository.deleteBeneficiary(beneficiary.id)
        assertTrue(repository.snapshot().beneficiaries.none { it.id == beneficiary.id })
        assertEquals(receipt, repository.snapshot().receipts.single())
        assertEquals(repository.snapshot(), BankRepository(storage).snapshot())
        expectBankException { repository.deleteBeneficiary(beneficiary.id) }
    }

    @Test
    fun beneficiaryAccountAcceptsUpperLengthBoundary() {
        val beneficiary = repository().addBeneficiary("Nombre de prueba", "Banco de prueba", "1".repeat(34), Currency.USD, BeneficiaryKind.OTHER_BANK)
        assertEquals(34, beneficiary.accountNumber.length)
    }

    @Test
    fun profileValidationAndRestartRetainTrimmedDetails() {
        val storage = MemoryPersistence()
        val repository = BankRepository(storage)
        repository.updateProfile("  Laura Demo  ", " laura@example.test ", "+1 (809) 555-0101")
        assertEquals(Profile("Laura Demo", "laura@example.test", "+1 (809) 555-0101"), BankRepository(storage).snapshot().profile)
        val before = repository.snapshot()
        expectBankException { repository.updateProfile("", "laura@example.test", "8095550101") }
        expectBankException { repository.updateProfile("Laura", "bad email", "8095550101") }
        expectBankException { repository.updateProfile("Laura", "laura@example.test", "123") }
        assertEquals(before, repository.snapshot())
    }

    @Test
    fun failedTransferPreservesMemoryStorageAndRetryId() {
        val storage = FailingPersistence()
        val repository = BankRepository(storage)
        val before = repository.snapshot()
        storage.failWrites = true
        expectBankException { repository.transfer(ownTransfer("retry-after-failure", 1_000L)) }
        assertEquals(before, repository.snapshot())
        assertEquals(before, BankRepository(storage).snapshot())
        storage.failWrites = false
        val receipt = repository.transfer(ownTransfer("retry-after-failure", 1_000L))
        assertEquals(1, repository.snapshot().receipts.size)
        assertEquals(receipt, BankRepository(storage).snapshot().receipts.single())
    }

    @Test
    fun failureRollsBackPaymentsBeneficiariesProfileAndReset() {
        val mutations: List<(BankRepository) -> Unit> = listOf(
            { it.pay(PaymentCommand("failed-payment", "dop-savings", billId = "bill-water", amountMinor = 100L)); Unit },
            { it.addBeneficiary("Nora Demo", "Banco de prueba", "123456", Currency.DOP, BeneficiaryKind.OTHER_BANK); Unit },
            { it.deleteBeneficiary("beneficiary-daniel") },
            { it.updateProfile("Nora Demo", "nora@example.test", "8095550101") },
            { it.reset(); Unit },
        )
        mutations.forEach { mutation ->
            val storage = FailingPersistence()
            val repository = BankRepository(storage)
            repository.transfer(ownTransfer("previous", 100L))
            val before = repository.snapshot()
            storage.failWrites = true
            expectBankException { mutation(repository) }
            assertEquals(before, repository.snapshot())
            assertEquals(before, BankRepository(storage).snapshot())
        }
    }

    @Test
    fun corruptSerializationNeverSilentlySeedsOrOverwritesStoredValue() {
        listOf("", "not json", "{}", "{\"accounts\":[]}").forEach { corrupted ->
            val storage = CountingPersistence(corrupted)
            expectBankException { BankRepository(storage) }
            assertEquals(corrupted, storage.read())
            assertEquals(0, storage.writes)
        }
    }

    @Test
    fun semanticCorruptionRejectsNegativeDuplicateAndDanglingRecords() {
        val corruptStates = listOf(
            initial.copy(accounts = initial.accounts.map { if (it.id == "dop-savings") it.copy(balanceMinor = -1L) else it }),
            initial.copy(accounts = initial.accounts + initial.accounts.first()),
            initial.copy(transactions = initial.transactions + initial.transactions.first().copy(id = "dangling", accountId = "missing")),
            initial.copy(bills = initial.bills.map { if (it.id == "bill-water") it.copy(paid = true) else it }),
            initial.copy(cards = initial.cards.map { if (it.id == "card-dop") it.copy(outstandingMinor = it.limitMinor + 1L) else it }),
        )
        corruptStates.forEach { state ->
            val storage = CountingPersistence(Json.encodeToString(state))
            expectBankException { BankRepository(storage) }
            assertEquals(0, storage.writes)
        }
    }

    @Test
    fun corruptedReceiptWithoutMatchingDebitIsRejected() {
        val storage = MemoryPersistence()
        val repository = BankRepository(storage)
        repository.transfer(ownTransfer("receipt-integrity", 100L))
        val corrupted = repository.snapshot().let { it.copy(transactions = it.transactions.filterNot { transaction -> transaction.id == "receipt-integrity:debit" }) }
        expectBankException { BankRepository(MemoryPersistence(Json.encodeToString(corrupted))) }
    }

    @Test
    fun corruptedOwnTransferWithoutMatchingCreditIsRejected() {
        val repository = repository()
        repository.transfer(ownTransfer("credit-integrity", 100L))
        val valid = repository.snapshot()
        val missingCredit = valid.copy(transactions = valid.transactions.filterNot { it.id == "credit-integrity:credit" })
        expectBankException { BankRepository(MemoryPersistence(Json.encodeToString(missingCredit))) }
        val wrongCredit = valid.copy(transactions = valid.transactions.map { if (it.id == "credit-integrity:credit") it.copy(amountMinor = 101L) else it })
        expectBankException { BankRepository(MemoryPersistence(Json.encodeToString(wrongCredit))) }
    }

    @Test
    fun readAndInitialWriteFailuresAreExplicit() {
        expectBankException { BankRepository(object : Persistence {
            override fun read(): String? = throw IllegalStateException("Unreadable storage")
            override fun write(value: String) = Unit
        }) }
        expectBankException { BankRepository(FailingPersistence().apply { failWrites = true }) }
    }

    @Test
    fun snapshotListModificationCannotChangeRepository() {
        val repository = repository()
        val snapshot = repository.snapshot()
        @Suppress("UNCHECKED_CAST")
        (snapshot.accounts as MutableList<Account>).clear()
        assertEquals(initial, repository.snapshot())
    }

    @Test
    fun resetReturnsOriginalFixturesAndPersistsDeterministically() {
        val storage = MemoryPersistence()
        val repository = BankRepository(storage)
        repository.transfer(ownTransfer("before-reset", 100L))
        assertNotEquals(initial, repository.snapshot())
        assertEquals(initial, repository.reset())
        assertEquals(initial, BankRepository(storage).snapshot())
        assertEquals(initial, repository.reset())
    }

    private fun repository(): BankRepository = BankRepository(MemoryPersistence())

    private fun ownTransfer(id: String, amount: Long) = TransferCommand(id, "dop-savings", destinationAccountId = "dop-current", amountMinor = amount)

    private fun balance(state: BankState, id: String): Long = state.accounts.single { it.id == id }.balanceMinor

    private fun expectBankException(action: () -> Unit) {
        try {
            action()
            fail("Expected BankException")
        } catch (error: BankException) {
            assertTrue(error.message.orEmpty().isNotBlank())
        }
    }

    private class CountingPersistence(initial: String? = null) : Persistence {
        private val memory = MemoryPersistence(initial)
        var writes = 0
            private set
        override fun read(): String? = memory.read()
        override fun write(value: String) {
            writes++
            memory.write(value)
        }
    }

    private class FailingPersistence : Persistence {
        private val memory = MemoryPersistence()
        var failWrites = false
        override fun read(): String? = memory.read()
        override fun write(value: String) {
            if (failWrites) throw IllegalStateException("Storage full")
            memory.write(value)
        }
    }
}
