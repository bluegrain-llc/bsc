package com.santacruz.modern.network

import com.santacruz.modern.data.Account
import com.santacruz.modern.data.Currency
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class LiveActivityCacheTest {
    private val account = Account("one", "Savings", "00123456", Currency.DOP, 150025)
    private val rows = BankTransactions(emptyList(), 0)

    @Test fun homeAndHistoryJoinOneReadAndReuseCompletedPages() = runTest {
        val gate = CompletableDeferred<Unit>()
        val calls = mutableListOf<Int>()
        val cache = LiveActivityCache(backgroundScope) { _, page -> calls += page; gate.await(); rows }
        val home = async { cache.get(account) }
        val history = async { cache.get(account) }
        runCurrent()
        assertEquals(listOf(0), calls)
        gate.complete(Unit)
        assertSame(home.await(), history.await())
        assertSame(rows, cache.get(account))
        cache.get(account, 1)
        assertEquals(listOf(0, 1), calls)
    }

    @Test fun differentCurrencyNeverSharesAResultAndFailureCanRetry() = runTest {
        var attempts = 0
        val cache = LiveActivityCache(backgroundScope) { _, _ ->
            attempts++
            if (attempts == 1) throw IOException("fictional offline")
            rows
        }
        try { cache.get(account); fail("Must expose failure") } catch (_: IOException) { }
        cache.get(account)
        cache.get(account.copy(currency = Currency.USD))
        assertEquals(3, attempts)
    }

    @Test fun switchingAccountsCancelsPendingReadAndCanReturnToIt() = runTest {
        val gate = CompletableDeferred<Unit>()
        var attempts = 0
        val cache = LiveActivityCache(backgroundScope) { _, _ -> attempts++; gate.await(); rows }
        val first = async { cache.get(account) }
        runCurrent()
        cache.select(account.copy(id = "two"))
        runCurrent()
        assertTrue(first.isCancelled)
        gate.complete(Unit)
        assertSame(rows, cache.get(account))
        assertEquals(2, attempts)
    }

    @Test fun refreshAndLogoutDiscardCompletedAndPendingData() = runTest {
        val gate = CompletableDeferred<Unit>()
        var attempts = 0
        val cache = LiveActivityCache(backgroundScope) { _, _ -> attempts++; if (attempts > 1) gate.await(); rows }
        cache.get(account)
        cache.clear()
        val next = async { cache.get(account) }
        runCurrent()
        cache.clear()
        runCurrent()
        assertTrue(next.isCancelled)
        gate.complete(Unit)
        cache.get(account)
        assertEquals(3, attempts)
    }
}
