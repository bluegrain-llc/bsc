package com.santacruz.modern.network

import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.*
import org.junit.Test

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class LiveTransferOptionsCacheTest {
    private fun options(kind: LiveTransferKind) = LiveTransferOptions(kind, emptyList(), emptyList(), JsonObject(emptyMap()))

    @Test fun preloadStartsAllTransferKindsAndPickerJoinsPendingRequest() = runTest {
        val gate = CompletableDeferred<Unit>()
        val calls = mutableListOf<LiveTransferKind>()
        val cache = LiveTransferOptionsCache(backgroundScope) { kind ->
            calls += kind; gate.await(); options(kind)
        }
        cache.preload()
        runCurrent()
        assertEquals(listOf(LiveTransferKind.OWN, LiveTransferKind.SAME_BANK, LiveTransferKind.OTHER_BANK), calls)
        val first = async { cache.get(LiveTransferKind.SAME_BANK) }
        val second = async { cache.get(LiveTransferKind.SAME_BANK) }
        runCurrent()
        assertFalse(first.isCompleted)
        assertEquals(3, calls.size)
        gate.complete(Unit)
        assertSame(first.await(), second.await())
        assertSame(first.await(), cache.get(LiveTransferKind.SAME_BANK))
        assertEquals(3, calls.size)
    }

    @Test fun preloadFailureIsQuietAndExplicitRetryCanLoadAgain() = runTest {
        var attempts = 0
        val cache = LiveTransferOptionsCache(backgroundScope) { kind ->
            attempts++
            if (kind == LiveTransferKind.SAME_BANK && attempts <= 3) throw IOException("offline")
            options(kind)
        }
        cache.preload()
        runCurrent()
        assertEquals(3, attempts)
        try { cache.get(LiveTransferKind.SAME_BANK); fail("Expected failed preload") }
        catch (_: IOException) { }
        assertEquals(3, attempts)
        assertEquals(LiveTransferKind.SAME_BANK, cache.get(LiveTransferKind.SAME_BANK).kind)
        assertEquals(4, attempts)
    }

    @Test fun clearingCancelsPendingReadsAndCannotRestorePreviousSessionData() = runTest {
        val gate = CompletableDeferred<Unit>()
        var calls = 0
        val cache = LiveTransferOptionsCache(backgroundScope) { kind ->
            calls++; gate.await(); options(kind)
        }
        cache.preload()
        val waiting = async { cache.get(LiveTransferKind.OTHER_BANK) }
        runCurrent()
        cache.clear()
        runCurrent()
        assertTrue(waiting.isCancelled)
        gate.complete(Unit)
        cache.preload()
        runCurrent()
        assertEquals(6, calls)
        assertEquals(LiveTransferKind.OTHER_BANK, cache.get(LiveTransferKind.OTHER_BANK).kind)
    }
}
