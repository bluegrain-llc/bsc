package com.santacruz.modern.network

import com.santacruz.modern.data.Account
import com.santacruz.modern.data.Currency
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/** Memory-only history reads shared by Home and the account's paginated history. */
class LiveActivityCache internal constructor(
    private val scope: CoroutineScope,
    private val read: suspend (Account, Int) -> BankTransactions,
) {
    constructor(client: MobileBankClient, scope: CoroutineScope) : this(scope, { account, page ->
        client.transactions(account, page = page)
    })

    private data class Key(val id: String, val currency: Currency, val page: Int)
    private val lock = Any()
    private val reads = mutableMapOf<Key, Deferred<Result<BankTransactions>>>()

    suspend fun get(account: Account, page: Int = 0): BankTransactions {
        val key = Key(account.id, account.currency, page)
        val pending = synchronized(lock) {
            reads.getOrPut(key) {
                scope.async(start = CoroutineStart.LAZY) {
                    try {
                        val result = read(account, page)
                        currentCoroutineContext().ensureActive()
                        Result.success(result)
                    } catch (cancelled: CancellationException) { throw cancelled }
                    catch (failure: Exception) { Result.failure(failure) }
                }
            }
        }
        val result = pending.await()
        if (result.isFailure) synchronized(lock) {
            if (reads[key] === pending) reads.remove(key)
        }
        return result.getOrThrow()
    }

    /** Retain completed reads, but an obsolete account must not keep a request running. */
    fun select(account: Account) = synchronized(lock) {
        val obsolete = reads.filter { (key, value) ->
            (key.id != account.id || key.currency != account.currency) && !value.isCompleted
        }.keys
        obsolete.forEach { reads.remove(it)?.cancel() }
    }

    fun clear() = synchronized(lock) {
        reads.values.forEach { it.cancel() }
        reads.clear()
    }
}
