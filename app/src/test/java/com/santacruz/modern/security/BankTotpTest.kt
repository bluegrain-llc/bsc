package com.santacruz.modern.security

import com.santacruz.modern.network.BankProtocol
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

class BankTotpTest {
    @Test fun rfc6238VectorsForAllSupportedAlgorithmsIncludingBeyond2038() {
        val times = listOf(59L, 1111111109, 1111111111, 1234567890, 2000000000, 20000000000)
        val vectors = mapOf(
            "sha1" to listOf("94287082", "07081804", "14050471", "89005924", "69279037", "65353130"),
            "sha256" to listOf("46119246", "68084774", "67062674", "91819424", "90698825", "77737706"),
            "sha512" to listOf("90693936", "25091201", "99943326", "93441116", "38618901", "47863826"))
        vectors.forEach { (algorithm, expected) ->
            val length = when (algorithm) { "sha1" -> 20; "sha256" -> 32; else -> 64 }
            val secret = ByteArray(length) { "1234567890"[it % 10].code.toByte() }
            val token = TotpParameters(base32(secret), digits = 8, algorithm = algorithm)
            assertEquals(expected, times.map(token::code))
        }
    }
    @Test fun bankDefaultsAndStepBoundariesPreserveLeadingZeros() {
        val token = TotpParameters.fromBank(BankProtocol.json.parseToJsonElement("""{"secretB32":"GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ"}""").jsonObject)
        assertEquals("287082", token.code(59))
        assertEquals("081804", token.code(1111111109))
        assertEquals(1, token.remaining(59)); assertEquals(30, token.remaining(60))
        assertEquals(token.code(30), token.code(59)); assertNotEquals(token.code(59), token.code(60))
    }
    @Test fun bankAsciiDecoderAndShortKeyExpansionArePreserved() {
        val bytes = ByteArray(20) { (128 + it).toByte() }
        val data = BankProtocol.json.parseToJsonElement("""{"secretB32":"${base32(bytes)}"}""").jsonObject
        val bank = TotpParameters.fromBank(data)
        val expected = TotpParameters(base32(ByteArray(20) { it.toByte() }))
        assertEquals(expected.code(1234567890), bank.code(1234567890))
        val short = "abcdefghijklmnop".toByteArray()
        val padded = ByteArray(20) { short[it % short.size] }
        assertEquals(TotpParameters(base32(padded)).code(59), TotpParameters(base32(short), keyEncoding = "ascii").code(59))
        val withEncoding = BankProtocol.json.parseToJsonElement("""{"secretB32":"${base32(bytes)}","encoding":"ascii"}""").jsonObject
        // Wire compatibility uses hex key normalization when encoding is present.
        assertEquals(TotpParameters(base32(bytes)).code(59), TotpParameters.fromBank(withEncoding).code(59))
    }
    @Test fun nativeCodesMatchSixtyIndependentPythonVectors() {
        val input = javaClass.getResourceAsStream("/totp/independent-vectors.json")!!.bufferedReader().use { it.readText() }
        val rows = BankProtocol.json.parseToJsonElement(input).jsonArray
        assertEquals(60, rows.size)
        for ((index, row) in rows.withIndex()) {
            val value = row.jsonObject
            val parameters = TotpParameters.fromBank(value["parameters"]!!.jsonObject)
            assertEquals("Independent fixture $index", value["expected"]!!.jsonPrimitive.content,
                parameters.code(value["epochSeconds"]!!.jsonPrimitive.long))
        }
    }
    @Test fun invalidParametersFailClosedAndSecretsAreRedacted() {
        val secret = "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ"
        for (data in listOf("{}", """{"secret":"$secret"}""", """{"secretB32":"invalid!"}""", """{"secretB32":"$secret","digits":2}""", """{"secretB32":"$secret","step":0}""", """{"secretB32":"$secret","algorithm":"md5"}""")) {
            try { TotpParameters.fromBank(BankProtocol.json.parseToJsonElement(data).jsonObject); fail("Accepted invalid parameters") } catch (_: IllegalArgumentException) { } catch (_: IllegalStateException) { }
        }
        assertFalse(TotpParameters(secret).toString().contains(secret))
        assertFalse(TokenRecord(TokenAccount("fake-user", "fake-customer", "fake-device"), TokenPhase.ACTIVE, TotpParameters(secret)).toString().contains("fake-user"))
    }
    @Test fun onlyConfirmedTokenForSameDeviceAndOwnerCanGenerateAnAuthorization() {
        val store = MemoryTokenStore()
        val owner = TokenAccount("fake-user", "customer-1", "device-1")
        val params = TotpParameters("GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ")
        for (phase in TokenPhase.entries) {
            store.write(TokenRecord(owner, phase, params))
            assertEquals(if (phase == TokenPhase.ACTIVE) "287082" else null, store.codeFor("fake-user", "customer-1", "device-1", 59))
        }
        store.write(TokenRecord(owner, TokenPhase.ACTIVE, params))
        assertNull(store.codeFor("other-user", "customer-1", "device-1", 59))
        assertNull(store.codeFor("fake-user", "customer-2", "device-1", 59))
        assertNull(store.codeFor("fake-user", "customer-1", "device-2", 59))
        assertEquals("287082", store.codeFor("fake-user", null, "device-1", 59))
    }
    private fun base32(bytes: ByteArray): String {
        val alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"
        return buildString {
            var buffer = 0; var bits = 0
            for (byte in bytes) {
                buffer = (buffer shl 8) or (byte.toInt() and 255); bits += 8
                while (bits >= 5) { bits -= 5; append(alphabet[(buffer shr bits) and 31]) }
            }
            if (bits > 0) append(alphabet[(buffer shl (5 - bits)) and 31])
        }
    }
}

class MemoryTokenStore : TokenStore {
    var value: TokenRecord? = null
    var failWritePhase: TokenPhase? = null
    override fun read() = value
    override fun write(record: TokenRecord) { if (record.phase == failWritePhase) error("Fake storage failure"); value = record }
    override fun clear() { value = null }
}
