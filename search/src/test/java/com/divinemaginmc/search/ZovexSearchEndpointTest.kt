package com.divinemaginmc.search

import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The search endpoint is user-supplied (`ZovexOptions.endpoint`), not compile-time: this app
 * does not ship a host it operates for that provider. Two things therefore have to hold.
 *
 * 1. A fresh instance is unconfigured — no default URL creeps back in.
 * 2. Calling search while unconfigured fails *before* any network call, with a message that
 *    tells the user where to fix it. If it instead fell through to `Request.Builder().url("")`,
 *    the user would see an opaque `IllegalArgumentException: Expected URL scheme`.
 */
class ZovexSearchEndpointTest {

    @Test
    fun `a fresh Zovex option set has no endpoint`() {
        assertEquals("", SearchServiceOptions.ZovexOptions().endpoint)
    }

    @Test
    fun `endpoint survives a JSON round trip`() {
        val json = Json
        val options = SearchServiceOptions.ZovexOptions(
            apiKey = "k",
            endpoint = "https://search.example.com/v1/search",
        )
        val encoded = json.encodeToString(SearchServiceOptions.ZovexOptions.serializer(), options)
        val decoded = json.decodeFromString(SearchServiceOptions.ZovexOptions.serializer(), encoded)

        assertEquals("https://search.example.com/v1/search", decoded.endpoint)
    }

    @Test
    fun `search without an endpoint fails with a pointer to the setting`() = runBlocking {
        val result = ZovexSearchService.search(
            params = buildJsonObject { put("query", "zovex") },
            commonOptions = SearchCommonOptions(),
            serviceOptions = SearchServiceOptions.ZovexOptions(apiKey = "k"),
        )

        assertTrue("expected a failure, got $result", result.isFailure)
        val message = result.exceptionOrNull()?.message.orEmpty()
        assertTrue("message should name the setting, was: $message", message.contains("endpoint"))
    }
}
