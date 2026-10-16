package com.santacruz.modern.network

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async

/** Session-only read cache. Opening a picker joins its preload instead of issuing another request. */
class LiveTransferOptionsCache internal constructor(
    private val scope: CoroutineScope,
    private val read: suspend (LiveTransferKind) -> LiveTransferOptions,
) {
    constructor(client: MobileBankClient, scope: CoroutineScope) : this(scope, { kind ->
        readLiveTransferOptions(kind) { client.businessRequest("GET", BankProtocol.API + "payee/${kind.contextRoute}") }
    })

    private val lock = Any()
    private val reads = mutableMapOf<LiveTransferKind, Deferred<Result<LiveTransferOptions>>>()

    private fun pending(kind: LiveTransferKind): Deferred<Result<LiveTransferOptions>> = synchronized(lock) {
        reads.getOrPut(kind) {
            scope.async(start = CoroutineStart.LAZY) {
                try { Result.success(read(kind)) }
                catch (cancelled: CancellationException) { throw cancelled }
                catch (failure: Exception) { Result.failure(failure) }
            }
        }
    }

    fun preload() {
        listOf(LiveTransferKind.OWN, LiveTransferKind.SAME_BANK, LiveTransferKind.OTHER_BANK).forEach {
            pending(it).start()
        }
    }

    suspend fun get(kind: LiveTransferKind): LiveTransferOptions {
        val pending = pending(kind)
        val result = pending.await()
        if (result.isFailure) synchronized(lock) {
            if (reads[kind] === pending) reads.remove(kind)
        }
        return result.getOrThrow()
    }

    /** Cancel before forgetting the session; late responses have no cache entry to repopulate. */
    fun clear() = synchronized(lock) {
        reads.values.forEach { it.cancel() }
        reads.clear()
    }
}
