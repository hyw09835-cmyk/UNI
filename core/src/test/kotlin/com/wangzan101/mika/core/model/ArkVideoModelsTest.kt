package com.wangzan101.mika.core.model

import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ArkVideoModelsTest {
    private lateinit var server: MockWebServer

    @Before fun setUp() { server = MockWebServer().also { it.start() } }
    @After fun tearDown() { server.shutdown() }

    @Test fun parseKeepsOnlyVideoGenerationAndSortsCheapestFirst() {
        val root = Json.parseToJsonElement(
            """{"object":"list","data":[
              {"id":"doubao-seed-2-1-pro","name":"seed","domain":"VLM"},
              {"id":"doubao-seedance-2-0-260128","name":"Seedance-2.0","version":"260128","domain":"VideoGeneration"},
              {"id":"doubao-seedance-2-0-mini-260615","name":"Seedance-2.0-mini","version":"260615","domain":"VideoGeneration"},
              {"id":"doubao-seedance-2-5-flash-261115","name":"Seedance-2.5-flash","domain":"VideoGeneration"}
            ]}""",
        )
        val list = ArkVideoModels.parse(root as kotlinx.serialization.json.JsonObject)
        assertEquals(
            listOf(
                "doubao-seedance-2-0-mini-260615",
                "doubao-seedance-2-5-flash-261115",
                "doubao-seedance-2-0-260128",
            ),
            list.map { it.id },
        )
        assertTrue(list.first().label.contains("mini", ignoreCase = true))
    }

    @Test fun listCallsOfficialModelsEndpoint() = runTest {
        server.enqueue(
            MockResponse().setHeader("Content-Type", "application/json").setBody(
                """{"data":[{"id":"doubao-seedance-2-0-mini-260615","name":"mini","domain":"VideoGeneration"}]}""",
            ),
        )
        val base = server.url("/api/v3/").toString().trimEnd('/')
        val result = ArkVideoModels.list(base, "sk-test", OkHttpClient()).getOrThrow()
        assertEquals(listOf("doubao-seedance-2-0-mini-260615"), result.map { it.id })
        val req = server.takeRequest()
        assertEquals("GET", req.method)
        assertEquals("/api/v3/models", req.path)
        assertEquals("Bearer sk-test", req.getHeader("Authorization"))
    }

    @Test fun arkSeedanceListModelsUsesSameEndpoint() = runTest {
        server.enqueue(
            MockResponse().setHeader("Content-Type", "application/json").setBody(
                """{"data":[{"id":"doubao-seedance-2-0-mini-260615","domain":"VideoGeneration"}]}""",
            ),
        )
        val base = server.url("/api/v3").toString().trimEnd('/')
        val result = ArkSeedance.listModels(base, "k", OkHttpClient()).getOrThrow()
        assertEquals("doubao-seedance-2-0-mini-260615", result.single().id)
    }
}
