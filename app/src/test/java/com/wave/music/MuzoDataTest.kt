package com.wave.music

import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MuzoDataTest {
    private class FakeTransport(private val handler: (String, Map<String, String>) -> MuzoHttpResponse) : MuzoTransport {
        val requests = mutableListOf<Pair<String, Map<String, String>>>()
        override suspend fun get(url: String, headers: Map<String, String>): MuzoHttpResponse {
            requests += url to headers
            return handler(url, headers)
        }
    }

    private class MemoryCredentialStore(var value: String? = null) : MuzoCredentialStore {
        var writes = 0
        override suspend fun read(): String? = value
        override suspend fun write(key: String): Boolean { writes++; value = key; return true }
        override suspend fun clear() { value = null }
    }

    private val key = "muzo_live_test_key_123456"
    private val usageBody = """{"status":"ok","usageToday":12,"dailyLimit":100,"remainingToday":88}"""
    private val streamBody = """{"id":"dQw4w9WgXcQ","format":"flac","url":"https://cdn-a.example.test/muzo/cdn/flac/lossless/dQw4w9WgXcQ","urls":["https://cdn-a.example.test/muzo/cdn/flac/lossless/dQw4w9WgXcQ","https://cdn-b.example.test/muzo/cdn/flac/lossless/dQw4w9WgXcQ","https://cdn-c.example.test/muzo/cdn/flac/lossless/dQw4w9WgXcQ"],"cdnInstances":["https://cdn-a.example.test","https://cdn-b.example.test","https://cdn-c.example.test"],"quality":"lossless_24bit"}"""

    @After fun clearAuth() = MuzoStreamAuth.clear()

    @Test fun usageUsesApiKeyHeaderAndParsesRealFields() = runBlocking {
        val transport = FakeTransport { _, _ -> MuzoHttpResponse(200, usageBody) }
        val client = MuzoClient(transport = transport)
        val result = client.fetchUsage(key)
        assertTrue(result is MuzoResult.Success)
        val usage = (result as MuzoResult.Success).value
        assertEquals(12, usage.usedToday)
        assertEquals(100, usage.dailyLimit)
        assertEquals(88, usage.remainingToday)
        val (url, headers) = transport.requests.single()
        assertTrue(url.endsWith("/api/v1/user/usage"))
        assertEquals(key, headers["X-API-Key"])
        assertFalse(headers.containsKey("Authorization"))
        assertFalse(url.contains(key))
    }

    @Test fun streamSelectsLosslessAndParsesAllowedCdnHosts() = runBlocking {
        MuzoStreamAuth.setKey(key)
        val transport = FakeTransport { _, _ -> MuzoHttpResponse(200, streamBody) }
        val client = MuzoClient(transport = transport)
        val result = client.resolveStream("dQw4w9WgXcQ", preferLossless = true, allowFallback = true)
        assertTrue(result is MuzoResult.Success)
        val selection = (result as MuzoResult.Success).value
        assertEquals(AudioFileFormat.FLAC, selection.format)
        assertEquals("audio/flac", selection.mimeType)
        assertEquals(listOf("cdn-a.example.test", "cdn-b.example.test", "cdn-c.example.test"), selection.allowedHosts.sorted())
        assertTrue(selection.url.startsWith("https://cdn-a.example.test/"))
        val headers = transport.requests.single().second
        assertEquals("Bearer $key", headers["Authorization"])
        MuzoStreamAuth.rememberHosts(selection.allowedHosts)
        assertTrue(MuzoStreamAuth.isAllowedHost("cdn-a.example.test", "https"))
        assertFalse(MuzoStreamAuth.isAllowedHost("cdn-other.example.test", "https"))
        assertFalse(MuzoStreamAuth.isAllowedHost("cdn-a.example.test", "http"))
    }

    @Test fun losslessWithoutFallbackRejectsLossyOnlyResponse() = runBlocking {
        MuzoStreamAuth.setKey(key)
        val body = """{"m4aUrl":"https://cdn-a.example.test/muzo/cdn/m4a/stream/dQw4w9WgXcQ","cdnInstances":["https://cdn-a.example.test"]}"""
        val client = MuzoClient(transport = FakeTransport { _, _ -> MuzoHttpResponse(200, body) })
        val noFallback = client.resolveStream("dQw4w9WgXcQ", preferLossless = true, allowFallback = false)
        assertEquals(MuzoResult.Failure(MuzoFailureReason.Unavailable), noFallback)
        val fallback = client.resolveStream("dQw4w9WgXcQ", preferLossless = true, allowFallback = true)
        assertEquals(AudioFileFormat.AAC, (fallback as MuzoResult.Success).value.format)
    }

    @Test fun rateLimitPreservesRetryAfterAndInvalidKeyDoesNotLeakBody() = runBlocking {
        val rate = MuzoClient(transport = FakeTransport { _, _ -> MuzoHttpResponse(429, "secret-ish-body", retryAfterMs = 42_000) })
        assertEquals(MuzoResult.Failure(MuzoFailureReason.RateLimited, 42_000), rate.fetchUsage(key))
        val invalid = MuzoClient(transport = FakeTransport { _, _ -> MuzoHttpResponse(401, key) })
        val result = invalid.fetchUsage(key)
        assertEquals(MuzoFailureReason.InvalidKey, (result as MuzoResult.Failure).reason)
        assertFalse(result.toString().contains(key))
    }

    @Test fun managerStartsWithoutNetworkAndOnlyPersistsValidatedKey() = runBlocking {
        val store = MemoryCredentialStore()
        val transport = FakeTransport { _, _ -> MuzoHttpResponse(200, usageBody) }
        val manager = MuzoDataManager(store, MuzoClient(transport = transport))
        manager.initialize()
        assertEquals(0, transport.requests.size)
        assertFalse(manager.state.value.configured)

        val failure = manager.validateAndSave("bad key with spaces")
        assertTrue(failure is MuzoResult.Failure)
        assertNull(store.value)
        assertEquals(0, transport.requests.size)

        val ok = manager.validateAndSave(key)
        assertTrue(ok is MuzoResult.Success)
        assertEquals(key, store.value)
        assertTrue(manager.state.value.connected)
        assertEquals(100, manager.state.value.usage?.dailyLimit)
        manager.disconnect()
        assertNull(store.value)
        assertFalse(manager.state.value.configured)
        assertNull(MuzoStreamAuth.currentKey())
    }

    @Test fun paidLookupRotatesAlternateCdnUrlsWithoutRepeatingCreditCall() = runBlocking {
        val store = MemoryCredentialStore(key)
        val transport = FakeTransport { _, _ -> MuzoHttpResponse(200, streamBody) }
        var now = 1_000_000L
        val manager = MuzoDataManager(store, MuzoClient(transport = transport), now = { now })
        manager.initialize()
        assertEquals(0, transport.requests.size)

        val first = manager.resolveStream("ytm:dQw4w9WgXcQ", true, true, null) as MuzoResult.Success
        assertEquals(1, transport.requests.size)
        val second = manager.resolveStream("ytm:dQw4w9WgXcQ", true, true, first.value.url) as MuzoResult.Success
        assertEquals(1, transport.requests.size)
        assertTrue(second.value.url != first.value.url)
        val third = manager.resolveStream("ytm:dQw4w9WgXcQ", true, true, second.value.url) as MuzoResult.Success
        assertEquals(1, transport.requests.size)
        assertTrue(third.value.url != first.value.url && third.value.url != second.value.url)
        val exhausted = manager.resolveStream("ytm:dQw4w9WgXcQ", true, true, third.value.url)
        assertEquals(MuzoResult.Failure(MuzoFailureReason.Unavailable), exhausted)
        assertEquals(1, transport.requests.size)

        now += 31 * 60_000L
        manager.resolveStream("ytm:dQw4w9WgXcQ", true, true, null)
        assertEquals(2, transport.requests.size)
    }
}
