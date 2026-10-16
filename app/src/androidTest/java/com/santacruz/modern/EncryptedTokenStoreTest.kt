package com.santacruz.modern

import androidx.test.platform.app.InstrumentationRegistry
import com.santacruz.modern.security.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Test

class EncryptedTokenStoreTest {
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val store get() = EncryptedTokenStore(context)
    @After fun cleanup() { store.clear() }
    @Test fun separateVaultInstancesCannotStartTwoEnrollmentsOrOverwriteANewerPhase() {
        store.clear()
        val first = TokenRecord(TokenAccount("fixture-user", "fixture-customer", "fixture-device"), TokenPhase.REQUESTING)
        val other = TokenRecord(first.account, TokenPhase.REQUESTING)
        val gate = java.util.concurrent.CountDownLatch(1)
        val executor = java.util.concurrent.Executors.newFixedThreadPool(2)
        try {
            val futures = listOf(first, other).map { record -> executor.submit<Boolean> { gate.await(); EncryptedTokenStore(context).compareAndSet(null, record) } }
            gate.countDown()
            assertEquals(1, futures.count { it.get() })
        } finally { executor.shutdownNow() }
        val current = store.read()!!
        val next = current.withPhase(TokenPhase.PROOF)
        assertTrue(store.compareAndSet(current, next))
        assertFalse(EncryptedTokenStore(context).compareAndSet(current, current.withPhase(TokenPhase.ACTIVE)))
        assertEquals(TokenPhase.PROOF, store.read()!!.phase)
    }
    @Test fun keystoreEncryptsSeedIdentityAndPendingPhaseAcrossStoreRecreation() {
        store.clear()
        val seed = "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ"
        val record = TokenRecord(TokenAccount("fixture-user", "fixture-customer", "fixture-device"), TokenPhase.PROOF, TotpParameters(seed))
        store.write(record)
        val preferences = context.getSharedPreferences("santacruz_native_token", 0)
        val first = preferences.getString("record", null)!!
        for (secret in listOf(seed, "fixture-user", "fixture-customer", "fixture-device", "PROOF")) assertFalse(first.contains(secret))
        val restored = store.read()!!
        assertEquals(TokenPhase.PROOF, restored.phase)
        assertEquals("287082", restored.parameters!!.code(59))
        store.write(record)
        assertNotEquals(first, preferences.getString("record", null))
        preferences.edit().putString("record", first.replace("ciphertext", "corrupted")).commit()
        try { store.read(); fail("Corrupted token silently accepted") } catch (_: org.json.JSONException) { }
        assertTrue(preferences.contains("record")) // Never silently forget a possibly bank-active token.
        store.clear(); assertNull(store.read())
    }
}
